package zelesta.topka.features.cosmetic.skin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;

@Environment(EnvType.CLIENT)
public final class SkinPhysics {
    private static final String[] TAIL_BONES = new String[]{"Tail", "tailseg1"};
    private final Spring[][] tailSegmentSprings = new Spring[TAIL_BONES.length][];
    private final Spring tailSpring = new Spring(0.1F, 0.8F);
    private final Spring leftEarYawSpring = new Spring(0.1F, 0.8F);
    private final Spring rightEarYawSpring = new Spring(0.1F, 0.8F);
    private float lastBodyYaw;
    private boolean wasSneaking;
    private long lastFrameNanos;

    public SkinPhysics() {
        for (int i = 0; i < this.tailSegmentSprings.length; i++) {
            this.tailSegmentSprings[i] = new Spring[]{new Spring(0.005F, 0.9F), new Spring(0.005F, 0.9F)};
        }
    }

    public static boolean applies(GeoModel geoModel) {
        return geoModel.bone("Tail") != null || geoModel.bone("LeftEar") != null;
    }

    public void apply(GeoModel geoModel, AbstractClientPlayerEntity player) {
        float frameTicks = this.frameTicks();
        Vec3d velocity = player.getVelocity();
        double d = forwardSpeed(player, velocity);
        double y = velocity.y;
        double d2 = sidewaysSpeed(player, velocity);
        float bodyYaw = player.getBodyYaw();
        float f2 = MathHelper.clamp(MathHelper.wrapDegrees(bodyYaw - this.lastBodyYaw), -20.0F, 20.0F);
        this.lastBodyYaw = bodyYaw;
        MinecraftClient client = MinecraftClient.getInstance();
        long l = client.world != null ? client.world.getTime() : player.age;
        boolean flag2 = player.isGliding() || player.isInSwimmingPose();
        this.animateTail(geoModel, frameTicks, l, d, y, d2, f2, flag2);
        this.animateEars(geoModel, frameTicks, player, d, y, d2);
    }

    private void animateTail(GeoModel geoModel, float f, long l, double d, double d2, double d3, float f2, boolean flag2) {
        float f3 = (float)(2.0 / (Math.abs(d2 * 30.0) + d * 30.0 + 1.0));

        for (int i = 1; i <= TAIL_BONES.length; i++) {
            float f4 = (float)Math.sin((float)l * 1.2F / 10.0 - i);
            float f5 = (float)(Math.sin((float)l / 10.0 - i) * 8.0);
            f4 += f2 * f3 + (float)(d3 * f3 * 40.0);
            f5 += (float)(d2 * 15.0 * f3);
            if (i == 1 && flag2) {
                f5 = 90.0F;
            }

            Spring[] helpers = this.tailSegmentSprings[i - 1];
            float f6 = helpers[1].step(f5, f);
            float f7 = helpers[0].step(f4, f);
            rotateBone(geoModel, TAIL_BONES[i - 1], f6, f7, 0.0F);
        }
    }

    private void animateEars(GeoModel geoModel, float f, AbstractClientPlayerEntity player, double value, double value2, double value3) {
        float f2 = (float)MathHelper.clamp(value, -0.75, 0.75);
        float f3 = (float)(MathHelper.clamp(value2, -1.5, 1.5) * 5.0);
        float f4 = (float)MathHelper.clamp(value3, -0.5, 0.5);
        float f5 = MathHelper.wrapDegrees(player.getPitch());
        float f6 = MathHelper.wrapDegrees(player.getHeadYaw() - player.getBodyYaw());
        boolean sneaking = player.isSneaking();
        if (sneaking && !this.wasSneaking) {
            this.tailSpring.velocity += 20.0F;
        } else if (!sneaking && this.wasSneaking) {
            this.tailSpring.velocity -= 20.0F;
        }

        this.wasSneaking = sneaking;
        float f7 = f5 < -22.5F ? -4.0F : 4.0F;
        float f8 = f5 + 2.0F * f7 * (f3 + f2 * 15.0F);
        float f9 = f6 - f4 * 400.0F;
        float f10 = this.tailSpring.step(f8, f);
        float f11 = this.leftEarYawSpring.step(f9, f);
        float f12 = this.rightEarYawSpring.step(f9, f);
        rotateBone(geoModel, "LeftEar", f10, f11 / 4.0F, f11 / 4.0F);
        rotateBone(geoModel, "RightEar", f10, f12 / 4.0F, f12 / 4.0F);
    }

    private static void rotateBone(GeoModel geoModel, String text, float f, float f2, float f3) {
        GeoBone geoBone = geoModel.bone(text);
        if (geoBone != null) {
            float[] basePose = geoModel.basePose(geoBone);
            geoBone.rotX = basePose[0] + (float)Math.toRadians(-f);
            geoBone.rotY = basePose[1] + (float)Math.toRadians(-f2);
            geoBone.rotZ = basePose[2] + (float)Math.toRadians(f3);
        }
    }

    private static double forwardSpeed(AbstractClientPlayerEntity player, Vec3d vec) {
        Vec3d rotationVector = player.getRotationVector();
        double d = Math.sqrt(rotationVector.x * rotationVector.x + rotationVector.z * rotationVector.z);
        return d < 1.0E-6 ? 0.0 : (vec.x * rotationVector.x + vec.z * rotationVector.z) / d;
    }

    private static double sidewaysSpeed(AbstractClientPlayerEntity player, Vec3d vec) {
        double radians = Math.toRadians(player.getYaw());
        return vec.x * Math.cos(radians) - vec.z * Math.sin(radians);
    }

    private float frameTicks() {
        long nanoTime = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = nanoTime;
            return 1.0F;
        } else {
            float f = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 5.0E7F, 0.05F, 2.0F);
            this.lastFrameNanos = nanoTime;
            return f;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Spring {
        private final float stiffness;
        private final float damping;
        private float position;
        private float velocity;

        Spring(float stiffness, float damping) {
            this.stiffness = stiffness;
            this.damping = damping;
        }

        float step(float f, float f2) {
            float f3 = f - this.position;
            this.velocity = this.velocity + f3 * Math.min(this.stiffness, 1.0F) * f2;
            this.position = this.position + (f3 * (1.0F - Math.min(this.damping, 1.0F)) + this.velocity) * f2;
            return this.position;
        }
    }
}
