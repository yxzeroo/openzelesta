package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class ScanLinesPass {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/scanlines");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/scanlines");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/scanlines");
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final float GUI_SCALE = 2.0F;
    private static final int UNIFORM_BYTES = 64;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("ScanLinesData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:scanlines_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.initialized = true;
        }
    }

    public void draw(float f, float f2, float f3, int i, float f4, float f5, float f6, float f7, float f8) {
        if (!(f3 <= 0.01F) && !(f <= 0.0F) && !(f2 <= 0.0F) && !(f4 <= 0.0F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                this.ensureInitialized();
                DrawBatcher.flushPending();
                float f9 = (float)(System.currentTimeMillis() % (long)Math.max(1.0F, f7)) / Math.max(1.0F, f7);
                this.uniformData.clear();
                this.uniformData.putFloat(client.getWindow().getFramebufferWidth() / 2.0F);
                this.uniformData.putFloat(client.getWindow().getFramebufferHeight() / 2.0F);
                this.uniformData.putFloat(f);
                this.uniformData.putFloat(f2);
                this.uniformData.putFloat(f4);
                this.uniformData.putFloat(f5);
                this.uniformData.putFloat(f6);
                this.uniformData.putFloat(f8);
                this.uniformData.putFloat((i >> 16 & 0xFF) / 255.0F);
                this.uniformData.putFloat((i >> 8 & 0xFF) / 255.0F);
                this.uniformData.putFloat((i & 0xFF) / 255.0F);
                this.uniformData.putFloat(Math.max(0.0F, Math.min(1.0F, f3)));
                this.uniformData.putFloat(f9);
                this.uniformData.putFloat(0.0F);
                this.uniformData.putFloat(0.0F);
                this.uniformData.putFloat(0.0F);
                this.uniformData.flip();
                this.uploadAndDraw(client);
            }
        }
    }

    private void uploadAndDraw(MinecraftClient client) {
        int remaining = this.uniformData.remaining();
        if (this.uniformBuffer == null || this.uniformBuffer.size() < remaining) {
            if (this.uniformBuffer != null) {
                this.uniformBuffer.close();
            }

            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:scanlines_uniform", 136, remaining);
        }

        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(
                () -> "client:scanlines_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty()
            )) {
            ScissorUtil.apply(renderPass);
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("ScanLinesData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    public void close() {
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
            this.uniformBuffer = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        this.initialized = false;
    }
}
