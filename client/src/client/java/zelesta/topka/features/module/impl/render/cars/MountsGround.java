package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

@Environment(EnvType.CLIENT)
public final class MountsGround {
    private static final float HEIGHT_SMOOTHING_RATE = 12.0F;
    private static final float TILT_SMOOTHING_RATE = 11.0F;
    private static final float MAX_BIKE_COMPRESSION = 0.03F;
    private static final float MAX_SUSPENSION_DROOP = 0.06F;
    private float height;
    private float prevHeight;
    private float pitchAngle;
    private float prevPitchAngle;
    private float rollAngle;
    private float prevRollAngle;
    private float landingImpact;
    private float prevLandingImpact;
    private final float[] wheelOffsets = new float[4];
    private final float[] previousWheelOffsets = new float[4];
    private boolean airborne;
    private boolean ready;

    public void reset() {
        this.ready = false;
        this.airborne = false;
        this.height = this.prevHeight = this.pitchAngle = this.prevPitchAngle = this.rollAngle = this.prevRollAngle = this.landingImpact = this.prevLandingImpact = 0.0F;

        for (int i = 0; i < 4; i++) {
            this.wheelOffsets[i] = this.previousWheelOffsets[i] = 0.0F;
        }
    }

    public void tick(MinecraftClient client, NamesHelper.Spec spec, Vec3d vec, float f, double prevHeight, boolean flag) {
        this.prevHeight = this.height;
        this.prevPitchAngle = this.pitchAngle;
        this.prevRollAngle = this.rollAngle;
        this.prevLandingImpact = this.landingImpact;
        System.arraycopy(this.wheelOffsets, 0, this.previousWheelOffsets, 0, 4);
        float f2 = 0.05F;
        if (!this.ready) {
            this.height = this.prevHeight = (float)prevHeight;
            this.ready = true;
        }

        float f3 = SpecHelper.scale(spec);
        double radians = Math.toRadians(f);
        double d2 = Math.cos(radians);
        double d3 = Math.sin(radians);
        float[] floats = new float[4];
        boolean[] flags = new boolean[4];
        float f4 = 0.0F;
        int i = 0;

        for (int j = 0; j < 4; j++) {
            NamesHelper.Wheel data = spec.wheels()[j];
            if (data != null) {
                double x = vec.x + f3 * (d2 * data.center().x - d3 * data.center().z);
                double z = vec.z + f3 * (d3 * data.center().x + d2 * data.center().z);
                Vec3d start = new Vec3d(x, prevHeight + 1.15, z);
                BlockHitResult blockHitResult = client.world
                    .raycast(new RaycastContext(start, start.add(0.0, -3.4, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, client.player));
                if (blockHitResult.getType() == Type.BLOCK) {
                    floats[j] = (float)blockHitResult.getPos().y;
                    flags[j] = true;
                    f4 += floats[j];
                    i++;
                }
            }
        }

        boolean flag2 = i == 0;
        float f5 = flag2 ? (float)prevHeight : f4 / i;

        for (int k = 0; k < 4; k++) {
            if (!flags[k]) {
                floats[k] = f5;
            }
        }

        boolean flag3 = spec.wheels()[1] != null;
        float f6 = flag3 ? (floats[0] + floats[1]) / 2.0F : floats[0];
        float f7 = flag3 ? (floats[2] + floats[3]) / 2.0F : floats[2];
        float f8 = flag3 ? (floats[0] + floats[2]) / 2.0F : f5;
        float f9 = flag3 ? (floats[1] + floats[3]) / 2.0F : f5;
        float f10 = (f6 + f7) / 2.0F;
        boolean flag4 = flag2 || flag && prevHeight - f10 > 2.4;
        float height = flag4 ? (float)prevHeight : f10;
        if (flag4) {
            this.height = height;
            this.airborne = true;
        } else {
            this.height = this.height + (height - this.height) * (1.0F - (float)Math.exp(-f2 * HEIGHT_SMOOTHING_RATE));
            if (Math.abs(height - this.height) < 0.002F) {
                this.height = height;
            }

            if (this.airborne) {
                this.landingImpact = 1.0F;
                this.airborne = false;
            }
        }

        this.landingImpact = Math.max(0.0F, this.landingImpact - f2 / 0.34F);
        float f12 = flag4 ? 0.0F : (float)Math.atan2(f6 - f7, f3 * spec.wheelbase());
        float f13 = !flag4 && flag3 ? (float)Math.atan2(f8 - f9, Math.max(0.5F, f3 * spec.track())) : 0.0F;
        f12 = Math.clamp(f12, -0.3F, 0.3F);
        f13 = Math.clamp(f13, -0.22F, 0.22F);
        float f14 = 1.0F - (float)Math.exp(-f2 * TILT_SMOOTHING_RATE);
        this.pitchAngle = this.pitchAngle + (f12 - this.pitchAngle) * f14;
        this.rollAngle = this.rollAngle + (f13 - this.rollAngle) * f14;

        for (int l = 0; l < 4; l++) {
            NamesHelper.Wheel data22 = spec.wheels()[l];
            if (data22 != null) {
                float f15 = data22.center().z / Math.max(0.5F, spec.wheelbase() / 2.0F);
                float f16 = flag3 ? data22.center().x / Math.max(0.3F, spec.track() / 2.0F) : 0.0F;
                float f17 = f10 + (f6 - f7) / 2.0F * f15 + (f8 - f9) / 2.0F * f16;
                if (spec.car()) {
                    f17 = this.height
                        + f3 * (data22.center().z * (float)Math.sin(this.pitchAngle) + data22.center().x * (float)Math.sin(this.rollAngle));
                }

                float f18 = flag4 ? -0.06F : Math.clamp((floats[l] - f17) / f3, -0.06F, spec.car() ? 0.065F : MAX_BIKE_COMPRESSION);
                this.wheelOffsets[l] = this.wheelOffsets[l]
                    + (f18 - this.wheelOffsets[l]) * (1.0F - (float)Math.exp(-f2 * 26.0F));
            }
        }
    }

    public float y(float f) {
        return this.prevHeight + (this.height - this.prevHeight) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float pitch(float f) {
        return this.prevPitchAngle + (this.pitchAngle - this.prevPitchAngle) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float roll(float f) {
        return this.prevRollAngle + (this.rollAngle - this.prevRollAngle) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float travel(int i, float f) {
        return this.previousWheelOffsets[i] + (this.wheelOffsets[i] - this.previousWheelOffsets[i]) * Math.clamp(f, 0.0F, 1.0F);
    }

    public float landing(float f) {
        return this.prevLandingImpact + (this.landingImpact - this.prevLandingImpact) * Math.clamp(f, 0.0F, 1.0F);
    }

    public boolean airborne() {
        return this.airborne;
    }

    public boolean ready() {
        return this.ready;
    }
}
