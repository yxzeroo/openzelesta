package zelesta.topka.features.module.impl.render.targetesp;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.render.GlowStripRenderer;

@Environment(EnvType.CLIENT)
public final class AuraGlowRenderer {
    private static final int RING_SEGMENTS = 96;
    private static final int EMBER_COUNT = 36;
    private static final float BOB_SPEED = 2.4F;
    private static final float EMBER_LIFETIME = 0.8F;
    private final GlowStripRenderer glowStripRenderer = new GlowStripRenderer();
    private long lastFrameMillis;
    private float bobPhase;
    private float highlightPhase;
    private float wavePhase;
    private double emberClock;

    public void renderOrbitRing(
        MatrixStack matrices,
        Immediate immediate,
        LivingEntity entity,
        float f,
        float f2,
        float f3,
        float f4,
        int i,
        int i2,
        float f5,
        float deltaTicks,
        boolean flag
    ) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        if (this.lastFrameMillis != 0L) {
            float f6 = Math.clamp((float)(measuringTimeMs - this.lastFrameMillis) / 1000.0F, 0.0F, 0.08F) * f2;
            this.bobPhase = (this.bobPhase + f6 * 2.4F) % (float) (Math.PI * 2);
            this.highlightPhase = (this.highlightPhase + f6 * 3.4F) % (float) (Math.PI * 2);
            this.wavePhase = (this.wavePhase + f6 * 1.35F) % (float) (Math.PI * 2);
            this.emberClock += f6;
        }

        this.lastFrameMillis = measuringTimeMs;
        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        this.glowStripRenderer.camera(camera);
        Vec3d vec = entity.getLerpedPos(deltaTicks).subtract(camera.getCameraPos());
        float f7 = Math.max(0.2F, entity.getHeight());
        float f8 = MathHelper.clamp(entity.getWidth() / 0.6F, 0.45F, 4.0F);
        float f9 = 0.72F * f * f8;
        float f10 = Math.min(f7 * 0.1F, 0.028F * f3 * (float)Math.sqrt(f8));
        float f11 = Math.min(f9 * (float)Math.tan(Math.toRadians(f4)), f7 * 0.3F);
        float x = (float)vec.x;
        float y = (float)vec.y;
        float z = (float)vec.z;
        float f12 = y + ringHeight(this.bobPhase, f7);
        float f13 = MathHelper.sin(this.bobPhase);
        float f14 = -f7 * 0.3F * f13 * Math.abs(f13);
        VertexConsumer buffer = immediate.getBuffer(GlowStripRenderer.layer(flag));
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        this.glowStripRenderer.clear();

        for (int j = 0; j < RING_SEGMENTS; j++) {
            float value2 = j * (float) (Math.PI * 2) / 96.0F;
            float value3 = (j + 1) * (float) (Math.PI * 2) / 96.0F;
            float f15 = 0.5F + 0.5F * MathHelper.cos(value2 - this.highlightPhase);
            int i3 = GlowStripRenderer.mix(i2, i, f15) | 0xFF000000;
            float x2 = x + f9 * MathHelper.cos(value2);
            float y2 = f12 + f11 * MathHelper.sin(value2 + this.wavePhase);
            float z2 = z + f9 * MathHelper.sin(value2);
            float x3 = x + f9 * MathHelper.cos(value3);
            float y3 = f12 + f11 * MathHelper.sin(value3 + this.wavePhase);
            float z3 = z + f9 * MathHelper.sin(value3);
            int argb = GlowStripRenderer.withAlpha(i3, f5 * 0.34F * Math.abs(f13));
            int argb2 = GlowStripRenderer.withAlpha(i3, 0.0F);
            buffer.vertex(positionMatrix, x2, y2, z2).texture(0.5F, 0.5F).color(argb);
            buffer.vertex(positionMatrix, x3, y3, z3).texture(0.5F, 0.5F).color(argb);
            buffer.vertex(positionMatrix, x3, y3 + f14, z3).texture(0.5F, 0.5F).color(argb2);
            buffer.vertex(positionMatrix, x2, y2 + f14, z2).texture(0.5F, 0.5F).color(argb2);
            this.glowStripRenderer
                .add(
                    x2, y2, z2, f10 * (0.9F + 0.3F * f15), GlowStripRenderer.withAlpha(i3, f5 * (0.75F + 0.25F * f15))
                );
        }

        this.glowStripRenderer.glow(buffer, positionMatrix, true, 1.4F, 1.0F);

        for (int k = 0; k < EMBER_COUNT; k++) {
            double d = this.emberClock / 0.8F + hashNoise(k, 0L);
            long l = (long)d;
            float f16 = (float)(d - l);
            float f17 = f16 * 0.8F;
            float value4 = hashNoise(k, l + 1L) * (float) (Math.PI * 2);
            float f18 = f9 * (1.0F + 0.22F * hashNoise(k, l + 2L) * f16);
            float f19 = y
                + ringHeight(this.bobPhase - f17 * 2.4F, f7)
                + f11 * MathHelper.sin(value4 + this.wavePhase)
                - f17 * f17 * 0.35F;
            if (!(f19 < y)) {
                float f20 = (1.0F - f16) * Math.min(1.0F, f16 * 6.0F);
                int i4 = GlowStripRenderer.mix(i, i2, hashNoise(k, l + 3L)) | 0xFF000000;
                this.glowStripRenderer
                    .orb(
                        buffer,
                        positionMatrix,
                        x + f18 * MathHelper.cos(value4),
                        f19,
                        z + f18 * MathHelper.sin(value4),
                        f10 * (0.55F + 0.45F * hashNoise(k, l + 4L)) * (1.0F - 0.5F * f16),
                        GlowStripRenderer.withAlpha(i4, f5 * f20),
                        0.5F
                    );
            }
        }
    }

    private static float ringHeight(float value2, float f) {
        return f * (0.52F - 0.46F * MathHelper.cos(value2));
    }

    private static float hashNoise(int i, long l) {
        long l2 = i * -7046029254386353131L ^ l * -4417276706812531889L;
        l2 ^= l2 >>> 29;
        l2 *= -4658895280553007687L;
        return (float)(l2 >>> 40) / 1.6777216E7F;
    }
}
