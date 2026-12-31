package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Ghost Hand",
    desc = "Interact through walls",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class GhostHand extends Module {
    private final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 1.0F, 6.0F, 0.1F);
    private final BooleanSetting interactThroughWalls = new BooleanSetting(this, "Interact through walls", false);
    private final BooleanSetting onlyContainers = new BooleanSetting(this, "Only containers", false)
        .setVisible(this.interactThroughWalls::getValue);
    private final BooleanSetting attackThroughWalls = new BooleanSetting(this, "Attack through walls", false);
    private final BooleanSetting attackPlayers = new BooleanSetting(this, "Attack players", true)
        .setVisible(this.attackThroughWalls::getValue);
    private final BooleanSetting attackMobs = new BooleanSetting(this, "Attack mobs", false).setVisible(this.attackThroughWalls::getValue);
    private final SliderSetting attackRange = new SliderSetting(this, "Attack range", 3.0F, 1.0F, 6.0F, 0.1F)
        .setVisible(this.attackThroughWalls::getValue);
    private boolean useWasPressed;
    private boolean attackWasPressed;

    public static GhostHand get() {
        return Instance.get(GhostHand.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.useWasPressed = false;
        this.attackWasPressed = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            boolean pressed = mc.options.useKey.isPressed();
            boolean flag3 = pressed && !this.useWasPressed;
            this.useWasPressed = pressed;
            boolean isPressed = mc.options.attackKey.isPressed();
            boolean flag4 = isPressed && !this.attackWasPressed;
            this.attackWasPressed = isPressed;
            if (flag3) {
                ItemStack mainHandStack = mc.player.getMainHandStack();
                if (mainHandStack.getItem() instanceof BlockItem) {
                    this.placeThroughWall();
                } else if (this.interactThroughWalls.getValue()) {
                    this.interactThroughWall();
                }
            }

            if (flag4) {
                this.attackThroughWall();
            }
        }
    }

    private void placeThroughWall() {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d rotationVec = mc.player.getRotationVec(1.0F);
        double floatValue = this.range.getValue().floatValue();
        boolean flag3 = false;

        for (double value = 0.5; value <= floatValue; value += 0.25) {
            Vec3d pos = eyePos.add(rotationVec.multiply(value));
            BlockPos ofFloored = BlockPos.ofFloored(pos);
            BlockState blockState = mc.world.getBlockState(ofFloored);
            if (!flag3) {
                if (blockState.isSolidBlock(mc.world, ofFloored)) {
                    flag3 = true;
                }
            } else if (blockState.isReplaceable()) {
                BlockHitResult placementHit = TargetPlaceUtil.buildPlacementHit(ofFloored);
                if (placementHit != null) {
                    TargetPlaceUtil.aimAt(placementHit.getPos());
                    TargetPlaceUtil.place(placementHit, mc.player.getInventory().getSelectedSlot(), true);
                    return;
                }
            }
        }
    }

    private void interactThroughWall() {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d rotationVec = mc.player.getRotationVec(1.0F);
        double floatValue = this.range.getValue().floatValue();
        boolean flag3 = false;

        for (double value = 0.5; value <= floatValue; value += 0.25) {
            Vec3d pos = eyePos.add(rotationVec.multiply(value));
            BlockPos ofFloored = BlockPos.ofFloored(pos);
            BlockState blockState = mc.world.getBlockState(ofFloored);
            if (!flag3) {
                if (blockState.isSolidBlock(mc.world, ofFloored)) {
                    flag3 = true;
                }
            } else if (!blockState.isAir()
                && !blockState.isReplaceable()
                && (!this.onlyContainers.getValue() || blockState.getBlock() instanceof BlockWithEntity)) {
                Direction facing = Direction.getFacing(rotationVec.x, rotationVec.y, rotationVec.z);
                if (facing == null) {
                    facing = Direction.UP;
                }

                BlockHitResult hitResult = new BlockHitResult(pos, facing.getOpposite(), ofFloored, true);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                mc.player.swingHand(Hand.MAIN_HAND);
                return;
            }
        }
    }

    private void attackThroughWall() {
        if (this.attackThroughWalls.getValue()) {
            if (!(mc.crosshairTarget instanceof EntityHitResult)) {
                Vec3d eyePos = mc.player.getEyePos();
                Vec3d rotationVec = mc.player.getRotationVec(1.0F);
                double floatValue = this.attackRange.getValue().floatValue();
                LivingEntity target = null;
                double maxValue = Double.MAX_VALUE;

                for (Entity entity : mc.world.getEntities()) {
                    if (entity instanceof LivingEntity entity2
                        && entity2.isAlive()
                        && entity != mc.player
                        && (
                            entity2 instanceof PlayerEntity
                                ? this.attackPlayers.getValue()
                                : entity2 instanceof MobEntity && this.attackMobs.getValue()
                        )) {
                        Vec3d center = entity2.getBoundingBox().getCenter();
                        Vec3d vec = center.subtract(eyePos);
                        double d = vec.length();
                        if (!(d < 0.001) && !(d > floatValue)) {
                            double d2 = MathHelper.clamp(rotationVec.dotProduct(vec.multiply(1.0 / d)), -1.0, 1.0);
                            if (!(d2 < 0.95)) {
                                BlockHitResult blockHitResult = mc.world
                                    .raycast(new RaycastContext(eyePos, center, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
                                if (blockHitResult.getType() == Type.BLOCK && d < maxValue) {
                                    maxValue = d;
                                    target = entity2;
                                }
                            }
                        }
                    }
                }

                if (target != null) {
                    mc.interactionManager.attackEntity(mc.player, target);
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            }
        }
    }
}
