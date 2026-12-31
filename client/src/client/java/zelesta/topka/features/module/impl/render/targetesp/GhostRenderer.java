package zelesta.topka.features.module.impl.render.targetesp;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.render.GlowStripRenderer;

@Environment(EnvType.CLIENT)
public final class GhostRenderer {
    public static final int MAX_GHOSTS = 6;
    private static final RenderLayer SOLID_LAYER = createLayer(
        "ghost_ring_solid", BlendFunction.TRANSLUCENT, DepthTestFunction.LEQUAL_DEPTH_TEST
    );
    private static final RenderLayer SOLID_THROUGH_LAYER = createLayer(
        "ghost_ring_solid_through", BlendFunction.TRANSLUCENT, DepthTestFunction.NO_DEPTH_TEST
    );
    private static final RenderLayer LIGHT_LAYER = createLayer(
        "ghost_ring_light", BlendFunction.LIGHTNING, DepthTestFunction.LEQUAL_DEPTH_TEST
    );
    private static final RenderLayer LIGHT_THROUGH_LAYER = createLayer(
        "ghost_ring_light_through", BlendFunction.LIGHTNING, DepthTestFunction.NO_DEPTH_TEST
    );
    private static final int TRAIL_POINTS = 44;
    private static final float RING_BOB_SPEED = 2.1F;
    private static final float TRAIL_SPEED = 2.7F;
    private static final float PHASE_DRIFT = 0.1F;
    private static final float TRAIL_ARC_PER_LENGTH = 1.05F;
    private static final float PHASE_PERIOD = 62.831856F;
    private static final int GLOW_EVERY = 3;
    private static final float SPRITE_SPACING = 0.85F;
    private static final double TELEPORT_DISTANCE_SQ = 2.25;
    private final GlowStripRenderer glowStripRenderer = new GlowStripRenderer();
    private final float[][] trailXs = new float[6][44];
    private final float[][] trailYs = new float[6][44];
    private final float[][] trailZs = new float[6][44];
    private long lastFrameMillis;
    private float ringPhase;
    private float trailPhase;
    private Vec3d lastTargetPos;
    private Vec3d targetVelocity = Vec3d.ZERO;

    private static RenderLayer createLayer(String text, BlendFunction blendFunction, DepthTestFunction depthTestFunction) {
        RenderPipeline renderPipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + text))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(depthTestFunction)
                .withDepthWrite(false)
                .withBlend(blendFunction)
                .build()
        );
        return RenderLayer.of(
            "client_" + text, RenderSetup.builder(renderPipeline).texture("Sampler0", GlowStripRenderer.TEXTURE).expectedBufferSize(131072).build()
        );
    }

    public void reset() {
        this.lastFrameMillis = 0L;
        this.ringPhase = 0.0F;
        this.trailPhase = 0.0F;
        this.lastTargetPos = null;
        this.targetVelocity = Vec3d.ZERO;
    }

    public void render(
        MatrixStack matrices,
        Immediate immediate,
        LivingEntity entity,
        boolean flag,
        Type type,
        int value,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        int i,
        int i2,
        float f6,
        float deltaTicks,
        boolean flag2
    ) {
        if (!(f6 <= 0.004F) && entity != null) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            float f7 = this.lastFrameMillis == 0L ? 0.0F : Math.clamp((float)(measuringTimeMs - this.lastFrameMillis) / 1000.0F, 0.0F, 0.08F);
            this.lastFrameMillis = measuringTimeMs;
            this.ringPhase = (this.ringPhase + f7 * f2 * 2.1F) % (float) (Math.PI * 2);
            this.trailPhase = (this.trailPhase + f7 * f2 * 2.7F) % PHASE_PERIOD;
            Vec3d lerpedPos = entity.getLerpedPos(deltaTicks);
            this.updateVelocity(lerpedPos, f7);
            Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
            Vec3d vec = lerpedPos.subtract(camera.getCameraPos());
            float f8 = Math.max(0.4F, entity.getHeight());
            float f9 = MathHelper.clamp(entity.getWidth() / 0.6F, 0.5F, 3.5F);
            float f10 = f4 * MathHelper.clamp(MathHelper.sqrt(f8 / 1.8F), 0.6F, 1.8F);
            float f11 = 0.74F * f * f9;
            float f12 = Math.min(TRAIL_ARC_PER_LENGTH * f3, 3.7699115F);
            int i3 = type == Type.WEAVE ? 2 : MathHelper.clamp(value, 1, 6);

            for (int j = 0; j < i3; j++) {
                this.computeTrail(vec, type, j, j * (float) (Math.PI * 2) / i3, f12, f8, f11 * 1.24F, f2);
            }

            this.glowStripRenderer.camera(camera);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();

            for (Level level : Level.values()) {
                VertexConsumer buffer = immediate.getBuffer(
                    level == Level.LIGHT ? (flag2 ? LIGHT_THROUGH_LAYER : LIGHT_LAYER) : (flag2 ? SOLID_THROUGH_LAYER : SOLID_LAYER)
                );
                if (flag) {
                    this.drawRing(buffer, positionMatrix, level, vec, f8, f11, 0.128F * f10, i, i2, f6, f5);
                }

                for (int k = 0; k < i3; k++) {
                    int i4 = GlowStripRenderer.mix(i, i2, 0.5F - 0.5F * MathHelper.cos(k * (float) (Math.PI * 2) / i3));
                    this.drawTrail(
                        buffer,
                        positionMatrix,
                        level,
                        this.trailXs[k],
                        this.trailYs[k],
                        this.trailZs[k],
                        0.13F * f10,
                        i4,
                        f6,
                        f5
                    );
                }
            }
        }
    }

    private void updateVelocity(Vec3d vec3d, float f) {
        if (this.lastTargetPos == null || vec3d.squaredDistanceTo(this.lastTargetPos) > TELEPORT_DISTANCE_SQ) {
            this.targetVelocity = Vec3d.ZERO;
        } else if (f > 0.0F) {
            Vec3d to = vec3d.subtract(this.lastTargetPos).multiply(1.0 / f);
            this.targetVelocity = this.targetVelocity.lerp(to, 1.0 - Math.exp(-9.0 * f));
        }

        this.lastTargetPos = vec3d;
    }

    private void drawRing(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Level level,
        Vec3d vec,
        float f,
        float f2,
        float f3,
        int i,
        int i2,
        float f4,
        float f5
    ) {
        float delta = 0.5F - 0.5F * MathHelper.cos(this.ringPhase);
        float x = (float)vec.x;
        float f6 = (float)vec.y + MathHelper.lerp(delta, Math.min(f * 0.1F, 0.18F), f * 0.95F);
        float z = (float)vec.z;
        int i3 = MathHelper.ceil((float) (Math.PI * 2) * f2 / (f3 * 0.34F) / 3.0F) * 3;
        float f7 = (float) (Math.PI * 2) * f2 / i3;

        for (int j = 0; j < i3; j++) {
            float value = j * (float) (Math.PI * 2) / i3;
            float f8 = MathHelper.cos(value);
            float f9 = MathHelper.sin(value);
            float f10 = x + f8 * f2;
            float f11 = z + f9 * f2;
            int i4 = GlowStripRenderer.mix(i2, i, 0.5F + 0.5F * f8);
            this.drawTrailPoint(
                vertexConsumer,
                matrix4f,
                level,
                j,
                f10,
                f6,
                f11,
                apparentLength(f10, f6, f11, -f9 * f7, 0.0F, f8 * f7),
                f3,
                i4,
                f4,
                f5
            );
        }
    }

    private void computeTrail(Vec3d vec, Type type, int i, float f, float f2, float f3, float f4, float f5) {
        float f6 = 0.42F - f + this.trailPhase * 0.1F;
        float f7 = f2 / 43.0F / (2.7F * Math.max(0.2F, f5));

        for (int j = 0; j < 44; j++) {
            float f8 = this.trailPhase - f2 * j / 43.0F;
            float value = f8 + f;
            float f9 = f4;

            float f10 = switch (type) {
                case SPIRAL -> 0.5F + 0.42F * MathHelper.sin(f8 * 0.7F + f);
                case WEAVE -> {
                    float f11 = i == 0 ? 1.0F : -1.0F;
                    value = f11 * f8;
                    yield 0.52F + 0.38F * MathHelper.sin(value + this.trailPhase * 0.1F) * f11;
                }
                default -> {
                    f9 = f4 * (1.0F + 0.07F * MathHelper.sin(value * 2.0F + i * 2.1F));
                    yield 0.52F + 0.4F * MathHelper.cos(value - f6) + 0.03F * MathHelper.sin(value * 2.0F + i);
                }
            };
            float f12 = Math.min(j * f7, 0.35F) * 0.45F;
            this.trailXs[i][j] = (float)(vec.x + MathHelper.cos(value) * f9 - this.targetVelocity.x * f12);
            this.trailYs[i][j] = (float)(vec.y + f3 * f10 - this.targetVelocity.y * f12);
            this.trailZs[i][j] = (float)(vec.z + MathHelper.sin(value) * f9 - this.targetVelocity.z * f12);
        }
    }

    private void drawTrail(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Level level,
        float[] floats,
        float[] floats2,
        float[] floats3,
        float f,
        int i,
        float f2,
        float f3
    ) {
        for (int j = 43; j >= 0; j--) {
            int i2 = Math.max(0, j - 1);
            int i3 = Math.min(43, j + 1);
            float f4 = 1.0F / (i3 - i2);
            float f5 = (floats[i3] - floats[i2]) * f4;
            float f6 = (floats2[i3] - floats2[i2]) * f4;
            float f7 = (floats3[i3] - floats3[i2]) * f4;
            float f8 = 1.0F - j / 43.0F;
            float f9 = f * (0.16F + 0.84F * (float)Math.pow(f8, 0.72));
            float f10 = Math.min(1.0F, f8 * 1.7F) * (float)Math.pow(f8, 0.35);
            this.drawTrailPoint(
                vertexConsumer,
                matrix4f,
                level,
                j,
                floats[j],
                floats2[j],
                floats3[j],
                apparentLength(floats[j], floats2[j], floats3[j], f5, f6, f7),
                f9,
                i,
                f2 * f10,
                f3
            );
        }
    }

    private static float apparentLength(float f, float f2, float f3, float f4, float f5, float f6) {
        float value = f4 * f4 + f5 * f5 + f6 * f6;
        float f7 = Math.max(1.0E-6F, f * f + f2 * f2 + f3 * f3);
        float f8 = f4 * f + f5 * f2 + f6 * f3;
        float f9 = MathHelper.sqrt(Math.max(0.0F, value - f8 * f8 / f7));
        return Math.max(f9, MathHelper.sqrt(value) * 0.4F);
    }

    private void drawTrailPoint(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Level level,
        int i,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        int i2,
        float f6,
        float f7
    ) {
        float f8 = f4 / (SPRITE_SPACING * f5) * f6;
        boolean flag = i % 3 == 0;
        switch (level) {
            case BODY:
                if (flag) {
                    this.drawSprite(vertexConsumer, matrix4f, f, f2, f3, f5 * 4.6F, i2, 0.0F, 1.86F * f7 * f8 / 4.6F);
                }

                this.drawSprite(vertexConsumer, matrix4f, f, f2, f3, f5 * 2.6F, i2, 0.0F, 1.9F * f8 / 2.6F);
                break;
            case CORE:
                this.drawSprite(vertexConsumer, matrix4f, f, f2, f3, f5 * 1.7F, i2, 0.88F, 3.0F * f8 / 1.7F);
                break;
            case LIGHT:
                if (flag) {
                    this.drawSprite(vertexConsumer, matrix4f, f, f2, f3, f5 * 5.4F, i2, 0.0F, 0.39F * f7 * f8 / 5.4F);
                }

                this.drawSprite(vertexConsumer, matrix4f, f, f2, f3, f5 * 2.4F, i2, 0.1F, 0.18F * f8 / 2.4F);
        }
    }

    private void drawSprite(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float f2, float f3, float f4, int i, float f5, float f6
    ) {
        this.glowStripRenderer
            .sprite(vertexConsumer, matrix4f, f, f2, f3, f4, GlowStripRenderer.withAlpha(GlowStripRenderer.mix(i, -1, f5), f6));
    }

    @Environment(EnvType.CLIENT)
    private static enum Level {
        BODY,
        CORE,
        LIGHT;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        LOOP,
        SPIRAL,
        WEAVE;
    }
}
