package zelesta.topka.other.utils.aura;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class MaceUtil implements IMinecraft {
    private static final double DRAG = 0.98;
    private static final double COLLISION_EPSILON = 1.0E-5;
    private static final double REST_SPEED_SQUARED = 1.0E-12;
    private static final int MAX_SIMULATION_TICKS = 400;

    public static boolean isHoldingMace() {
        return mc.player != null && mc.player.getMainHandStack().isOf(Items.MACE);
    }

    public static double getFallDistance() {
        return mc.player == null ? 0.0 : mc.player.fallDistance;
    }

    public static boolean canMaceCrit() {
        return mc.player != null && mc.player.fallDistance > 1.5 && !mc.player.isOnGround() && !mc.player.isGliding();
    }

    public static Optional<Vec3d> findLandingPosition() {
        return mc.player != null && mc.world != null ? findLandingPosition(mc.player, mc.world) : Optional.empty();
    }

    public static Optional<Vec3d> findLandingPosition(PlayerEntity entity, World world) {
        if (world == null || entity.isOnGround()) {
            return Optional.empty();
        } else if (entity.getAbilities().flying) {
            return Optional.empty();
        } else if (entity.isGliding()) {
            return Optional.empty();
        } else if (entity.hasVehicle()) {
            return Optional.empty();
        } else if (entity.isClimbing()) {
            return Optional.empty();
        } else if (entity.hasStatusEffect(StatusEffects.LEVITATION)) {
            return Optional.empty();
        } else if (!entity.isTouchingWater() && !entity.isInLava()) {
            double attributeValue = entity.getAttributeValue(EntityAttributes.GRAVITY);
            Box boundingBox = entity.getBoundingBox();
            Vec3d velocity = entity.getVelocity();
            double x = 0.0;
            double y = 0.0;
            double z = 0.0;
            List<VoxelShape> collisions = new ArrayList<>();

            for (int i = 0; i < MAX_SIMULATION_TICKS; i++) {
                double x2 = velocity.x * 0.98;
                double y2 = (velocity.y - attributeValue) * 0.98;
                double z2 = velocity.z * 0.98;
                Vec3d movement = new Vec3d(x2, y2, z2);
                Box entityBoundingBox = boundingBox.offset(x, y, z);
                Vec3d vec = Entity.adjustMovementForCollisions(entity, movement, entityBoundingBox, world, collisions);
                if (movement.y < -1.0E-5 && vec.y > movement.y + 1.0E-5) {
                    return Optional.of(entity.getEntityPos().add(x + vec.x, y + vec.y, z + vec.z));
                }

                x += vec.x;
                y += vec.y;
                z += vec.z;
                Box box = boundingBox.offset(x, y, z);
                if (touchesFluid(world, box)) {
                    return Optional.of(entity.getEntityPos().add(x, y, z));
                }

                if (Math.abs(vec.x - movement.x) > 1.0E-5) {
                    velocity = new Vec3d(0.0, velocity.y, velocity.z);
                }

                if (Math.abs(vec.y - movement.y) > 1.0E-5) {
                    velocity = new Vec3d(velocity.x, 0.0, velocity.z);
                }

                if (Math.abs(vec.z - movement.z) > 1.0E-5) {
                    velocity = new Vec3d(velocity.x, velocity.y, 0.0);
                }

                if (velocity.lengthSquared() < REST_SPEED_SQUARED && movement.y >= -1.0E-5) {
                    break;
                }
            }

            return Optional.of(entity.getEntityPos().add(x, y, z));
        } else {
            return Optional.empty();
        }
    }

    public static boolean isAboutToLandOrGetCaught() {
        return mc.player != null && mc.world != null ? isAboutToLandOrGetCaught(mc.player, mc.world) : false;
    }

    public static boolean isAboutToLandOrGetCaught(Entity entity, World world) {
        if (world != null && !entity.isOnGround()) {
            double d = entity instanceof LivingEntity entity2 ? entity2.getAttributeValue(EntityAttributes.GRAVITY) : 0.08;
            Vec3d velocity = entity.getVelocity();
            double y = 0.0;

            for (int i = 0; i < 2; i++) {
                double y2 = (velocity.y - d) * 0.98;
                Box box = entity.getBoundingBox().offset(0.0, y, 0.0);
                Box box2 = box.offset(0.0, y2, 0.0);
                if (y2 < 0.0 && sweptPathHitsCushion(world, box, box2)) {
                    return true;
                }

                y += y2;
                velocity = new Vec3d(velocity.x, y2, velocity.z);
            }

            return false;
        } else {
            return false;
        }
    }

    private static boolean touchesFluid(World world, Box box) {
        for (BlockPos pos : BlockPos.iterate(
            (int)Math.floor(box.minX),
            (int)Math.floor(box.minY),
            (int)Math.floor(box.minZ),
            (int)Math.floor(box.maxX),
            (int)Math.floor(box.maxY),
            (int)Math.floor(box.maxZ)
        )) {
            FluidState fluidState = world.getFluidState(pos);
            if (fluidState.isIn(FluidTags.WATER) || fluidState.isIn(FluidTags.LAVA)) {
                return true;
            }
        }

        return false;
    }

    private static boolean sweptPathHitsCushion(World world, Box box, Box box2) {
        double d = Math.min(box.minY, box2.minY);
        double d2 = Math.max(box.maxY, box2.maxY);

        for (BlockPos pos : BlockPos.iterate(
            (int)Math.floor(box.minX),
            (int)Math.floor(d),
            (int)Math.floor(box.minZ),
            (int)Math.floor(box.maxX),
            (int)Math.floor(d2),
            (int)Math.floor(box.maxZ)
        )) {
            BlockState blockState = world.getBlockState(pos);
            if (!blockState.isOf(Blocks.COBWEB) && !blockState.isOf(Blocks.SWEET_BERRY_BUSH)) {
                FluidState fluidState = world.getFluidState(pos);
                if (!fluidState.isIn(FluidTags.WATER) && !fluidState.isIn(FluidTags.LAVA)) {
                    continue;
                }

                return true;
            }

            return true;
        }

        return false;
    }
}
