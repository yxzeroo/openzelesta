package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.aura.BodyPointUtil;
import zelesta.topka.other.utils.aura.GcdUtil;

@Environment(EnvType.CLIENT)
public class FuntimeRotation implements AuraRotation {
    private static final float FLICK_TRIGGER_ANGLE = 18.0F;
    private static final float MAX_FLICK_YAW_STEP = 60.0F;
    private static final float MAX_FLICK_PITCH_STEP = 40.0F;
    private static final float MAX_TRACK_YAW_STEP = 20.0F;
    private static final float MAX_TRACK_PITCH_STEP = 14.0F;
    private static final float WOBBLE_SPEED = 0.16F;
    private static final int WOBBLE_SEARCH_STEPS = 5;
    private static final float WOBBLE_MARGIN = 0.85F;
    private static final int SIDE_SWITCH_TICKS = 14;
    private static final int FALLBACK_POINT_COUNT = 3;
    private static final float TRACK_BLEND = 0.55F;
    private static final float WOBBLE_YAW = 1.2F;
    private static final int FLICK_TICKS = 3;
    private static final float MAX_PITCH = 89.0F;
    private static final double MIN_ORBIT_RADIUS = 0.14;
    private static final double MAX_ORBIT_RADIUS = 0.26;
    private static final float MIN_NOISE = 0.02F;
    private static final float MAX_NOISE = 0.14F;
    private static final float NOISE_CHANCE = 0.3F;
    private int targetId = Integer.MIN_VALUE;
    private int flickTicksLeft;
    private int flickTicks;
    private float flickProgress;
    private int fallbackPointIndex;
    private int pointTicks;
    private int pointSide = 1;
    private float wobblePhase;
    private float wobbleDirection = 1.0F;
    private float cooldownYawOffset;
    private float cooldownPitchOffset;
    private double orbitAngle;
    private double orbitSpeed;
    private double orbitRadius;
    private double aimHeightFraction;
    private double aimHeightOffset;
    private double driftX;
    private double driftZ;
    private int orbitTicksLeft;
    private int driftTicksLeft;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        if (this.targetId != entity.getId()) {
            this.targetId = entity.getId();
            this.pointTicks = 0;
            this.fallbackPointIndex = current.nextInt(3);
            this.wobblePhase = (float)(current.nextDouble() * Math.PI * 2.0);
            this.rollCooldownOffsets(current);
            this.startFlick(current);
            this.rollOrbit(current);
        }

        this.updateOrbit(entity, current);
        double floatValue = attackAura.range.getValue().floatValue();
        boolean throughWalls = attackAura.throughWalls.getValue();
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        Vec3d eyePos = mc.player.getEyePos();
        Rotation rotation = this.applyWobble(entity, Rotation.between(eyePos, this.chooseAimPoint(entity, eyePos, floatValue, throughWalls)), floatValue, throughWalls);
        if (!flag) {
            rotation = this.addCooldownOffset(attackAura, rotation, current);
        }

        float f = MathHelper.wrapDegrees(rotation.yaw - yaw);
        float f2 = rotation.pitch - pitch;
        if (this.flickTicksLeft <= 0 && Math.hypot(f, f2) > 18.0) {
            this.startFlick(current);
        }

        boolean flag3 = this.flickTicksLeft > 0;
        float f3 = flag3 ? this.nextFlickFraction() : MathHelper.lerp(TRACK_BLEND, 0.62F, 0.2F);
        float max = flag3 ? MAX_FLICK_YAW_STEP : MAX_TRACK_YAW_STEP;
        float max2 = flag3 ? MAX_FLICK_PITCH_STEP : MAX_TRACK_PITCH_STEP;
        float f4 = addNoise(MathHelper.clamp(f * f3, -max, max), f, current);
        float f5 = addNoise(MathHelper.clamp(f2 * f3, -max2, max2), f2, current);
        float aimYaw = yaw + GcdUtil.quantizeStep(f4, f);
        float aimPitch = MathHelper.clamp(pitch + GcdUtil.quantizeStep(f5, f2), -89.0F, 89.0F);
        if (flag && !attackAura.lookHits(aimYaw, aimPitch)) {
            aimYaw = attackAura.aimYaw;
            aimPitch = attackAura.aimPitch;
        }

        AuraRotation.rotate(aimYaw, aimPitch);
        this.pointTicks++;
    }

    private Rotation addCooldownOffset(AttackAura attackAura, Rotation rotation, ThreadLocalRandom threadLocalRandom) {
        float f = 1.0F - mc.player.getAttackCooldownProgress(1.0F);
        float f2 = f * f;
        float f3 = attackAura.hitCount % 2 == 0 ? 1.0F : -1.0F;
        float f4 = randomBetween(threadLocalRandom, 5.0F, 15.0F) * MathHelper.cos(mc.player.age * 0.5F);
        float f5 = randomBetween(threadLocalRandom, 5.0F, 10.0F) * MathHelper.sin(mc.player.age * 0.5F);
        return new Rotation(
            rotation.yaw + (float)Math.ceil(f2 * (f4 + this.cooldownYawOffset * f3)),
            MathHelper.clamp(rotation.pitch + (float)Math.ceil(f2 * (f5 + this.cooldownPitchOffset * f3)), -89.0F, 89.0F)
        );
    }

    private void rollCooldownOffsets(ThreadLocalRandom threadLocalRandom) {
        this.cooldownYawOffset = randomBetween(threadLocalRandom, 310.0F, 530.0F);
        this.cooldownPitchOffset = randomBetween(threadLocalRandom, 310.0F, 530.0F);
    }

    private static float randomBetween(ThreadLocalRandom threadLocalRandom, float start, float end) {
        return MathHelper.lerp(threadLocalRandom.nextFloat(), start, end);
    }

    private void startFlick(ThreadLocalRandom threadLocalRandom) {
        this.flickTicks = Math.max(2, 3 + (threadLocalRandom.nextBoolean() ? 0 : 1));
        this.flickTicksLeft = this.flickTicks;
        this.flickProgress = 0.0F;
    }

    private float nextFlickFraction() {
        int i = this.flickTicks - this.flickTicksLeft + 1;
        float flickProgress = minimumJerk((float)i / this.flickTicks);
        float f2 = this.flickProgress >= 1.0F ? 1.0F : MathHelper.clamp((flickProgress - this.flickProgress) / (1.0F - this.flickProgress), 0.0F, 1.0F);
        this.flickProgress = flickProgress;
        if (--this.flickTicksLeft <= 0) {
            this.flickProgress = 0.0F;
        }

        return f2;
    }

    public static float minimumJerk(float f) {
        return PreLaunch.invokeNativeF1(28179, f);
    }

    private Vec3d chooseAimPoint(LivingEntity entity, Vec3d pos, double d, boolean flag) {
        if (this.pointTicks >= 14) {
            this.switchSide();
        }

        Vec3d orbitPoint = this.orbitPoint(entity);
        Rotation rotation = Rotation.between(pos, orbitPoint);
        if (BodyPointUtil.hits(pos, entity, rotation.yaw, rotation.pitch, d, flag)) {
            return orbitPoint;
        } else {
            for (int i = 0; i < 3; i++) {
                int fallbackPointIndex = (this.fallbackPointIndex + i) % 3;
                Vec3d vec = this.fallbackPoint(entity, pos, fallbackPointIndex);
                Rotation rotation2 = Rotation.between(pos, vec);
                if (BodyPointUtil.hits(entity, rotation2.yaw, rotation2.pitch, d, flag)) {
                    if (i != 0) {
                        this.fallbackPointIndex = fallbackPointIndex;
                        this.pointTicks = 0;
                    }

                    return vec;
                }
            }

            Rotation rotation3 = BodyPointUtil.nearestHitRotation(entity, pos, mc.player.getYaw(), mc.player.getPitch(), d, flag, 0.05);
            return rotation3 != null
                ? pos.add(
                    Vec3d.fromPolar(rotation3.pitch, rotation3.yaw).multiply(Math.min(d, pos.distanceTo(entity.getBoundingBox().getCenter())))
                )
                : BodyPointUtil.findAimPointOr(entity, d, flag, entity.getEyePos());
        }
    }

    private void rollOrbit(ThreadLocalRandom threadLocalRandom) {
        this.aimHeightFraction = randomBetween(threadLocalRandom, 0.78F, 0.92F);
        this.aimHeightOffset = (threadLocalRandom.nextDouble() - 0.5) * 0.04;
        this.orbitRadius = MathHelper.lerp(threadLocalRandom.nextDouble(), MIN_ORBIT_RADIUS, MAX_ORBIT_RADIUS);
        this.orbitSpeed = (Math.PI * 2) / MathHelper.lerp(threadLocalRandom.nextDouble(), 40.0, 60.0) * (threadLocalRandom.nextBoolean() ? 1.0 : -1.0);
        this.orbitAngle = threadLocalRandom.nextDouble() * Math.PI * 2.0;
        this.orbitTicksLeft = 20 + threadLocalRandom.nextInt(21);
        this.driftX = 0.0;
        this.driftZ = 0.0;
        this.driftTicksLeft = 14 + threadLocalRandom.nextInt(13);
    }

    private void updateOrbit(LivingEntity entity, ThreadLocalRandom threadLocalRandom) {
        if (--this.orbitTicksLeft <= 0) {
            this.rollOrbit(threadLocalRandom);
        }

        this.orbitAngle = this.orbitAngle + this.orbitSpeed * MathHelper.clamp(0.8 + mc.player.distanceTo(entity) * 0.05, 0.8, 1.15);
        if (--this.driftTicksLeft <= 0) {
            this.driftX = MathHelper.clamp(this.driftX + (threadLocalRandom.nextDouble() - 0.5) * 0.02, -0.05, 0.05);
            this.driftZ = MathHelper.clamp(this.driftZ + (threadLocalRandom.nextDouble() - 0.5) * 0.02, -0.05, 0.05);
            this.driftTicksLeft = 14 + threadLocalRandom.nextInt(13);
        }

        if (threadLocalRandom.nextFloat() < 0.12F) {
            this.orbitAngle = this.orbitAngle + (threadLocalRandom.nextDouble() - 0.5) * 0.05;
        }

        this.orbitAngle = MathHelper.wrapDegrees(Math.toDegrees(this.orbitAngle)) * Math.PI / 180.0;
    }

    private Vec3d orbitPoint(LivingEntity entity) {
        Box contract = entity.getBoundingBox().contract(0.05);
        double value8 = entity.getX() + this.driftX + Math.cos(this.orbitAngle) * this.orbitRadius;
        double value9 = entity.getZ() + this.driftZ + Math.sin(this.orbitAngle) * this.orbitRadius;
        double value10 = entity.getY() + entity.getHeight() * this.aimHeightFraction + this.aimHeightOffset + Math.sin(this.orbitAngle) * 0.005;
        return new Vec3d(
            MathHelper.clamp(value8, contract.minX, contract.maxX),
            MathHelper.clamp(value10, contract.minY, contract.maxY),
            MathHelper.clamp(value9, contract.minZ, contract.maxZ)
        );
    }

    private static float addNoise(float f, float f2, ThreadLocalRandom threadLocalRandom) {
        if (!(Math.abs(f2) < 1.0E-4F) && !(threadLocalRandom.nextFloat() >= NOISE_CHANCE)) {
            float f3 = f + (threadLocalRandom.nextFloat() * 2.0F - 1.0F) * randomBetween(threadLocalRandom, MIN_NOISE, MAX_NOISE);
            if (Math.abs(f3) > Math.abs(f2)) {
                return f2;
            } else {
                return Math.signum(f3) != Math.signum(f2) ? 0.0F : f3;
            }
        } else {
            return f;
        }
    }

    private Vec3d fallbackPoint(LivingEntity entity, Vec3d vec, int i) {
        Box contract = entity.getBoundingBox().contract(0.05);
        double max = contract.maxY - 0.18;
        double end = MathHelper.clamp(contract.maxY - 0.75, contract.minY + 0.1, max);
        double y = MathHelper.clamp(MathHelper.lerp(i / 2.0, max, end), contract.minY, contract.maxY);
        double x = (contract.minX + contract.maxX) * 0.5;
        double z = (contract.minZ + contract.maxZ) * 0.5;
        double d = x - vec.x;
        double d2 = z - vec.z;
        double d3 = Math.hypot(d, d2);
        if (d3 < 1.0E-6) {
            return new Vec3d(x, y, z);
        } else {
            double d4 = Math.min(contract.getLengthX(), contract.getLengthZ()) * 0.22 * this.pointSide;
            return new Vec3d(
                MathHelper.clamp(x - d2 / d3 * d4, contract.minX, contract.maxX),
                y,
                MathHelper.clamp(z + d / d3 * d4, contract.minZ, contract.maxZ)
            );
        }
    }

    private void switchSide() {
        this.fallbackPointIndex = (this.fallbackPointIndex + 1) % 3;
        this.pointTicks = 0;
        this.pointSide = -this.pointSide;
        this.wobbleDirection = -this.wobbleDirection;
    }

    private Rotation applyWobble(LivingEntity entity, Rotation rotation, double d, boolean flag) {
        this.wobblePhase += WOBBLE_SPEED;
        float f = (float)Math.sin(this.wobblePhase);
        float f2 = (float)Math.sin(this.wobblePhase * 0.37F + 1.3F);
        float f3 = WOBBLE_YAW * this.wobbleDirection * (f * 0.75F + f2 * 0.25F);
        float f4 = 0.54F * (float)Math.sin(this.wobblePhase * 0.61F);
        float f5 = maxWobbleScale(entity, rotation, f3, f4, d, flag) * WOBBLE_MARGIN;
        return new Rotation(rotation.yaw + f3 * f5, MathHelper.clamp(rotation.pitch + f4 * f5, -89.0F, 89.0F));
    }

    private static float maxWobbleScale(LivingEntity entity, Rotation rotation, float f, float f2, double d, boolean flag) {
        if (wobbledRotationHits(entity, rotation, f, f2, 1.0F, d, flag)) {
            return 1.0F;
        } else {
            float f3 = 0.0F;
            float f4 = 1.0F;

            for (int i = 0; i < WOBBLE_SEARCH_STEPS; i++) {
                float f5 = (f3 + f4) * 0.5F;
                if (wobbledRotationHits(entity, rotation, f, f2, f5, d, flag)) {
                    f3 = f5;
                } else {
                    f4 = f5;
                }
            }

            return f3;
        }
    }

    private static boolean wobbledRotationHits(
        LivingEntity entity, Rotation rotation, float f, float f2, float f3, double d, boolean flag
    ) {
        return BodyPointUtil.rotationIntersectsTarget(
            entity, rotation.yaw + f * f3, MathHelper.clamp(rotation.pitch + f2 * f3, -89.0F, 89.0F), d, 0.0, 0.0, flag
        );
    }

    @Override
    public void onAttack() {
        this.switchSide();
        this.rollCooldownOffsets(ThreadLocalRandom.current());
    }

    @Override
    public void reset() {
        this.targetId = Integer.MIN_VALUE;
        this.flickTicksLeft = 0;
        this.flickTicks = 0;
        this.flickProgress = 0.0F;
        this.fallbackPointIndex = 0;
        this.pointTicks = 0;
        this.pointSide = 1;
        this.wobblePhase = 0.0F;
        this.wobbleDirection = 1.0F;
        this.cooldownYawOffset = 0.0F;
        this.cooldownPitchOffset = 0.0F;
        this.orbitRadius = 0.0;
        this.orbitTicksLeft = 0;
    }

    public static float jerkDelta(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(28180, f, f2, f3);
    }

    public static float calcPitchCurve(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(28181, f, f2, f3, f4);
    }

    public static float calcYawCurve(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(28182, f, f2, f3, f4);
    }

    public static float applyBezier(float f, float f2, float f3, float f4, float f5) {
        return PreLaunch.invokeNativeF5(28183, f, f2, f3, f4, f5);
    }

    public static float antiShake(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(28184, f, f2, f3);
    }
}
