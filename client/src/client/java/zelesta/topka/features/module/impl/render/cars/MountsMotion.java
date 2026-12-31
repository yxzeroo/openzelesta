package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class MountsMotion {
    private Activity activity = Activity.ABSENT;
    private float boardingProgress;
    private float prevBoardingProgress;
    private float heading;
    private float prevHeading;
    private float speed;
    private float steering;
    private float animationTime;
    private float boardingSeconds = 0.45F;

    public void summon(float prevHeading) {
        this.activity = Activity.PARKED;
        this.boardingProgress = this.prevBoardingProgress = this.speed = this.steering = this.animationTime = 0.0F;
        this.heading = this.prevHeading = prevHeading;
    }

    public boolean enter(boolean flag) {
        return this.enter(flag, 0.45F);
    }

    public boolean enter(boolean flag, float f) {
        if (this.activity == Activity.PARKED && flag) {
            this.activity = Activity.RIDING;
            this.boardingSeconds = Math.max(0.1F, f);
            return true;
        } else {
            return false;
        }
    }

    public void leave() {
        if (this.activity == Activity.RIDING) {
            this.activity = Activity.PARKED;
        }
    }

    public void clear() {
        this.activity = Activity.ABSENT;
        this.boardingProgress = this.prevBoardingProgress = this.speed = this.steering = this.animationTime = 0.0F;
    }

    public Activity state() {
        return this.activity;
    }

    public boolean riding() {
        return this.activity == Activity.RIDING;
    }

    public boolean visible() {
        return this.activity != Activity.ABSENT;
    }

    public void tick(float f, float f2, float f3, boolean flag) {
        this.tick(f, f2, f3, flag, 12.0F);
    }

    public void tick(float f, float f2, float f3, boolean flag, float f4) {
        if (this.visible() && Float.isFinite(f) && !(f <= 0.0F)) {
            float f5 = Math.min(f, 0.1F);
            this.animationTime += f5;
            this.prevBoardingProgress = this.boardingProgress;
            this.prevHeading = this.heading;
            float f6 = this.riding() ? 1.0F : 0.0F;
            this.boardingProgress = flag ? f6 : approach(this.boardingProgress, f6, f5 / (this.riding() ? this.boardingSeconds : 0.45F));
            float f7 = this.riding() && Float.isFinite(f2) ? Math.clamp(f2, 0.0F, 40.0F) : 0.0F;
            this.speed = this.speed + (f7 - this.speed) * (1.0F - (float)Math.exp(-f5 * 9.0F));
            float f8 = this.riding() && Float.isFinite(f3) ? wrap(f3 - this.heading) : 0.0F;
            float f9 = Float.isFinite(f4) ? Math.clamp(f4, 1.0F, 30.0F) : 12.0F;
            float f10 = f8 * (1.0F - (float)Math.exp(-f5 * f9));
            this.heading += f10;
            this.steering = this.steering
                + (Math.clamp(f8 / 40.0F, -1.0F, 1.0F) - this.steering) * (1.0F - (float)Math.exp(-f5 * 8.0F));
        }
    }

    public void tickDriving(float f, float f2, float f3, float f4, boolean flag) {
        this.tick(f, f2, f3, flag);
        if (this.riding() && Float.isFinite(f) && !(f <= 0.0F)) {
            if (Float.isFinite(f3)) {
                this.heading = this.prevHeading + wrap(f3 - this.prevHeading);
            }

            if (Float.isFinite(f4)) {
                this.steering = Math.clamp(f4, -1.0F, 1.0F);
            }
        }
    }

    public float boarding(float f) {
        return this.prevBoardingProgress + (this.boardingProgress - this.prevBoardingProgress) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float yaw(float f) {
        return this.prevHeading + wrap(this.heading - this.prevHeading) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float speed() {
        return this.speed;
    }

    public float steering() {
        return this.steering;
    }

    public float time(float f) {
        return this.animationTime + Math.clamp(f, 0.0F, 1.0F) * 0.05F;
    }

    public static float wrap(float f) {
        return ((f + 180.0F) % 360.0F + 360.0F) % 360.0F - 180.0F;
    }

    private static float approach(float f, float f2, float f3) {
        return f < f2 ? Math.min(f2, f + f3) : Math.max(f2, f - f3);
    }

    @Environment(EnvType.CLIENT)
    public static enum Activity {
        ABSENT,
        PARKED,
        RIDING;
    }
}
