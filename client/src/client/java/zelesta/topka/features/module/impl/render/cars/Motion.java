package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Motion {
    private float heading;
    private float prevHeading;
    private float steer;
    private float prevSteer;
    private float speed;
    private float prevSpeed;
    private float signedDistance;
    private float slipAngle;
    private final float[] wheelAngles = new float[4];
    private final float[] previousWheelAngles = new float[4];
    private float crankAngle;
    private float prevCrankAngle;

    public void reset(float f) {
        this.heading = this.prevHeading = Float.isFinite(f) ? f : 0.0F;
        this.steer = this.prevSteer = this.speed = this.prevSpeed = this.signedDistance = this.slipAngle = 0.0F;

        for (int i = 0; i < 4; i++) {
            this.wheelAngles[i] = this.previousWheelAngles[i] = 0.0F;
        }

        this.crankAngle = this.prevCrankAngle = 0.0F;
    }

    public void heading(float f) {
        this.heading = this.prevHeading = Float.isFinite(f) ? f : 0.0F;
        this.steer = this.prevSteer = 0.0F;
    }

    public void tick(float f, double d, double d2, float f2, boolean flag, boolean flag2, NamesHelper.Spec spec) {
        if (Float.isFinite(f) && !(f <= 0.0F)) {
            float f3 = Math.min(f, 0.1F);
            this.prevHeading = this.heading;
            this.prevSteer = this.steer;
            this.prevSpeed = this.speed;
            this.prevCrankAngle = this.crankAngle;
            System.arraycopy(this.wheelAngles, 0, this.previousWheelAngles, 0, 4);
            double d3 = Math.hypot(d, d2);
            if (Double.isFinite(d3) && !(d3 > 8.0)) {
                this.speed = Math.min(40.0F, (float)d3 / f3);
                double radians = Math.toRadians(this.heading);
                this.signedDistance = Math.clamp((float)(-Math.sin(radians) * d + Math.cos(radians) * d2), -40.0F * f3, 40.0F * f3);
                float f4 = flag2 && Float.isFinite(f2) ? Math.clamp(f2, -1.0F, 1.0F) : 0.0F;
                float f5 = SpecHelper.scale(spec);
                float f6 = 11.0F;
                if (spec.car()) {
                    float f7 = this.speed / (5.6F * f5);
                    f4 /= 1.0F + 0.38F * f7 * f7;
                    f6 = f4 == 0.0F ? 10.0F : (spec.x5() ? 5.5F : 7.0F);
                }

                this.steer = this.steer + (f4 - this.steer) * (1.0F - (float)Math.exp(-f3 * f6));
                if (Math.abs(this.steer) < 1.0E-4F) {
                    this.steer = 0.0F;
                }

                float f8 = this.steer * turnAngleRadians(spec);
                this.slipAngle = (float)Math.atan(0.5 * Math.tan(f8));
                if (flag && flag2 && Math.abs(this.signedDistance) > 0.001F) {
                    float f9 = Math.max(1.1F, f5 * effectiveWheelbase(spec));
                    this.heading = this.heading
                        - (float)Math.toDegrees(this.signedDistance * Math.cos(this.slipAngle) / f9 * Math.tan(f8));
                }

                float f10 = spec.car() ? (float)Math.tan(f8) / spec.wheelbase() : 0.0F;

                for (int i = 0; i < 4; i++) {
                    NamesHelper.Wheel data = spec.wheels()[i];
                    if (data != null) {
                        float f11 = 1.0F - data.center().x * f10;
                        if (i < 2 && f10 != 0.0F) {
                            f11 = (float)Math.hypot(f11, f10 * spec.wheelbase());
                        }

                        this.wheelAngles[i] = wrapRadians(this.wheelAngles[i] + this.signedDistance * f11 / (f5 * data.radius()));
                    }
                }

                if (spec.crank() != null) {
                    this.crankAngle = wrapRadians(this.crankAngle + this.signedDistance / spec.wheels()[2].radius() * spec.crank().ratio());
                }
            } else {
                this.speed = this.signedDistance = 0.0F;
            }
        }
    }

    private static float effectiveWheelbase(NamesHelper.Spec spec) {
        return spec.bike() ? spec.wheelbase() * 1.25F : spec.wheelbase();
    }

    private static float turnAngleRadians(NamesHelper.Spec spec) {
        return (float)Math.toRadians(spec.turnAngle());
    }

    private static float wrapRadians(float f) {
        float f2 = (float) (Math.PI * 2);
        return f % f2;
    }

    public MoveInput input(float f, float f2) {
        if (Float.isFinite(f) && Float.isFinite(f2)) {
            double radians = Math.toRadians(MountsMotion.wrap(this.heading - (float)Math.toDegrees(this.slipAngle) - f2));
            return new MoveInput((float)(-Math.sin(radians) * f), (float)(Math.cos(radians) * f));
        } else {
            return new MoveInput(0.0F, 0.0F);
        }
    }

    public float yaw(float f) {
        return lerp(this.prevHeading, this.heading, f);
    }

    public float steering(float f) {
        return lerp(this.prevSteer, this.steer, f);
    }

    public float speedKmh(float f) {
        return lerp(this.prevSpeed, this.speed, f) * 3.6F;
    }

    public float speed() {
        return this.speed;
    }

    public float signedDistance() {
        return this.signedDistance;
    }

    public float spin(int i, float f) {
        return lerpAngle(this.previousWheelAngles[i], this.wheelAngles[i], f);
    }

    public float crank(float f) {
        return lerpAngle(this.prevCrankAngle, this.crankAngle, f);
    }

    public float angleRadians(NamesHelper.Spec spec, float f) {
        return this.steering(f) * (float)Math.toRadians(spec.car() ? spec.turnAngle() : spec.steerVisual());
    }

    private static float lerp(float f, float f2, float f3) {
        return f + (f2 - f) * Math.clamp(f3, 0.0F, 1.0F);
    }

    private static float lerpAngle(float f, float f2, float f3) {
        float f4 = (float) (Math.PI * 2);
        float f5 = (f2 - f) % f4;
        if (f5 > Math.PI) {
            f5 -= f4;
        }

        if (f5 < -Math.PI) {
            f5 += f4;
        }

        return f + f5 * Math.clamp(f3, 0.0F, 1.0F);
    }

    @Environment(EnvType.CLIENT)
    public record MoveInput(float sideways, float forward) {
    }
}
