package zelesta.topka.features.module.impl.render.targetesp;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.Random;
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
import org.joml.Vector3f;
import zelesta.topka.features.module.impl.render.TargetEsp;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class CrystalsRenderer {
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/visuals/targetesps/glow.png");
    private static final int MAX_CRYSTALS = 40;
    private static final int SIDES = 6;
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final Vector3f LIGHT_DIRECTION = new Vector3f(0.35F, 1.0F, 0.25F).normalize();
    private static final RenderPipeline PIPELINE = registerPipeline("crystal_esp", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final RenderPipeline THROUGH_PIPELINE = registerPipeline("crystal_esp_through", DepthTestFunction.NO_DEPTH_TEST);
    private static final RenderLayer LAYER = RenderLayer.of(
        "crystal_esp", RenderSetup.builder(PIPELINE).translucent().expectedBufferSize(65536).build()
    );
    private static final RenderLayer THROUGH_LAYER = RenderLayer.of(
        "crystal_esp_through", RenderSetup.builder(THROUGH_PIPELINE).translucent().expectedBufferSize(65536).build()
    );
    private final float[] orbitAngles = new float[40];
    private final float[] heightFractions = new float[40];
    private final float[] radiusJitters = new float[40];
    private final float[] verticalTilts = new float[40];
    private final float[] sideTilts = new float[40];
    private final float[] spinSpeeds = new float[40];
    private final float[] sizeScales = new float[40];
    private final float[] bobPhases = new float[40];
    private final float[] crystalPositions = new float[120];
    private final Vector3f crystalDirection = new Vector3f();
    private final Vector3f sideAxis = new Vector3f();
    private final Vector3f upAxis = new Vector3f();
    private final Vector3f topTip = new Vector3f();
    private final Vector3f bottomTip = new Vector3f();
    private final Vector3f[] crystalDirections = new Vector3f[6];
    private final Vector3f edgeA = new Vector3f();
    private final Vector3f edgeB = new Vector3f();
    private final Vector3f faceNormal = new Vector3f();
    private LivingEntity target;
    private int lastHurtTime;
    private float hitPulse;
    private float orbitAngle;
    private float animationTime;
    private long lastFrameMillis;

    public CrystalsRenderer() {
        for (int i = 0; i < 6; i++) {
            this.crystalDirections[i] = new Vector3f();
        }

        for (int j = 0; j < 40; j++) {
            Random random = new Random(j * 7919L + 31L);
            this.orbitAngles[j] = random.nextFloat() * (float) (Math.PI * 2);
            this.heightFractions[j] = 0.05F + random.nextFloat() * 0.9F;
            this.radiusJitters[j] = random.nextFloat();
            this.verticalTilts[j] = (random.nextFloat() - 0.5F) * 1.4F;
            this.sideTilts[j] = (random.nextFloat() - 0.5F) * 1.2F;
            this.spinSpeeds[j] = (random.nextBoolean() ? 1.0F : -1.0F) * (0.6F + random.nextFloat() * 1.4F);
            this.sizeScales[j] = 0.75F + random.nextFloat() * 0.5F;
            this.bobPhases[j] = random.nextFloat() * (float) (Math.PI * 2);
        }
    }

    private static RenderPipeline registerPipeline(String path, DepthTestFunction depthTestFunction) {
        return RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", path))
                .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
                .withCull(false)
                .withDepthTestFunction(depthTestFunction)
                .withDepthWrite(false)
                .withBlend(BlendFunction.TRANSLUCENT)
                .build()
        );
    }

    public void clear() {
        this.target = null;
        this.lastHurtTime = 0;
        this.hitPulse = 0.0F;
        this.lastFrameMillis = 0L;
    }

    public void render(
        MatrixStack matrices,
        Immediate immediate,
        LivingEntity livingEntity,
        int value,
        float f,
        float f2,
        float f3,
        boolean flag,
        int i,
        int i2,
        float f4,
        float deltaTicks
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && livingEntity != null && !(f4 <= 0.001F)) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            float f5 = this.lastFrameMillis == 0L ? 0.016F : MathHelper.clamp((float)(measuringTimeMs - this.lastFrameMillis) / 1000.0F, 0.001F, 0.05F);
            this.lastFrameMillis = measuringTimeMs;
            if (livingEntity != this.target) {
                this.target = livingEntity;
                this.lastHurtTime = livingEntity.hurtTime;
                this.hitPulse = 0.0F;
            }

            if (livingEntity.hurtTime > this.lastHurtTime) {
                this.hitPulse = 1.0F;
            }

            this.lastHurtTime = livingEntity.hurtTime;
            this.hitPulse = this.hitPulse * (float)Math.exp(-f5 * 3.2F);
            this.orbitAngle = (this.orbitAngle + f5 * f2 * (0.55F + this.hitPulse * 2.5F)) % 628.31854F;
            this.animationTime = (this.animationTime + f5 * f2) % 3600.0F;
            Camera camera = client.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            Vec3d lerpedPos = livingEntity.getLerpedPos(deltaTicks);
            float f6 = Math.max(0.4F, livingEntity.getHeight());
            float f7 = livingEntity.getWidth() * 0.5F + 0.25F * f3;
            float f8 = (float)(lerpedPos.x - cameraPos.x);
            float f9 = (float)(lerpedPos.y - cameraPos.y);
            float f10 = (float)(lerpedPos.z - cameraPos.z);
            int i3 = MathHelper.clamp(value, 1, 40);
            float f11 = 0.2F * f * MathHelper.clamp((float)Math.sqrt(f6 / 1.8F), 0.6F, 1.6F);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            VertexConsumer buffer = immediate.getBuffer(flag ? THROUGH_LAYER : LAYER);

            for (int j = 0; j < i3; j++) {
                float value2 = this.orbitAngle + this.orbitAngles[j];
                float f12 = f7 * (1.0F + this.radiusJitters[j] * 0.55F * f3) * (1.0F + this.hitPulse * 0.7F * f3);
                float f13 = f6 * this.heightFractions[j] + MathHelper.sin(this.animationTime * 1.6F + this.bobPhases[j]) * 0.06F;
                float f14 = MathHelper.cos(value2);
                float f15 = MathHelper.sin(value2);
                float f16 = f8 + f14 * f12;
                float f17 = f10 + f15 * f12;
                float f18 = f9 + f13;
                this.crystalPositions[j * 3] = f16;
                this.crystalPositions[j * 3 + 1] = f18;
                this.crystalPositions[j * 3 + 2] = f17;
                this.crystalDirection
                    .set(f14 - f15 * this.sideTilts[j], this.verticalTilts[j], f15 + f14 * this.sideTilts[j])
                    .normalize();
                this.sideAxis.set(this.crystalDirection.y, -this.crystalDirection.x, 0.0F);
                if (this.sideAxis.lengthSquared() < 1.0E-4F) {
                    this.sideAxis.set(1.0F, 0.0F, 0.0F);
                }

                this.sideAxis.normalize();
                this.crystalDirection.cross(this.sideAxis, this.upAxis).normalize();
                float value3 = this.animationTime * this.spinSpeeds[j] * 1.8F + this.orbitAngles[j];
                float f19 = MathHelper.cos(value3);
                float f20 = MathHelper.sin(value3);
                float f21 = f11 * (1.0F - this.hitPulse * 0.25F);
                float f22 = this.sizeScales[j] * f21;
                float f23 = 0.34F * f21;
                this.topTip.set(this.crystalDirection).mul(f22).add(f16, f18, f17);
                this.bottomTip.set(this.crystalDirection).mul(-f22 * 0.55F).add(f16, f18, f17);

                for (int k = 0; k < 6; k++) {
                    float value4 = k * (float) (Math.PI * 2) / 6.0F;
                    float f24 = MathHelper.cos(value4) * f19 - MathHelper.sin(value4) * f20;
                    float f25 = MathHelper.sin(value4) * f19 + MathHelper.cos(value4) * f20;
                    this.crystalDirections[k]
                        .set(this.sideAxis)
                        .mul(f24 * f23)
                        .add(this.upAxis.x * f25 * f23, this.upAxis.y * f25 * f23, this.upAxis.z * f25 * f23)
                        .add(f16, f18, f17);
                }

                float f26 = (float)j / i3;
                int i4 = ColorUtil.interpolateColor(i, i2, f26 * 0.4F);
                int i5 = ColorUtil.interpolateColor(i, i2, 0.5F + f26 * 0.3F);
                int i6 = ColorUtil.interpolateColor(i, i2, 0.85F);
                float f27 = f4 * 0.88F;

                for (int l = 0; l < 6; l++) {
                    Vector3f vector3f = this.crystalDirections[l];
                    Vector3f vector3f10 = this.crystalDirections[(l + 1) % 6];
                    this.drawFace(buffer, positionMatrix, this.topTip, vector3f, vector3f10, i4, i5, f27);
                    this.drawFace(buffer, positionMatrix, this.bottomTip, vector3f10, vector3f, i6, i5, f27);
                }
            }

            float f28 = (float)Math.cos(Math.toRadians(camera.getYaw()));
            float f29 = (float)Math.sin(Math.toRadians(camera.getYaw()));
            float radians = (float)Math.toRadians(camera.getPitch());
            float f30 = -f29 * (float)Math.sin(radians);
            float f31 = (float)Math.cos(radians);
            float f32 = f28 * (float)Math.sin(radians);
            VertexConsumer vertexConsumer = immediate.getBuffer(TargetEsp.ROMB_ESP.apply(GLOW_TEXTURE));

            for (int m = 0; m < i3; m++) {
                float f33 = this.crystalPositions[m * 3];
                float f34 = this.crystalPositions[m * 3 + 1];
                float f35 = this.crystalPositions[m * 3 + 2];
                float f36 = 0.75F + 0.25F * MathHelper.sin(this.animationTime * 4.0F + this.bobPhases[m] * 3.0F);
                int argb = ColorUtil.replAlpha(ColorUtil.interpolateColor(i, i2, (float)m / i3), f4 * 0.32F * f36);
                int argb2 = ColorUtil.replAlpha(ColorUtil.interpolateColor(-1, i, 0.35F), f4 * 0.5F * f36);
                drawGlow(vertexConsumer, positionMatrix, f33, f34, f35, f11 * 1.7F, f28, f29, f30, f31, f32, argb);
                drawGlow(vertexConsumer, positionMatrix, f33, f34, f35, f11 * 0.45F, f28, f29, f30, f31, f32, argb2);
            }
        }
    }

    private void drawFace(VertexConsumer vertexConsumer, Matrix4f matrix, Vector3f vector3f, Vector3f vector3f10, Vector3f vector3f11, int i, int i2, float f) {
        vector3f10.sub(vector3f, this.edgeA);
        vector3f11.sub(vector3f, this.edgeB);
        this.edgeA.cross(this.edgeB, this.faceNormal);
        if (!(this.faceNormal.lengthSquared() < 1.0E-10F)) {
            this.faceNormal.normalize();
            float f2 = -(vector3f.x + vector3f10.x + vector3f11.x) / 3.0F;
            float f3 = -(vector3f.y + vector3f10.y + vector3f11.y) / 3.0F;
            float f4 = -(vector3f.z + vector3f10.z + vector3f11.z) / 3.0F;
            float f5 = (float)Math.sqrt(f2 * f2 + f3 * f3 + f4 * f4);
            float f6 = f5 > 1.0E-4F
                ? Math.abs(this.faceNormal.x * f2 + this.faceNormal.y * f3 + this.faceNormal.z * f4) / f5
                : 1.0F;
            float f7 = 0.5F + 0.5F * Math.abs(this.faceNormal.dot(LIGHT_DIRECTION));
            float f8 = (1.0F - f6) * (1.0F - f6) * 0.75F;
            float f9 = (float)Math.pow(Math.abs(this.faceNormal.dot(LIGHT_DIRECTION)), 12.0) * 0.6F;
            int argb = shadeColor(i, f7, f8 + f9, f);
            int argb2 = shadeColor(i2, f7 * 0.9F, f8, f * 0.92F);
            vertexConsumer.vertex(matrix, vector3f.x, vector3f.y, vector3f.z).color(argb);
            vertexConsumer.vertex(matrix, vector3f10.x, vector3f10.y, vector3f10.z).color(argb2);
            vertexConsumer.vertex(matrix, vector3f11.x, vector3f11.y, vector3f11.z).color(argb2);
        }
    }

    private static int shadeColor(int i, float f, float f2, float value) {
        float value2 = (i >> 16 & 0xFF) / 255.0F * f + f2;
        float value3 = (i >> 8 & 0xFF) / 255.0F * f + f2;
        float value4 = (i & 0xFF) / 255.0F * f + f2;
        int i2 = (int)(MathHelper.clamp(value2, 0.0F, 1.0F) * 255.0F);
        int i3 = (int)(MathHelper.clamp(value3, 0.0F, 1.0F) * 255.0F);
        int i4 = (int)(MathHelper.clamp(value4, 0.0F, 1.0F) * 255.0F);
        int i5 = (int)(MathHelper.clamp(value, 0.0F, 1.0F) * 255.0F);
        return i5 << 24 | i2 << 16 | i3 << 8 | i4;
    }

    private static void drawGlow(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        int argb
    ) {
        vertexConsumer.vertex(matrix, f - f5 * f4 - f7 * f4, f2 - f8 * f4, f3 - f6 * f4 - f9 * f4)
            .texture(0.0F, 0.0F)
            .color(argb);
        vertexConsumer.vertex(matrix, f - f5 * f4 + f7 * f4, f2 + f8 * f4, f3 - f6 * f4 + f9 * f4)
            .texture(0.0F, 1.0F)
            .color(argb);
        vertexConsumer.vertex(matrix, f + f5 * f4 + f7 * f4, f2 + f8 * f4, f3 + f6 * f4 + f9 * f4)
            .texture(1.0F, 1.0F)
            .color(argb);
        vertexConsumer.vertex(matrix, f + f5 * f4 - f7 * f4, f2 - f8 * f4, f3 + f6 * f4 - f9 * f4)
            .texture(1.0F, 0.0F)
            .color(argb);
    }
}
