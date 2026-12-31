package zelesta.topka.features.module.impl.player;

import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.AttributeModifiersComponent.Entry;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.math.StopWatch;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Elytra Helper",
    desc = "Swaps elytra and boosts",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class ElytraHelper extends Module {
    public final BindSetting swapChestKey = new BindSetting(this, "Swap");
    public final BindSetting fireworkKey = new BindSetting(this, "Firework");
    public final BindSetting pearlKey = new BindSetting(this, "Pearl throw");
    public final BooleanSetting autoStart = new BooleanSetting(this, "Auto start after swap", false);
    public final BooleanSetting useFlyCommand = new BooleanSetting(this, "Use /fly on swap", false)
        .setVisible(() -> this.autoStart.getValue());
    public final BooleanSetting autoFirework = new BooleanSetting(this, "Auto firework", false).setVisible(() -> this.autoStart.getValue());
    public final BooleanSetting swapByUse = new BooleanSetting(this, "Swap by use", true);
    public final ModeSetting fireworkSwapMode = new ModeSetting(
        this, "Firework swap mode", "Silent packet", "Hotbar select", "Offhand swap"
    );
    public final BooleanSetting autoPvpSwap = new BooleanSetting(this, "AutoPvpSwap", false);
    public final BooleanSetting autoTakeoff = new BooleanSetting(this, "Auto takeoff", false);
    public final BooleanSetting removeElytraOnLanding = new BooleanSetting(this, "Remove elytra on landing", false);
    private static final float FLOAT_20_0 = 20.0F;
    private static final int CHEST_SLOT = 6;
    private static final double FLY_LIFT_HEIGHT = 0.19999997F;
    private static final int AUTO_START_TIMEOUT_TICKS = 15;
    private boolean autoStarting;
    private volatile boolean flyCommandDenied;
    private int autoStartTick;
    private boolean wasGliding;
    private boolean onGround;
    private boolean pearlSelected;
    private boolean wasInPvp = false;
    private boolean pvpJustEnded = false;
    private long pvpEndTime = 0L;
    private State state = State.IDLE;
    private int pearlSlot = -1;
    private int selectedSlot = -1;
    private final StopWatch stopWatch = new StopWatch();

    public static ElytraHelper get() {
        return Instance.get(ElytraHelper.class);
    }

    public boolean isPvpJustEnded() {
        if (this.pvpJustEnded && System.currentTimeMillis() - this.pvpEndTime < 3000L) {
            return true;
        } else {
            this.pvpJustEnded = false;
            return false;
        }
    }

    public void clearPvpEnded() {
        this.pvpJustEnded = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.autoStarting = false;
        this.releaseJump();
        this.state = State.IDLE;
        this.pearlSlot = -1;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            int i = event.getKey();
            if (i != -1) {
                if (this.swapChestKey.get() != -1 && i == this.swapChestKey.get()) {
                    this.swapChestItem();
                } else if (this.fireworkKey.get() != -1 && i == this.fireworkKey.get() && mc.player.isGliding()) {
                    this.useFirework();
                } else if (this.pearlKey.get() != -1
                    && i == this.pearlKey.get()
                    && !mc.player.isOnGround()
                    && this.state == State.IDLE) {
                    this.startPearlThrow();
                }
            }
        }
    }

    private void startPearlThrow() {
        this.pearlSlot = -1;

        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ENDER_PEARL)) {
                this.pearlSlot = i;
                break;
            }
        }

        if (this.pearlSlot == -1) {
            mc.player.sendMessage(Text.literal("Pearl not found!").formatted(Formatting.RED), true);
        } else {
            this.selectedSlot = mc.player.getInventory().getSelectedSlot();
            this.stopWatch.reset();
            this.state = State.PREPARE;
        }
    }

    private void tickPearlThrow() {
        if (mc.interactionManager != null) {
            switch (this.state) {
                case PREPARE:
                    if (!this.stopWatch.hasTimePassed(50L)) {
                        return;
                    }

                    this.stopWatch.reset();
                    this.state = State.SWAP;
                    break;
                case SWAP:
                    this.pearlSelected = false;
                    if (this.pearlSlot < 9) {
                        mc.player.getInventory().setSelectedSlot(this.pearlSlot);
                        mc.interactionManager.syncSelectedSlot();
                        this.pearlSelected = true;
                    } else if (!mc.player.isSprinting()) {
                        mc.interactionManager
                            .clickSlot(mc.player.playerScreenHandler.syncId, this.pearlSlot, this.selectedSlot, SlotActionType.SWAP, mc.player);
                        this.pearlSelected = true;
                    }

                    if (!this.pearlSelected) {
                        this.state = State.IDLE;
                        return;
                    }

                    if (!this.stopWatch.hasTimePassed(30L)) {
                        return;
                    }

                    this.stopWatch.reset();
                    this.state = State.THROW;
                    break;
                case THROW:
                    if (this.pearlSelected) {
                        InvUtil.interactItem(Hand.MAIN_HAND);
                    }

                    if (!this.stopWatch.hasTimePassed(30L)) {
                        return;
                    }

                    this.stopWatch.reset();
                    this.state = State.RESTORE;
                    break;
                case RESTORE:
                    if (this.pearlSelected) {
                        if (this.pearlSlot < 9) {
                            mc.player.getInventory().setSelectedSlot(this.selectedSlot);
                            mc.interactionManager.syncSelectedSlot();
                        } else if (mc.player.networkHandler != null) {
                            mc.interactionManager
                                .clickSlot(
                                    mc.player.playerScreenHandler.syncId, this.pearlSlot, this.selectedSlot, SlotActionType.SWAP, mc.player
                                );
                            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                        }
                    }

                    this.pearlSelected = false;
                    this.stopWatch.reset();
                    this.state = State.COOLDOWN;
                    break;
                case COOLDOWN:
                    if (!this.stopWatch.hasTimePassed(70L)) {
                        return;
                    }

                    this.state = State.IDLE;
            }
        }
    }

    private void swapChestItem() {
        boolean isOf = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        int slot = isOf ? this.findBestChestplateSlot() : this.findElytraSlot();
        if (slot != -1) {
            if (this.swapByUse.getValue() && slot < 9) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                mc.player.getInventory().setSelectedSlot(slot);
                mc.interactionManager.syncSelectedSlot();
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                mc.player.getInventory().setSelectedSlot(selectedSlot);
                mc.interactionManager.syncSelectedSlot();
            } else {
                int slotId = slot < 9 ? slot + 36 : slot;
                ArmorUtil.swapIntoArmorHandler(slotId, 6);
            }

            if (!isOf && this.autoStart.getValue()) {
                this.autoStarting = true;
                this.autoStartTick = mc.player.age;
                this.flyCommandDenied = false;
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            boolean pvp = ServerUtil.isPvp();
            if (this.wasInPvp && !pvp) {
                this.pvpJustEnded = true;
                this.pvpEndTime = System.currentTimeMillis();
            }

            this.wasInPvp = pvp;
            if (this.autoPvpSwap.getValue()
                && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                && (ServerUtil.isPvp() || this.isEnemyNearby())) {
                int bestChestplateSlot = this.findBestChestplateSlot();
                if (bestChestplateSlot != -1) {
                    int slotId = bestChestplateSlot < 9 ? bestChestplateSlot + 36 : bestChestplateSlot;
                    ArmorUtil.swapIntoArmorHandler(slotId, 6);
                }
            }

            if (this.removeElytraOnLanding.getValue()) {
                if (mc.player.isGliding()) {
                    this.wasGliding = true;
                } else if (this.wasGliding && mc.player.isOnGround() && !this.onGround) {
                    this.wasGliding = false;
                    if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                        this.swapChestItem();
                    }
                }
            }

            this.onGround = mc.player.isOnGround();
            if (this.state != State.IDLE) {
                this.tickPearlThrow();
            }

            this.tickAutoStart();
            this.tickAutoTakeoff();
        }
    }

    private void tickAutoTakeoff() {
        if (this.autoTakeoff.getValue() && mc.player != null) {
            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                if (mc.player.isOnGround()) {
                    mc.player.jump();
                } else if (!mc.player.isGliding() && !mc.player.getAbilities().flying && mc.player.networkHandler != null) {
                    mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                }
            }
        }
    }

    private void tickAutoStart() {
        if (this.autoStarting && mc.player.age >= 5) {
            if (!this.handleFlyCommand()) {
                this.startGliding();
            }
        } else {
            this.autoStarting = mc.player != null && this.autoStarting && mc.player.age >= 5;
        }
    }

    private boolean handleFlyCommand() {
        if (this.useFlyCommand.getValue() && !this.flyCommandDenied) {
            if (this.autoStartTick + 1 == mc.player.age) {
                mc.player.networkHandler.sendChatCommand("fly");
            }

            boolean allowFlying = mc.player.getAbilities().allowFlying;
            if (allowFlying && this.autoStartTick <= mc.player.age && mc.player.isOnGround()) {
                mc.player
                    .networkHandler
                    .sendPacket(
                        new PositionAndOnGround(
                            mc.player.getX(), mc.player.getY() + 0.19999997F, mc.player.getZ(), false, mc.player.horizontalCollision
                        )
                    );
                mc.player.setPosition(mc.player.getX(), mc.player.getY() + 0.19999997F, mc.player.getZ());
                this.autoStartTick = mc.player.age + 9;
            }

            if (allowFlying && !mc.player.isOnGround()) {
                mc.player.getAbilities().flying = true;
                mc.player.setVelocity(0.0, 0.0, 0.0);
                mc.player.sendAbilitiesUpdate();
                this.autoStarting = false;
                return true;
            } else if (mc.player.age - this.autoStartTick > 15
                || mc.player.age - this.autoStartTick > 3 && !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                this.autoStarting = false;
                return true;
            } else {
                return true;
            }
        } else {
            return false;
        }
    }

    private void startGliding() {
        boolean gliding = mc.player.isGliding();
        boolean isOf = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        if (!gliding && isOf) {
            mc.options.jumpKey.setPressed(mc.player.age % 2 == 0);
            if (!this.autoFirework.getValue()) {
                this.autoStarting = false;
                this.releaseJump();
            }
        } else if (gliding
            && this.autoFirework.getValue()
            && !mc.player.isTouchingWater()
            && !mc.player.isOnGround()
            && mc.player.age - this.autoStartTick >= 2) {
            this.useFirework();
            this.autoStarting = false;
            this.releaseJump();
        } else {
            if (mc.player.age - this.autoStartTick > 15) {
                this.autoStarting = false;
                this.releaseJump();
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.autoStarting && mc.player != null && !mc.player.isGliding()) {
            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                event.setForward(0.0F);
                event.setStrafe(0.0F);
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && this.autoStarting && !this.flyCommandDenied) {
            if (event.getPacket() instanceof GameMessageS2CPacket gameMessageS2CPacket) {
                if (gameMessageS2CPacket.content().getString().contains("Эту команду могут писать только донатеры выше рангом")) {
                    this.flyCommandDenied = true;
                }
            }
        }
    }

    private void useFirework() {
        if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
            mc.player.swingHand(Hand.OFF_HAND);
        } else if (mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
        } else {
            int selectedSlot = -1;

            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).isOf(Items.FIREWORK_ROCKET)) {
                    selectedSlot = i;
                    break;
                }
            }

            if (selectedSlot != -1) {
                int selectedSlot3 = mc.player.getInventory().getSelectedSlot();
                if (this.fireworkSwapMode.is("Silent packet")) {
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                    InvUtil.sendSequencedPacket(
                        sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, mc.player.getYaw(), mc.player.getPitch())
                    );
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot3));
                } else if (this.fireworkSwapMode.is("Offhand swap")) {
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, selectedSlot + 36, 40, SlotActionType.SWAP, mc.player);
                    mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                    mc.player.swingHand(Hand.OFF_HAND);
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, selectedSlot + 36, 40, SlotActionType.SWAP, mc.player);
                } else {
                    mc.player.getInventory().setSelectedSlot(selectedSlot);
                    mc.interactionManager.syncSelectedSlot();
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    mc.player.swingHand(Hand.MAIN_HAND);
                    mc.player.getInventory().setSelectedSlot(selectedSlot3);
                    mc.interactionManager.syncSelectedSlot();
                }
            }
        }
    }

    private boolean isEnemyNearby() {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player
                && player.isAlive()
                && !Client.get().friendManager().isFriend(player.getName().getString())
                && mc.player.distanceTo(player) <= 5.0) {
                return true;
            }
        }

        return false;
    }

    private int findElytraSlot() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ELYTRA)) {
                return i;
            }
        }

        return -1;
    }

    private int findBestChestplateSlot() {
        ItemStack equippedStack = mc.player.getEquippedStack(EquipmentSlot.CHEST);
        float f = equippedStack.isOf(Items.ELYTRA) ? -1.0F : this.scoreChestplate(equippedStack);
        int i = -1;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (!stack.isEmpty()
                && stack.contains(DataComponentTypes.EQUIPPABLE)
                && stack.get(DataComponentTypes.EQUIPPABLE).slot() == EquipmentSlot.CHEST
                && !stack.isOf(Items.ELYTRA)) {
                float scoreChestplate = this.scoreChestplate(stack);
                if (scoreChestplate > f) {
                    f = scoreChestplate;
                    i = j;
                }
            }
        }

        return i;
    }

    private float scoreChestplate(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0F;
        } else {
            float f = 0.0F;
            Registry<Enchantment> orThrow = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            Optional<? extends RegistryEntry<Enchantment>> entry = orThrow.getEntry(Enchantments.PROTECTION.getValue());
            if (entry.isPresent()) {
                f += EnchantmentHelper.getLevel((RegistryEntry<Enchantment>)entry.get(), stack);
            }

            AttributeModifiersComponent attributeModifiersComponent = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (attributeModifiersComponent != null) {
                for (Entry modifier : attributeModifiersComponent.modifiers()) {
                    if (modifier.attribute() == EntityAttributes.ARMOR || modifier.attribute() == EntityAttributes.ARMOR_TOUGHNESS) {
                        f = (float)(f + modifier.modifier().value());
                    }
                }
            }

            return f;
        }
    }

    private void releaseJump() {
        if (mc.player != null) {
            mc.options.jumpKey.setPressed(false);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        PREPARE,
        SWAP,
        THROW,
        RESTORE,
        COOLDOWN;
    }
}
