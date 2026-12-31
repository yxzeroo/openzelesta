package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class LightningRenderer {
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Tessellator TESSELLATOR = new Tessellator(786432);
    private static final RenderPipeline LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/lightning_lines"))
            .withBlend(BlendFunction.ADDITIVE)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .build()
    );
    private static final RenderPipeline XRAY_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/lightning_xray"))
            .withBlend(BlendFunction.ADDITIVE)
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.GREATER_DEPTH_TEST)
            .build()
    );

    private LightningRenderer() {
    }

    public static BufferBuilder beginLines() {
        return TESSELLATOR.begin(DrawMode.LINES, VertexFormats.POSITION_COLOR_NORMAL_LINE_WIDTH);
    }

    public static void drawLines(BuiltBuffer builtBuffer) {
        draw(builtBuffer, LINES_PIPELINE);
    }

    public static void drawXrayLines(BuiltBuffer builtBuffer) {
        draw(builtBuffer, XRAY_PIPELINE);
    }

    private static void draw(BuiltBuffer builtBuffer, RenderPipeline pipeline) {
        try (builtBuffer) {
            DrawParameters drawParameters = builtBuffer.getDrawParameters();
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (drawParameters.indexCount() != 0 && framebuffer != null) {
                GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                GpuBuffer buffer = drawParameters.format().uploadImmediateVertexBuffer(builtBuffer.getBuffer());
                ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(drawParameters.mode());
                GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(drawParameters.indexCount());

                try (RenderPass renderPass = RenderSystem.getDevice()
                        .createCommandEncoder()
                        .createRenderPass(
                            () -> "client:lightning_esp",
                            framebuffer.getColorAttachmentView(),
                            OptionalInt.empty(),
                            framebuffer.useDepthAttachment ? framebuffer.getDepthAttachmentView() : null,
                            OptionalDouble.empty()
                        )) {
                    renderPass.setPipeline(pipeline);
                    renderPass.disableScissor();
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.setVertexBuffer(0, buffer);
                    renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                    renderPass.drawIndexed(0, 0, drawParameters.indexCount(), 1);
                    return;
                }
            }
        }
    }
}
