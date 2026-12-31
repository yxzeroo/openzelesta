package zelesta.topka.features.module.impl.combat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.CooldownUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerActionResponseS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.SetPlayerInventoryS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.TimerUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto GApple",
    category = Category.COMBAT,
    desc = "Auto golden apple"
)
@Environment(EnvType.CLIENT)
public class AutoGApple extends Module {
    private static final long CONFIRMATION_TIMEOUT_MS = 1000L;
    private static final long RETRY_DELAY_MS = 100L;
    private static final int OFFHAND_SLOT_ID = 45;
    private static final Logger LOGGER = LoggerFactory.getLogger(AutoGApple.class);
    private static final Executor LOG_EXECUTOR = Executors.newSingleThreadExecutor(action -> {
        Thread thread = new Thread(action, "Auto GApple diagnostics");
        thread.setDaemon(true);
        return thread;
    });
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Health", "Always");
    private final SliderSetting health = new SliderSetting(this, "Health", 10.0F, 2.0F, 20.0F, 0.5F);
    private final BooleanSetting predictHeal = new BooleanSetting(this, "Predict heal", false);
    private final SliderSetting useDelay = new SliderSetting(this, "Use delay", 0.4F, 0.0F, 2.0F, 0.05F);
    private final BooleanSetting onlyEnchanted = new BooleanSetting(this, "Only enchanted", false);
    private final BooleanSetting countAbsorption = new BooleanSetting(this, "Count absorption", true);
    private final BooleanSetting returnSlot = new BooleanSetting(this, "Return slot", true);
    private final BooleanSetting eatAtStart = new BooleanSetting(this, "Eat at start", false);
    private final BooleanSetting skipWithRegen = new BooleanSetting(this, "Skip with regen", false);
    private final BooleanSetting diagnostics = new BooleanSetting(this, "Diagnostics", false);
    private final TimerUtil timerUtil = new TimerUtil();
    private final TimerUtil confirmationTimer = new TimerUtil();
    private int selectedSlot = -1;
    private int eatingSlot = -1;
    private int eatTicks;
    private int startCount;
    private boolean awaitingConfirmation;
    private boolean completionReceived;
    private boolean consumptionConfirmed;
    private boolean originalCountReported;
    private boolean retryPending;
    private Item item;
    private Hand eatingHand;
    private final UUID sessionId = UUID.randomUUID();
    private int attemptCount;
    private int diagnosticsSlot = -1;
    private int sequence = -1;
    private Identifier cooldownGroup;
    private long attemptStartNanos;
    private long stoppedNanos;
    private volatile boolean diagnosticsFailed;

    public static AutoGApple get() {
        return Instance.get(AutoGApple.class);
    }

    public boolean isEating() {
        return this.eatingHand != null;
    }

    public int getEatTicks() {
        return this.eatTicks;
    }

    public boolean holdsMainHand() {
        return this.eatingHand == Hand.MAIN_HAND && this.isUsingGapple();
    }

    public boolean isUsingOffhandGapple() {
        return this.eatingHand == Hand.OFF_HAND && this.isUsingGapple();
    }

    public boolean isUsingGapple() {
        return this.isEating()
            && mc.player != null
            && mc.player.isUsingItem()
            && mc.player.getActiveHand() == this.eatingHand
            && mc.player.getActiveItem().isOf(this.item);
    }

    private boolean isStillEating() {
        return this.isUsingGapple() && mc.player.getItemUseTimeLeft() > 0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.stopEating();
    }

    private boolean isGapple(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        } else {
            return this.onlyEnchanted.getValue()
                ? stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
                : stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
        }
    }

    private int getGappleSlot() {
        if (mc.player == null) {
            return -1;
        } else {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (this.isGapple(stack)) {
                    return i;
                }
            }

            return -1;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (this.shouldLogDiagnostics()) {
            this.logDiagnostic("world_load");
        }

        this.diagnosticsSlot = -1;
        this.clearAttempt();
        this.retryPending = false;
        this.timerUtil.reset();
    }

    public void stopEating() {
        boolean flag7 = this.isUsingGapple() && mc.interactionManager != null;
        if (this.isEating() && this.shouldLogDiagnostics()) {
            this.logDiagnostic("stop release=" + flag7);
        }

        int selectedSlot = this.selectedSlot;
        int eatingSlot = this.eatingSlot;
        this.clearAttempt();
        if (flag7) {
            mc.interactionManager.stopUsingItem(mc.player);
        }

        if (this.stoppedNanos == 0L) {
            this.stoppedNanos = System.nanoTime();
        }

        if (this.returnSlot.getValue() && selectedSlot != -1 && mc.player != null && mc.player.getInventory().getSelectedSlot() == eatingSlot) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
        }

        this.timerUtil.reset();
    }

    private void clearAttempt() {
        this.eatTicks = 0;
        this.eatingHand = null;
        this.item = null;
        this.eatingSlot = -1;
        this.selectedSlot = -1;
        this.awaitingConfirmation = false;
        this.completionReceived = false;
        this.consumptionConfirmed = false;
        this.originalCountReported = false;
    }

    private void swapToOffhand(int i) {
        if (mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i + 36, 40, SlotActionType.SWAP, mc.player);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.player.isAlive()) {
            if (this.isEating()) {
                this.eatTicks++;
                if ((this.eatTicks == 1 || this.eatTicks % 8 == 0) && this.shouldLogDiagnostics()) {
                    this.logDiagnostic("sample " + this.describeState());
                }

                this.checkConsumption();
            } else {
                boolean flag7 = mc.player.isUsingItem() && mc.player.getActiveItem().isOf(Items.SHIELD);
                if ((!mc.player.isUsingItem() || flag7) && !mc.player.isSpectator()) {
                    if (this.eatAtStart.getValue()
                        && mc.player.age == 15
                        && mc.player.getAbsorptionAmount() == 0.0F
                        && !mc.player.hasStatusEffect(StatusEffects.REGENERATION)
                        && !this.isGapple(mc.player.getOffHandStack())) {
                        int gappleSlot = this.getGappleSlot();
                        if (gappleSlot != -1) {
                            this.swapToOffhand(gappleSlot);
                        }
                    }

                    float health = mc.player.getHealth();
                    if (this.countAbsorption.getValue()) {
                        health += mc.player.getAbsorptionAmount();
                    }

                    boolean flag8 = this.predictHeal.getValue() && AttackAura.get().isEnabled() && AttackAura.target != null;
                    boolean flag9 = this.mode.is("Health") && health > this.health.getValue() && !flag8;
                    long l = this.retryPending ? RETRY_DELAY_MS : (long)(this.useDelay.getValue() * 1000.0F);
                    if (!flag9 && this.timerUtil.isReached(l)) {
                        if (!this.skipWithRegen.getValue() || !mc.player.hasStatusEffect(StatusEffects.REGENERATION)) {
                            ItemStack offHandStack = mc.player.getOffHandStack();
                            ItemCooldownManager itemCooldownManager = mc.player.getItemCooldownManager();
                            if (this.isGapple(offHandStack)) {
                                if (!itemCooldownManager.isCoolingDown(offHandStack)) {
                                    if (flag7) {
                                        mc.interactionManager.stopUsingItem(mc.player);
                                    }

                                    this.startEating(Hand.OFF_HAND, 40);
                                }
                            } else {
                                int slot = this.getGappleSlot();
                                if (slot != -1 && !itemCooldownManager.isCoolingDown(mc.player.getInventory().getStack(slot))) {
                                    if (flag7) {
                                        mc.interactionManager.stopUsingItem(mc.player);
                                    }

                                    this.selectedSlot = mc.player.getInventory().getSelectedSlot();
                                    mc.player.getInventory().setSelectedSlot(slot);
                                    this.startEating(Hand.MAIN_HAND, slot);
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (this.isEating() && this.shouldLogDiagnostics()) {
                this.logDiagnostic("abort player_or_world_unavailable");
            }

            this.diagnosticsSlot = -1;
            this.clearAttempt();
        }
    }

    private void startEating(Hand hand, int eatingSlot) {
        ItemStack stackInHand = mc.player.getStackInHand(hand);
        this.eatingHand = hand;
        this.eatingSlot = eatingSlot;
        this.item = stackInHand.getItem();
        this.startCount = stackInHand.getCount();
        if (this.diagnostics.getValue() && !this.diagnosticsFailed) {
            this.attemptCount++;
            this.diagnosticsSlot = eatingSlot;
            this.sequence = -1;
            this.cooldownGroup = mc.player.getItemCooldownManager().getGroup(stackInHand);
            this.attemptStartNanos = System.nanoTime();
            this.stoppedNanos = 0L;
            this.logDiagnostic("start hand=" + hand + " slot=" + eatingSlot + " maxUseTicks=" + stackInHand.getMaxUseTime(mc.player) + " " + this.describeState());
        }

        ActionResult actionResult = mc.interactionManager.interactItem(mc.player, hand);
        if (this.shouldLogDiagnostics()) {
            this.logDiagnostic("interaction accepted=" + actionResult.isAccepted() + " " + this.describeState());
        }

        if (!this.isUsingGapple()) {
            this.finishAttempt("Item use did not start");
        }
    }

    private void checkConsumption() {
        boolean usingGapple = this.isUsingGapple();
        if (!usingGapple || mc.player.getItemUseTimeLeft() <= 0) {
            if (!usingGapple && !this.completionReceived) {
                ItemStack stackInHand = mc.player.getStackInHand(this.eatingHand);
                if (!stackInHand.isOf(this.item) && (!stackInHand.isEmpty() || this.startCount > 1)) {
                    this.finishAttempt("Apple removed from hand during item use");
                    return;
                }
            }

            if (!this.awaitingConfirmation) {
                this.awaitingConfirmation = true;
                this.confirmationTimer.reset();
                if (this.shouldLogDiagnostics()) {
                    this.logDiagnostic("awaiting_confirmation " + this.describeState());
                }
            }

            if ((this.consumptionConfirmed || this.completionReceived) && !usingGapple) {
                this.consumptionConfirmed = true;
                this.finishAttempt("Consumption confirmed");
            } else if (this.confirmationTimer.isReached(CONFIRMATION_TIMEOUT_MS)) {
                this.finishAttempt(this.originalCountReported ? "Server reported the original apple count" : "No consumption confirmation");
            }
        }
    }

    private void finishAttempt(String text) {
        if (this.shouldLogDiagnostics()) {
            this.logDiagnostic(
                "finish result=\""
                    + text
                    + "\" completionPacket="
                    + this.completionReceived
                    + " confirmed="
                    + this.consumptionConfirmed
                    + " originalCountReported="
                    + this.originalCountReported
                    + " "
                    + this.describeState()
            );
        }

        this.retryPending = !this.consumptionConfirmed;
        if (this.diagnostics.getValue()) {
            mc.player.sendMessage(Text.literal("Auto GApple · " + (this.eatingHand == Hand.OFF_HAND ? "offhand" : "main hand") + " · " + text), true);
        }

        this.stopEating();
    }

    @EventHandler(
        priority = -500
    )
    public void onPacket(EventPacket event) {
        Packet<?> packet = event.getPacket();
        boolean cancelled = event.isCancelled();
        if (event.isSend()) {
            if (mc.isOnThread() && this.shouldLogDiagnostics() && isTracedOutgoingPacket(packet)) {
                this.logDiagnostic("c2s event " + this.describePacket(packet) + " cancelled=" + cancelled);
            }
        } else {
            boolean flag7 = packet instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getStatus() == 9
                || packet instanceof EntityStatusEffectS2CPacket
                || packet instanceof SetPlayerInventoryS2CPacket
                || packet instanceof ScreenHandlerSlotUpdateS2CPacket
                || packet instanceof InventoryS2CPacket;
            boolean flag8 = (
                    flag7
                        || packet instanceof PlayerActionResponseS2CPacket
                        || packet instanceof EntityTrackerUpdateS2CPacket
                        || packet instanceof CooldownUpdateS2CPacket
                )
                && this.diagnostics.getValue();
            if (flag7 && !cancelled || flag8) {
                long nanoTime = System.nanoTime();
                mc.execute(() -> {
                    if (flag8 && this.shouldLogDiagnostics() && nanoTime >= this.attemptStartNanos) {
                        this.traceIncoming(packet, cancelled, nanoTime);
                    }

                    if (flag7 && !cancelled) {
                        this.trackConfirmation(packet);
                    }
                });
            }
        }
    }

    private boolean shouldLogDiagnostics() {
        return this.diagnosticsSlot != -1
            && this.diagnostics.getValue()
            && !this.diagnosticsFailed
            && (this.stoppedNanos == 0L || System.nanoTime() - this.stoppedNanos < TimeUnit.SECONDS.toNanos(2L));
    }

    private void logDiagnostic(String text) {
        this.trace(text, System.nanoTime());
    }

    private void trace(String text, long l) {
        long millis = TimeUnit.NANOSECONDS.toMillis(l - this.attemptStartNanos);
        String text6 = Instant.now() + " session=" + this.sessionId + " attempt=" + this.attemptCount + " elapsedMs=" + millis + " " + text + System.lineSeparator();
        LOG_EXECUTOR.execute(() -> {
            if (!this.diagnosticsFailed) {
                Path autoGappleLog = ZelestaPaths.AUTO_GAPPLE_LOG;

                try {
                    Files.createDirectories(autoGappleLog.getParent());
                    Files.writeString(autoGappleLog, text6, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException exception) {
                    this.diagnosticsFailed = true;
                    LOGGER.warn("Could not write Auto GApple diagnostics to {}", autoGappleLog, exception);
                }
            }
        });
    }

    private String describeState() {
        return "tick="
            + this.eatTicks
            + " using="
            + mc.player.isUsingItem()
            + " activeHand="
            + mc.player.getActiveHand()
            + " remainingTicks="
            + mc.player.getItemUseTimeLeft()
            + " offhand="
            + describeStack(mc.player.getOffHandStack())
            + " absorption="
            + mc.player.getAbsorptionAmount()
            + " regeneration="
            + mc.player.hasStatusEffect(StatusEffects.REGENERATION);
    }

    private static String describeStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        } else if (stack.isOf(Items.GOLDEN_APPLE)) {
            return "golden_apple:" + stack.getCount();
        } else if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
            return "enchanted_golden_apple:" + stack.getCount();
        } else {
            return "other";
        }
    }

    public static boolean isTracedOutgoingPacket(Packet<?> packet) {
        if (packet instanceof PlayerInteractItemC2SPacket) {
            return true;
        } else {
            return packet instanceof PlayerActionC2SPacket playerActionC2SPacket
                ? playerActionC2SPacket.getAction() == Action.RELEASE_USE_ITEM || playerActionC2SPacket.getAction() == Action.SWAP_ITEM_WITH_OFFHAND
                : packet instanceof ClickSlotC2SPacket clickSlotC2SPacket
                    && (clickSlotC2SPacket.syncId() == 0 && clickSlotC2SPacket.slot() == 45 || clickSlotC2SPacket.actionType() == SlotActionType.SWAP && clickSlotC2SPacket.button() == 40);
        }
    }

    public void onNetworkWrite(Packet<?> packet, boolean flag7) {
        if (this.isEnabled() && this.diagnostics.getValue()) {
            long nanoTime = System.nanoTime();
            mc.execute(() -> {
                if (this.shouldLogDiagnostics() && nanoTime >= this.attemptStartNanos) {
                    this.trace("c2s netty_write " + this.describePacket(packet) + " flush=" + flag7, nanoTime);
                }
            });
        }
    }

    private String describePacket(Packet<?> packet) {
        if (packet instanceof PlayerInteractItemC2SPacket playerInteractItemC2SPacket) {
            if (this.sequence == -1 && playerInteractItemC2SPacket.getHand() == this.eatingHand) {
                this.sequence = playerInteractItemC2SPacket.getSequence();
            }

            return "use hand=" + playerInteractItemC2SPacket.getHand() + " sequence=" + playerInteractItemC2SPacket.getSequence();
        } else if (packet instanceof PlayerActionC2SPacket playerActionC2SPacket) {
            return "action=" + playerActionC2SPacket.getAction();
        } else {
            ClickSlotC2SPacket clickSlotC2SPacket = (ClickSlotC2SPacket)packet;
            return "offhand_click syncId="
                + clickSlotC2SPacket.syncId()
                + " revision="
                + clickSlotC2SPacket.revision()
                + " slot="
                + clickSlotC2SPacket.slot()
                + " button="
                + clickSlotC2SPacket.button()
                + " action="
                + clickSlotC2SPacket.actionType();
        }
    }

    private void traceIncoming(Packet<?> packet, boolean flag7, long l) {
        if (mc.player != null && mc.world != null) {
            String text;
            if (packet instanceof PlayerActionResponseS2CPacket playerActionResponseS2CPacket) {
                text = "action_ack sequence="
                    + playerActionResponseS2CPacket.sequence()
                    + " matchesUse="
                    + (playerActionResponseS2CPacket.sequence() == this.sequence);
            } else if (packet instanceof CooldownUpdateS2CPacket cooldownUpdateS2CPacket && cooldownUpdateS2CPacket.cooldownGroup().equals(this.cooldownGroup)) {
                text = "item_cooldown group=" + cooldownUpdateS2CPacket.cooldownGroup() + " ticks=" + cooldownUpdateS2CPacket.cooldown();
            } else if (packet instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getEntity(mc.world) == mc.player) {
                text = "consume_item";
            } else if (packet instanceof EntityTrackerUpdateS2CPacket entityTrackerUpdateS2CPacket && entityTrackerUpdateS2CPacket.id() == mc.player.getId()) {
                text = "local_entity_update fields=" + entityTrackerUpdateS2CPacket.trackedValues().stream().map(serializedEntry -> {
                    String text5;
                    if (serializedEntry.value() instanceof Byte byteValue) {
                        text5 = serializedEntry.id() + "=" + Byte.toUnsignedInt(byteValue);
                    } else {
                        text5 = Integer.toString(serializedEntry.id());
                    }

                    return text5;
                }).toList();
            } else if (packet instanceof EntityStatusEffectS2CPacket entityStatusEffectS2CPacket
                && entityStatusEffectS2CPacket.getEntityId() == mc.player.getId()
                && (entityStatusEffectS2CPacket.getEffectId().equals(StatusEffects.ABSORPTION) || entityStatusEffectS2CPacket.getEffectId().equals(StatusEffects.REGENERATION))) {
                String text6 = entityStatusEffectS2CPacket.getEffectId().equals(StatusEffects.ABSORPTION) ? "absorption" : "regeneration";
                text = "effect name=" + text6 + " amplifier=" + entityStatusEffectS2CPacket.getAmplifier() + " durationTicks=" + entityStatusEffectS2CPacket.getDuration();
            } else {
                ItemStack itemStack = this.getUpdatedStack((Packet<?>)packet, this.diagnosticsSlot);
                if (itemStack == null) {
                    return;
                }
                text = "inventory source=" + (switch (packet) {
                    case SetPlayerInventoryS2CPacket setPlayerInventoryS2CPacket -> "player_slot";
                    case ScreenHandlerSlotUpdateS2CPacket screenHandlerSlotUpdateS2CPacket -> {
                        yield "handler_slot syncId="
                            + screenHandlerSlotUpdateS2CPacket.getSyncId()
                            + " revision="
                            + screenHandlerSlotUpdateS2CPacket.getRevision()
                            + " wireSlot="
                            + screenHandlerSlotUpdateS2CPacket.getSlot();
                    }
                    case InventoryS2CPacket inventoryS2CPacket -> {
                        yield "full_inventory syncId=" + inventoryS2CPacket.syncId() + " revision=" + inventoryS2CPacket.revision();
                    }
                    default -> packet.getClass().getSimpleName();
                }) + " slot=" + this.diagnosticsSlot + " stack=" + describeStack(itemStack);
            }

            this.trace("s2c " + text + " cancelled=" + flag7 + " afterStop=" + (this.stoppedNanos != 0L && l >= this.stoppedNanos), l);
        }
    }

    private void trackConfirmation(Packet<?> packet) {
        if (this.isEating() && mc.player != null && mc.world != null) {
            if (packet instanceof EntityStatusS2CPacket entityStatusS2CPacket) {
                if (entityStatusS2CPacket.getEntity(mc.world) == mc.player) {
                    this.completionReceived = true;
                }
            } else if (!this.consumptionConfirmed) {
                if (packet instanceof EntityStatusEffectS2CPacket entityStatusEffectS2CPacket) {
                    this.consumptionConfirmed = this.completionReceived
                        && entityStatusEffectS2CPacket.getEntityId() == mc.player.getId()
                        && (entityStatusEffectS2CPacket.getEffectId().equals(StatusEffects.ABSORPTION) || entityStatusEffectS2CPacket.getEffectId().equals(StatusEffects.REGENERATION));
                } else {
                    ItemStack itemStack = this.getUpdatedStack(packet, this.eatingSlot);
                    if (itemStack != null) {
                        boolean isOf = itemStack.isOf(this.item);
                        if (!this.completionReceived || !itemStack.isEmpty() && (!isOf || itemStack.getCount() >= this.startCount)) {
                            if (isOf && itemStack.getCount() == this.startCount && !this.isStillEating()) {
                                this.originalCountReported = true;
                            }
                        } else {
                            this.consumptionConfirmed = true;
                        }
                    }
                }
            }
        }
    }

    private ItemStack getUpdatedStack(Packet<?> packet, int i) {
        int i2 = i == 40 ? 45 : i + 36;
        int syncId = mc.player.playerScreenHandler.syncId;
        Objects.requireNonNull(packet);

        return switch (packet) {
            case SetPlayerInventoryS2CPacket setPlayerInventoryS2CPacket when setPlayerInventoryS2CPacket.slot() == i -> setPlayerInventoryS2CPacket.contents();
            case ScreenHandlerSlotUpdateS2CPacket screenHandlerSlotUpdateS2CPacket when screenHandlerSlotUpdateS2CPacket.getSyncId() == syncId && screenHandlerSlotUpdateS2CPacket.getSlot() == i2 -> screenHandlerSlotUpdateS2CPacket.getStack();
            case InventoryS2CPacket inventoryS2CPacket when inventoryS2CPacket.syncId() == syncId && i2 < inventoryS2CPacket.contents().size() -> inventoryS2CPacket.contents()
                .get(i2);
            default -> null;
        };
    }
}
