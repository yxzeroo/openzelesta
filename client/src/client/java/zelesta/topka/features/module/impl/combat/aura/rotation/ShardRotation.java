package zelesta.topka.features.module.impl.combat.aura.rotation;

import java.util.Random;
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
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.BodyPointUtil;
import zelesta.topka.other.utils.aura.GcdUtil;

@Environment(EnvType.CLIENT)
public class ShardRotation implements AuraRotation {
    private static final double HIT_SEARCH_STEP = 0.08;
    private final Random random = new Random();
    private final AimPointSelector aimPointSelector = new AimPointSelector(this.random);
    private final TurnSimulator turnSimulator = new TurnSimulator(this.random);
    private int targetId = Integer.MIN_VALUE;
    private Rotation rotation;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag) {
        if (mc.player != null && entity != null) {
            if (mc.player.isBlocking()) {
                this.turnSimulator.onTeleportReset();
                this.rotation = null;
            } else {
                if (this.targetId != entity.getId()) {
                    this.aimPointSelector.reset();
                    this.targetId = entity.getId();
                }

                int age = mc.player.age;
                Vec3d eyePos = mc.player.getEyePos();
                double d = Math.max(0.5, (double)Math.max(attackAura.range.getValue(), attackAura.aimRange.getValue()));
                boolean throughWalls = attackAura.throughWalls.getValue();
                Rotation rotation = new Rotation(mc.player.getYaw(), mc.player.getPitch());
                Vec3d aimPoint = this.aimPointSelector.selectAimPoint(age, entity.getId(), entity.getBoundingBox(), eyePos, d);
                Rotation rotation3 = rotationTowards(rotation, eyePos, aimPoint);
                if (!BodyPointUtil.hits(eyePos, entity, rotation3.yaw, rotation3.pitch, d, throughWalls)) {
                    Rotation rotation4 = BodyPointUtil.nearestHitRotation(entity, eyePos, rotation.yaw, rotation.pitch, d, throughWalls, 0.08);
                    if (rotation4 != null) {
                        rotation3 = rotation4;
                    } else if (vec != null) {
                        rotation3 = rotationTowards(rotation, eyePos, vec);
                    }
                }

                double d2 = Math.hypot(entity.getX() - eyePos.x, entity.getZ() - eyePos.z);
                float f = Math.max(0.1F, attackAura.shardSpeed.getValue()) * (mc.player.isGliding() ? 3.0F : 1.0F);
                Rotation rotation5 = this.turnSimulator.step(age, rotation, rotation3, d2, f, flag);
                this.rotation = rotation5;
                this.applyRotation(rotation5, entity);
            }
        }
    }

    @Override
    public void onFrame(AttackAura attackAura, LivingEntity entity) {
        if (mc.player != null && entity != null && this.rotation != null && !mc.player.isBlocking()) {
            this.applyRotation(this.rotation, entity);
        }
    }

    private void applyRotation(Rotation rotation, LivingEntity entity) {
        float f = mc.player.isGliding() && entity.isGliding() ? 360.0F : 45.0F;
        RotationComponent.update(rotation, 180.0F, 180.0F, f, f, 2, 15, false);
    }

    @Override
    public void onAttack() {
        this.aimPointSelector.onAttack();
        this.turnSimulator.onAttack();
    }

    @Override
    public void reset() {
        this.aimPointSelector.reset();
        this.turnSimulator.reset();
        this.targetId = Integer.MIN_VALUE;
        this.rotation = null;
    }

    private static Rotation rotationTowards(Rotation rotation, Vec3d vec, Vec3d vec2) {
        double d = vec2.x - vec.x;
        double d2 = vec2.y - vec.y;
        double d3 = vec2.z - vec.z;
        double d4 = Math.hypot(d, d3);
        float f = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(d3, d)) - 90.0);
        float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(d2, Math.max(1.0E-6, d4))), -90.0, 90.0);
        return new Rotation(rotation.yaw + MathHelper.wrapDegrees(f - rotation.yaw), pitch);
    }

    @Environment(EnvType.CLIENT)
    private static final class TurnSimulator {
        private static final double SPEED_RECOVERY = 0.2;
        private static final double DOUBLE_1_25 = 1.25;
        private static final int STUCK_TICKS = 4;
        private final Random random;
        private boolean hasOutput;
        private int lastTick = Integer.MIN_VALUE;
        private Rotation rotation = new Rotation(0.0F, 0.0F);
        private float yawVelocity;
        private float pitchVelocity;
        private float yawAcceleration;
        private float pitchAcceleration;
        private float yawRemainder;
        private float pitchRemainder;
        private float lastTargetYaw;
        private float lastTargetPitch;
        private boolean hasLastTarget;
        private float yawTargetVelocity;
        private float pitchTargetVelocity;
        private double speedScale = 1.0;
        private double yawNoise;
        private double pitchNoise;
        private double axisCoupling;
        private int yawStuckTicks;
        private int pitchStuckTicks;
        private int attackSlowTicks;

        private static float nativeDistanceFactor(float f) {
            return PreLaunch.invokeNativeF1(32273, f);
        }

        private static float nativeMaxYawStep(float f, float f2, float f3, float f4) {
            return PreLaunch.invokeNativeF4(32274, f, f2, f3, f4);
        }

        private static float nativeMaxPitchStep(float f, float f2, float f3) {
            return PreLaunch.invokeNativeF3(32275, f, f2, f3);
        }

        private static float nativeLimitAcceleration(float f, float f2, float f3) {
            return PreLaunch.invokeNativeF3(32276, f, f2, f3);
        }

        TurnSimulator(Random random) {
            this.random = random;
        }

        void reset() {
            this.hasOutput = false;
            this.lastTick = Integer.MIN_VALUE;
            this.rotation = new Rotation(0.0F, 0.0F);
            this.clearMotion();
            this.speedScale = 1.0;
            this.axisCoupling = 0.0;
            this.attackSlowTicks = 0;
        }

        void onTeleportReset() {
            this.clearMotion();
            this.lastTick = Integer.MIN_VALUE;
            this.hasOutput = false;
        }

        void onAttack() {
            this.attackSlowTicks = 2;
            this.yawNoise = this.yawNoise + this.random.nextGaussian() * 0.015;
            this.pitchNoise = this.pitchNoise + this.random.nextGaussian() * 0.012;
        }

        private void clearMotion() {
            this.yawVelocity = this.pitchVelocity = 0.0F;
            this.yawAcceleration = this.pitchAcceleration = 0.0F;
            this.yawRemainder = this.pitchRemainder = 0.0F;
            this.yawTargetVelocity = this.pitchTargetVelocity = 0.0F;
            this.hasLastTarget = false;
            this.yawNoise = this.pitchNoise = 0.0;
            this.yawStuckTicks = this.pitchStuckTicks = 0;
        }

        Rotation step(int lastTick, Rotation rotation, Rotation rotation3, double d, float f, boolean flag3) {
            if (this.hasOutput && lastTick == this.lastTick) {
                return this.rotation;
            } else {
                double d2 = Math.max(1.0E-4, (double)GcdUtil.getGCDValue());
                if (this.hasOutput && lastTick >= this.lastTick && lastTick - this.lastTick <= 2) {
                    if (lastTick - this.lastTick == 2) {
                        this.yawVelocity *= 0.45F;
                        this.pitchVelocity *= 0.45F;
                        this.yawAcceleration *= 0.35F;
                        this.pitchAcceleration *= 0.35F;
                        this.yawTargetVelocity *= 0.55F;
                        this.pitchTargetVelocity *= 0.55F;
                    }

                    float f2 = Math.abs(MathHelper.wrapDegrees(rotation.yaw - this.rotation.yaw));
                    float f3 = Math.abs(rotation.pitch - this.rotation.pitch);
                    float f4 = Math.max((float)(d2 * 4.0), 4.0F);
                    if (f2 > 38.0F || f3 > 28.0F) {
                        this.clearMotion();
                    } else if (f2 > f4 || f3 > f4) {
                        this.yawVelocity *= 0.65F;
                        this.pitchVelocity *= 0.65F;
                        this.yawAcceleration *= 0.5F;
                        this.pitchAcceleration *= 0.5F;
                    }
                } else {
                    this.clearMotion();
                }

                this.speedScale = MathHelper.clamp(this.speedScale + SPEED_RECOVERY * (1.0 - this.speedScale) + this.random.nextGaussian() * 0.03, 0.88, 1.14);
                this.yawNoise = this.yawNoise * 0.6 + this.random.nextGaussian() * 0.02;
                this.pitchNoise = this.pitchNoise * 0.6 + this.random.nextGaussian() * 0.016;
                this.axisCoupling = MathHelper.clamp(this.axisCoupling * 0.78 + this.random.nextGaussian() * 0.02, -0.1, 0.1);
                float f5 = MathHelper.wrapDegrees(rotation3.yaw - rotation.yaw);
                float f6 = MathHelper.clamp(rotation3.pitch, -90.0F, 90.0F) - MathHelper.clamp(rotation.pitch, -90.0F, 90.0F);
                float f7 = (float)Math.hypot(f5, f6);
                double d3 = Double.isFinite(d) ? Math.max(0.0, d) : 2.5;
                double nativeDistanceFactor2 = nativeDistanceFactor((float)d3);
                if (d3 < 0.7 && Math.abs(f5) > 45.0F) {
                    nativeDistanceFactor2 *= 0.75;
                }

                double d5 = this.speedScale * f;
                float f8 = (0.72F + 0.16F * nativeErrorResponse(Math.abs(f5))) * (float)this.speedScale;
                float f9 = (0.68F + 0.16F * nativeErrorResponse(Math.abs(f6))) * (float)this.speedScale;
                if (flag3) {
                    f8 *= 1.06F;
                    f9 *= 1.06F;
                }

                if (this.attackSlowTicks > 0) {
                    this.attackSlowTicks--;
                    f8 *= 0.96F;
                    f9 *= 0.96F;
                }

                if (this.hasLastTarget) {
                    float value5 = MathHelper.wrapDegrees(rotation3.yaw - this.lastTargetYaw);
                    float value6 = rotation3.pitch - this.lastTargetPitch;
                    if (Math.abs(value5) < 32.0F && Math.abs(value6) < 24.0F) {
                        float f10 = MathHelper.clamp(value5, -22.0F, 22.0F);
                        float f11 = MathHelper.clamp(value6, -14.0F, 14.0F);
                        this.yawTargetVelocity = f10 * this.yawTargetVelocity < 0.0F && Math.abs(f10) > 1.8F
                            ? f10 * 0.55F
                            : this.yawTargetVelocity * 0.35F + f10 * 0.65F;
                        this.pitchTargetVelocity = f11 * this.pitchTargetVelocity < 0.0F && Math.abs(f11) > 1.5F
                            ? f11 * 0.55F
                            : this.pitchTargetVelocity * 0.35F + f11 * 0.65F;
                    } else {
                        this.yawTargetVelocity *= 0.35F;
                        this.pitchTargetVelocity *= 0.35F;
                    }
                }

                this.lastTargetYaw = rotation3.yaw;
                this.lastTargetPitch = rotation3.pitch;
                this.hasLastTarget = true;
                float max = nativeMaxYawStep((float)nativeDistanceFactor2, (float)d5, (float)d3, f);
                float max2 = nativeMaxPitchStep((float)nativeDistanceFactor2, (float)d5, f);
                float f12 = (float)MathHelper.clamp(0.68 + 0.22 * nativeDistanceFactor2, 0.64, 0.9);
                float f13 = MathHelper.clamp(f5 * f8 + this.yawTargetVelocity * f12, -max, max);
                float f14 = MathHelper.clamp(f6 * f9 + this.pitchTargetVelocity * f12, -max2, max2);
                float f15 = Math.abs(f5) > 30.0F ? 0.86F : 0.94F;
                float f16 = Math.abs(f6) > 24.0F ? 0.85F : 0.93F;
                float f17 = this.yawVelocity * f5 < 0.0F ? 1.38F : 1.0F;
                float f18 = this.pitchVelocity * f6 < 0.0F ? 1.38F : 1.0F;
                float f19 = (f13 - this.yawVelocity) * f15 * f17;
                float f20 = (f14 - this.pitchVelocity) * f16 * f18;
                float f21 = Math.min((float)((4.8 + 6.4 * nativeDistanceFactor2) * d5), 11.4F * f);
                float f22 = Math.min((float)((3.5 + 4.4 * nativeDistanceFactor2) * d5), 8.0F * f);
                float yawAcceleration = nativeLimitAcceleration(f19, this.yawAcceleration, f21);
                float pitchAcceleration = nativeLimitAcceleration(f20, this.pitchAcceleration, f22);
                this.yawAcceleration = yawAcceleration;
                this.pitchAcceleration = pitchAcceleration;
                this.yawVelocity = MathHelper.clamp(this.yawVelocity + yawAcceleration, -max, max);
                this.pitchVelocity = MathHelper.clamp(this.pitchVelocity + pitchAcceleration, -max2, max2);
                double d6 = f7 < 0.8F ? MathHelper.clamp(f7 * 1.5, 0.05, 0.35) : MathHelper.clamp(f7 / 8.0, 0.35, 1.0);
                float f25 = this.yawVelocity + (float)(this.yawNoise * d6);
                float f26 = this.pitchVelocity + (float)(this.pitchNoise * d6) + (float)(this.yawVelocity * this.axisCoupling * 0.045);
                if (Math.abs(f25) < d2 * 0.18 && Math.abs(f5) < d2 * 0.45) {
                    this.yawRemainder *= 0.65F;
                } else if (f25 * this.yawRemainder < 0.0F && Math.abs(f25) > d2) {
                    this.yawRemainder *= 0.45F;
                }

                if (Math.abs(f26) < d2 * 0.18 && Math.abs(f6) < d2 * 0.45) {
                    this.pitchRemainder *= 0.65F;
                } else if (f26 * this.pitchRemainder < 0.0F && Math.abs(f26) > d2) {
                    this.pitchRemainder *= 0.45F;
                }

                boolean flag4 = Math.abs(f25 + this.yawRemainder) >= d2 * 0.55;
                boolean flag5 = Math.abs(f26 + this.pitchRemainder) >= d2 * 0.55;
                if (this.yawStuckTicks >= 4 && flag5 && d2 <= 0.75) {
                    float f27 = f5 != 0.0F ? Math.signum(f5) : (this.yawNoise >= 0.0 ? 1.0F : -1.0F);
                    f25 += f27 * (float)(d2 * 0.6);
                }

                if (this.pitchStuckTicks >= 4 && flag4 && Math.abs(rotation.pitch) < 88.0F && d2 <= 0.75) {
                    float f28 = f6 != 0.0F ? Math.signum(f6) : (this.pitchNoise >= 0.0 ? 1.0F : -1.0F);
                    f26 += f28 * (float)(d2 * 0.6);
                }

                float yaw = snapYaw(rotation.yaw, f25 + this.yawRemainder, d2);
                float pitch = snapPitch(rotation.pitch, f26 + this.pitchRemainder, d2);
                float f31 = yaw - rotation.yaw;
                float f32 = pitch - rotation.pitch;
                float max3 = (float)(d2 * 2.25);
                this.yawRemainder = MathHelper.clamp(f25 + this.yawRemainder - f31, -max3, max3);
                if (Math.abs(pitch) >= 89.999F) {
                    this.pitchRemainder = 0.0F;
                    this.pitchVelocity = 0.0F;
                } else {
                    this.pitchRemainder = MathHelper.clamp(f26 + this.pitchRemainder - f32, -max3, max3);
                }

                this.yawStuckTicks = f31 == 0.0F ? this.yawStuckTicks + 1 : 0;
                this.pitchStuckTicks = f32 == 0.0F ? this.pitchStuckTicks + 1 : 0;
                this.lastTick = lastTick;
                this.hasOutput = true;
                this.rotation = new Rotation(yaw, pitch);
                return this.rotation;
            }
        }

        private static float snapYaw(float f, float f2, double d) {
            return f + (float)(Math.round(f2 / d) * d);
        }

        private static float snapPitch(float f, float f2, double d) {
            long l = Math.round(f2 / d);

            while (l != 0L && Math.abs(f + l * d) > 90.0) {
                l -= Long.signum(l);
            }

            return f + (float)(l * d);
        }

        private static float nativeErrorResponse(float f) {
            return PreLaunch.invokeNativeF1(32272, f);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class AimPointSelector {
        private static final double MIN_HORIZONTAL_INSET = 0.08;
        private static final double MIN_HEIGHT_FRACTION = 0.36;
        private static final double MAX_HEIGHT_FRACTION = 0.82;
        private final Random random;
        private int lastTick = Integer.MIN_VALUE;
        private int targetId = Integer.MIN_VALUE;
        private double offsetX;
        private double offsetY = 0.1;
        private double offsetZ;
        private double goalX;
        private double goalY = 0.1;
        private double goalZ;
        private int retargetTicks;

        private static float nativeSpread(float f) {
            return PreLaunch.invokeNativeF1(32277, f);
        }

        AimPointSelector(Random random) {
            this.random = random;
        }

        void reset() {
            this.lastTick = Integer.MIN_VALUE;
            this.targetId = Integer.MIN_VALUE;
            this.offsetX = this.randomBetween(-0.14, 0.14);
            this.offsetY = this.randomBetween(-0.1, 0.22);
            this.offsetZ = this.randomBetween(-0.14, 0.14);
            this.goalX = this.offsetX;
            this.goalY = this.offsetY;
            this.goalZ = this.offsetZ;
            this.retargetTicks = 7 + this.random.nextInt(10);
        }

        void onAttack() {
            this.goalX = MathHelper.clamp(this.goalX + this.random.nextGaussian() * 0.1, -0.38, 0.38);
            this.goalY = MathHelper.clamp(this.goalY + this.random.nextGaussian() * 0.1, -0.36, 0.38);
            this.goalZ = MathHelper.clamp(this.goalZ + this.random.nextGaussian() * 0.1, -0.38, 0.38);
            this.retargetTicks = 5 + this.random.nextInt(10);
        }

        Vec3d selectAimPoint(int lastTick, int targetId, Box box, Vec3d vec, double d) {
            if (targetId != this.targetId || lastTick < this.lastTick || this.lastTick != Integer.MIN_VALUE && lastTick - this.lastTick > 5) {
                this.reset();
                this.targetId = targetId;
            }

            if (lastTick != this.lastTick) {
                if (this.retargetTicks <= 0) {
                    this.goalX = this.randomBetween(-0.28, 0.28);
                    this.goalY = this.randomBetween(-0.48, 0.48);
                    this.goalZ = this.randomBetween(-0.28, 0.28);
                    this.retargetTicks = 8 + this.random.nextInt(12);
                } else {
                    this.retargetTicks--;
                }

                double d2 = 0.24;
                this.offsetX = MathHelper.clamp(
                    this.offsetX + d2 * (this.goalX - this.offsetX) + this.random.nextGaussian() * 0.022, -0.36, 0.36
                );
                this.offsetY = MathHelper.clamp(
                    this.offsetY + d2 * (this.goalY - this.offsetY) + this.random.nextGaussian() * 0.034, -0.58, 0.58
                );
                this.offsetZ = MathHelper.clamp(
                    this.offsetZ + d2 * (this.goalZ - this.offsetZ) + this.random.nextGaussian() * 0.022, -0.36, 0.36
                );
                this.lastTick = lastTick;
            }

            Box box2 = shrinkHitbox(box);
            Vec3d center = box2.getCenter();
            double d3 = Math.hypot(center.x - vec.x, center.z - vec.z);
            double nativeSpread2 = nativeSpread((float)d3);
            double x = MathHelper.clamp(center.x + this.offsetX * nativeSpread2 * box2.getLengthX() * 0.5, box2.minX, box2.maxX);
            double y = MathHelper.clamp(center.y + this.offsetY * nativeSpread2 * box2.getLengthY() * 0.5, box2.minY, box2.maxY);
            double z = MathHelper.clamp(center.z + this.offsetZ * nativeSpread2 * box2.getLengthZ() * 0.5, box2.minZ, box2.maxZ);
            return clampToReach(vec, new Vec3d(x, y, z), box2, Math.max(0.4, d - 0.04));
        }

        private static Box shrinkHitbox(Box box) {
            double lengthX = box.getLengthX();
            double lengthY = box.getLengthY();
            double lengthZ = box.getLengthZ();
            double d = Math.min(Math.max(0.08, lengthX * 0.16), lengthX * 0.36);
            double d2 = Math.min(Math.max(0.08, lengthZ * 0.16), lengthZ * 0.36);
            double x1 = box.minX + d;
            double x2 = box.maxX - d;
            if (x1 > x2) {
                x1 = x2 = (box.minX + box.maxX) * 0.5;
            }

            double z1 = box.minZ + d2;
            double z2 = box.maxZ - d2;
            if (z1 > z2) {
                z1 = z2 = (box.minZ + box.maxZ) * 0.5;
            }

            double d3 = Math.min(0.06, lengthY * 0.15);
            double y1 = Math.max(box.minY + d3, box.minY + lengthY * 0.36);
            double y2 = Math.min(box.maxY - d3, box.minY + lengthY * MAX_HEIGHT_FRACTION);
            if (y1 > y2) {
                y1 = y2 = box.minY + lengthY * 0.62;
            }

            return new Box(x1, y1, z1, x2, y2, z2);
        }

        private static Vec3d clampToReach(Vec3d vec, Vec3d vec2, Box box, double d) {
            if (vec.distanceTo(vec2) <= d) {
                return vec2;
            } else {
                Vec3d vec3 = new Vec3d(
                    MathHelper.clamp(vec.x, box.minX, box.maxX),
                    MathHelper.clamp(vec.y, box.minY, box.maxY),
                    MathHelper.clamp(vec.z, box.minZ, box.maxZ)
                );
                if (vec.distanceTo(vec3) > d) {
                    return vec3;
                } else {
                    double delta = 0.0;
                    double d2 = 1.0;

                    for (int i = 0; i < 12; i++) {
                        double delta2 = (delta + d2) * 0.5;
                        if (vec.distanceTo(vec3.lerp(vec2, delta2)) <= d) {
                            delta = delta2;
                        } else {
                            d2 = delta2;
                        }
                    }

                    return vec3.lerp(vec2, delta);
                }
            }
        }

        private double randomBetween(double d, double d2) {
            return d + (d2 - d) * this.random.nextDouble();
        }
    }
}
