package zelesta.topka.features.module.impl.render.hats;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.render.Emotes;
import zelesta.topka.features.module.impl.render.Hats;
import zelesta.topka.features.module.impl.render.Wings;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.HandPatternRenderer;

@Environment(EnvType.CLIENT)
public class HatRenderer {
    private static final Map<Integer, Float> SMOOTHED_YAWS = new ConcurrentHashMap<>();
    private static final Map<Integer, Float> SMOOTHED_PITCHES = new ConcurrentHashMap<>();
    private static long lastFrameNanos = 0L;
    private static final double HEAD_PIVOT_DROP = 0.22;
    private static final float FLOAT_NEG_45_0 = -45.0F;
    private static final BufferAllocator TRIANGLE_ALLOCATOR = new BufferAllocator(262144);
    private static final BufferAllocator LINE_ALLOCATOR = new BufferAllocator(131072);
    private static final BufferAllocator SOLID_ALLOCATOR = new BufferAllocator(131072);
    public static final RenderPipeline HAT_TRIANGLES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/hat_triangles"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    public static final RenderPipeline HAT_SOLID_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/hat_solid"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .build()
    );
    public static final RenderPipeline HAT_LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/hat_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    public static final RenderLayer HAT_TRIANGLES_LAYER = RenderLayer.of(
        "client_hat_triangles", RenderSetup.builder(HAT_TRIANGLES_PIPELINE).expectedBufferSize(65536).build()
    );
    public static final RenderLayer HAT_SOLID_LAYER = RenderLayer.of(
        "client_hat_solid", RenderSetup.builder(HAT_SOLID_PIPELINE).expectedBufferSize(65536).build()
    );
    public static final RenderLayer HAT_LINES_LAYER = RenderLayer.of(
        "client_hat_lines", RenderSetup.builder(HAT_LINES_PIPELINE).expectedBufferSize(65536).build()
    );

    public static void clearSmoothed() {
        SMOOTHED_YAWS.clear();
        SMOOTHED_PITCHES.clear();
        lastFrameNanos = 0L;
    }

    public static void render(EventRender3D event, Hats hats) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && hats.isEnabled() && !Emotes.isPlaying()) {
            Camera camera = client.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            float tickDelta = event.getTickDelta();
            long nanoTime = System.nanoTime();
            float f = lastFrameNanos == 0L ? 0.016F : MathHelper.clamp((float)(nanoTime - lastFrameNanos) / 1.0E9F, 0.001F, 0.08F);
            lastFrameNanos = nanoTime;
            float delta = 1.0F - (float)Math.exp(-18.0F * f);
            float f2 = (float)(System.currentTimeMillis() % 1000000L) / 1000.0F;
            List<AbstractClientPlayerEntity> players = client.world.getPlayers();
            Immediate immediate = VertexConsumerProvider.immediate(TRIANGLE_ALLOCATOR);
            Immediate immediate2 = VertexConsumerProvider.immediate(LINE_ALLOCATOR);
            Immediate immediate3 = VertexConsumerProvider.immediate(SOLID_ALLOCATOR);
            Object vertexConsumer = hats.isTextured()
                ? new HatMeshConsumer(immediate.getBuffer(HandPatternRenderer.UNTEXTURED_LAYER), hats.patternCode())
                : immediate.getBuffer(HAT_TRIANGLES_LAYER);
            VertexConsumer buffer = immediate3.getBuffer(HAT_SOLID_LAYER);
            VertexConsumer lineConsumer = immediate2.getBuffer(HAT_LINES_LAYER);
            int primaryColor = hats.getPrimaryColor();
            int secondaryColor = hats.getSecondaryColor();
            float x = hats.scale.getValue();
            float heightOffset = hats.heightOffset.getValue();
            boolean flag = !hats.isTextured();
            String mode = hats.mode.getValue();

            for (AbstractClientPlayerEntity player : players) {
                if (hats.appliesTo(player)) {
                    double x2 = MathHelper.lerp((double)tickDelta, player.lastRenderX, player.getX()) - cameraPos.x;
                    double y = Speed.tpAuraRenderY(player, MathHelper.lerp((double)tickDelta, player.lastRenderY, player.getY())) - cameraPos.y;
                    double z = MathHelper.lerp((double)tickDelta, player.lastRenderZ, player.getZ()) - cameraPos.z;
                    float end = MathHelper.lerpAngleDegrees(tickDelta, player.lastHeadYaw, player.headYaw);
                    float pitch = player.getPitch(tickDelta);
                    Float start = SMOOTHED_YAWS.get(player.getId());
                    Float start2 = SMOOTHED_PITCHES.get(player.getId());
                    float f4;
                    if (start != null && !Float.isNaN(start) && !(Math.abs(MathHelper.wrapDegrees(end - start)) > 90.0F)) {
                        f4 = MathHelper.lerpAngleDegrees(delta, start, end);
                    } else {
                        f4 = end;
                    }

                    float f5;
                    if (start2 != null && !Float.isNaN(start2) && !(Math.abs(pitch - start2) > 60.0F)) {
                        f5 = MathHelper.lerp(delta, start2, pitch);
                    } else {
                        f5 = pitch;
                    }

                    SMOOTHED_YAWS.put(player.getId(), f4);
                    SMOOTHED_PITCHES.put(player.getId(), f5);
                    float leaningPitch = player.getLeaningPitch(tickDelta);
                    boolean flag2 = mode.equals("China");
                    float deg = flag2 && !hats.chinaFollowPitch.getValue() ? 0.0F : f5;
                    MatrixStack matrixStack = event.getMatrixStack();
                    matrixStack.push();
                    if (!player.isGliding() && !(leaningPitch > 0.0F)) {
                        matrixStack.translate(x2, y + player.getEyeHeight(player.getPose()) - 0.22, z);
                        matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-f4));
                        matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
                    } else {
                        float f6 = MathHelper.lerpAngleDegrees(tickDelta, player.lastBodyYaw, player.bodyYaw);
                        matrixStack.translate(x2, y, z);
                        Wings.applyBodyRotation(matrixStack, player, f6, tickDelta);
                        matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
                        matrixStack.translate(0.0, player.getEyeHeight(EntityPose.STANDING) - 0.22, 0.0);
                        matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.wrapDegrees(f4 - f6)));
                        float deg2 = player.isGliding() ? -45.0F : MathHelper.lerp(leaningPitch, deg, player.isTouchingWater() ? -45.0F : deg);
                        matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg2));
                    }

                    matrixStack.translate(0.0, 0.44 + heightOffset, 0.0);
                    matrixStack.scale(x, x, x);
                    Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                    HatMesh hatCanvas = new HatMesh((VertexConsumer)vertexConsumer, lineConsumer, positionMatrix);
                    switch (mode) {
                        case "TopHat" -> drawTopHat(positionMatrix, (VertexConsumer)vertexConsumer, primaryColor, secondaryColor, flag);
                        case "Ears" -> CatHatRenderer.render(hatCanvas.with(positionMatrix, buffer), CatHatColor.byLabel(hats.catColor.getValue()), f2, player);
                        case "China" -> {
                            float chinaOpacity = hats.chinaOpacity.getValue();
                            boolean flag3 = !hats.isTextured() && chinaOpacity >= 0.99F;
                            drawChinaHat(
                                positionMatrix,
                                (VertexConsumer)(flag3 ? buffer : vertexConsumer),
                                (VertexConsumer)vertexConsumer,
                                primaryColor,
                                hats.getChinaSecondaryColor(),
                                hats.colorMode.is("Rainbow"),
                                hats.rainbowSpeed.getValue(),
                                hats.chinaRadius.getValue(),
                                hats.chinaHeight.getValue(),
                                chinaOpacity,
                                hats.chinaSpin.getValue(),
                                hats.chinaRimGlow.getValue(),
                                f2,
                                flag
                            );
                        }
                        case "Crown" -> CrownRenderer.render(hatCanvas, primaryColor, secondaryColor);
                        case "Horns" -> drawHorns(positionMatrix, (VertexConsumer)vertexConsumer, primaryColor, secondaryColor);
                        case "Witch" -> drawWitchHat(positionMatrix, (VertexConsumer)vertexConsumer, primaryColor, secondaryColor, flag);
                    }

                    matrixStack.pop();
                }
            }

            immediate3.draw();
            immediate.draw();
            immediate2.draw();
        }
    }

    private static void drawChinaHat(
        Matrix4f matrix,
        VertexConsumer vertexConsumer,
        VertexConsumer vertexConsumer2,
        int i,
        int i2,
        boolean flag,
        float f,
        float f2,
        float y,
        float f3,
        float f4,
        boolean flag2,
        float f5,
        boolean flag3
    ) {
        int s = 128;
        int i3 = MathHelper.clamp(Math.round(f3 * 255.0F), 0, 255);
        float f6 = f5 * f4 * 2.0F;
        int i4 = flag ? ColorUtil.getGlobalRainbow(f, 0L) : ColorUtil.interpolateColor(i, i2, 0.35F);
        int argb = i3 << 24 | i4 & 16777215;
        float f7 = f2 + 0.032F;

        for (int j = 0; j < s; j++) {
            float f8 = (float)j / s;
            float f9 = (float)(j + 1) / s;
            float value = f8 * (float) (Math.PI * 2);
            float value2 = f9 * (float) (Math.PI * 2);
            float f10 = MathHelper.cos(value);
            float f11 = MathHelper.sin(value);
            float f12 = MathHelper.cos(value2);
            float f13 = MathHelper.sin(value2);
            float x = f10 * f2;
            float z = f11 * f2;
            float x2 = f12 * f2;
            float z2 = f13 * f2;
            int i5;
            int i6;
            if (flag) {
                float f14 = (f8 + f5 * f * 0.35F) % 1.0F;
                float f15 = (f9 + f5 * f * 0.35F) % 1.0F;
                i5 = Color.HSBtoRGB(f14, 0.78F, 1.0F);
                i6 = Color.HSBtoRGB(f15, 0.78F, 1.0F);
            } else {
                float f16 = 0.5F + 0.5F * MathHelper.sin(value + f6);
                float f17 = 0.5F + 0.5F * MathHelper.sin(value2 + f6);
                i5 = ColorUtil.multDark(ColorUtil.interpolateColor(i, i2, f16), 0.88F);
                i6 = ColorUtil.multDark(ColorUtil.interpolateColor(i, i2, f17), 0.88F);
            }

            int argb2 = i3 << 24 | i5 & 16777215;
            int argb3 = i3 << 24 | i6 & 16777215;
            vertexConsumer.vertex(matrix, 0.0F, y, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, x, 0.0F, z).color(argb2);
            vertexConsumer.vertex(matrix, x2, 0.0F, z2).color(argb3);
            if (flag3 && flag2) {
                float x3 = f10 * f7;
                float z3 = f11 * f7;
                float x4 = f12 * f7;
                float z4 = f13 * f7;
                int i7 = MathHelper.clamp(Math.round(i3 * 0.45F), 0, 255);
                int argb4 = i7 << 24 | i5 & 16777215;
                int argb5 = i7 << 24 | i6 & 16777215;
                int argb6 = i5 & 16777215;
                int argb7 = i6 & 16777215;
                vertexConsumer2.vertex(matrix, x, 0.0F, z).color(argb4);
                vertexConsumer2.vertex(matrix, x3, -0.008F, z3).color(argb6);
                vertexConsumer2.vertex(matrix, x4, -0.008F, z4).color(argb7);
                vertexConsumer2.vertex(matrix, x, 0.0F, z).color(argb4);
                vertexConsumer2.vertex(matrix, x4, -0.008F, z4).color(argb7);
                vertexConsumer2.vertex(matrix, x2, 0.0F, z2).color(argb5);
            }
        }
    }

    private static void drawHorns(Matrix4f matrix4f, VertexConsumer vertexConsumer, int i, int i2) {
        drawHorn(matrix4f, vertexConsumer, 1.0F, i, i2);
        drawHorn(matrix4f, vertexConsumer, -1.0F, i, i2);
    }

    private static void drawHorn(Matrix4f matrix, VertexConsumer vertexConsumer, float f, int i, int i2) {
        float[][] floats = new float[][]{
            {f * 0.22F, 0.05F, 0.05F, 0.08F},
            {f * 0.29F, 0.14F, 0.0F, 0.065F},
            {f * 0.36F, 0.24F, -0.09F, 0.045F},
            {f * 0.44F, 0.32F, -0.22F, 0.005F}
        };

        for (int j = 0; j < floats.length - 1; j++) {
            float[] floats2 = floats[j];
            float[] floats3 = floats[j + 1];
            int argb = lerpArgb(i, i2, j / 3.0F);
            int argb2 = lerpArgb(i, i2, (j + 1) / 3.0F);
            int b = 12;

            for (int k = 0; k < b; k++) {
                float f2 = (float)(k * 2 * Math.PI / b);
                float f3 = (float)((k + 1) * 2 * Math.PI / b);
                float f4 = (float)Math.cos(f2) * floats2[3];
                float f5 = (float)Math.sin(f2) * floats2[3];
                float f6 = (float)Math.cos(f3) * floats2[3];
                float f7 = (float)Math.sin(f3) * floats2[3];
                float f8 = (float)Math.cos(f2) * floats3[3];
                float f9 = (float)Math.sin(f2) * floats3[3];
                float f10 = (float)Math.cos(f3) * floats3[3];
                float f11 = (float)Math.sin(f3) * floats3[3];
                vertexConsumer.vertex(matrix, floats2[0] + f4, floats2[1] + f5, floats2[2]).color(argb);
                vertexConsumer.vertex(matrix, floats2[0] + f6, floats2[1] + f7, floats2[2]).color(argb);
                vertexConsumer.vertex(matrix, floats3[0] + f10, floats3[1] + f11, floats3[2]).color(argb2);
                vertexConsumer.vertex(matrix, floats2[0] + f4, floats2[1] + f5, floats2[2]).color(argb);
                vertexConsumer.vertex(matrix, floats3[0] + f10, floats3[1] + f11, floats3[2]).color(argb2);
                vertexConsumer.vertex(matrix, floats3[0] + f8, floats3[1] + f9, floats3[2]).color(argb2);
            }
        }
    }

    private static void drawTopHat(Matrix4f matrix, VertexConsumer vertexConsumer, int argb, int argb2, boolean flag) {
        int b = 72;
        float f = 0.55F;
        float f2 = 0.35F;
        float y = 0.38F;
        float y2 = 0.08F;
        int argb3 = ColorUtil.multDark(argb, 0.58F);

        for (int i = 0; i < b; i++) {
            float f3 = (float)(i * 2 * Math.PI / b);
            float f4 = (float)((i + 1) * 2 * Math.PI / b);
            float f5 = (float)Math.cos(f3);
            float f6 = (float)Math.sin(f3);
            float f7 = (float)Math.cos(f4);
            float f8 = (float)Math.sin(f4);
            float x = f5 * f;
            float z = f6 * f;
            float x2 = f7 * f;
            float z2 = f8 * f;
            vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, x, 0.0F, z).color(argb);
            vertexConsumer.vertex(matrix, x2, 0.0F, z2).color(argb);
            if (flag) {
                vertexConsumer.vertex(matrix, 0.0F, -0.003F, 0.0F).color(argb3);
                vertexConsumer.vertex(matrix, x2, -0.003F, z2).color(argb3);
                vertexConsumer.vertex(matrix, x, -0.003F, z).color(argb3);
                float x3 = f5 * (f + 0.01F);
                float z3 = f6 * (f + 0.01F);
                float x4 = f7 * (f + 0.01F);
                float z4 = f8 * (f + 0.01F);
                int argb4 = argb & 16777215;
                vertexConsumer.vertex(matrix, x, 5.0E-4F, z).color(argb);
                vertexConsumer.vertex(matrix, x3, 5.0E-4F, z3).color(argb4);
                vertexConsumer.vertex(matrix, x4, 5.0E-4F, z4).color(argb4);
                vertexConsumer.vertex(matrix, x, 5.0E-4F, z).color(argb);
                vertexConsumer.vertex(matrix, x4, 5.0E-4F, z4).color(argb4);
                vertexConsumer.vertex(matrix, x2, 5.0E-4F, z2).color(argb);
            }
        }

        for (int j = 0; j < b; j++) {
            float f9 = (float)(j * 2 * Math.PI / b);
            float f10 = (float)((j + 1) * 2 * Math.PI / b);
            float x5 = (float)Math.cos(f9) * f2;
            float z5 = (float)Math.sin(f9) * f2;
            float x6 = (float)Math.cos(f10) * f2;
            float z6 = (float)Math.sin(f10) * f2;
            vertexConsumer.vertex(matrix, x5, 0.0F, z5).color(argb2);
            vertexConsumer.vertex(matrix, x6, 0.0F, z6).color(argb2);
            vertexConsumer.vertex(matrix, x6, y2, z6).color(argb2);
            vertexConsumer.vertex(matrix, x5, 0.0F, z5).color(argb2);
            vertexConsumer.vertex(matrix, x6, y2, z6).color(argb2);
            vertexConsumer.vertex(matrix, x5, y2, z5).color(argb2);
            vertexConsumer.vertex(matrix, x5, y2, z5).color(argb);
            vertexConsumer.vertex(matrix, x6, y2, z6).color(argb);
            vertexConsumer.vertex(matrix, x6, y, z6).color(argb);
            vertexConsumer.vertex(matrix, x5, y2, z5).color(argb);
            vertexConsumer.vertex(matrix, x6, y, z6).color(argb);
            vertexConsumer.vertex(matrix, x5, y, z5).color(argb);
            vertexConsumer.vertex(matrix, 0.0F, y, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, x5, y, z5).color(argb);
            vertexConsumer.vertex(matrix, x6, y, z6).color(argb);
        }
    }

    private static void drawWitchHat(Matrix4f matrix, VertexConsumer vertexConsumer, int argb, int argb2, boolean flag) {
        int b = 72;
        float f = 0.68F;
        float f2 = 0.34F;
        float x = 0.0F;
        float y = 0.48F;
        float z = -0.16F;
        int argb3 = ColorUtil.multDark(argb, 0.58F);

        for (int i = 0; i < b; i++) {
            float f3 = (float)(i * 2 * Math.PI / b);
            float f4 = (float)((i + 1) * 2 * Math.PI / b);
            float f5 = (float)Math.cos(f3);
            float f6 = (float)Math.sin(f3);
            float f7 = (float)Math.cos(f4);
            float f8 = (float)Math.sin(f4);
            float x2 = f5 * f;
            float z2 = f6 * f;
            float x3 = f7 * f;
            float z3 = f8 * f;
            vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, x2, 0.0F, z2).color(argb);
            vertexConsumer.vertex(matrix, x3, 0.0F, z3).color(argb);
            if (flag) {
                vertexConsumer.vertex(matrix, 0.0F, -0.003F, 0.0F).color(argb3);
                vertexConsumer.vertex(matrix, x3, -0.003F, z3).color(argb3);
                vertexConsumer.vertex(matrix, x2, -0.003F, z2).color(argb3);
                float x4 = f5 * (f + 0.01F);
                float z4 = f6 * (f + 0.01F);
                float x5 = f7 * (f + 0.01F);
                float z5 = f8 * (f + 0.01F);
                int argb4 = argb & 16777215;
                vertexConsumer.vertex(matrix, x2, 5.0E-4F, z2).color(argb);
                vertexConsumer.vertex(matrix, x4, 5.0E-4F, z4).color(argb4);
                vertexConsumer.vertex(matrix, x5, 5.0E-4F, z5).color(argb4);
                vertexConsumer.vertex(matrix, x2, 5.0E-4F, z2).color(argb);
                vertexConsumer.vertex(matrix, x5, 5.0E-4F, z5).color(argb4);
                vertexConsumer.vertex(matrix, x3, 5.0E-4F, z3).color(argb);
            }
        }

        for (int j = 0; j < b; j++) {
            float f9 = (float)(j * 2 * Math.PI / b);
            float f10 = (float)((j + 1) * 2 * Math.PI / b);
            float x6 = (float)Math.cos(f9) * f2;
            float z6 = (float)Math.sin(f9) * f2;
            float x7 = (float)Math.cos(f10) * f2;
            float z7 = (float)Math.sin(f10) * f2;
            vertexConsumer.vertex(matrix, x6, 0.0F, z6).color(argb2);
            vertexConsumer.vertex(matrix, x7, 0.0F, z7).color(argb2);
            vertexConsumer.vertex(matrix, x7, 0.06F, z7).color(argb2);
            vertexConsumer.vertex(matrix, x6, 0.0F, z6).color(argb2);
            vertexConsumer.vertex(matrix, x7, 0.06F, z7).color(argb2);
            vertexConsumer.vertex(matrix, x6, 0.06F, z6).color(argb2);
            vertexConsumer.vertex(matrix, x6, 0.06F, z6).color(argb);
            vertexConsumer.vertex(matrix, x7, 0.06F, z7).color(argb);
            vertexConsumer.vertex(matrix, x, y, z).color(argb);
        }
    }

    private static int lerpArgb(int i, int i2, float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        int i3 = i >> 24 & 0xFF;
        int i4 = i >> 16 & 0xFF;
        int i5 = i >> 8 & 0xFF;
        int i6 = i & 0xFF;
        int i7 = i2 >> 24 & 0xFF;
        int i8 = i2 >> 16 & 0xFF;
        int i9 = i2 >> 8 & 0xFF;
        int i10 = i2 & 0xFF;
        int i11 = (int)(i3 + (i7 - i3) * value);
        int i12 = (int)(i4 + (i8 - i4) * value);
        int i13 = (int)(i5 + (i9 - i5) * value);
        int i14 = (int)(i6 + (i10 - i6) * value);
        return i11 << 24 | i12 << 16 | i13 << 8 | i14;
    }
}
