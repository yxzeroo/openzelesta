package zelesta.topka.features.module.impl.combat;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PlayerHeadItem;
import net.minecraft.item.ShieldItem;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Sprint;
import zelesta.topka.inject.HandledScreenAccessor;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.notification.NotificationManager.Type;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;

@ModuleInfo(
    name = "Auto Totem",
    desc = "Auto offhand totem",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoTotem extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(AutoTotem.class);
    }

    private static final int OFFHAND_SWAP_BUTTON = 40;
    private static final int OFFHAND_SLOT_ID = 45;
    private static final float TNT_EXPLOSION_POWER = 4.0F;
    private static final long SWAP_TIMEOUT_MS = 1000L;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final ModeSetting swapMode = new ModeSetting(this, "Swap mode", "Instant", "Hotbar F-Swap");
    private final BooleanSetting alwaysTotem = new BooleanSetting(this, "Always totem", true);
    private final BooleanSetting healthWithElytra = new BooleanSetting(this, "Health with elytra", true);
    private final ModeSetting item = new ModeSetting(this, "Item", "Totem", "Gapple", "Crystal", "Shield");
    private final BooleanSetting gappleOnUse = new BooleanSetting(this, "Gapple on use", true).setVisible(() -> !this.item.is("Totem"));
    private final BooleanSetting crapple = new BooleanSetting(this, "Crapple", true)
        .setVisible(() -> !this.item.is("Totem") && !this.item.is("Crystal"));
    private final SliderSetting shieldHp = new SliderSetting(this, "Shield HP", 8.0F, 1.0F, 20.0F, 0.5F)
        .setVisible(() -> this.item.is("Shield"));
    private final BooleanSetting dynamite = new BooleanSetting(this, "Dynamite", true);
    private final BooleanSetting creeper = new BooleanSetting(this, "Creeper", true);
    private final BooleanSetting anchor = new BooleanSetting(this, "Anchor", true);
    private final BooleanSetting obsidianNearby = new BooleanSetting(this, "Obsidian nearby", false);
    private final SliderSetting distanceToObsidian = new SliderSetting(this, "Distance to obsidian", 4.0F, 1.0F, 8.0F, 1.0F)
        .setVisible(() -> this.obsidianNearby.getValue());
    private final BooleanSetting trident = new BooleanSetting(this, "Trident", false);
    private final SliderSetting distanceToTrident = new SliderSetting(this, "Distance to trident", 10.0F, 1.0F, 20.0F, 0.5F)
        .setVisible(() -> this.trident.getValue());
    private final BooleanSetting fall = new BooleanSetting(this, "Fall", true);
    private final BooleanSetting endCrystal = new BooleanSetting(this, "End Crystal", false);
    private final BooleanSetting lethalCrystal = new BooleanSetting(this, "Lethal crystal", true);
    private final BooleanSetting predictPosition = new BooleanSetting(this, "Predict position", true);
    private final BooleanSetting fallingMace = new BooleanSetting(this, "Falling mace", true);
    private final BooleanSetting bindSwap = new BooleanSetting(this, "Bind swap", false);
    private final BindSetting swapBind = new BindSetting(this, "Swap bind");
    private final BooleanSetting noSwapWhileEating = new BooleanSetting(this, "No swap while eating", true);
    private final SliderSetting health = new SliderSetting(this, "Health", 4.0F, 1.0F, 20.0F, 0.5F);
    private final SliderSetting healthWhileUsingElytra = new SliderSetting(this, "Health while using elytra", 9.0F, 0.0F, 20.0F, 0.5F)
        .setVisible(() -> this.healthWithElytra.getValue());
    private final SliderSetting distanceToCrystal = new SliderSetting(this, "Distance to crystal", 4.0F, 1.0F, 10.0F, 1.0F)
        .setVisible(() -> this.endCrystal.getValue());
    private final SliderSetting distanceToTnt = new SliderSetting(this, "Distance to TNT", 30.0F, 3.0F, 50.0F, 1.0F)
        .setVisible(() -> this.dynamite.getValue());
    private final SliderSetting maceRange = new SliderSetting(this, "Mace range", 6.0F, 1.0F, 16.0F, 0.5F)
        .setVisible(() -> this.fallingMace.getValue());
    private final SliderSetting maceHeight = new SliderSetting(this, "Mace height", 2.0F, 1.0F, 10.0F, 0.5F)
        .setVisible(() -> this.fallingMace.getValue());
    private final BooleanSetting doNotSwapIfOrb = new BooleanSetting(this, "Do not swap if orb", false);
    private final ModeSetting totemPreference = new ModeSetting(this, "Totem preference", "Non-enchanted", "Enchanted", "Any");
    private final BooleanSetting takeFromHotbar = new BooleanSetting(this, "Take from hotbar", true);
    private final BooleanSetting randomTotemSlot = new BooleanSetting(this, "Random totem slot", false);
    private final SliderSetting swapBackDelay = new SliderSetting(this, "Swap back delay", 0.5F, 0.0F, 5.0F, 0.1F);
    private final SliderSetting cooldownAfterPop = new SliderSetting(this, "Cooldown after pop", 0.0F, 0.0F, 5000.0F, 50.0F);
    private final BooleanSetting swapNotifications = new BooleanSetting(this, "Swap notifications", true);
    private final BooleanSetting legitBypass = new BooleanSetting(this, "Legit bypass", false);
    private final ModeSetting bypassMode = new ModeSetting(this, "Bypass mode", "Silent", "Open inv", "Strict inv")
        .setVisible(() -> this.legitBypass.getValue());
    private final SliderSetting legitDelayMin = new SliderSetting(this, "Legit delay min", 0.0F, 0.0F, 1000.0F, 10.0F)
        .setVisible(() -> this.legitBypass.getValue());
    private final SliderSetting legitDelayMax = new SliderSetting(this, "Legit delay max", 60.0F, 0.0F, 1500.0F, 10.0F)
        .setVisible(() -> this.legitBypass.getValue());
    private final BooleanSetting stopSprint = new BooleanSetting(this, "Stop sprint", true)
        .setVisible(() -> this.legitBypass.getValue() && this.bypassMode.is("Silent"));
    private final BooleanSetting moveCursor = new BooleanSetting(this, "Move cursor", true)
        .setVisible(() -> this.legitBypass.getValue() && !this.bypassMode.is("Silent"));
    private final BooleanSetting hotbarTotem = new BooleanSetting(this, "Hotbar totem", false)
        .setVisible(() -> this.legitBypass.getValue() && !this.bypassMode.is("Silent"));
    private final SliderSetting hotbarTotemSlot = new SliderSetting(this, "Hotbar totem slot", 9.0F, 1.0F, 9.0F, 1.0F)
        .setVisible(() -> this.hotbarTotem.getValue() && this.legitBypass.getValue() && !this.bypassMode.is("Silent"));
    private final BooleanSetting instantReTotem = new BooleanSetting(this, "Instant re-totem", true);
    private final BooleanSetting totemguardBypass = new BooleanSetting(this, "TotemGuard bypass", false);
    private final SliderSetting reactionMin = new SliderSetting(this, "Reaction min", 450.0F, 420.0F, 1500.0F, 10.0F)
        .setVisible(() -> this.totemguardBypass.getValue() && !this.legitBypass.getValue());
    private final SliderSetting reactionMax = new SliderSetting(this, "Reaction max", 750.0F, 420.0F, 2000.0F, 10.0F)
        .setVisible(() -> this.totemguardBypass.getValue() && !this.legitBypass.getValue());
    private final SliderSetting clickDelayMin = new SliderSetting(this, "Click delay min", 120.0F, 100.0F, 500.0F, 10.0F)
        .setVisible(() -> this.totemguardBypass.getValue() && !this.legitBypass.getValue());
    private final SliderSetting clickDelayMax = new SliderSetting(this, "Click delay max", 280.0F, 100.0F, 800.0F, 10.0F)
        .setVisible(() -> this.totemguardBypass.getValue() && !this.legitBypass.getValue());
    private final MultiBooleanSetting numberKey = new MultiBooleanSetting(
            this,
            "Swap patterns",
            new BooleanSetting("Swap", true),
            new BooleanSetting("Pickup", true),
            new BooleanSetting("Number key", true)
        )
        .setVisible(() -> this.legitBypass.getValue() || this.totemguardBypass.getValue());
    private final BooleanSetting duplicateSlotGuard = new BooleanSetting(this, "Duplicate slot guard", true)
        .setVisible(() -> this.legitBypass.getValue() || this.totemguardBypass.getValue());
    private final Queue<Packet<?>> heldPackets = new ConcurrentLinkedQueue<>();
    private final Deque<Vec3d> positionHistory = new ArrayDeque<>(4);
    private final List<Vec3d> crystalPositions = new ArrayList<>();
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private ItemStack previousOffhandStack = ItemStack.EMPTY;
    private int previousItemSlot = -1;
    private int safeTicks;
    private boolean hasPreviousItem;
    private int lastNotifiedSlot = -1;
    private int lastSentSlot = -1;
    private volatile boolean recheckPending;
    private SwapState swapState = SwapState.IDLE;
    private SwapMode type;
    private int sourceSlot = -1;
    private int swapHotbarSlot = -1;
    private int targetSlot = 40;
    private int swapStep;
    private long nextStepTime;
    private long swapDeadline;
    private boolean openedInventory;
    private boolean movementLocked;
    private boolean sprintStopped;
    private boolean insertingTotem;
    private double cursorX = Double.NaN;
    private double cursorY = Double.NaN;

    public static AutoTotem get() {
        return Instance.get(AutoTotem.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!nativeModuleGate) {
            return;
        }

        if (event.isSend()) {
            this.filterDuplicateSlotPacket(event);
        } else {
            Packet packet = event.getPacket();
            if (packet instanceof UpdateSelectedSlotS2CPacket) {
                this.lastSentSlot = -1;
            } else if (packet instanceof EntityStatusS2CPacket || packet instanceof EntitySpawnS2CPacket || packet instanceof BlockUpdateS2CPacket || packet instanceof ExplosionS2CPacket || packet instanceof HealthUpdateS2CPacket || packet instanceof ScreenHandlerSlotUpdateS2CPacket || packet instanceof InventoryS2CPacket) {
                this.heldPackets.add(packet);
                if (packet instanceof EntityStatusS2CPacket && ((EntityStatusS2CPacket)packet).getStatus() == 35) {
                    this.recheckPending = true;
                } else if (packet instanceof EntitySpawnS2CPacket && ((EntitySpawnS2CPacket)packet).getEntityType() == EntityType.END_CRYSTAL || packet instanceof BlockUpdateS2CPacket && ((BlockUpdateS2CPacket)packet).getState().isOf(Blocks.RESPAWN_ANCHOR) || packet instanceof HealthUpdateS2CPacket || packet instanceof ExplosionS2CPacket || packet instanceof ScreenHandlerSlotUpdateS2CPacket || packet instanceof InventoryS2CPacket) {
                    this.recheckPending = true;
                }
            }
        }
    }

    private void filterDuplicateSlotPacket(EventPacket event) {
        if (this.isDuplicateSlotGuardActive()) {
            Packet packet = event.getPacket();
            if (packet instanceof UpdateSelectedSlotC2SPacket) {
                int selectedSlot = ((UpdateSelectedSlotC2SPacket)packet).getSelectedSlot();
                if (selectedSlot != this.lastSentSlot) {
                    this.lastSentSlot = selectedSlot;
                } else {
                    event.cancel();
                }
            }
        }
    }

    private boolean isDuplicateSlotGuardActive() {
        return (this.legitBypass.getValue() || this.totemguardBypass.getValue()) && this.duplicateSlotGuard.getValue();
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.movementLocked && mc.player != null) {
            PlayerInput input = event.getInput();
            event.setForward(0.0F);
            event.setStrafe(0.0F);
            event.setInput(new PlayerInput(false, false, false, false, false, input.sneak(), false));
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (nativeModuleGate) {
            if (this.isPlayerReady()) {
                this.processPackets();
                this.recordPosition();
                this.updateTotem();
                this.crystalPositions.clear();
                this.recheckPending = false;
            } else {
                this.resetState(true);
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (nativeModuleGate && this.recheckPending) {
            this.recheckPending = false;
            if (this.isPlayerReady()) {
                this.processPackets();
                this.updateTotem();
                this.crystalPositions.clear();
            } else {
                this.resetState(true);
            }
        }
    }

    private boolean isPlayerReady() {
        return mc.player != null && mc.world != null && mc.interactionManager != null && mc.player.isAlive() && !mc.player.isSpectator();
    }

    public boolean isSwapping() {
        return this.isEnabled()
            && (this.movementLocked || this.swapState == SwapState.EXECUTING || this.swapState == SwapState.OPENING_INV || this.swapState == SwapState.CLOSING_INV);
    }

    public boolean holdsSprint() {
        return this.isEnabled() && this.movementLocked;
    }

    private void processPackets() {
        Packet<?> packet;
        while ((packet = this.heldPackets.poll()) != null) {
            if (packet instanceof EntityStatusS2CPacket statusPacket) {
                if (statusPacket.getStatus() == 35 && statusPacket.getEntity(mc.world) == mc.player) {
                    this.stopWatchShadow.reset();
                    this.lastNotifiedSlot = -1;
                    this.safeTicks = 0;
                    if (this.instantReTotem.getValue()) {
                        this.clearPoppedTotem();
                    }

                    if (this.swapState == SwapState.WAITING || this.targetSlot != 40) {
                        this.resetSwap(false);
                    }
                }
            } else if (packet instanceof EntitySpawnS2CPacket spawnPacket) {
                if (spawnPacket.getEntityType() == EntityType.END_CRYSTAL) {
                    this.crystalPositions.add(new Vec3d(spawnPacket.getX(), spawnPacket.getY(), spawnPacket.getZ()));
                }
            } else if (packet instanceof BlockUpdateS2CPacket blockPacket) {
                if (blockPacket.getState().isOf(Blocks.RESPAWN_ANCHOR)) {
                    this.safeTicks = 0;
                }
            } else if (packet instanceof ExplosionS2CPacket) {
                this.safeTicks = 0;
            }
        }
    }

    private void clearPoppedTotem() {
        if (!mc.player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING) && mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            mc.player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
        }
    }

    private void recordPosition() {
        this.positionHistory.addLast(mc.player.getEntityPos());

        while (this.positionHistory.size() > 3) {
            this.positionHistory.removeFirst();
        }
    }

    private Vec3d getLaggedPosition() {
        return this.positionHistory.size() >= 3 ? this.positionHistory.peekFirst() : null;
    }

    private void updateTotem() {
        if (this.swapState == SwapState.IDLE) {
            boolean isHealthLow = this.isHealthLow();
            boolean isThreatened = this.isThreatened();
            boolean flag9 = isHealthLow || isThreatened || this.item.is("Totem") && this.alwaysTotem.getValue();
            if (!this.isBlockedByEating(isHealthLow)) {
                if (flag9) {
                    this.safeTicks = 0;
                    if (!(this.cooldownAfterPop.getValue() > 0.0F)
                        || this.stopWatchShadow.isReached(this.cooldownAfterPop.getValue().longValue())
                        || mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)
                    ) {
                        this.equipTotem(isHealthLow);
                        this.refillHotbarTotem();
                    }
                } else if (this.hasPreviousItem && !this.previousOffhandStack.isEmpty()) {
                    int i = Math.round(this.swapBackDelay.getValue() * 20.0F);
                    this.safeTicks++;
                    if (this.safeTicks >= i) {
                        this.restorePreviousItem();
                    }
                } else if (!this.item.is("Totem")) {
                    this.equipPreferredItem();
                }
            }
        } else {
            this.tickSwap();
        }
    }

    private void refillHotbarTotem() {
        if (this.swapState == SwapState.IDLE) {
            int hotbarRefillSlot = this.getHotbarRefillSlot();
            if (hotbarRefillSlot != -1) {
                this.beginHotbarRefill(hotbarRefillSlot, this.hotbarTotemSlot.getValue().intValue() - 1);
            }
        }
    }

    private int getHotbarRefillSlot() {
        if (!this.legitBypass.getValue()) {
            return -1;
        }

        if (this.bypassMode.is("Silent")) {
            return -1;
        }

        if (!this.hotbarTotem.getValue()) {
            return -1;
        }

        if (!mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            return -1;
        }

        if (mc.player.getInventory().getStack(this.hotbarTotemSlot.getValue().intValue() - 1).isOf(Items.TOTEM_OF_UNDYING)) {
            return -1;
        }

        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                return i;
            }
        }

        return -1;
    }

    private boolean isBlockedByEating(boolean flag7) {
        return this.noSwapWhileEating.getValue() && mc.player.isUsingItem() && !flag7 && !(mc.player.getActiveItem().getItem() instanceof ShieldItem);
    }

    private void equipTotem(boolean flag7) {
        ItemStack offHandStack = mc.player.getOffHandStack();
        boolean isOf = offHandStack.isOf(Items.TOTEM_OF_UNDYING);
        if ((!isOf || !this.matchesPreference(offHandStack))
            && (!isOf || !mc.player.isUsingItem() || !this.noSwapWhileEating.getValue())
            && !mc.player.getItemCooldownManager().isCoolingDown(Items.TOTEM_OF_UNDYING.getDefaultStack())
        ) {
            int preferredTotemSlot = this.getPreferredTotemSlot(isOf);
            if (preferredTotemSlot != -1) {
                if (this.isBypassEnabled()) {
                    this.beginOffhandSwap(preferredTotemSlot);
                } else if (this.swapSlotToOffhand(preferredTotemSlot, true)) {
                    this.onInstantSwap(preferredTotemSlot);
                }
            }
        }
    }

    private boolean matchesPreference(ItemStack stack) {
        if (this.totemPreference.is("Any")) {
            return true;
        }

        boolean flag7 = this.totemPreference.is("Enchanted");
        if (stack.hasGlint() == flag7) {
            return true;
        }

        Predicate<ItemStack> predicate = stack2 -> stack2.hasGlint() == flag7;
        return this.searchSlotMatching(predicate) == -1;
    }

    private boolean swapSlotToOffhand(int previousItemSlot, boolean flag7) {
        ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
        if (currentScreenHandler == null) {
            return false;
        }

        ItemStack offHandStack = mc.player.getOffHandStack();
        if (flag7 && !this.hasPreviousItem && !offHandStack.isEmpty() && !offHandStack.isOf(Items.TOTEM_OF_UNDYING)) {
            this.previousOffhandStack = offHandStack.copy();
            this.previousItemSlot = previousItemSlot;
            this.hasPreviousItem = true;
        }

        if (this.swapMode.is("Hotbar F-Swap") && previousItemSlot < 9 && mc.currentScreen == null) {
            this.swapFromHotbar(previousItemSlot);
            return true;
        }

        int slotId = this.toScreenSlotId(currentScreenHandler, previousItemSlot);
        if (slotId == -1) {
            return false;
        }

        ClientPlayerInteractionManager clientPlayerInteractionManager = mc.interactionManager;
        int syncId = currentScreenHandler.syncId;
        clientPlayerInteractionManager.clickSlot(syncId, slotId, 40, SlotActionType.SWAP, mc.player);
        if (mc.currentScreen != null) {
            return true;
        }

        if (currentScreenHandler != mc.player.playerScreenHandler) {
            return true;
        }

        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(currentScreenHandler.syncId));
        return true;
    }

    private void swapFromHotbar(int selectedSlot2) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (selectedSlot2 != selectedSlot) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
            mc.player.getInventory().setSelectedSlot(selectedSlot2);
        }

        ItemStack mainHandStack = mc.player.getMainHandStack();
        ItemStack offHandStack = mc.player.getOffHandStack();
        mc.player.setStackInHand(Hand.MAIN_HAND, offHandStack);
        mc.player.setStackInHand(Hand.OFF_HAND, mainHandStack);
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
        if (selectedSlot2 != selectedSlot) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
            mc.player.getInventory().setSelectedSlot(selectedSlot);
        }
    }

    private void restorePreviousItem() {
        if (this.hasPreviousItem && !this.previousOffhandStack.isEmpty()) {
            ItemStack offHandStack = mc.player.getOffHandStack();
            if (!this.isSameItem(offHandStack, this.previousOffhandStack) && (offHandStack.isEmpty() || offHandStack.isOf(Items.TOTEM_OF_UNDYING))) {
                int previousItem = this.locatePreviousItem();
                if (previousItem != -1) {
                    if (this.isBypassEnabled()) {
                        this.beginOffhandSwap(previousItem);
                    } else if (this.swapSlotToOffhand(previousItem, false)) {
                        this.forgetPreviousItem();
                        return;
                    }

                    return;
                }
            }
        }

        this.forgetPreviousItem();
    }

    private int locatePreviousItem() {
        int i;
        if (this.previousItemSlot >= 0) {
            int previousItemSlot = this.previousItemSlot;
            if (previousItemSlot < 36) {
                if (this.isSameItem(mc.player.getInventory().getStack(this.previousItemSlot), this.previousOffhandStack)) {
                    return this.previousItemSlot;
                }

                i = 0;
            } else {
                i = 0;
            }
        } else {
            i = 0;
        }

        while (i < 36) {
            if (ItemStack.areItemsAndComponentsEqual(mc.player.getInventory().getStack(i), this.previousOffhandStack)) {
                return i;
            }

            i++;
        }

        for (int j = 0; j < 36; j++) {
            if (this.isSameItem(mc.player.getInventory().getStack(j), this.previousOffhandStack)) {
                return j;
            }
        }

        return -1;
    }

    private boolean isSameItem(ItemStack stack, ItemStack stack2) {
        return !stack.isEmpty() && !stack2.isEmpty() && stack.getItem() == stack2.getItem() && stack.hasGlint() == stack2.hasGlint();
    }

    private void equipPreferredItem() {
        Item preferredItem = this.getPreferredItem();
        if (preferredItem == null || mc.player.getOffHandStack().isOf(preferredItem)) {
            return;
        }

        int previousItemSlot;
        if (preferredItem == Items.SHIELD) {
            if (mc.player.getItemCooldownManager().isCoolingDown(Items.SHIELD.getDefaultStack())) {
                return;
            }

            previousItemSlot = 0;
        } else {
            previousItemSlot = 0;
        }

        while (previousItemSlot < 36) {
            if (mc.player.getInventory().getStack(previousItemSlot).isOf(preferredItem)) {
                if (this.isBypassEnabled()) {
                    this.beginOffhandSwap(previousItemSlot);
                } else {
                    this.swapSlotToOffhand(previousItemSlot, false);
                }

                break;
            }

            previousItemSlot++;
        }
    }

    private Item getPreferredItem() {
        if (this.gappleOnUse.getValue() && mc.options.useKey.isPressed()) {
            ItemStack mainHandStack = mc.player.getMainHandStack();
            if (mainHandStack.isIn(ItemTags.SWORDS) || mainHandStack.getItem() instanceof AxeItem || mainHandStack.getItem() instanceof TridentItem) {
                return this.getGappleItem();
            }
        }

        if (this.item.is("Gapple")) {
            return this.getGappleItem();
        }

        if (this.item.is("Crystal")) {
            return Items.END_CRYSTAL;
        }

        if (!this.item.is("Shield")) {
            return Items.TOTEM_OF_UNDYING;
        }

        if (this.getEffectiveHealth() <= this.shieldHp.getValue()) {
            return this.getGappleItem();
        }

        if (this.hasItem(Items.SHIELD) && !mc.player.getItemCooldownManager().isCoolingDown(Items.SHIELD.getDefaultStack())) {
            return Items.SHIELD;
        }

        return this.getGappleItem();
    }

    private Item getGappleItem() {
        if (!this.crapple.getValue()
            || !this.hasItem(Items.GOLDEN_APPLE)
            || !mc.player.hasStatusEffect(StatusEffects.ABSORPTION) && this.hasItem(Items.ENCHANTED_GOLDEN_APPLE)
        ) {
            return Items.ENCHANTED_GOLDEN_APPLE;
        }

        return Items.GOLDEN_APPLE;
    }

    private boolean hasItem(Item item) {
        int i = 0;

        while (i < 36) {
            if (!mc.player.getInventory().getStack(i).isOf(item)) {
                i++;
                continue;
            }

            return true;
        }

        return false;
    }

    private boolean isBypassEnabled() {
        return this.legitBypass.getValue() || this.totemguardBypass.getValue();
    }

    private void beginOffhandSwap(int previousItemSlot) {
        if (this.swapState != SwapState.IDLE) {
            return;
        }

        ItemStack stack = mc.player.getInventory().getStack(previousItemSlot);
        if (stack.isEmpty()) {
            return;
        }

        ItemStack offHandStack = mc.player.getOffHandStack();
        if (!stack.isOf(Items.TOTEM_OF_UNDYING) || !offHandStack.isOf(Items.TOTEM_OF_UNDYING) || stack.hasGlint() != offHandStack.hasGlint()) {
            if (stack.isOf(Items.TOTEM_OF_UNDYING) && !this.hasPreviousItem && !offHandStack.isEmpty() && !offHandStack.isOf(Items.TOTEM_OF_UNDYING)) {
                this.previousOffhandStack = offHandStack.copy();
                this.previousItemSlot = previousItemSlot;
                this.hasPreviousItem = true;
            }

            this.insertingTotem = stack.isOf(Items.TOTEM_OF_UNDYING);
            this.scheduleSwap(previousItemSlot, 40);
        }
    }

    private void beginHotbarRefill(int sourceSlot, int targetSlot) {
        if (this.swapState == SwapState.IDLE) {
            this.insertingTotem = false;
            this.scheduleSwap(sourceSlot, targetSlot);
        }
    }

    private void scheduleSwap(int sourceSlot, int targetSlot) {
        this.sourceSlot = sourceSlot;
        this.targetSlot = targetSlot;
        this.swapStep = 0;
        this.openedInventory = false;
        this.sprintStopped = false;
        if (!this.legitBypass.getValue()) {
            this.swapState = SwapState.WAITING;
            this.nextStepTime = System.currentTimeMillis() + this.randomDelay(this.reactionMin, this.reactionMax);
            return;
        }

        long delay = this.randomDelay(this.legitDelayMin, this.legitDelayMax);
        if (this.bypassMode.is("Strict inv")) {
            if (!(mc.currentScreen instanceof InventoryScreen)) {
                this.resetSwap(false);
                return;
            }
        } else if (this.bypassMode.is("Open inv") && mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen)) {
            this.resetSwap(false);
            return;
        }

        this.swapState = SwapState.WAITING;
        this.nextStepTime = System.currentTimeMillis() + delay;
    }

    private void tickSwap() {
        if (this.swapState == SwapState.IDLE) {
            return;
        }

        long currentTimeMillis = System.currentTimeMillis();
        if (this.swapState != SwapState.CLOSING_INV) {
            if (this.sourceSlot >= 0 && this.sourceSlot < 36) {
                if ((this.swapState != SwapState.EXECUTING || this.swapStep == 0)
                    && mc.player.getInventory().getStack(this.sourceSlot).isEmpty()
                ) {
                    this.abortSwap();
                } else if (this.swapState != SwapState.WAITING) {
                    if (this.swapState != SwapState.OPENING_INV) {
                        long swapDeadline = this.swapDeadline;
                        if (currentTimeMillis != swapDeadline && (currentTimeMillis <= swapDeadline ? -1 : 1) > 0) {
                            this.abortSwap();
                            return;
                        }

                        if (this.legitBypass.getValue() && this.bypassMode.is("Silent") && this.stopSprint.getValue()) {
                            if (!this.sprintStopped) {
                                this.sprintStopped = true;
                                return;
                            }
                        } else if (!this.legitBypass.getValue() && mc.player.isSprinting()) {
                            return;
                        }

                        if (this.legitBypass.getValue() && !this.bypassMode.is("Silent")) {
                            Screen currentScreen = mc.currentScreen;
                            if (!(currentScreen != null && currentScreen instanceof InventoryScreen)) {
                                this.abortSwap();
                                return;
                            }

                            this.moveCursorToSlot((InventoryScreen)currentScreen, this.sourceSlot);
                        }

                        long nextStepTime = this.nextStepTime;
                        if (currentTimeMillis != nextStepTime && (currentTimeMillis <= nextStepTime ? -1 : 1) < 0) {
                            return;
                        }

                        this.executeSwapStep(currentTimeMillis);
                    } else {
                        Screen inventoryScreen = mc.currentScreen;
                        if (inventoryScreen != null && inventoryScreen instanceof InventoryScreen) {
                            this.moveCursorToSlot((InventoryScreen)inventoryScreen, this.sourceSlot);
                            long nextStepTime2 = this.nextStepTime;
                            if (currentTimeMillis != nextStepTime2 && (currentTimeMillis <= nextStepTime2 ? -1 : 1) < 0) {
                                return;
                            }

                            this.beginExecution(currentTimeMillis);
                        } else {
                            this.resetSwap(false);
                        }
                    }
                } else if (this.insertingTotem && mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) && this.matchesPreference(mc.player.getOffHandStack())) {
                    this.resetSwap(false);
                } else {
                    if (this.legitBypass.getValue() && this.bypassMode.is("Strict inv")) {
                        Screen currentScreen3 = mc.currentScreen;
                        if (!(currentScreen3 != null && currentScreen3 instanceof InventoryScreen)) {
                            this.resetSwap(false);
                            return;
                        }

                        this.moveCursorToSlot((InventoryScreen)currentScreen3, this.sourceSlot);
                    }

                    long nextStepTime3 = this.nextStepTime;
                    if (currentTimeMillis != nextStepTime3 && (currentTimeMillis <= nextStepTime3 ? -1 : 1) < 0) {
                        return;
                    }

                    if (this.legitBypass.getValue() && this.bypassMode.is("Open inv") && mc.currentScreen == null) {
                        mc.setScreen(new InventoryScreen(mc.player));
                        this.openedInventory = true;
                        this.swapState = SwapState.OPENING_INV;
                        this.nextStepTime = currentTimeMillis + Math.max(40L, this.randomDelay(this.legitDelayMin, this.legitDelayMax));
                        this.swapDeadline = currentTimeMillis + 1000L;
                    } else {
                        this.beginExecution(currentTimeMillis);
                    }
                }
            } else {
                this.abortSwap();
            }
        } else {
            long nextStepTime4 = this.nextStepTime;
            if (currentTimeMillis != nextStepTime4 && (currentTimeMillis <= nextStepTime4 ? -1 : 1) < 0) {
                return;
            }

            if (this.openedInventory) {
                Screen currentScreen4 = mc.currentScreen;
                if (currentScreen4 != null && currentScreen4 instanceof InventoryScreen) {
                    mc.player.closeHandledScreen();
                }
            }

            this.finishSwap();
        }
    }

    private void beginExecution(long nextStepTime) {
        this.type = this.chooseSwapMode();
        this.swapStep = 0;
        this.swapState = SwapState.EXECUTING;
        this.nextStepTime = nextStepTime;
        this.swapDeadline = nextStepTime + 1000L;
        if (!this.legitBypass.getValue() || this.bypassMode.is("Silent") && this.stopSprint.getValue()) {
            this.movementLocked = true;
            AttackAura.stoptick = 2;
            Sprint sprint = Sprint.get();
            if (sprint != null) {
                sprint.tick = Math.max(sprint.tick, 2);
            }

            mc.player.setSprinting(false);
            this.sprintStopped = !mc.player.isSprinting();
        } else {
            this.sprintStopped = true;
        }
    }

    private SwapMode chooseSwapMode() {
        int targetSlot = this.targetSlot;
        if (targetSlot != 40) {
            return SwapMode.SWAP;
        }

        ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
        boolean flag7 = currentScreenHandler == mc.player.playerScreenHandler;
        List list2 = new ArrayList();
        if (this.numberKey.getValue("Swap")) {
            list2.add(SwapMode.SWAP);
        }

        if (this.numberKey.getValue("Pickup") && flag7 && currentScreenHandler.getCursorStack().isEmpty()) {
            list2.add(SwapMode.PICKUP);
        }

        if (this.numberKey.getValue("Number key") && flag7) {
            int sourceSlot = this.sourceSlot;
            if (sourceSlot >= 9 && mc.player.getMainHandStack().isEmpty()) {
                list2.add(SwapMode.NUMBER_KEY);
            }
        }

        return list2.isEmpty() ? SwapMode.SWAP : (SwapMode)list2.get(SECURE_RANDOM.nextInt(list2.size()));
    }

    private void executeSwapStep(long l) {
        ScreenHandler handler = mc.player.currentScreenHandler;
        int slotId = this.toScreenSlotId(handler, this.sourceSlot);
        if (slotId == -1) {
            this.abortSwap();
            return;
        }

        switch (this.type) {
            case SWAP -> {
                mc.interactionManager.clickSlot(handler.syncId, slotId, this.targetSlot, SlotActionType.SWAP, mc.player);
                this.sendClosePacket(handler);
                this.completeSwap(this.insertingTotem, l);
            }
            case PICKUP -> {
                if (this.swapStep == 0) {
                    if (!handler.getCursorStack().isEmpty()) {
                        this.abortSwap();
                        return;
                    }

                    mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                } else if (this.swapStep == 1) {
                    if (handler.getCursorStack().isEmpty()) {
                        this.abortSwap();
                        return;
                    }

                    mc.interactionManager.clickSlot(handler.syncId, OFFHAND_SLOT_ID, 0, SlotActionType.PICKUP, mc.player);
                } else {
                    if (!handler.getCursorStack().isEmpty()) {
                        mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                    }

                    this.sendClosePacket(handler);
                    this.completeSwap(this.insertingTotem, l);
                }
            }
            case NUMBER_KEY -> {
                if (this.swapStep == 0) {
                    this.swapHotbarSlot = mc.player.getInventory().getSelectedSlot();
                    mc.interactionManager.clickSlot(handler.syncId, slotId, this.swapHotbarSlot, SlotActionType.SWAP, mc.player);
                } else {
                    if (this.swapHotbarSlot < 0 || this.swapHotbarSlot >= 9 || mc.player.getInventory().getStack(this.swapHotbarSlot).isEmpty()) {
                        this.abortSwap();
                        return;
                    }

                    mc.interactionManager.clickSlot(handler.syncId, 36 + this.swapHotbarSlot, 40, SlotActionType.SWAP, mc.player);
                    this.sendClosePacket(handler);
                    this.completeSwap(this.insertingTotem, l);
                }
            }
        }

        if (this.swapState == SwapState.EXECUTING) {
            this.swapStep++;
            this.nextStepTime = l + this.clickDelay();
            this.swapDeadline = l + 1000L;
        }
    }

    private void completeSwap(boolean flag7, long l) {
        this.movementLocked = false;
        int targetSlot = this.targetSlot;
        if (targetSlot == 40) {
            if (flag7) {
                ItemStack offHandStack = mc.player.getOffHandStack();
                if (offHandStack.isOf(Items.TOTEM_OF_UNDYING)) {
                    this.notifyTotemInserted(offHandStack.copy());
                }
            } else {
                this.forgetPreviousItem();
            }

            int hotbarRefillSlot = this.getHotbarRefillSlot();
            if (this.openedInventory && hotbarRefillSlot != -1 && mc.currentScreen instanceof InventoryScreen) {
                this.sourceSlot = hotbarRefillSlot;
                this.targetSlot = this.hotbarTotemSlot.getValue().intValue() - 1;
                this.insertingTotem = false;
                this.swapState = SwapState.OPENING_INV;
                this.nextStepTime = Math.max(40L, this.randomDelay(this.legitDelayMin, this.legitDelayMax)) + l;
                return;
            }
        }

        if (this.openedInventory && mc.currentScreen instanceof InventoryScreen) {
            this.swapState = SwapState.CLOSING_INV;
            this.nextStepTime = l + Math.max(30L, this.randomDelay(this.legitDelayMin, this.legitDelayMax));
        } else {
            this.finishSwap();
        }
    }

    private void finishSwap() {
        this.resetSwap(false);
    }

    private void abortSwap() {
        this.resetSwap(true);
    }

    private void resetSwap(boolean flag7) {
        if (flag7) {
            this.returnCursorStack();
        }

        if (this.openedInventory && mc.player != null && mc.currentScreen instanceof InventoryScreen) {
            mc.player.closeHandledScreen();
        }

        this.movementLocked = false;
        this.openedInventory = false;
        this.sprintStopped = false;
        this.insertingTotem = false;
        this.swapState = SwapState.IDLE;
        this.type = null;
        this.sourceSlot = -1;
        this.swapHotbarSlot = -1;
        this.targetSlot = 40;
        this.swapStep = 0;
        this.cursorX = Double.NaN;
        this.cursorY = Double.NaN;
    }

    private void returnCursorStack() {
        if (mc.player != null && mc.interactionManager != null && this.sourceSlot >= 0) {
            ScreenHandler currentScreenHandler = mc.player.currentScreenHandler;
            if (currentScreenHandler != null && !currentScreenHandler.getCursorStack().isEmpty()) {
                int slotId = this.toScreenSlotId(currentScreenHandler, this.sourceSlot);
                if (slotId != -1) {
                    mc.interactionManager.clickSlot(currentScreenHandler.syncId, slotId, 0, SlotActionType.PICKUP, mc.player);
                }
            }
        }
    }

    private void sendClosePacket(ScreenHandler screenHandler) {
        if (mc.currentScreen == null && screenHandler == mc.player.playerScreenHandler) {
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(screenHandler.syncId));
        }
    }

    private void moveCursorToSlot(InventoryScreen inventoryScreen, int i) {
        if (!this.moveCursor.getValue()) {
            return;
        }

        ScreenHandler screenHandler = inventoryScreen.getScreenHandler();
        int index = this.toScreenSlotId(screenHandler, i);
        if (index >= 0 && index < screenHandler.slots.size()) {
            Slot slot = screenHandler.getSlot(index);
            HandledScreenAccessor handledScreenAccessor = (HandledScreenAccessor)inventoryScreen;
            int scaleFactor = mc.getWindow().getScaleFactor();
            int screenX = handledScreenAccessor.getScreenX();
            int x = slot.x;
            int screenY = handledScreenAccessor.getScreenY();
            int y = slot.y;
            if (Double.isNaN(this.cursorX) || Double.isNaN(this.cursorY)) {
                this.cursorX = mc.mouse.getX();
                this.cursorY = mc.mouse.getY();
            }

            this.cursorX += ((screenX + x + 8.0) * scaleFactor - this.cursorX) * 0.45;
            this.cursorY += ((y + screenY + 8.0) * scaleFactor - this.cursorY) * 0.45;
            GLFW.glfwSetCursorPos(mc.getWindow().getHandle(), this.cursorX, this.cursorY);
        }
    }

    private long clickDelay() {
        SliderSetting sliderSetting;
        SliderSetting sliderSetting2;
        if (this.legitBypass.getValue()) {
            SliderSetting legitDelayMin = this.legitDelayMin;
            sliderSetting = this.legitDelayMax;
            sliderSetting2 = legitDelayMin;
        } else {
            SliderSetting clickDelayMin = this.clickDelayMin;
            sliderSetting = this.clickDelayMax;
            sliderSetting2 = clickDelayMin;
        }

        return this.randomDelay(sliderSetting2, sliderSetting);
    }

    private long randomDelay(SliderSetting sliderSetting, SliderSetting sliderSetting2) {
        float f = Math.max(0.0F, sliderSetting.getValue());
        float f2 = Math.max(f, sliderSetting2.getValue());
        if (f2 <= 0.0F) {
            return 0L;
        }

        return f == f2 ? (long)f : (long)MathUtil.randomGaussian(f, f2);
    }

    private int toScreenSlotId(ScreenHandler screenHandler, int i) {
        if (i < 0) {
            return -1;
        }

        if (i >= 36) {
            return -1;
        }

        if (screenHandler == mc.player.playerScreenHandler) {
            return i >= 9 ? i : i + 36;
        }

        for (Slot slot : screenHandler.slots) {
            if (slot.inventory == mc.player.getInventory() && slot.getIndex() == i) {
                return slot.id;
            }
        }

        return -1;
    }

    private int getPreferredTotemSlot(boolean flag7) {
        boolean flag8 = this.totemPreference.is("Enchanted");
        if (!this.totemPreference.is("Any")) {
            Predicate<ItemStack> predicate = stack -> stack.hasGlint() == flag8;
            int slotMatching = this.searchSlotMatching(predicate);
            if (slotMatching != -1) {
                return slotMatching;
            }
        }

        return flag7 ? -1 : this.searchSlotMatching(stack2 -> true);
    }

    private int searchSlotMatching(Predicate<ItemStack> predicate) {
        int first = this.takeFromHotbar.getValue() ? 0 : 9;
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        List<Integer> slots = this.randomTotemSlot.getValue() ? new ArrayList<>() : null;

        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(Items.TOTEM_OF_UNDYING) && predicate.test(stack)) {
                if (!this.randomTotemSlot.getValue()) {
                    return slot;
                }

                slots.add(slot);
            }
        }

        int fallback = -1;
        if (first == 0) {
            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = mc.player.getInventory().getStack(slot);
                if (stack.isOf(Items.TOTEM_OF_UNDYING) && predicate.test(stack)) {
                    if (slot == selectedSlot) {
                        fallback = slot;
                    } else {
                        if (!this.randomTotemSlot.getValue()) {
                            return slot;
                        }

                        slots.add(slot);
                    }
                }
            }
        }

        return slots != null && !slots.isEmpty() ? slots.get(SECURE_RANDOM.nextInt(slots.size())) : fallback;
    }

    private void onInstantSwap(int lastNotifiedSlot) {
        if (lastNotifiedSlot != this.lastNotifiedSlot) {
            this.lastNotifiedSlot = lastNotifiedSlot;
            ItemStack offHandStack = mc.player.getOffHandStack();
            if (offHandStack.isOf(Items.TOTEM_OF_UNDYING)) {
                this.notifyTotemInserted(offHandStack.copy());
            }
        }
    }

    private void notifyTotemInserted(ItemStack stack) {
        if (this.swapNotifications.getValue() && !stack.isEmpty()) {
            NotificationManager.send("Totem inserted", Type.MODULE, stack, 1500L);
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (!this.bindSwap.getValue() || !this.isPlayerReady() || event.getKey() != this.swapBind.get() || mc.currentScreen != null) {
            return;
        }

        Item item = mc.player.getOffHandStack().getItem();
        Item item3;
        if (item != Items.TOTEM_OF_UNDYING) {
            item3 = Items.TOTEM_OF_UNDYING;
        } else if (this.item.is("Crystal")) {
            item3 = Items.END_CRYSTAL;
        } else {
            item3 = !this.item.is("Gapple") && this.hasItem(Items.SHIELD) ? Items.SHIELD : this.getGappleItem();
        }

        if (item == item3) {
            return;
        }

        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item3)) {
                if (this.isBypassEnabled()) {
                    this.beginOffhandSwap(i);
                } else {
                    this.swapSlotToOffhand(i, false);
                }

                break;
            }
        }
    }

    private static float nativeHealthCheck(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(39957, f, f2, f3);
    }

    private static float nativeFallCheck(boolean flag7, double d) {
        return (Float)PreLaunch.invokeNative0(39958, flag7, d);
    }

    private boolean isHealthLow() {
        float effectiveHealth = this.getEffectiveHealth();
        if (nativeHealthCheck(mc.player.getHealth(), effectiveHealth - mc.player.getHealth(), this.health.getValue()) > 0.5F) {
            return true;
        }

        if (this.healthWithElytra.getValue()
            && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
            && nativeHealthCheck(mc.player.getHealth(), effectiveHealth - mc.player.getHealth(), this.healthWhileUsingElytra.getValue()) > 0.5F
        ) {
            return true;
        }

        return this.isCrystalLethal(effectiveHealth) || this.isAnchorLethal(effectiveHealth) || this.isTntLethal(effectiveHealth) || this.isFallingMaceNearby() || this.isFallLethal(effectiveHealth);
    }

    private boolean isThreatened() {
        if (!(this.doNotSwapIfOrb.getValue() && mc.player.getOffHandStack().getItem() instanceof PlayerHeadItem)) {
            if (this.isCrystalNearby()) {
                return true;
            }

            if (this.isAnchorNearby()) {
                return true;
            }

            if (this.isTntNearby()) {
                return true;
            }

            if (this.isCreeperNearby()) {
                return true;
            }

            if (this.isObsidianNearby()) {
                return true;
            }
        }

        return this.isTridentNearby() || this.isFallingFast();
    }

    private float getEffectiveHealth() {
        StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.ABSORPTION);
        float f;
        if (statusEffect != null) {
            int duration = statusEffect.getDuration();
            f = duration > 40 ? mc.player.getAbsorptionAmount() : 0.0F;
        } else {
            f = 0.0F;
        }

        return f + mc.player.getHealth();
    }

    private boolean isCrystalLethal(float f) {
        if (!this.lethalCrystal.getValue()) {
            return false;
        }

        Box expand = mc.player.getBoundingBox().expand(12.0);
        Vec3d vec = this.predictPosition.getValue() ? this.getLaggedPosition() : null;

        for (EndCrystalEntity var5e : mc.world.getEntitiesByClass(EndCrystalEntity.class, expand, Entity::isAlive)) {
            if (this.isExplosionLethal(var5e.getEntityPos(), 6.0F, null, f, vec)) {
                return true;
            }
        }

        for (Vec3d vector : this.crystalPositions) {
            if (mc.player.squaredDistanceTo(vector) <= 144.0 && this.isExplosionLethal(vector, 6.0F, null, f, vec)) {
                return true;
            }
        }

        return false;
    }

    private boolean isAnchorLethal(float f) {
        if (!this.anchor.getValue()) {
            return false;
        }

        BlockPos blockPos = mc.player.getBlockPos();
        if (!ExplosionUtil.anchorsExplode(blockPos)) {
            return false;
        }

        Vec3d vec = this.predictPosition.getValue() ? this.getLaggedPosition() : null;
        Mutable vec2 = new Mutable();

        for (int i = -6; i <= 6; i++) {
            for (int j = -6; j <= 6; j++) {
                for (int k = -6; k <= 6; k++) {
                    vec2.set(blockPos.getX() + i, blockPos.getY() + j, blockPos.getZ() + k);
                    BlockState blockState = mc.world.getBlockState(vec2);
                    boolean isOf = blockState.isOf(Blocks.RESPAWN_ANCHOR);
                    if (isOf && blockState.get(RespawnAnchorBlock.CHARGES) > 0 && this.isExplosionLethal(Vec3d.ofCenter(vec2), 5.0F, vec2.toImmutable(), f, vec)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean isTntLethal(float f) {
        if (!this.dynamite.getValue()) {
            return false;
        }

        Box expand = mc.player.getBoundingBox().expand(10.0);
        Vec3d vec = this.predictPosition.getValue() ? this.getLaggedPosition() : null;

        for (Entity otherEntity : mc.world.getOtherEntities(mc.player, expand)) {
            if ((otherEntity instanceof TntEntity || otherEntity instanceof TntMinecartEntity) && this.isExplosionLethal(otherEntity.getEntityPos(), 4.0F, null, f, vec)) {
                return true;
            }
        }

        return false;
    }

    private boolean isExplosionLethal(Vec3d vec, float f, BlockPos pos, float f2, Vec3d vec2) {
        float f3 = ExplosionUtil.damage(vec, f, mc.player, pos);
        if (f3 >= f2) {
            return true;
        }

        Vec3d entityPos = mc.player.getEntityPos();
        double squaredDistanceTo = entityPos.squaredDistanceTo(vec);
        double d2 = (double)f * 2.0;
        double d3 = d2 * d2;
        if (vec2 != null) {
            double squaredDistanceTo2 = vec2.squaredDistanceTo(vec);
            if (squaredDistanceTo2 < squaredDistanceTo && squaredDistanceTo2 <= d3) {
                if (f3 > 0.0F) {
                    double d5 = Math.sqrt(squaredDistanceTo);
                    double d6 = Math.sqrt(squaredDistanceTo2);
                    double d7 = d5 / d2;
                    if (d7 < 1.0) {
                        double d8 = d6 / d2;
                        if (d8 < 1.0) {
                            double d9 = 1.0 - d7;
                            double d10 = Math.max(0.01, d9 * d9 + d9);
                            double d11 = 1.0 - d8;
                            if ((float)((d11 * d11 + d11) / d10) * f3 >= f2) {
                                return true;
                            }
                        }
                    }
                } else if (ExplosionUtil.reaches(vec2.add(0.0, mc.player.getStandingEyeHeight(), 0.0), vec, pos, mc.player)) {
                    double d12 = 1.0 - Math.sqrt(squaredDistanceTo2) / d2;
                    if ((float)((d12 * d12 + d12) * 0.5 * 7.0 * d2 + 1.0) * 0.5F >= f2) {
                        return true;
                    }
                }
            }
        }

        double squaredDistanceTo3 = entityPos.add(mc.player.getVelocity()).squaredDistanceTo(vec);
        if (!(f3 > 0.0F)) {
            return false;
        }

        if (!(squaredDistanceTo3 < squaredDistanceTo)) {
            return false;
        }

        if (!(squaredDistanceTo3 <= d3)) {
            return false;
        }

        double d14 = Math.sqrt(squaredDistanceTo);
        double d15 = Math.sqrt(squaredDistanceTo3);
        double d16 = d14 / d2;
        if (!(d16 < 1.0)) {
            return false;
        }

        double d17 = d15 / d2;
        if (!(d17 < 1.0)) {
            return false;
        }

        double d18 = 1.0 - d16;
        double d19 = Math.max(0.01, d18 * d18 + d18);
        double d20 = 1.0 - d17;
        return (float)((d20 * d20 + d20) / d19) * f3 >= f2;
    }

    private boolean isCrystalNearby() {
        if (!this.endCrystal.getValue()) {
            return false;
        }

        double range = this.distanceToCrystal.getValue() * this.distanceToCrystal.getValue();
        Box expand = mc.player.getBoundingBox().expand(this.distanceToCrystal.getValue().floatValue());

        for (EndCrystalEntity crystal : mc.world.getEntitiesByClass(EndCrystalEntity.class, expand, Entity::isAlive)) {
            if (mc.player.squaredDistanceTo(crystal) <= range) {
                return true;
            }
        }

        for (Vec3d pos : this.crystalPositions) {
            if (mc.player.squaredDistanceTo(pos) <= range) {
                return true;
            }
        }

        return false;
    }

    private boolean isAnchorNearby() {
        if (!this.anchor.getValue()) {
            return false;
        }

        BlockPos blockPos = mc.player.getBlockPos();
        if (!ExplosionUtil.anchorsExplode(blockPos)) {
            return false;
        }

        Mutable mutable = new Mutable();

        for (int i = -5; i <= 5; i++) {
            for (int j = -5; j <= 5; j++) {
                for (int k = -5; k <= 5; k++) {
                    mutable.set(blockPos.getX() + i, blockPos.getY() + j, blockPos.getZ() + k);
                    BlockState blockState = mc.world.getBlockState(mutable);
                    if (blockState.isOf(Blocks.RESPAWN_ANCHOR) && blockState.get(RespawnAnchorBlock.CHARGES) > 0) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean isTntNearby() {
        if (!this.dynamite.getValue()) {
            return false;
        }

        float distanceToTnt = this.distanceToTnt.getValue();
        float distanceToTnt2 = this.distanceToTnt.getValue();
        Box expand = mc.player.getBoundingBox().expand(this.distanceToTnt.getValue().floatValue());

        for (Entity otherEntity : mc.world.getOtherEntities(mc.player, expand)) {
            if ((otherEntity instanceof TntEntity || otherEntity instanceof TntMinecartEntity) && mc.player.squaredDistanceTo(otherEntity) <= distanceToTnt * distanceToTnt2) {
                return true;
            }
        }

        return false;
    }

    private boolean isCreeperNearby() {
        if (!this.creeper.getValue()) {
            return false;
        }

        float value3 = Math.min(this.distanceToTnt.getValue(), 8.0F);
        Box expand = mc.player.getBoundingBox().expand(value3);

        for (CreeperEntity entity : mc.world.getEntitiesByClass(CreeperEntity.class, expand, Entity::isAlive)) {
            if (mc.player.squaredDistanceTo(entity) <= value3 * value3) {
                return true;
            }
        }

        return false;
    }

    private boolean isObsidianNearby() {
        if (!this.obsidianNearby.getValue()) {
            return false;
        }

        int intValue = this.distanceToObsidian.getValue().intValue();
        BlockPos blockPos = mc.player.getBlockPos();
        Mutable mutable = new Mutable();
        int i = 0 - intValue;

        for (int j = i; j <= intValue; j++) {
            for (int k = i; k <= intValue; k++) {
                for (int l = i; l <= intValue; l++) {
                    mutable.set(blockPos.getX() + j, blockPos.getY() + k, blockPos.getZ() + l);
                    if (mc.world.getBlockState(mutable).isOf(Blocks.OBSIDIAN)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean isFallingMaceNearby() {
        if (!this.fallingMace.getValue()) {
            return false;
        }

        float x = this.maceRange.getValue();
        float maceHeight = this.maceHeight.getValue();
        Box box = mc.player.getBoundingBox().expand(x, Math.max((double)x, maceHeight + 8.0), x);

        for (LivingEntity entity : mc.world.getEntitiesByClass(LivingEntity.class, box, entity2 -> entity2 != mc.player && entity2.isAlive())) {
            if (!(entity instanceof PlayerEntity player && Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(player.getName().getString()))
                && !entity.isOnGround()
                && !(entity.getY() - mc.player.getY() < maceHeight)
                && (!(entity.fallDistance < 1.0) || !(entity.getVelocity().y > -0.15))
                && !(mc.player.distanceTo(entity) > x)
            ) {
                if (entity.getMainHandStack().isOf(Items.MACE)) {
                    return true;
                }

                if (entity.getOffHandStack().isOf(Items.MACE)) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean isTridentNearby() {
        if (!this.trident.getValue()) {
            return false;
        }

        float distanceToTrident = this.distanceToTrident.getValue();
        float distanceToTrident2 = this.distanceToTrident.getValue();
        Box expand = mc.player.getBoundingBox().expand(this.distanceToTrident.getValue().floatValue());

        for (TridentEntity entity : mc.world.getEntitiesByClass(TridentEntity.class, expand, Entity::isAlive)) {
            if (mc.player.squaredDistanceTo(entity) <= distanceToTrident * distanceToTrident2 && entity.getVelocity().lengthSquared() > 1.0E-4) {
                return true;
            }
        }

        return false;
    }

    private boolean isFallLethal(float f) {
        if (!this.fall.getValue()) {
            return false;
        }

        if (mc.player.isTouchingWater()) {
            return false;
        }

        if (mc.player.isClimbing()) {
            return false;
        }

        if (mc.player.isGliding()) {
            return false;
        }

        if (mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
            return false;
        }

        double fallDistance = mc.player.fallDistance;
        if (fallDistance <= 3.0) {
            return false;
        }

        double d = Math.ceil(fallDistance - 3.0);
        StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.RESISTANCE);
        float f2;
        if (statusEffect != null) {
            int i = statusEffect.getAmplifier() + 1;
            f2 = Math.max(0.0F, (25 - i * 5) * (float)d / 25.0F);
        } else {
            f2 = (float)d;
        }

        return f2 >= f;
    }

    private boolean isFallingFast() {
        return this.fall.getValue()
            && !mc.player.isOnGround()
            && !mc.player.isTouchingWater()
            && !mc.player.isClimbing()
            && !mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)
            && nativeFallCheck(mc.player.isOnGround(), mc.player.getVelocity().y) > 0.5F
            && mc.player.getVelocity().y < -0.85
            && mc.player.fallDistance > 5.0;
    }

    private void forgetPreviousItem() {
        this.previousOffhandStack = ItemStack.EMPTY;
        this.previousItemSlot = -1;
        this.safeTicks = 0;
        this.hasPreviousItem = false;
        this.lastNotifiedSlot = -1;
    }

    private void resetState(boolean flag7) {
        this.heldPackets.clear();
        this.crystalPositions.clear();
        this.positionHistory.clear();
        this.recheckPending = false;
        this.resetSwap(flag7);
        this.forgetPreviousItem();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetState(true);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState(true);
        this.lastSentSlot = -1;
    }

    @Environment(EnvType.CLIENT)
    private static enum SwapState {
        IDLE,
        WAITING,
        OPENING_INV,
        EXECUTING,
        CLOSING_INV;
    }

    @Environment(EnvType.CLIENT)
    private static enum SwapMode {
        SWAP,
        PICKUP,
        NUMBER_KEY;
    }
}
