package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class BlurPipeline implements DrawBatcher.Owner {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/blur");
    private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/blur");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/blur");
    private static final float DOWNSCALE_FACTOR = 2.0F;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int UNIFORM_BYTES = 128;
    private static final int BUFFER_COUNT = 64;
    private GpuBuffer[] uniformBuffers;
    private int bufferIndex = 0;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private final ArrayList<GpuBuffer> arrayList = new ArrayList<>();

    private int halfFramebufferWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferWidth() / 2.0) : 960;
    }

    private int halfFramebufferHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferHeight() / 2.0) : 540;
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffers = new GpuBuffer[64];
            this.initialized = true;
        }
    }

    private GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = this.uniformBuffers[this.bufferIndex];
        if (buffer == null) {
            int bufferIndex = this.bufferIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_uniform_" + bufferIndex, 136, 128L);
            this.uniformBuffers[this.bufferIndex] = buffer;
        }

        this.bufferIndex = (this.bufferIndex + 1) % 64;
        return buffer;
    }

    public void drawBlur(float f, float f2, float f3, float f4, float f5, float[] floats, int i) {
        this.renderBlur(f, f2, f3, f4, f5, floats, i, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public void drawGlassBlur(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float[] floats,
        int i,
        float f6,
        float f7,
        float f8,
        float f9
    ) {
        this.renderBlur(f, f2, f3, f4, f5, floats, i, f6, f7, f8, f9);
    }

    private void renderBlur(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float[] floats,
        int i,
        float f6,
        float f7,
        float f8,
        float f9
    ) {
        SeparableBlur.ensure();
        if (SeparableBlur.isReady()) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                this.ensureInitialized();
                int cachedWidth = SeparableBlur.getCachedWidth();
                int cachedHeight = SeparableBlur.getCachedHeight();
                int halfFramebufferWidth = this.halfFramebufferWidth();
                int halfFramebufferHeight = this.halfFramebufferHeight();
                this.writeUniforms(f, f2, f3, f4, halfFramebufferWidth, halfFramebufferHeight, cachedWidth, cachedHeight, 2.0F, f5, floats, i, f6, f7, f8, f9);
                GpuBuffer uniformBuffer = this.nextUniformBuffer();
                RenderSystem.getDevice()
                    .createCommandEncoder()
                    .writeToBuffer(uniformBuffer.slice(0L, this.uniformData.remaining()), this.uniformData);
                this.arrayList.add(uniformBuffer);
                if (DrawBatcher.isEnabled()) {
                    DrawBatcher.register(this);
                    if (this.arrayList.size() >= 64) {
                        DrawBatcher.drawImmediate(this);
                    }
                } else {
                    DrawBatcher.flushPending();
                    DrawBatcher.drawImmediate(this);
                }
            }
        }
    }

    @Override
    public int batchLayer() {
        return -1;
    }

    @Override
    public void uploadBatch(CommandEncoder commandEncoder) {
    }

    @Override
    public void drawBatch(RenderPass renderPass) {
        if (!this.arrayList.isEmpty()) {
            if (!SeparableBlur.isReady()) {
                this.arrayList.clear();
            } else {
                GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
                renderPass.setPipeline(PIPELINE);
                renderPass.setVertexBuffer(0, this.vertexBuffer);
                renderPass.bindTexture("Sampler0", SeparableBlur.getBlurredView(), sampler);

                for (GpuBuffer buffer : this.arrayList) {
                    renderPass.setUniform("BlurData", buffer);
                    renderPass.draw(0, 6);
                }

                this.arrayList.clear();
            }
        }
    }

    @Override
    public void discardBatch() {
        this.arrayList.clear();
    }

    public boolean hasPending() {
        return !this.arrayList.isEmpty();
    }

    public void flush() {
        if (!this.arrayList.isEmpty()) {
            DrawBatcher.drawImmediate(this);
        }
    }

    private void writeUniforms(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        int i,
        int i2,
        float f7,
        float f8,
        float[] floats,
        int i3,
        float f9,
        float f10,
        float f11,
        float f12
    ) {
        this.uniformData.clear();
        this.uniformData.putFloat(f);
        this.uniformData.putFloat(f2);
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(f4);
        this.uniformData.putFloat(f5);
        this.uniformData.putFloat(f6);
        this.uniformData.putFloat(f7);
        this.uniformData.putFloat(f8);
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(floats[0]);
        this.uniformData.putFloat(floats[1]);
        this.uniformData.putFloat(floats[2]);
        this.uniformData.putFloat(floats[3]);
        float f13 = (i3 >> 24 & 0xFF) / 255.0F;
        float f14 = (i3 >> 16 & 0xFF) / 255.0F;
        float f15 = (i3 >> 8 & 0xFF) / 255.0F;
        float f16 = (i3 & 0xFF) / 255.0F;
        this.uniformData.putFloat(f14);
        this.uniformData.putFloat(f15);
        this.uniformData.putFloat(f16);
        this.uniformData.putFloat(f13);
        this.uniformData.putFloat(Math.max(0.0F, f9));
        this.uniformData.putFloat(Math.max(0.0F, f10));
        this.uniformData.putFloat(Math.max(0.0F, f11));
        this.uniformData.putFloat(Math.max(0.0F, f12));
        this.uniformData.flip();
    }

    public void close() {
        this.arrayList.clear();
        if (this.uniformBuffers != null) {
            for (GpuBuffer gpuBuffer : this.uniformBuffers) {
                if (gpuBuffer != null) {
                    gpuBuffer.close();
                }
            }

            this.uniformBuffers = null;
        }

        this.bufferIndex = 0;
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
