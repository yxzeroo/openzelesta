package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.InteractionRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Extinguish",
    category = Category.PLAYER,
    desc = "Puts out fire with a water bucket"
)
@Environment(EnvType.CLIENT)
public class Extinguish extends Module {
    private static final int PICKUP_DELAY_TICKS = 2;
    private static final int PICKUP_TIMEOUT_TICKS = 20;
    private static final int COOLDOWN_TICKS = 10;
    private BlockPos waterPos;
    private int selectedSlot = -1;
    private int ticksSincePlace;
    private int cooldownTicks;

    public static Extinguish get() {
        return Instance.get(Extinguish.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || !mc.player.isAlive()) {
            this.reset();
        } else if (this.waterPos != null) {
            this.tickPickup();
        } else if (this.cooldownTicks > 0) {
            this.cooldownTicks--;
        } else if (this.canExtinguish()) {
            BlockPos blockPos = mc.player.getBlockPos();
            if (mc.world.getBlockState(blockPos).getBlock() instanceof AbstractFireBlock) {
                mc.interactionManager.attackBlock(blockPos, Direction.UP);
                mc.player.swingHand(Hand.MAIN_HAND);
            } else {
                this.placeWater();
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.restoreSlot();
        this.reset();
    }

    private boolean canExtinguish() {
        if (!mc.player.isOnFire() || !mc.player.isOnGround()) {
            return false;
        } else if (mc.player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            return false;
        } else if (InvUtil.getItemInHotBar(Items.WATER_BUCKET) == -1) {
            return false;
        } else if (mc.player.isTouchingWaterOrRain() || mc.player.isInLava()) {
            return false;
        } else if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            return false;
        } else {
            BlockPos blockPos = mc.player.getBlockPos();
            return mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.WATER_EVAPORATES_GAMEPLAY, blockPos)
                ? false
                : mc.world.getBlockState(blockPos).isReplaceable()
                    && mc.world.getBlockState(blockPos.down()).isSideSolidFullSquare(mc.world, blockPos.down(), Direction.UP);
        }
    }

    private void placeWater() {
        int itemInHotBar = InvUtil.getItemInHotBar(Items.WATER_BUCKET);
        this.selectedSlot = mc.player.getInventory().getSelectedSlot();
        this.selectSlot(itemInHotBar);
        this.waterPos = mc.player.getBlockPos();
        this.ticksSincePlace = 0;
        this.useItemWithRotation(new Rotation(mc.player.getYaw(), 90.0F));
    }

    private void tickPickup() {
        this.ticksSincePlace++;
        if (this.ticksSincePlace >= 2) {
            if (!isWaterSource(this.waterPos) && isWaterSource(this.waterPos.up())) {
                this.waterPos = this.waterPos.up();
            }

            boolean flag = mc.player.getMainHandStack().isOf(Items.BUCKET)
                && isWaterSource(this.waterPos)
                && mc.player.getEyePos().isInRange(Vec3d.ofCenter(this.waterPos), mc.player.getBlockInteractionRange());
            if (flag || this.ticksSincePlace >= PICKUP_TIMEOUT_TICKS) {
                if (flag) {
                    this.useItemWithRotation(Rotation.between(mc.player.getEyePos(), Vec3d.ofCenter(this.waterPos)));
                }

                this.restoreSlot();
                this.waterPos = null;
                this.cooldownTicks = COOLDOWN_TICKS;
            }
        }
    }

    private static boolean isWaterSource(BlockPos pos) {
        return mc.world.getFluidState(pos).isStill() && mc.world.getFluidState(pos).isIn(FluidTags.WATER);
    }

    private void useItemWithRotation(Rotation rotation) {
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        mc.player.setYaw(rotation.yaw);
        mc.player.setPitch(rotation.pitch);
        ((InteractionRotation)mc.interactionManager).zelesta$interactItemWithRotation(mc.player, Hand.MAIN_HAND, rotation);
        mc.player.swingHand(Hand.MAIN_HAND);
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private void restoreSlot() {
        if (this.selectedSlot != -1 && mc.player != null && mc.interactionManager != null) {
            this.selectSlot(this.selectedSlot);
        }

        this.selectedSlot = -1;
    }

    private void reset() {
        this.waterPos = null;
        this.selectedSlot = -1;
        this.ticksSincePlace = 0;
        this.cooldownTicks = 0;
    }
}
