package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.BodyPointUtil;

@Environment(EnvType.CLIENT)
public class SmoothRotation implements AuraRotation {
    private static final float IDLE_DEADZONE = 3.0F;
    private static final double OFFSET_BLEND = 0.06;
    private static final float ATTACK_SPEED_SCALE = 1.6F;
    private Vec3d aimOffset = Vec3d.ZERO;
    private Vec3d goalOffset = Vec3d.ZERO;
    private int offsetTicks;
    private float currentYaw = Float.NaN;
    private float currentPitch = Float.NaN;
    private float yawVelocity;
    private float pitchVelocity;
    private float yawNoise;
    private float pitchNoise;
    private float speedVariance = 1.0F;
    private long nextVarianceMillis;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        Rotation rotation = this.smoothTowards(
            new Rotation(mc.player), Rotation.between(mc.player.getEyePos(), this.chooseAimPoint(attackAura, entity)), flag ? ATTACK_SPEED_SCALE : 1.0F
        );
        AuraRotation.rotate(rotation.yaw, rotation.pitch);
    }

    @Override
    public void onIdle(AttackAura attackAura) {
        if (RotationComponent.isRotating()) {
            Rotation rotation = new Rotation(mc.player);
            Rotation rotation2 = FreeLookUtil.active ? new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch) : rotation;
            if (!(rotation.getDelta(rotation2) < IDLE_DEADZONE)) {
                Rotation rotation3 = this.smoothTowards(rotation, rotation2, 1.0F);
                AuraRotation.rotate(rotation3.yaw, rotation3.pitch);
            }
        }
    }

    private Vec3d chooseAimPoint(AttackAura attackAura, LivingEntity entity) {
        double d = Math.max(attackAura.range.getValue(), attackAura.aimRange.getValue());
        Vec3d vec = BodyPointUtil.bestColumnPoint(
            entity.getBoundingBox(), d, attackAura.throughWalls.getValue(), mc.player.getYaw(), mc.player.getPitch()
        );
        Vec3d vec2 = vec != null ? vec : entity.getEyePos();
        if (--this.offsetTicks <= 0) {
            this.offsetTicks = ThreadLocalRandom.current().nextInt(20, 41);
            this.goalOffset = new Vec3d(randomLerp(-0.16F, 0.16F), randomLerp(-0.2F, 0.1F), randomLerp(-0.16F, 0.16F));
        }

        this.aimOffset = this.aimOffset.add(this.goalOffset.subtract(this.aimOffset).multiply(OFFSET_BLEND));
        double value = MathHelper.clamp(mc.player.getEyePos().distanceTo(vec2) * 0.035, 0.03, 0.22);
        return vec2.add(entity.getVelocity().multiply(value)).add(this.aimOffset);
    }

    private Rotation smoothTowards(Rotation rotation, Rotation rotation2, float f) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        long currentTimeMillis = System.currentTimeMillis();
        if (Float.isNaN(this.currentYaw)
            || Math.abs(MathHelper.wrapDegrees(rotation.yaw - this.currentYaw)) > 45.0F
            || Math.abs(rotation.pitch - this.currentPitch) > 30.0F) {
            this.currentYaw = rotation.yaw;
            this.currentPitch = rotation.pitch;
            this.yawVelocity = 0.0F;
            this.pitchVelocity = 0.0F;
        }

        if (currentTimeMillis >= this.nextVarianceMillis) {
            this.speedVariance = 0.9F + current.nextFloat() * 0.2F;
            this.nextVarianceMillis = currentTimeMillis + 120L + current.nextInt(181);
        }

        float f2 = MathHelper.wrapDegrees(rotation2.yaw - this.currentYaw);
        float f3 = rotation2.pitch - this.currentPitch;
        float f4 = (float)Math.hypot(f2, f3);
        float max = interpolateSpeed(f4, 2.4F, 24.0F) * this.speedVariance * f;
        float max2 = interpolateSpeed(f4, 1.55F, 14.0F) * this.speedVariance * f;
        float f5 = Math.min(f4 / 45.0F, 1.0F);
        this.yawVelocity = approach(this.yawVelocity, MathHelper.clamp(f2 * 0.58F, -max, max), 2.25F + f5 * 2.25F);
        this.pitchVelocity = approach(this.pitchVelocity, MathHelper.clamp(f3 * 0.48F, -max2, max2), 1.45F + f5 * 1.55F);
        float f6 = MathHelper.clamp(f4 / 18.0F, 0.0F, 1.0F);
        this.yawNoise = this.yawNoise * 0.82F + (current.nextFloat() * 2.0F - 1.0F) * 0.18F * f6;
        this.pitchNoise = this.pitchNoise * 0.86F + (current.nextFloat() * 2.0F - 1.0F) * 0.12F * f6;
        float f7 = this.yawVelocity + this.yawNoise;
        float f8 = this.pitchVelocity + this.pitchNoise;
        if (f4 < 0.35F) {
            f7 = f2;
            f8 = f3;
        }

        float currentYaw = this.currentYaw + f7;
        float currentPitch = MathHelper.clamp(this.currentPitch + f8, -90.0F, 90.0F);
        this.yawVelocity = MathHelper.wrapDegrees(currentYaw - this.currentYaw);
        this.pitchVelocity = currentPitch - this.currentPitch;
        this.currentYaw = currentYaw;
        this.currentPitch = currentPitch;
        return new Rotation(currentYaw, currentPitch);
    }

    public static float interpolateSpeed(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(19247, f, f2, f3);
    }

    public static float approach(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(11383, f, f2, f3);
    }

    public static float randomLerp(float f, float f2) {
        return PreLaunch.invokeNativeF2(19248, f, f2);
    }

    @Override
    public void reset() {
        this.aimOffset = Vec3d.ZERO;
        this.goalOffset = Vec3d.ZERO;
        this.offsetTicks = 0;
        this.currentYaw = Float.NaN;
        this.currentPitch = Float.NaN;
        this.yawVelocity = 0.0F;
        this.pitchVelocity = 0.0F;
    }

    public static float smoothStep(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(19249, f, f2, f3, f4);
    }

    public static float calcSpeedMultiplier(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(19250, f, f2, f3);
    }

    public static float clampDelta(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(19251, f, f2, f3);
    }
}
