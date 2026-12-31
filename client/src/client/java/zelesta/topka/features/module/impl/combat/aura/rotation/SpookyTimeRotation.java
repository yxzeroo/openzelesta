package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;

@Environment(EnvType.CLIENT)
public class SpookyTimeRotation implements AuraRotation {
    private static final int MOTION_HISTORY_SIZE = 6;
    private static final int MOTION_LAG_TICKS = 4;
    private static final float[][] PROFILES = new float[][]{
        {0.55F, 0.8F, 25.0F, 42.0F, 0.35F, 0.015F, 0.3F, 0.5F},
        {0.35F, 0.55F, 15.0F, 30.0F, 0.5F, 0.03F, 0.15F, 0.9F},
        {0.7F, 0.95F, 30.0F, 48.0F, 0.25F, 0.01F, 0.45F, 0.35F},
        {0.3F, 0.45F, 14.0F, 26.0F, 0.6F, 0.05F, 0.1F, 1.1F},
        {0.45F, 0.65F, 20.0F, 36.0F, 0.4F, 0.025F, 0.2F, 0.7F}
    };
    private static final float[] PROFILE_WEIGHTS = new float[]{0.2F, 0.2F, 0.2F, 0.15F, 0.25F};
    private static final float[][] JITTER_PATTERNS = new float[][]{
        {1.0F, -0.6F, 0.3F, -0.15F},
        {0.7F, 0.5F, -0.8F, -0.2F, 0.4F},
        {1.0F, -1.0F, 0.5F, 0.2F},
        {0.5F, 0.9F, -0.4F, -0.9F, 0.3F, 0.6F},
        {-0.8F, 1.0F, -0.3F, 0.4F}
    };
    private final float[] flickOffsets = new float[8];
    private final Vec3d[] motionHistory = new Vec3d[6];
    private int flickLength;
    private int flickIndex;
    private int profileIndex = 4;
    private int profileTicks;
    private double speedScale = 0.78;
    private float leadFactor = 0.7F;
    private float correctionGain;
    private float pitchDeadzone;
    private int jitterTicks;
    private int jitterIndex;
    private float[] jitterPattern = JITTER_PATTERNS[0];
    private int correctionTicks;
    private int motionHistoryIndex;
    private int motionSamples;
    private int targetId = -1;
    private int lastStrafeSign;
    private int reactionTicks;
    private Vec3d smoothedLead = Vec3d.ZERO;
    private Vec3d aimOffset = Vec3d.ZERO;
    private Vec3d goalOffset = Vec3d.ZERO;
    private int offsetTicks;
    private float attackKickYaw;
    private int kickTicks;
    private float shakeAmplitude;
    private int shakeTicks;

    public SpookyTimeRotation() {
        Arrays.fill(this.motionHistory, Vec3d.ZERO);
    }

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        if (entity.getId() != this.targetId) {
            this.initForTarget(current);
            this.targetId = entity.getId();
        }

        if (--this.profileTicks <= 0 || current.nextFloat() < 0.002F) {
            this.pickProfile(current);
        }

        this.speedScale = MathHelper.clamp(this.speedScale + (current.nextDouble() - 0.5) * 0.02 + (0.78 - this.speedScale) * 0.01, 0.55, 1.0);
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float[] floats = PROFILES[this.profileIndex];
        float f = floats[7];
        Vec3d targetMotion = attackAura.targetMotion;
        this.motionHistory[this.motionHistoryIndex] = targetMotion;
        this.motionHistoryIndex = (this.motionHistoryIndex + 1) % 6;
        this.motionSamples = Math.min(this.motionSamples + 1, 6);
        Vec3d vec2 = this.motionSamples > 4 ? this.motionHistory[(this.motionHistoryIndex - 4 + 6) % 6] : targetMotion;
        double radians = Math.toRadians(yaw);
        double d = targetMotion.x * Math.cos(radians) + targetMotion.z * Math.sin(radians);
        int lastStrafeSign = d > 0.02 ? 1 : (d < -0.02 ? -1 : 0);
        boolean flag2 = this.lastStrafeSign != 0 && lastStrafeSign != 0 && lastStrafeSign != this.lastStrafeSign;
        this.lastStrafeSign = lastStrafeSign;
        if (--this.offsetTicks <= 0) {
            this.offsetTicks = current.nextInt(50, 110);
            this.goalOffset = new Vec3d(current.nextDouble(-0.22, 0.22), current.nextDouble(-0.3, 0.08), current.nextDouble(-0.22, 0.22));
        }

        this.aimOffset = this.aimOffset.add(this.goalOffset.subtract(this.aimOffset).multiply(0.06));
        Vec3d vec3 = vec.add(this.aimOffset);
        if (vec2.lengthSquared() > 1.0E-6) {
            double d2 = MathHelper.clamp(attackAura.aimEye.distanceTo(entity.getBoundingBox().getCenter()) / 3.0, 0.0, 1.0);
            Vec3d vec4 = vec2.multiply(d2 * this.leadFactor);
            this.smoothedLead = this.smoothedLead.add(vec4.subtract(this.smoothedLead).multiply(0.5));
            vec3 = vec3.add(this.smoothedLead);
        } else {
            this.smoothedLead = this.smoothedLead.multiply(0.5);
        }

        Vec3d vec5 = vec3.subtract(attackAura.aimEye);
        float f2 = (float)Math.toDegrees(Math.atan2(vec5.z, vec5.x)) - 90.0F;
        float f3 = (float)(-Math.toDegrees(Math.atan2(vec5.y * f, Math.hypot(vec5.x, vec5.z))));
        float f4 = MathHelper.wrapDegrees(f2 - yaw);
        float f5 = MathHelper.clamp(f3 - pitch, -90.0F, 90.0F);
        float f6 = (float)Math.hypot(f4, f5);
        float jitter = 0.0F;
        float f8 = 0.0F;
        if (f6 < 1.5F) {
            this.flickLength = 0;
            this.flickIndex = 0;
        }

        if (flag2 && !flag && f6 > 4.0F && f6 < 30.0F && this.reactionTicks == 0 && current.nextFloat() < 0.35F) {
            this.reactionTicks = current.nextInt(1, 4);
        }

        if (this.reactionTicks > 0 && !flag) {
            this.reactionTicks--;
            if (this.jitterTicks > 0) {
                this.jitterTicks--;
                jitter = this.nextJitter(floats, 10.0F);
                f8 = jitter * 0.5F;
            }
        } else if (f6 >= 0.05F) {
            this.reactionTicks = 0;
            float f9 = floats[2] + (floats[3] - floats[2]) * current.nextFloat();
            float f10 = f9 * (float)current.nextDouble(0.45, 0.65);
            float max = f9 * (float)this.speedScale + (flag ? 10.0F : 0.0F);
            float max2 = f10 * (float)this.speedScale + (flag ? 6.0F : 0.0F);
            if (flag) {
                jitter = MathHelper.clamp(f4 * 0.85F, -max * 1.3F, max * 1.3F);
                f8 = MathHelper.clamp(f5 * 0.85F, -max2 * 1.3F, max2 * 1.3F);
            } else if (f6 > 6.0F) {
                if (this.flickIndex >= this.flickLength) {
                    this.planFlick(current, floats);
                }

                float f11 = this.flickOffsets[this.flickIndex++];
                jitter = MathHelper.clamp(f4 * f11, -max, max);
                f8 = MathHelper.clamp(f5 * f11 * (0.6F + f * 0.4F), -max2, max2);
            } else if (this.correctionTicks > 0) {
                this.correctionTicks--;
                jitter = MathHelper.clamp(f4 * this.correctionGain, -max, max);
                f8 = MathHelper.clamp(f5 * this.correctionGain * 0.7F, -max2, max2);
            } else if (current.nextFloat() < 0.12F + floats[5]) {
                this.correctionTicks = current.nextInt(1, 4);
                this.correctionGain = (float)(current.nextDouble(0.25, 0.6) * this.speedScale);
                this.pitchDeadzone = (float)current.nextDouble(0.2, 0.5);
            }

            if (!flag && f6 > 5.0F && f6 < 45.0F && current.nextFloat() < floats[6]) {
                float f12 = (float)current.nextDouble(1.12, 1.45);
                jitter = MathHelper.clamp(jitter * f12, -max * 1.2F, max * 1.2F);
                f8 = MathHelper.clamp(f8 * f12, -max2 * 1.2F, max2 * 1.2F);
            }

            if (!flag && Math.abs(f5) < this.pitchDeadzone) {
                f8 = 0.0F;
            }

            if (Math.abs(jitter) > 0.1F && Math.abs(f8) > 0.1F) {
                float f13 = Math.abs(jitter) / Math.abs(f8);
                if (f13 > 0.85F && f13 < 1.18F) {
                    jitter *= 1.25F;
                }
            }

            if (!flag && this.jitterTicks > 0) {
                this.jitterTicks--;
                float jitter2 = this.nextJitter(floats, f6);
                jitter += jitter2;
                f8 += jitter2 * 0.5F;
            } else if (!flag && this.jitterTicks == 0 && current.nextFloat() < floats[5]) {
                this.jitterTicks = current.nextInt(1, 5);
                this.jitterPattern = JITTER_PATTERNS[current.nextInt(JITTER_PATTERNS.length)];
                this.jitterIndex = 0;
            }
        }

        if (!flag && this.kickTicks > 0) {
            this.kickTicks--;
            jitter += this.attackKickYaw;
            this.attackKickYaw *= 0.34F;
        }

        if (this.shakeTicks > 0) {
            this.shakeTicks--;
            jitter += (current.nextFloat() - 0.5F) * this.shakeAmplitude;
            f8 += (current.nextFloat() - 0.5F) * this.shakeAmplitude;
        }

        float aimYaw = yaw + jitter;
        float aimPitch = MathHelper.clamp(pitch + f8, -89.5F, 89.5F);
        if (flag && !attackAura.lookHits(aimYaw, aimPitch)) {
            aimYaw = attackAura.aimYaw;
            aimPitch = attackAura.aimPitch;
        }

        RotationComponent.update(new Rotation(aimYaw, aimPitch), 180.0F, 180.0F, 45.0F, 45.0F, 1, 15, false);
    }

    private float nextJitter(float[] floats, float f) {
        float f2 = this.jitterPattern[this.jitterIndex % this.jitterPattern.length];
        this.jitterIndex++;
        return f2 * (0.15F + Math.min(f * 0.02F, 0.35F)) * floats[4];
    }

    private void planFlick(ThreadLocalRandom threadLocalRandom, float[] floats) {
        this.flickLength = threadLocalRandom.nextInt(3, 7);
        this.flickIndex = 0;
        float f = (float)threadLocalRandom.nextDouble(floats[0], floats[1] + 0.15);
        int i = threadLocalRandom.nextFloat() < floats[6] ? threadLocalRandom.nextInt(1, this.flickLength - 1) : -1;

        for (int j = 0; j < this.flickLength; j++) {
            float f2 = (float)Math.sin((j + 0.5) / this.flickLength * Math.PI);
            this.flickOffsets[j] = j == i ? -((float)threadLocalRandom.nextDouble(0.1, 0.28)) : MathHelper.clamp(f2 * f, 0.1F, 1.0F);
        }
    }

    private void initForTarget(ThreadLocalRandom threadLocalRandom) {
        this.reset();
        this.pickProfile(threadLocalRandom);
        this.speedScale = threadLocalRandom.nextDouble(0.65, 0.9);
        this.leadFactor = (float)threadLocalRandom.nextDouble(0.35, 0.8);
    }

    private void pickProfile(ThreadLocalRandom threadLocalRandom) {
        float f = threadLocalRandom.nextFloat();
        float f2 = 0.0F;

        for (int i = 0; i < PROFILES.length; i++) {
            f2 += PROFILE_WEIGHTS[i];
            if (f <= f2) {
                this.profileIndex = i;
                break;
            }
        }

        this.profileTicks = threadLocalRandom.nextInt(80, 160);
        this.flickLength = 0;
        this.flickIndex = 0;
    }

    @Override
    public void onAttack() {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        this.shakeAmplitude = 0.15F + current.nextFloat() * 0.2F;
        this.shakeTicks = 3 + current.nextInt(3);
        this.flickLength = 0;
        this.flickIndex = 0;
        if (current.nextInt(3) != 0) {
            this.attackKickYaw = (current.nextBoolean() ? -1.0F : 1.0F) * (float)current.nextDouble(22.0, 34.0);
            this.kickTicks = 2;
        }
    }

    @Override
    public void reset() {
        this.attackKickYaw = 0.0F;
        this.kickTicks = 0;
        this.shakeTicks = 0;
        this.targetId = -1;
        this.profileTicks = 0;
        this.speedScale = 0.78;
        this.leadFactor = 0.7F;
        this.correctionGain = 0.0F;
        this.pitchDeadzone = 0.0F;
        this.jitterTicks = 0;
        this.jitterIndex = 0;
        this.jitterPattern = JITTER_PATTERNS[0];
        this.correctionTicks = 0;
        this.motionHistoryIndex = 0;
        this.motionSamples = 0;
        this.lastStrafeSign = 0;
        this.reactionTicks = 0;
        this.smoothedLead = Vec3d.ZERO;
        this.aimOffset = Vec3d.ZERO;
        this.goalOffset = Vec3d.ZERO;
        this.offsetTicks = 0;
        this.flickLength = 0;
        this.flickIndex = 0;
        Arrays.fill(this.motionHistory, Vec3d.ZERO);
    }

    public static float spookyAngle(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(31776, f, f2, f3, f4);
    }

    public static float spookySpeed(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31777, f, f2, f3);
    }

    public static float spookyCurve(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31778, f, f2, f3);
    }

    public static float spookyJitter(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31779, f, f2, f3);
    }

    public static float spookyDamp(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31780, f, f2, f3);
    }

    public static float spookyStep(float f, float f2, float f3, float f4) {
        return PreLaunch.invokeNativeF4(31781, f, f2, f3, f4);
    }
}
