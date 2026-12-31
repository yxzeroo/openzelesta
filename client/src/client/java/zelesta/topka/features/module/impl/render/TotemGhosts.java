package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.manager.event_impl.EventRender3D;

@Environment(EnvType.CLIENT)
final class TotemGhosts {
    private static final float[][] PART_BOXES = new float[][]{
        {-0.25F, 1.5F, -0.25F, 0.25F, 2.0F, 0.25F},
        {-0.25F, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F},
        {0.25F, 0.75F, -0.125F, 0.5F, 1.5F, 0.125F},
        {-0.5F, 0.75F, -0.125F, -0.25F, 1.5F, 0.125F},
        {0.0F, 0.0F, -0.125F, 0.25F, 0.75F, 0.125F},
        {-0.25F, 0.0F, -0.125F, 0.0F, 0.75F, 0.125F}
    };
    private static final float[][] PART_PIVOTS = new float[][]{
        {0.0F, 1.5F, 0.0F}, {0.0F, 0.75F, 0.0F}, {0.375F, 1.4F, 0.0F}, {-0.375F, 1.4F, 0.0F}, {0.125F, 0.75F, 0.0F}, {-0.125F, 0.75F, 0.0F}
    };
    private static final int PART_COUNT = PART_BOXES.length;
    private static final int[][] BOX_FACES = new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
    private static final int[][] BOX_EDGES = new int[][]{
        {0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };
    private static final float[][] WING_OUTLINE = new float[][]{
        {0.1F, 0.55F}, {0.45F, 0.78F}, {0.8F, 0.55F}, {1.05F, 0.1F}, {1.1F, -0.35F}, {0.85F, -0.75F}, {0.45F, -0.85F}, {0.15F, -0.45F}
    };
    private static final Identifier PARTICLES_TEXTURE_1 = Identifier.of("client", "textures/visuals/particles_1.png");
    private static final Identifier PARTICLES_TEXTURE_2 = Identifier.of("client", "textures/visuals/particles_2.png");
    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "totem_ghost_fill"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer FILL_LAYER = RenderLayer.of(
        "totem_ghost_fill", RenderSetup.builder(FILL_PIPELINE).translucent().expectedBufferSize(4096).build()
    );
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "totem_ghost_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer LINE_LAYER = RenderLayer.of(
        "totem_ghost_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "totem_ghost_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer BIG_GLOW_LAYER = RenderLayer.of(
        "totem_ghost_glow_big",
        RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", PARTICLES_TEXTURE_1).translucent().expectedBufferSize(1024).build()
    );
    private static final RenderLayer SMALL_GLOW_LAYER = RenderLayer.of(
        "totem_ghost_glow_small",
        RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", PARTICLES_TEXTURE_2).translucent().expectedBufferSize(1024).build()
    );
    private final List<Ghost> ghosts = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private final BufferAllocator glowBufferAllocator = new BufferAllocator(8192);

    void clear() {
        this.ghosts.clear();
    }

    boolean isEmpty() {
        return this.ghosts.isEmpty();
    }

    void spawn(Entity entity) {
        if (entity != null) {
            Ghost helper = new Ghost(entity.getEntityPos(), entity.getYaw());
            if (entity instanceof LivingEntity entity2) {
                helper.bodyYaw = entity2.getBodyYaw();
                helper.headYawDeg = MathHelper.clamp(MathHelper.wrapDegrees(entity2.getHeadYaw() - entity2.getBodyYaw()), -75.0F, 75.0F);
                float animationProgress = entity2.limbAnimator.getAnimationProgress();
                float f = Math.min(entity2.limbAnimator.getSpeed(), 1.0F);
                helper.partPitchDeg[0] = entity2.getPitch();
                helper.partPitchDeg[2] = (float)Math.toDegrees(MathHelper.cos(animationProgress * 0.6662F + (float) Math.PI) * 2.0F * f * 0.5F);
                helper.partPitchDeg[3] = (float)Math.toDegrees(MathHelper.cos(animationProgress * 0.6662F) * 2.0F * f * 0.5F);
                helper.partPitchDeg[4] = (float)Math.toDegrees(MathHelper.cos(animationProgress * 0.6662F) * 1.4F * f);
                helper.partPitchDeg[5] = (float)Math.toDegrees(MathHelper.cos(animationProgress * 0.6662F + (float) Math.PI) * 1.4F * f);
            } else {
                helper.bodyYaw = entity.getYaw();
            }

            this.ghosts.add(helper);
        }
    }

    void render(EventRender3D event, boolean flag, float f, float f2, int i) {
        if (!this.ghosts.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            long l = Math.max(1L, (long)(f2 * 1000.0F));
            int red = i >> 16 & 0xFF;
            int green = i >> 8 & 0xFF;
            int blue = i & 0xFF;
            MatrixStack matrixStack = event.getMatrixStack();
            Vec3d cameraPos = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
            Iterator<Ghost> iterator = this.ghosts.iterator();

            while (iterator.hasNext()) {
                Ghost helper = iterator.next();
                float f3 = (float)(currentTimeMillis - helper.start) / (float)l;
                if (f3 >= 1.0F) {
                    iterator.remove();
                } else {
                    float f4 = 1.0F - (1.0F - f3) * (1.0F - f3) * (1.0F - f3);
                    float f5 = Math.min(f3 * 8.0F, 1.0F);
                    float f6 = f3 > 0.55F ? 1.0F - (f3 - 0.55F) / 0.45F : 1.0F;
                    helper.alphaValue = f5 * f6;
                    double x = helper.x - cameraPos.x;
                    double y = helper.y - cameraPos.y + f4 * f;
                    double z = helper.z - cameraPos.z;
                    matrixStack.push();
                    matrixStack.translate(x, y, z);
                    matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-helper.bodyYaw + f3 * 40.0F));

                    for (int j = 0; j < PART_COUNT; j++) {
                        float deg = helper.partPitchDeg[j];
                        float f7 = j == 0 ? helper.headYawDeg : 0.0F;
                        if (deg == 0.0F && f7 == 0.0F) {
                            helper.partMatrices[j].set(matrixStack.peek().getPositionMatrix());
                        } else {
                            float[] floats = PART_PIVOTS[j];
                            matrixStack.push();
                            matrixStack.translate(floats[0], floats[1], floats[2]);
                            if (f7 != 0.0F) {
                                matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-f7));
                            }

                            if (deg != 0.0F) {
                                matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
                            }

                            matrixStack.translate(-floats[0], -floats[1], -floats[2]);
                            helper.partMatrices[j].set(matrixStack.peek().getPositionMatrix());
                            matrixStack.pop();
                        }
                    }

                    matrixStack.pop();
                    matrixStack.push();
                    matrixStack.translate(x, y + 1.1, z);
                    matrixStack.multiply(MinecraftClient.getInstance().gameRenderer.getCamera().getRotation());
                    helper.glowMatrix.set(matrixStack.peek().getPositionMatrix());
                    matrixStack.pop();
                }
            }

            if (!this.ghosts.isEmpty()) {
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                VertexConsumer buffer = immediate.getBuffer(FILL_LAYER);

                for (Ghost ghost : this.ghosts) {
                    int alpha = (int)(ghost.alphaValue * 0.25F * 255.0F);
                    if (alpha > 0) {
                        for (int k = 0; k < PART_COUNT; k++) {
                            addBoxFaces(buffer, ghost.partMatrices[k], PART_BOXES[k], red, green, blue, alpha);
                        }
                    }
                }

                buffer = immediate.getBuffer(LINE_LAYER);

                for (Ghost helper3 : this.ghosts) {
                    int alpha2 = (int)(helper3.alphaValue * 0.45F * 255.0F);
                    if (alpha2 > 0) {
                        for (int m = 0; m < PART_COUNT; m++) {
                            addBoxEdges(buffer, helper3.partMatrices[m], PART_BOXES[m], red, green, blue, alpha2);
                        }
                    }
                }

                if (flag) {
                    VertexConsumer vertexConsumer = immediate.getBuffer(FILL_LAYER);
                    Immediate immediate2 = VertexConsumerProvider.immediate(this.glowBufferAllocator);
                    VertexConsumer buffer3 = immediate2.getBuffer(LINE_LAYER);

                    for (Ghost helper4 : this.ghosts) {
                        float f8 = (float)(currentTimeMillis - helper4.start) / (float)l;
                        int alpha3 = (int)(helper4.alphaValue * 255.0F);
                        if (alpha3 > 0) {
                            this.renderWings(matrixStack, cameraPos, helper4, f8, f, vertexConsumer, buffer3, red, green, blue, alpha3);
                        }
                    }

                    immediate2.draw();
                }

                buffer = immediate.getBuffer(BIG_GLOW_LAYER);

                for (Ghost helper5 : this.ghosts) {
                    addGlowQuad(buffer, helper5.glowMatrix, red, green, blue, (int)(110.0F * helper5.alphaValue), 1.5F);
                }

                buffer = immediate.getBuffer(SMALL_GLOW_LAYER);

                for (Ghost helper6 : this.ghosts) {
                    addGlowQuad(buffer, helper6.glowMatrix, red, green, blue, (int)(160.0F * helper6.alphaValue), 0.7F);
                }

                immediate.draw();
            }
        }
    }

    private void renderWings(
        MatrixStack matrices,
        Vec3d vec,
        Ghost helper,
        float f,
        float f2,
        VertexConsumer vertexConsumer,
        VertexConsumer vertexConsumer2,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        double x = helper.x - vec.x;
        double y = helper.y - vec.y + (1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f)) * f2;
        double z = helper.z - vec.z;
        float radians = (float)Math.toRadians(20.0F + 55.0F * Math.min(f * 2.0F, 1.0F));
        float f3 = MathHelper.sin(f % 1.0F * 12.56F) * 0.08F;
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-helper.bodyYaw + f * 40.0F));
        matrices.translate(0.0F, 1.35F, -0.12F);

        for (int b = -1; b <= 1; b += 2) {
            for (int j = 0; j < WING_OUTLINE.length - 1; j++) {
                float[] floats = WING_OUTLINE[j];
                float[] floats2 = WING_OUTLINE[j + 1];
                float x2 = b * floats[0] * MathHelper.cos(radians + f3);
                float z2 = -floats[0] * MathHelper.sin(radians + f3);
                float x3 = b * floats2[0] * MathHelper.cos(radians + f3);
                float z3 = -floats2[0] * MathHelper.sin(radians + f3);
                float y2 = floats[1];
                float y3 = floats2[1];
                int alpha2 = Math.max(0, alpha / 3);
                vertexConsumer.vertex(matrices.peek().getPositionMatrix(), 0.0F, y2 * 0.35F, 0.0F).color(red, green, blue, alpha);
                vertexConsumer.vertex(matrices.peek().getPositionMatrix(), x2, y2, z2).color(red, green, blue, alpha2);
                vertexConsumer.vertex(matrices.peek().getPositionMatrix(), x3, y3, z3).color(red, green, blue, alpha2);
                vertexConsumer.vertex(matrices.peek().getPositionMatrix(), 0.0F, y3 * 0.35F, 0.0F).color(red, green, blue, alpha);
            }

            float[] floats3 = WING_OUTLINE[0];
            float[] floats4 = WING_OUTLINE[WING_OUTLINE.length - 1];
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            float x4 = b * floats3[0] * MathHelper.cos(radians + f3);
            float z4 = -floats3[0] * MathHelper.sin(radians + f3);
            float x5 = b * floats4[0] * MathHelper.cos(radians + f3);
            float z5 = -floats4[0] * MathHelper.sin(radians + f3);
            vertexConsumer2.vertex(positionMatrix, x4, floats3[1], z4).color(red, green, blue, alpha);

            for (int i = 1; i < WING_OUTLINE.length; i++) {
                float[] floats5 = WING_OUTLINE[i];
                float x6 = b * floats5[0] * MathHelper.cos(radians + f3);
                float z6 = -floats5[0] * MathHelper.sin(radians + f3);
                vertexConsumer2.vertex(positionMatrix, x6, floats5[1], z6).color(red, green, blue, alpha);
                vertexConsumer2.vertex(positionMatrix, x6, floats5[1], z6).color(red, green, blue, alpha);
            }

            vertexConsumer2.vertex(positionMatrix, x5, floats4[1], z5).color(red, green, blue, alpha);
        }

        matrices.pop();
        matrices.push();
        matrices.translate(x, y + 2.15F + MathHelper.sin(f * 6.28F) * 0.05F, z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 120.0F));
        Matrix4f positionMatrix2 = matrices.peek().getPositionMatrix();
        int b2 = 40;
        float f4 = 0.32F;
        float f5 = 0.06F;

        for (int k = 0; k < b2; k++) {
            float value = (float)((double)k / b2 * Math.PI * 2.0);
            float value2 = (float)((double)(k + 1) / b2 * Math.PI * 2.0);
            float f6 = MathHelper.cos(value);
            float f7 = MathHelper.sin(value);
            float f8 = MathHelper.cos(value2);
            float f9 = MathHelper.sin(value2);
            vertexConsumer.vertex(positionMatrix2, f6 * (f4 - f5), 0.0F, f7 * (f4 - f5)).color(red, green, blue, 0);
            vertexConsumer.vertex(positionMatrix2, f6 * f4, 0.0F, f7 * f4).color(red, green, blue, alpha);
            vertexConsumer.vertex(positionMatrix2, f8 * f4, 0.0F, f9 * f4).color(red, green, blue, alpha);
            vertexConsumer.vertex(positionMatrix2, f8 * (f4 - f5), 0.0F, f9 * (f4 - f5)).color(red, green, blue, 0);
        }

        matrices.pop();
    }

    private static float boxCoordinate(float[] floats, int i, int i2) {
        return (i >> i2 & 1) == 0 ? floats[i2] : floats[i2 + 3];
    }

    private static void addBoxFaces(VertexConsumer vertexConsumer, Matrix4f matrix, float[] floats, int red, int green, int blue, int alpha) {
        for (int[] ints : BOX_FACES) {
            for (int i : ints) {
                vertexConsumer.vertex(matrix, boxCoordinate(floats, i, 0), boxCoordinate(floats, i, 1), boxCoordinate(floats, i, 2)).color(red, green, blue, alpha);
            }
        }
    }

    private static void addBoxEdges(VertexConsumer vertexConsumer, Matrix4f matrix, float[] floats, int red, int green, int blue, int alpha) {
        for (int[] ints : BOX_EDGES) {
            vertexConsumer.vertex(matrix, boxCoordinate(floats, ints[0], 0), boxCoordinate(floats, ints[0], 1), boxCoordinate(floats, ints[0], 2))
                .color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, boxCoordinate(floats, ints[1], 0), boxCoordinate(floats, ints[1], 1), boxCoordinate(floats, ints[1], 2))
                .color(red, green, blue, alpha);
        }
    }

    private static void addGlowQuad(VertexConsumer vertexConsumer, Matrix4f matrix, int red, int green, int blue, int alpha, float x) {
        if (alpha > 0) {
            vertexConsumer.vertex(matrix, -x, -x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(0.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, x, -x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(1.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, x, x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(1.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, -x, x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(0.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Ghost {
        final double x;
        final double y;
        final double z;
        final long start;
        float bodyYaw;
        float headYawDeg;
        final float[] partPitchDeg = new float[TotemGhosts.PART_COUNT];
        float alphaValue;
        final Matrix4f[] partMatrices = new Matrix4f[TotemGhosts.PART_COUNT];
        final Matrix4f glowMatrix = new Matrix4f();

        Ghost(Vec3d vec, float bodyYaw) {
            this.x = vec.x;
            this.y = vec.y;
            this.z = vec.z;
            this.bodyYaw = bodyYaw;
            this.start = System.currentTimeMillis();

            for (int i = 0; i < TotemGhosts.PART_COUNT; i++) {
                this.partMatrices[i] = new Matrix4f();
            }
        }
    }
}
