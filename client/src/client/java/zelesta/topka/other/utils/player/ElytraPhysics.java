package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public final class ElytraPhysics {
    private ElytraPhysics() {
    }

    public static Vec3d calculateGlidingVelocity(PlayerEntity player, Vec3d vec, Vec3d vec2) {
        double d = 0.08;
        if (vec.y <= 0.0 && player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
            d = 0.01;
        }

        float value = player.getPitch() * (float) (Math.PI / 180.0);
        double d2 = Math.sqrt(vec2.x * vec2.x + vec2.z * vec2.z);
        double horizontalLength = vec.horizontalLength();
        float f = MathHelper.cos(value);
        f = (float)(f * (f * Math.min(1.0, vec2.length() / 0.4)));
        Vec3d vec3 = vec.add(0.0, d * (-1.0 + f * 0.75), 0.0);
        if (vec3.y < 0.0 && d2 > 0.0) {
            double y = vec3.y * -0.1 * f;
            vec3 = vec3.add(vec2.x * y / d2, y, vec2.z * y / d2);
        }

        if (value < 0.0F && d2 > 0.0) {
            double d3 = horizontalLength * -MathHelper.sin(value) * 0.04;
            vec3 = vec3.add(-vec2.x * d3 / d2, d3 * 3.2, -vec2.z * d3 / d2);
        }

        if (d2 > 0.0) {
            vec3 = vec3.add((vec2.x / d2 * horizontalLength - vec3.x) * 0.1, 0.0, (vec2.z / d2 * horizontalLength - vec3.z) * 0.1);
        }

        return vec3.multiply(0.99, 0.98, 0.99);
    }

    public static Vec3d simulateTravelInFluidVelocity(PlayerEntity player, Vec3d motion, boolean flag, boolean flag2) {
        double gravity = 0.08;
        boolean falling = motion.y <= 0.0;
        if (falling && player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
            gravity = 0.01;
        }

        if (flag && player.shouldSwimInFluids()) {
            float x = player.isSprinting() ? 0.9F : 0.8F;
            float attributeValue = (float)player.getAttributeValue(EntityAttributes.WATER_MOVEMENT_EFFICIENCY);
            if (!player.isOnGround()) {
                attributeValue *= 0.5F;
            }

            if (attributeValue > 0.0F) {
                x += (0.54600006F - x) * attributeValue / 3.0F;
            }

            if (player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE)) {
                x = 0.96F;
            }

            motion = motion.multiply(x, 0.8, x);
            return player.applyFluidMovingSpeed(gravity, falling, motion);
        } else {
            if (flag2 && player.shouldSwimInFluids()) {
                if (player.getFluidHeight(FluidTags.LAVA) <= player.getSwimHeight()) {
                    motion = motion.multiply(0.5, 0.8, 0.5);
                    motion = player.applyFluidMovingSpeed(gravity, falling, motion);
                } else {
                    motion = motion.multiply(0.5);
                }

                if (!player.hasNoGravity()) {
                    motion = motion.add(0.0, -gravity / 4.0, 0.0);
                }
            }

            return motion;
        }
    }
}
