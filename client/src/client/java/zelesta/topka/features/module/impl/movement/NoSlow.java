package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CarpetBlock;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.TimerUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Slow",
    category = Category.MOVEMENT,
    desc = "No item-use slowdown"
)
@Environment(EnvType.CLIENT)
public class NoSlow extends Module {
    private static final int RESPRINT_USE_TICKS = 3;
    private static final double DEFAULT_SNEAKING_SPEED = 0.3;
    private static final double FULL_SNEAKING_SPEED = 1.0;
    public ModeSetting type = new ModeSetting(this, "Mode", "Normal", "Grim", "Spooky", "FunTime", "RW")
        .alias("Vanilla", "Normal")
        .alias("Singleplayer", "Normal")
        .alias("MetaHvH", "Normal")
        .alias("NCP", "Normal")
        .alias("Input", "Normal")
        .alias("Grim V3", "Grim")
        .alias("Grim Click", "Grim")
        .alias("Grim Delay", "Grim")
        .alias("Grim Offhand", "Grim")
        .alias("Offhand", "Grim")
        .alias("Ticks", "Grim")
        .alias("HolyWorld", "Grim");
    private final BooleanSetting sneak = new BooleanSetting(this, "Sneak", true);
    private final BooleanSetting soulsand = new BooleanSetting(this, "Soulsand", true);
    private final BooleanSetting honey = new BooleanSetting(this, "Honey", true);
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean cancelledLastTick;
    private boolean sprinting;
    private boolean resprintPending;
    private int useTicks;
    private int spookyTicks;
    private int previousSlot = -1;

    public static NoSlow get() {
        return Instance.get(NoSlow.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private void resetState() {
        this.restoreSlot();
        this.resetSneakingSpeed();
        this.resetCounters();
    }

    private void resetCounters() {
        this.restoreSlot();
        this.useTicks = 0;
        this.spookyTicks = 0;
        this.cancelledLastTick = false;
        this.sprinting = false;
        this.resprintPending = false;
    }

    private void resetSneakingSpeed() {
        if (mc.player != null) {
            EntityAttributeInstance attributeInstance = mc.player.getAttributeInstance(EntityAttributes.SNEAKING_SPEED);
            if (attributeInstance != null && attributeInstance.getBaseValue() != 0.3) {
                attributeInstance.setBaseValue(0.3);
            }
        }
    }

    private void restoreSlot() {
        if (this.previousSlot != -1) {
            if (mc.player != null && mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.previousSlot));
            }

            this.previousSlot = -1;
        }
    }

    @EventHandler
    public void onSneakTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            EntityAttributeInstance attributeInstance = mc.player.getAttributeInstance(EntityAttributes.SNEAKING_SPEED);
            if (attributeInstance != null) {
                double baseValue = this.sneak.getValue() && mc.player.isSneaking() ? 1.0 : 0.3;
                if (attributeInstance.getBaseValue() != baseValue) {
                    attributeInstance.setBaseValue(baseValue);
                }
            }
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player != null && mc.world != null) {
            if (this.soulsand.getValue() || this.honey.getValue()) {
                BlockPos down = mc.player.getBlockPos().down();
                BlockState blockState = mc.world.getBlockState(down);
                boolean flag3 = this.soulsand.getValue() && blockState.isOf(Blocks.SOUL_SAND)
                    || this.honey.getValue()
                        && (blockState.isOf(Blocks.HONEY_BLOCK) || mc.world.getBlockState(mc.player.getBlockPos()).isOf(Blocks.HONEY_BLOCK));
                if (flag3) {
                    Vec3d movement = event.getMovement();
                    event.setMovement(new Vec3d(movement.x * 2.5, movement.y, movement.z * 2.5));
                }
            }
        }
    }

    @EventHandler
    public void onSlow(UsingItemEvent event) {
        if (event.getType() == 1 && mc.player != null && mc.world != null) {
            if (mc.player.isUsingItem() && !mc.player.isGliding() && !mc.player.hasVehicle()) {
                switch (this.type.getValue()) {
                    case "Normal" -> event.cancel();
                    case "Spooky" -> this.slowSpooky(event);
                    case "RW" -> this.slowReallyWorld(event);
                    case "Grim" -> this.slowGrim(event);
                    case "FunTime" -> this.slowFunTime(event);
                }
            }
        }
    }

    private void slowGrim(UsingItemEvent event) {
        if (!mc.options.sneakKey.isPressed() && !mc.player.isSneaking()) {
            int itemUseTime = mc.player.getItemUseTime();
            if (itemUseTime <= 1) {
                this.sprinting = mc.player.isSprinting();
                this.resprintPending = true;
                this.cancelledLastTick = false;
                if (this.sprinting) {
                    mc.player.setSprinting(false);
                }
            } else if (itemUseTime == 2) {
                this.cancelledLastTick = false;
            } else {
                if (itemUseTime == 3 && this.resprintPending) {
                    this.resprintPending = false;
                    if (this.sprinting && this.canSprint()) {
                        mc.player.setSprinting(true);
                    }
                }

                if (itemUseTime < 3 || !this.hasMovementInput()) {
                    this.cancelledLastTick = false;
                } else if (this.cancelledLastTick) {
                    this.cancelledLastTick = false;
                } else {
                    this.cancelledLastTick = true;
                    event.cancel();
                }
            }
        } else {
            this.cancelledLastTick = false;
        }
    }

    private void slowSpooky(UsingItemEvent sprintingInternal) {
        if (!this.isMainHandConflict()) {
            this.spookyTicks++;
            if (this.spookyTicks >= 2) {
                this.spookyTicks = 0;
                if (this.canSprint()) {
                    mc.player.setSprinting(true);
                }

                sprintingInternal.cancel();
            }
        }
    }

    private boolean isMainHandConflict() {
        if (mc.player.getActiveHand() != Hand.MAIN_HAND) {
            return false;
        } else {
            UseAction useAction = mc.player.getOffHandStack().getUseAction();
            return mc.player.getMainHandStack().getUseAction() == UseAction.BLOCK || useAction == UseAction.EAT || useAction == UseAction.DRINK;
        }
    }

    private void slowFunTime(UsingItemEvent event) {
        if (this.useTicks > 0 && mc.player.getItemUseTime() > 1) {
            boolean flag3 = mc.player.getMainHandStack().getItem() instanceof CrossbowItem
                || mc.player.getOffHandStack().getItem() instanceof CrossbowItem;
            if (flag3) {
                event.cancel();
            } else {
                Block block = mc.world.getBlockState(mc.player.getBlockPos()).getBlock();
                if (mc.player.isOnGround() && (block == Blocks.SNOW || block instanceof CarpetBlock)) {
                    event.cancel();
                }
            }
        }
    }

    private void slowReallyWorld(UsingItemEvent event) {
        if (mc.player.getActiveHand() == Hand.OFF_HAND) {
            int itemInHotBar = InvUtil.getItemInHotBar(Items.BOW);
            if (itemInHotBar != -1) {
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                if (itemInHotBar != selectedSlot && this.useTicks == 1 && mc.player.networkHandler != null) {
                    this.previousSlot = selectedSlot;
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(itemInHotBar));
                } else if (this.useTicks > 1 && this.useTicks < 5) {
                    this.interactItem(Hand.MAIN_HAND);
                } else if (this.useTicks == 6) {
                    this.restoreSlot();
                }

                if (mc.player.isSwimming() || !this.timerUtil.hasTimeElapsed(2000L) || this.useTicks > 1) {
                    if (this.canSprint()) {
                        mc.player.setSprinting(true);
                    }

                    event.cancel();
                }
            }
        }
    }

    private boolean hasMovementInput() {
        return mc.player.input != null && mc.player.input.getMovementInput().lengthSquared() > 1.0E-4F;
    }

    private boolean canSprint() {
        return mc.player.input != null
            && mc.player.input.hasForwardMovement()
            && !mc.player.horizontalCollision
            && !mc.player.isSneaking()
            && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
            && (!mc.player.isTouchingWater() || mc.player.isSwimming())
            && (mc.player.getAbilities().allowFlying || mc.player.getHungerManager().getFoodLevel() > 6);
    }

    public void sendSequencedPacket(SequencedPacketCreator packetCreator) {
        if (mc.interactionManager != null && mc.world != null) {
            mc.interactionManager.sendSequencedPacket(mc.world, packetCreator);
        }
    }

    public void interactItem(Hand hand) {
        this.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(hand, sequence, mc.player.getYaw(), mc.player.getPitch()));
    }

    @EventHandler
    public void onUpdate(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.hurtTime == 10) {
                this.timerUtil.reset();
            }

            if (!mc.player.isUsingRiptide()) {
                if (mc.player.isUsingItem()) {
                    this.useTicks++;
                } else {
                    this.resetCounters();
                }
            }
        }
    }
}
