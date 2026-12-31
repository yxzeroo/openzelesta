package zelesta.topka.other.utils.render;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public final class HandSway {
    private static final float PI = (float) Math.PI;
    private static final long MAX_GAP_NANOS = 250000000L;
    private final float[] swayVelocities = new float[2];
    private final float[] swayAngles = new float[2];
    private final float[] swingProgresses = new float[2];
    private final long[] stepNanos = new long[2];
    private float walkPhase;
    private float walkBlend;
    private float verticalOffset;
    private float verticalVelocity;
    private float sneakBlend;
    private float idlePhase;
    private float lastPitch;
    private float pitchDelta;
    private float horizontalSpeed;
    private long lastUpdateNanos;

    public void reset() {
        Arrays.fill(this.swayVelocities, 0.0F);
        Arrays.fill(this.swayAngles, 0.0F);
        Arrays.fill(this.swingProgresses, 0.0F);
        Arrays.fill(this.stepNanos, 0L);
        this.walkPhase = this.walkBlend = this.verticalOffset = this.verticalVelocity = this.sneakBlend = this.idlePhase = this.pitchDelta = this.horizontalSpeed = 0.0F;
        this.lastUpdateNanos = 0L;
    }

    private static float elapsedSteps(long l, long l2) {
        return l2 != 0L && l - l2 <= MAX_GAP_NANOS ? Math.min((float)(l - l2) / 1.0E9F * 30.0F, 3.0F) : 0.0F;
    }

    public void update(PlayerEntity player, int i, float f, boolean flag, boolean flag2) {
        long nanoTime = System.nanoTime();
        if (nanoTime - this.lastUpdateNanos > 1000000L) {
            float f2 = elapsedSteps(nanoTime, this.lastUpdateNanos);
            this.lastUpdateNanos = nanoTime;
            Vec3d velocity = player.getVelocity();
            this.horizontalSpeed = (float)Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            float y = (float)velocity.y;
            if (this.horizontalSpeed > 0.08F && Math.abs(y) < 0.08F && player.isOnGround()) {
                this.walkPhase = this.walkPhase + this.horizontalSpeed * f2;
                this.walkBlend += 0.1F * f2;
            } else {
                this.walkBlend -= 0.1F * f2;
            }

            this.walkBlend = MathHelper.clamp(this.walkBlend, 0.0F, 1.0F);
            this.verticalVelocity = this.verticalVelocity + (-y + MathHelper.sin(this.sneakBlend * (float) Math.PI) * 0.14F) * 0.27F * f2;
            this.verticalVelocity = this.verticalVelocity - 0.1F * this.verticalOffset * f2;
            this.verticalVelocity = this.verticalVelocity * (float)Math.pow(0.82F, f2);
            this.verticalOffset = this.verticalOffset + this.verticalVelocity * f2;
            this.sneakBlend = MathHelper.clamp(this.sneakBlend + (player.isSneaking() ? 0.1F : -0.1F) * f2, 0.0F, 1.0F);
            this.idlePhase += 0.04F * f2;
            float pitch = player.getPitch();
            this.pitchDelta = f2 == 0.0F ? 0.0F : pitch - this.lastPitch;
            this.lastPitch = pitch;
        }

        float f3 = elapsedSteps(nanoTime, this.stepNanos[i]);
        this.stepNanos[i] = nanoTime;
        this.swingProgresses[i] = MathHelper.clamp(this.swingProgresses[i] + (flag2 ? 0.07F : -0.07F) * f3, 0.0F, 1.0F);
        float f4 = -this.horizontalSpeed * 22.0F * this.walkBlend
            - MathHelper.sin(f * (float) Math.PI) * 8.0F
            + this.verticalOffset * 3.0F
            + MathHelper.sin(this.sneakBlend * (float) Math.PI) * 0.3F
            + this.pitchDelta;
        if (flag) {
            f4 += 12.0F * MathHelper.sin(this.swingProgresses[i] * (float) Math.PI);
        }

        this.swayVelocities[i] += f4 * 0.15F * f3;
        this.swayVelocities[i] -= 0.04F * this.swayAngles[i] * f3;
        this.swayVelocities[i] *= (float)Math.pow(0.85F, f3);
        this.swayAngles[i] += this.swayVelocities[i] * f3;
    }

    public float shield(int i) {
        return this.swingProgresses[i];
    }

    public void apply(MatrixStack matrices, int i, int i2, float f, boolean flag) {
        float f2 = i;
        matrices.translate(0.0F, -0.08F * this.sneakBlend, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, 4.0F * MathHelper.sin(this.sneakBlend * (float) Math.PI), 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, f * -0.03F + this.swayAngles[i2] * 0.1F, 0.0F);
        matrices.translate(0.0F, 0.01F * MathHelper.sin(this.idlePhase), 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, 1.1F * f2 * MathHelper.cos(this.idlePhase), 0.3F * f2);
        rotate(matrices, RotationAxis.POSITIVE_Y, 0.5F * MathHelper.sin(this.idlePhase), 0.3F * f2);
        rotate(matrices, RotationAxis.POSITIVE_Z, 2.0F * MathHelper.sin(this.idlePhase * 0.3F), 0.3F * f2);
        float f3 = flag ? 0.7F : 1.0F;
        rotate(matrices, RotationAxis.POSITIVE_X, 2.0F * this.verticalOffset * f3, 0.0F);
        matrices.translate(0.0F, 0.06F * this.verticalOffset * f3, 0.0F);
        float value = i > 0 ? this.walkPhase : this.walkPhase - 0.75F;
        rotate(matrices, RotationAxis.POSITIVE_X, 1.5F * MathHelper.sin(value) * this.walkBlend, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Y, -0.5F * MathHelper.cos(this.walkPhase * 1.5F) * this.walkBlend * f2, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, MathHelper.cos(this.walkPhase * 1.5F) * this.walkBlend * f2, 0.0F);
    }

    public static void rotate(MatrixStack matrices, RotationAxis rotationAxis, float deg, float originX) {
        if (deg != 0.0F) {
            matrices.multiply(rotationAxis.rotationDegrees(deg), originX, -0.4F, 0.0F);
        }
    }
}
