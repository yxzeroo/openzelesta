package zelesta.hud.render.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Map.Entry;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

@Environment(EnvType.CLIENT)
public final class DrawPass {
    private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f NO_OFFSET = new Vector3f();
    private static final Matrix4f IDENTITY = new Matrix4f();
    @Nullable
    private static GpuBuffer quadBuffer;

    private DrawPass() {
    }

    public static BufferBuilder beginPhase(MineeShader shader) {
        return Tessellator.getInstance().begin(shader.mode(), shader.vertexFormat());
    }

    public static boolean renderPreparedDraws(
        MineeShader shader,
        BlendMode blendMode,
        MineeShader.State state,
        BufferBuilder bufferBuilder,
        GpuTextureView gpuTextureView,
        @Nullable GpuTextureView gpuTextureView2,
        Matrix4fc matrix4fc
    ) {
        BuiltBuffer endNullable = bufferBuilder.endNullable();
        if (endNullable == null) {
            return false;
        }

        try (endNullable) {
            return renderPreparedDraws(shader, blendMode, state, endNullable, gpuTextureView, gpuTextureView2, matrix4fc);
        }
    }

    public static boolean renderPreparedDraws(
        MineeShader shader,
        BlendMode blendMode,
        MineeShader.State state,
        BuiltBuffer builtBuffer,
        GpuTextureView colorAttachment,
        @Nullable GpuTextureView gpuTextureView,
        Matrix4fc modelView
    ) {
        if (shader.ready(blendMode, state) && hasAllSamplers(shader)) {
            DrawParameters drawParameters = builtBuffer.getDrawParameters();
            GpuBufferSlice slice = shader.upload(shader.snapshotValues());
            GpuBufferSlice slice2 = RenderSystem.getDynamicUniforms().write(modelView, WHITE, NO_OFFSET, IDENTITY);
            GpuBuffer buffer = drawParameters.format().uploadImmediateVertexBuffer(builtBuffer.getBuffer());
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(drawParameters.mode());
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(drawParameters.indexCount());
            IndexType indexType = sequentialBuffer.getIndexType();

            try (RenderPass renderPass = RenderSystem.getDevice()
                    .createCommandEncoder()
                    .createRenderPass(
                        () -> "zelesta " + shader.name(),
                        colorAttachment,
                        OptionalInt.empty(),
                        state == MineeShader.State.NONE ? null : gpuTextureView,
                        OptionalDouble.empty()
                    )) {
                renderPass.setPipeline(shader.pipeline(blendMode, state));
                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", slice2);
                if (slice != null) {
                    renderPass.setUniform("MineeParams", slice);
                }

                bindTextures(renderPass, shader);
                renderPass.setVertexBuffer(0, buffer);
                renderPass.setIndexBuffer(indexBuffer, indexType);
                renderPass.drawIndexed(0, 0, drawParameters.indexCount(), 1);
            }

            return true;
        } else {
            return false;
        }
    }

    public static boolean screen(MineeShader shader, BlendMode blendMode, GpuTextureView colorAttachment, boolean flag) {
        if (shader.ready(blendMode) && hasAllSamplers(shader)) {
            GpuBufferSlice slice = shader.upload(shader.snapshotValues());
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(6);

            try (RenderPass renderPass = RenderSystem.getDevice()
                    .createCommandEncoder()
                    .createRenderPass(() -> "zelesta " + shader.name(), colorAttachment, flag ? OptionalInt.of(0) : OptionalInt.empty())) {
                renderPass.setPipeline(shader.pipeline(blendMode));
                if (slice != null) {
                    renderPass.setUniform("MineeParams", slice);
                }

                bindTextures(renderPass, shader);
                renderPass.setVertexBuffer(0, screenQuad());
                renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                renderPass.drawIndexed(0, 0, 6, 1);
            }

            return true;
        } else {
            return false;
        }
    }

    private static GpuBuffer screenQuad() {
        if (quadBuffer == null || quadBuffer.isClosed()) {
            try (MemoryStack stackPush = MemoryStack.stackPush()) {
                ByteBuffer data = stackPush.malloc(48);
                float[] floats = new float[]{0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F};

                for (int i = 0; i < 4; i++) {
                    data.putFloat(floats[i * 2]).putFloat(floats[i * 2 + 1]).putFloat(0.0F);
                }

                data.flip();
                quadBuffer = RenderSystem.getDevice().createBuffer(() -> "zelesta screen quad", 32, data);
            }
        }

        return quadBuffer;
    }

    private static boolean hasAllSamplers(MineeShader shader) {
        Map<String, MineeShader.TextureBinding> currentTextures = shader.currentTextures();

        for (String sampler : shader.getSamplers()) {
            if (!currentTextures.containsKey(sampler)) {
                return false;
            }
        }

        return true;
    }

    private static void bindTextures(RenderPass renderPass, MineeShader shader) {
        for (Entry<String, MineeShader.TextureBinding> entry : shader.currentTextures().entrySet()) {
            renderPass.bindTexture(entry.getKey(), entry.getValue().view(), entry.getValue().sampler());
        }
    }

    public static VertexFormat screenFormat() {
        return VertexFormats.POSITION;
    }
}
