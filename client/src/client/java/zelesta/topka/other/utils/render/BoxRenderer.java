package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public class BoxRenderer implements IMinecraft {
    private static final RenderLayer CLEAR_FILL_LAYER = createLayer("box_clear_fill", DrawMode.QUADS, true);
    private static final RenderLayer CLEAR_LINE_LAYER = createLayer("box_clear_line", DrawMode.DEBUG_LINES, false);

    private static RenderLayer createLayer(String text, DrawMode vertexFormatMode, boolean cull) {
        return RenderLayer.of(
            "zelesta_" + text,
            RenderSetup.builder(
                    RenderPipelines.register(
                        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                            .withLocation(Identifier.of("client", "pipeline/" + text))
                            .withVertexFormat(VertexFormats.POSITION_COLOR, vertexFormatMode)
                            .withCull(cull)
                            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                            .withDepthWrite(false)
                            .withBlend(BlendFunction.TRANSLUCENT)
                            .build()
                    )
                )
                .expectedBufferSize(4096)
                .build()
        );
    }

    public static void draw(
        EventRender3D event,
        BufferAllocator bufferAllocator,
        Box box,
        int i,
        boolean flag,
        boolean flag2,
        boolean flag3,
        float f,
        float f2,
        int i2,
        int i3
    ) {
        draw(event, bufferAllocator, List.of(box), i, flag, flag2, flag3, f, f2, i2, i3);
    }

    public static void draw(
        EventRender3D event,
        BufferAllocator bufferAllocator,
        List<Box> boxs,
        int i,
        boolean flag,
        boolean flag2,
        boolean flag3,
        float f,
        float f2,
        int i2,
        int i3
    ) {
        draw(event, bufferAllocator, boxs, i4 -> i, flag, flag2, flag3, f, f2, i2, i3, false);
    }

    public static void draw(
        EventRender3D event,
        BufferAllocator buffer,
        List<Box> boxs,
        IntUnaryOperator intUnaryOperator,
        boolean flag,
        boolean flag2,
        boolean flag3,
        float glowRadius,
        float glowStrength,
        int i,
        int i2,
        boolean flag4
    ) {
        if (!boxs.isEmpty()) {
            int[] ints = new int[4];
            MatrixStack matrixStack = event.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(buffer);
            GlowSceneRenderer glowSceneRenderer = null;
            if (flag3) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            if (flag) {
                VertexConsumer vertexConsumer = immediate.getBuffer(flag4 ? CLEAR_FILL_LAYER : EntityEsp.BOX_FILL_LAYER);

                for (int j = 0; j < boxs.size(); j++) {
                    Box box = boxs.get(j);
                    Arrays.fill(ints, intUnaryOperator.applyAsInt(j));
                    EntityEsp.drawBoxFill(
                        vertexConsumer,
                        positionMatrix,
                        box.minX - cameraPos.x,
                        box.minY - cameraPos.y,
                        box.minZ - cameraPos.z,
                        box.maxX - cameraPos.x,
                        box.maxY - cameraPos.y,
                        box.maxZ - cameraPos.z,
                        ints,
                        i
                    );
                }
            }

            if (flag2) {
                VertexConsumer buffer3 = immediate.getBuffer(flag4 ? CLEAR_LINE_LAYER : EntityEsp.BOX_LINE_LAYER);

                for (int k = 0; k < boxs.size(); k++) {
                    Box box2 = boxs.get(k);
                    Arrays.fill(ints, intUnaryOperator.applyAsInt(k));
                    EntityEsp.drawBoxOutline(
                        buffer3,
                        positionMatrix,
                        box2.minX - cameraPos.x,
                        box2.minY - cameraPos.y,
                        box2.minZ - cameraPos.z,
                        box2.maxX - cameraPos.x,
                        box2.maxY - cameraPos.y,
                        box2.maxZ - cameraPos.z,
                        ints,
                        i2,
                        10.0,
                        0.01
                    );
                }
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                float insideFade = flag4 ? 1.0F : 0.55F;
                if (isSingleColor(boxs.size(), intUnaryOperator)) {
                    glowSceneRenderer.finishSolid(intUnaryOperator.applyAsInt(0), glowRadius, glowStrength, 1.2F, 1.0F, insideFade);
                } else {
                    glowSceneRenderer.finishMixed(glowRadius, glowStrength, 1.2F, 1.0F, insideFade);
                }
            }
        }
    }

    private static boolean isSingleColor(int i, IntUnaryOperator intUnaryOperator) {
        int i2 = intUnaryOperator.applyAsInt(0) & 16777215;

        for (int j = 1; j < i; j++) {
            if ((intUnaryOperator.applyAsInt(j) & 16777215) != i2) {
                return false;
            }
        }

        return true;
    }
}
