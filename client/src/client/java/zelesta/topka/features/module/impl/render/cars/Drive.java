package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Drive {
    private boolean riding;
    private NamesHelper.Spec spec;
    private int gear = 1;
    private float startupProgress;
    private float throttleLevel;
    private float revBuildup;
    private float rpmLevel;
    private float pitchAngle;
    private float bankAngle;
    private float leanAngle;
    private float stuntLevel;
    private float bounceOffset;
    private float bounceVelocity;
    private float brakeLevel;
    private float prevStartupProgress;
    private float prevThrottleLevel;
    private float prevRpmLevel;
    private float prevPitchAngle;
    private float prevBankAngle;
    private float prevLeanAngle;
    private float prevStuntLevel;
    private float prevBounceOffset;
    private float prevBrakeLevel;
    private float shiftTimer;
    private float autoShiftDelay;
    private float cooldown;
    private float stuntTime = -1.0F;
    private float lastSpeed;
    private float lastPedalDirection;
    private float coastingPedal;

    public void enter(NamesHelper.Spec spec) {
        this.reset();
        this.spec = spec;
        this.riding = true;
    }

    public void leave() {
        this.riding = false;
        this.stuntTime = -1.0F;
        this.coastingPedal = this.revBuildup = 0.0F;
    }

    public void reset() {
        this.riding = false;
        this.gear = 1;
        this.startupProgress = this.throttleLevel = this.revBuildup = this.rpmLevel = this.pitchAngle = this.bankAngle = this.leanAngle = this.stuntLevel = this.bounceOffset = this.bounceVelocity = this.brakeLevel = 0.0F;
        this.prevStartupProgress = this.prevThrottleLevel = this.prevRpmLevel = this.prevPitchAngle = this.prevBankAngle = this.prevLeanAngle = this.prevStuntLevel = this.prevBounceOffset = this.prevBrakeLevel = 0.0F;
        this.shiftTimer = this.autoShiftDelay = this.cooldown = this.lastSpeed = this.lastPedalDirection = this.coastingPedal = 0.0F;
        this.stuntTime = -1.0F;
    }

    private int gearCount() {
        if (this.spec == null) {
            return 5;
        } else {
            return switch (this.spec.kind()) {
                case BICYCLE -> 1;
                case QUAD -> 4;
                case CAR -> this.spec.x5() ? 8 : 6;
                case MOTORBIKE -> 6;
            };
        }
    }

    public void tick(
        float f,
        boolean riding,
        NamesHelper.Spec spec,
        float f2,
        float lastSpeed,
        float f4,
        float f5,
        float f6,
        boolean flag3,
        float f7
    ) {
        if (Float.isFinite(f) && !(f <= 0.0F)) {
            f = Math.min(0.1F, f);
            this.riding = riding;
            this.spec = spec;
            this.gear = Math.min(this.gear, this.gearCount());
            this.savePreviousState();
            f2 = Float.isFinite(f2) ? Math.clamp(f2, -1.0F, 1.0F) : 0.0F;
            lastSpeed = Float.isFinite(lastSpeed) ? Math.clamp(lastSpeed, 0.0F, 40.0F) : 0.0F;
            f5 = Float.isFinite(f5) ? Math.clamp(f5, -1.0F, 1.0F) : 0.0F;
            f6 = Float.isFinite(f6) ? Math.clamp(f6, 0.4F, 5.0F) : 1.6F;
            this.shiftTimer = Math.max(0.0F, this.shiftTimer - f);
            this.autoShiftDelay = Math.max(0.0F, this.autoShiftDelay - f);
            this.cooldown = Math.max(0.0F, this.cooldown - f);
            boolean hasEngine = spec.hasEngine();
            this.startupProgress = approach(this.startupProgress, this.riding ? 1.0F : 0.0F, f / (hasEngine ? 1.05F : 0.25F));
            float f8 = this.riding ? Math.abs(f2) : 0.0F;
            boolean flag4 = this.riding && Math.abs(f4) > 0.12F && f2 * f4 < 0.0F;
            if (spec.car()) {
                float coastingPedal = Math.clamp(f4 / 5.6F, -1.0F, 1.0F);
                if (!this.riding || flag4) {
                    this.coastingPedal = this.revBuildup = 0.0F;
                    f8 = 0.0F;
                } else if (f8 > 0.01F) {
                    this.coastingPedal = coastingPedal;
                    this.revBuildup = Math.max(this.revBuildup, Math.abs(coastingPedal) * 0.82F);
                } else {
                    this.coastingPedal = approach(this.coastingPedal, 0.0F, f * (spec.x5() ? 0.84F : 1.08F));
                    if (this.coastingPedal * coastingPedal <= 0.0F) {
                        this.coastingPedal = 0.0F;
                    }

                    this.coastingPedal = Math.copySign(Math.min(Math.abs(this.coastingPedal), Math.abs(coastingPedal)), this.coastingPedal);
                }
            }

            if (f8 > 0.01F && this.lastPedalDirection != 0.0F && Math.signum(f2) != this.lastPedalDirection) {
                this.revBuildup = 0.0F;
            }

            if (f8 > 0.01F) {
                this.lastPedalDirection = Math.signum(f2);
            }

            if (this.riding && f8 > 0.01F && this.startupProgress > 0.7F) {
                this.revBuildup = Math.min(1.0F, this.revBuildup + f / (f6 * (spec.x5() ? 1.22F : 1.0F)));
            } else {
                this.revBuildup = Math.max(0.0F, this.revBuildup - f * 2.8F);
            }

            this.throttleLevel = damp(this.throttleLevel, f8 * smoothstep(this.startupProgress), f, f8 > this.throttleLevel ? 8.0F : 13.0F);
            this.brakeLevel = damp(this.brakeLevel, flag4 ? 1.0F : 0.0F, f, flag4 ? 16.0F : 11.0F);
            if (this.stuntTime >= 0.0F && this.riding) {
                this.stuntTime += f;
                float f10 = spec.kind() == NamesHelper.CarKind.MOTORBIKE ? 2.4F : 1.15F;
                float f11 = this.stuntTime / f10;
                this.stuntLevel = f11 < 0.26F ? smoothstep(f11 / 0.26F) : (f11 < 0.51F ? 1.0F : 1.0F - smoothstep((f11 - 0.51F) / 0.49F));
                if (f11 >= 1.0F) {
                    this.stuntLevel = 0.0F;
                    this.stuntTime = -1.0F;
                }
            } else {
                this.stuntLevel = damp(this.stuntLevel, 0.0F, f, 12.0F);
                if (this.stuntLevel < 0.001F) {
                    this.stuntLevel = 0.0F;
                }

                if (!this.riding) {
                    this.stuntTime = -1.0F;
                }
            }

            float f12 = 5.6F;
            float f13 = lastSpeed / f12;
            float f14 = 0.14F + Math.min(1.0F, f13 / (0.22F + this.gear * 0.16F)) * 0.68F + this.throttleLevel * 0.14F;
            boolean flag5 = f4 < -0.12F || f2 < 0.0F && Math.abs(f4) <= 0.12F;
            if (spec.car()) {
                float f15 = flag5 ? 0.5F : this.gearRatio(this.gear);
                f14 = 0.11F + Math.min(1.0F, f13 / f15) * 0.73F + this.throttleLevel * 0.14F;
            }

            if (!flag3 && this.riding && hasEngine && this.startupProgress >= 0.99F && this.autoShiftDelay <= 0.0F) {
                if (!spec.car() || !flag5 && !(lastSpeed < 0.2F)) {
                    if (f14 > 0.88F && f13 > 0.12F && this.gear < this.gearCount()) {
                        this.changeGear(this.gear + 1);
                    } else if (f14 < 0.32F && this.gear > 1) {
                        this.changeGear(this.gear - 1);
                    }
                } else {
                    this.gear = 1;
                }
            }

            float f16 = 1.0F - 0.38F * (this.shiftTimer / 0.25F);
            f14 = (f14 * f16 + (hasEngine ? this.stuntLevel * 0.72F : 0.0F)) * smoothstep(this.startupProgress);
            this.rpmLevel = damp(this.rpmLevel, this.riding ? Math.clamp(f14, 0.0F, 1.0F) : 0.0F, f, 10.0F);
            float f17 = (lastSpeed - this.lastSpeed) / f;
            this.lastSpeed = lastSpeed;
            boolean bike = spec.bike();
            float f18 = bike ? 0.024F : 0.006F;
            float f19 = bike ? 0.075F : 0.02F;
            this.pitchAngle = damp(
                this.pitchAngle,
                this.riding
                    ? Math.clamp(-f17 * f18 * Math.signum(f4 == 0.0F ? 1.0F : f4), -f19, f19)
                        + this.brakeLevel * (bike ? 0.05F : 0.012F)
                    : 0.0F,
                f,
                8.0F
            );
            float f20 = f5 * Math.min(1.0F, f13 * f13 * 1.25F);
            this.bankAngle = damp(this.bankAngle, this.riding && !bike ? -f20 * (spec.x5() ? 0.049F : 0.033F) : 0.0F, f, 7.0F);
            float f21 = 0.0F;
            if (this.riding && bike) {
                float f22 = Math.max(
                    1.6F, spec.wheelbase() * 1.25F / (float)Math.tan(Math.max(0.02F, Math.toRadians(spec.turnAngle()) * Math.abs(f5)))
                );
                float f23 = (float)Math.atan2(lastSpeed * lastSpeed, f22 * 9.8F);
                float f24 = spec.kind() == NamesHelper.CarKind.MOTORBIKE ? 0.62F : 0.16F;
                f21 = Math.signum(f5) * Math.min(f24, f23) * (Math.abs(f5) > 0.02F ? 1 : 0);
            }

            this.leanAngle = damp(this.leanAngle, f21, f, 6.0F);
            float f25 = 170.0F;
            float f26 = 15.0F;
            this.bounceVelocity = this.bounceVelocity + (-f25 * this.bounceOffset - f26 * this.bounceVelocity) * f;
            this.bounceVelocity -= f7 * (bike ? 2.2F : 0.31F) * f * 20.0F;
            this.bounceOffset = Math.clamp(this.bounceOffset + this.bounceVelocity * f, bike ? -0.09F : -0.03F, bike ? 0.06F : 0.025F);
        }
    }

    public boolean shift(int i) {
        if (this.riding && this.spec != null && this.spec.hasEngine() && !(this.startupProgress < 0.8F) && !(this.shiftTimer > 0.0F) && i != 0) {
            int gear = Math.clamp((long)(this.gear + Integer.signum(i)), 1, this.gearCount());
            if (gear == this.gear) {
                return false;
            } else {
                this.changeGear(gear);
                return true;
            }
        } else {
            return false;
        }
    }

    private void changeGear(int gear) {
        this.gear = gear;
        this.shiftTimer = 0.25F;
        this.autoShiftDelay = this.spec.car() ? 0.36F : 0.9F;
    }

    public boolean action() {
        if (this.riding && !(this.startupProgress < 0.7F) && !(this.cooldown > 0.0F)) {
            this.stuntTime = 0.0F;
            this.cooldown = this.spec != null && this.spec.kind() == NamesHelper.CarKind.MOTORBIKE ? 2.6F : 1.5F;
            return true;
        } else {
            return false;
        }
    }

    private float gearRatio(int i) {
        return 0.29F + 0.77F * (i - 1) / (this.gearCount() - 1);
    }

    public float pedal(float f, boolean flag2) {
        if (!this.riding || this.spec == null) {
            return 0.0F;
        } else if (f == 0.0F) {
            return this.coastingPedal;
        } else if (this.lastPedalDirection == f && !(this.brakeLevel > 0.3F)) {
            float f2 = f < 0.0F ? 0.46F : (flag2 ? this.gearRatio(this.gear) : 1.0F);
            float f3 = (0.055F + 0.945F * smoothstep(this.revBuildup)) * smoothstep((this.startupProgress - 0.55F) / 0.45F);
            return f * Math.min(f2, f3) * (1.0F - 0.09F * this.shiftTimer / 0.25F);
        } else {
            return 0.0F;
        }
    }

    public float inputScale(boolean flag2) {
        if (!this.riding) {
            return 1.0F;
        } else {
            float f;
            if (flag2) {
                switch (this.gear) {
                    case 1:
                        f = 0.3F;
                        break;
                    case 2:
                        f = 0.48F;
                        break;
                    case 3:
                        f = 0.67F;
                        break;
                    case 4:
                        f = 0.84F;
                        break;
                    default:
                        f = 1.0F;
                }
            } else {
                f = 1.0F;
            }

            return Math.clamp(
                (0.045F + 0.955F * (float)Math.pow(smoothstep(this.revBuildup), 1.35))
                    * f
                    * smoothstep((this.startupProgress - 0.55F) / 0.45F)
                    * (1.0F - 0.32F * this.shiftTimer / 0.25F),
                0.0F,
                1.0F
            );
        }
    }

    public int gear() {
        return this.gear;
    }

    public float cooldown() {
        return this.cooldown;
    }

    public float startup(float f) {
        return lerp(this.prevStartupProgress, this.startupProgress, f);
    }

    public float throttle(float f) {
        return lerp(this.prevThrottleLevel, this.throttleLevel, f);
    }

    public float rpm(float f) {
        return lerp(this.prevRpmLevel, this.rpmLevel, f);
    }

    public float pitch(float f) {
        return lerp(this.prevPitchAngle, this.pitchAngle, f);
    }

    public float bank(float f) {
        return lerp(this.prevBankAngle, this.bankAngle, f);
    }

    public float lean(float f) {
        return lerp(this.prevLeanAngle, this.leanAngle, f);
    }

    public float stunt(float f) {
        return lerp(this.prevStuntLevel, this.stuntLevel, f);
    }

    public float heave(float f) {
        return lerp(this.prevBounceOffset, this.bounceOffset, f);
    }

    public float brake(float f) {
        return lerp(this.prevBrakeLevel, this.brakeLevel, f);
    }

    private void savePreviousState() {
        this.prevStartupProgress = this.startupProgress;
        this.prevThrottleLevel = this.throttleLevel;
        this.prevRpmLevel = this.rpmLevel;
        this.prevPitchAngle = this.pitchAngle;
        this.prevBankAngle = this.bankAngle;
        this.prevLeanAngle = this.leanAngle;
        this.prevStuntLevel = this.stuntLevel;
        this.prevBounceOffset = this.bounceOffset;
        this.prevBrakeLevel = this.brakeLevel;
    }

    private static float lerp(float f, float f2, float f3) {
        return f + (f2 - f) * Math.clamp(f3, 0.0F, 1.0F);
    }

    private static float smoothstep(float f) {
        f = Math.clamp(f, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }

    private static float approach(float f, float f2, float f3) {
        return f < f2 ? Math.min(f2, f + f3) : Math.max(f2, f - f3);
    }

    private static float damp(float f, float f2, float f3, float f4) {
        return f + (f2 - f) * (1.0F - (float)Math.exp(-f3 * f4));
    }
}
