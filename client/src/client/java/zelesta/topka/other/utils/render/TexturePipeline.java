package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class TexturePipeline implements DrawBatcher.Owner {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/texture");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/texture");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/texture");
    private static final float GUI_SCALE = 2.0F;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline PREMULTIPLIED_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/texture_glow"))
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int UNIFORM_BYTES = 8208;
    private static final int UNIFORM_BUFFER_COUNT = 64;
    private GpuBuffer[] uniformBuffers;
    private int nextUniformIndex = 0;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private final ArrayList<DrawCall> arrayList = new ArrayList<>();
    private int drawnSegments = 0;
    private int takenSegments = 0;
    private final Map<GpuTexture, GpuTextureView> textureViews = new HashMap<>();

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:texture_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffers = new GpuBuffer[64];
            this.initialized = true;
        }
    }

    private GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = this.uniformBuffers[this.nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex = this.nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:texture_uniform_" + nextUniformIndex, 136, 8208L);
            this.uniformBuffers[this.nextUniformIndex] = buffer;
        }

        this.nextUniformIndex = (this.nextUniformIndex + 1) % 64;
        return buffer;
    }

    public void drawGlowTexture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10
    ) {
        this.drawTextured(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, f10, PREMULTIPLIED_PIPELINE, FilterMode.LINEAR);
    }

    public void drawTexture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9
    ) {
        this.drawTexture(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, 0.0F, FilterMode.LINEAR);
    }

    public void drawTexture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10
    ) {
        this.drawTexture(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, f10, FilterMode.LINEAR);
    }

    public void drawTexture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10,
        FilterMode filterMode
    ) {
        this.submitQuad(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, f10, PIPELINE, filterMode, false);
    }

    public void drawTexture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10,
        FilterMode filterMode,
        boolean flag2
    ) {
        this.submitQuad(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, f10, PIPELINE, filterMode, flag2);
    }

    private void drawTextured(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10,
        RenderPipeline renderPipeline,
        FilterMode filterMode
    ) {
        this.submitQuad(identifier, f, f2, f3, f4, f5, f6, f7, f8, ints, floats, f9, f10, renderPipeline, filterMode, false);
    }

    private void submitQuad(
        Identifier id,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int[] ints,
        float[] floats,
        float f9,
        float f10,
        RenderPipeline pipeline,
        FilterMode filterMode,
        boolean flag2
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            AbstractTexture texture = client.getTextureManager().getTexture(id);
            if (texture != null) {
                GpuTexture gpuTexture;
                GpuTextureView gpuTextureView;
                try {
                    gpuTexture = texture.getGlTexture();
                    gpuTextureView = texture.getGlTextureView();
                } catch (IllegalStateException exception) {
                    return;
                }

                if (gpuTexture != null && !gpuTexture.isClosed()) {
                    this.ensureInitialized();
                    float f11 = client.getWindow().getFramebufferWidth() / 2.0F;
                    float f12 = client.getWindow().getFramebufferHeight() / 2.0F;
                    this.writeUniforms(f, f2, f3, f4, f5, f6, f7, f8, f11, f12, 2.0F, ints, floats, f9, f10);
                    GpuBuffer uniformBuffer = this.nextUniformBuffer();
                    RenderSystem.getDevice()
                        .createCommandEncoder()
                        .writeToBuffer(uniformBuffer.slice(0L, this.uniformData.remaining()), this.uniformData);
                    boolean mipmaps = flag2 && gpuTexture.getMipLevels() > 1;
                    GpuTextureView view = gpuTextureView != null && !gpuTextureView.isClosed() ? gpuTextureView : this.getCachedTextureView(gpuTexture);
                    if (view != null && !view.isClosed()) {
                        this.arrayList.add(new DrawCall(pipeline, view, uniformBuffer, filterMode, mipmaps));
                        if (DrawBatcher.isEnabled()) {
                            DrawBatcher.register(this);
                            if (this.arrayList.size() >= 64) {
                                DrawBatcher.flushPending();
                            }
                        } else {
                            DrawBatcher.flushPending();
                            DrawBatcher.drawImmediate(this);
                        }
                    }
                }
            }
        }
    }

    @Override
    public int batchLayer() {
        return 2;
    }

    @Override
    public void uploadBatch(CommandEncoder commandEncoder) {
    }

    @Override
    public void drawBatch(RenderPass renderPass) {
        this.drawSegment(renderPass, this.arrayList.size() - this.drawnSegments);
        this.discardBatch();
    }

    @Override
    public boolean segmented() {
        return true;
    }

    @Override
    public int takeSegment() {
        int i = this.arrayList.size() - this.takenSegments;
        this.takenSegments = this.arrayList.size();
        return i;
    }

    @Override
    public boolean segmentsFull() {
        return this.arrayList.size() >= 63;
    }

    @Override
    public void dropDrawn() {
        this.arrayList.subList(0, this.drawnSegments).clear();
        this.takenSegments = this.takenSegments - this.drawnSegments;
        this.drawnSegments = 0;
    }

    @Override
    public void drawSegment(RenderPass renderPass, int i) {
        RenderPipeline renderPipeline = null;

        for (int j = this.drawnSegments + i; this.drawnSegments < j; this.drawnSegments++) {
            DrawCall drawCall = this.arrayList.get(this.drawnSegments);
            if (!drawCall.view().isClosed()) {
                if (drawCall.pipeline() != renderPipeline) {
                    renderPass.setPipeline(drawCall.pipeline());
                    renderPass.setVertexBuffer(0, this.vertexBuffer);
                    renderPipeline = drawCall.pipeline();
                }

                GpuSampler sampler = RenderSystem.getSamplerCache().get(drawCall.filterMode(), drawCall.mipmaps());
                renderPass.bindTexture("Sampler0", drawCall.view(), sampler);
                renderPass.setUniform("TextureData", drawCall.uniformBuffer());
                renderPass.draw(0, 6);
            }
        }
    }

    @Override
    public void discardBatch() {
        this.arrayList.clear();
        this.drawnSegments = 0;
        this.takenSegments = 0;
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
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        int[] ints,
        float[] floats,
        float f12,
        float f13
    ) {
        this.uniformData.clear();
        this.uniformData.putFloat(f9);
        this.uniformData.putFloat(f10);
        this.uniformData.putFloat(f12);
        this.uniformData.putFloat(f11);
        this.uniformData.putFloat(f);
        this.uniformData.putFloat(f2);
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(f4);
        this.uniformData.putFloat(f5);
        this.uniformData.putFloat(f6);
        this.uniformData.putFloat(f7);
        this.uniformData.putFloat(f8);
        this.uniformData.putFloat(floats[0]);
        this.uniformData.putFloat(floats[1]);
        this.uniformData.putFloat(floats[2]);
        this.uniformData.putFloat(floats[3]);
        float radians = (float)Math.toRadians(f13);
        this.uniformData.putFloat(radians);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(0.0F);

        for (int i = 0; i < 4; i++) {
            int i2 = i < ints.length ? ints[i] : ints[ints.length - 1];
            float f14 = (i2 >> 24 & 0xFF) / 255.0F;
            float f15 = (i2 >> 16 & 0xFF) / 255.0F;
            float f16 = (i2 >> 8 & 0xFF) / 255.0F;
            float f17 = (i2 & 0xFF) / 255.0F;
            this.uniformData.putFloat(f15);
            this.uniformData.putFloat(f16);
            this.uniformData.putFloat(f17);
            this.uniformData.putFloat(f14);
        }

        this.uniformData.flip();
    }

    private GpuTextureView getCachedTextureView(GpuTexture texture) {
        GpuTextureView gpuTextureView = this.textureViews.get(texture);
        if (gpuTextureView == null || gpuTextureView.isClosed()) {
            this.textureViews.entrySet().removeIf(entry -> {
                if (!entry.getKey().isClosed() && !entry.getValue().isClosed()) {
                    return false;
                } else {
                    if (!entry.getValue().isClosed()) {
                        entry.getValue().close();
                    }

                    return true;
                }
            });
            gpuTextureView = RenderSystem.getDevice().createTextureView(texture);
            this.textureViews.put(texture, gpuTextureView);
        }

        return gpuTextureView;
    }

    public void close() {
        this.discardBatch();

        for (GpuTextureView gpuTextureView : this.textureViews.values()) {
            if (!gpuTextureView.isClosed()) {
                gpuTextureView.close();
            }
        }

        this.textureViews.clear();
        if (this.uniformBuffers != null) {
            for (GpuBuffer gpuBuffer : this.uniformBuffers) {
                if (gpuBuffer != null) {
                    gpuBuffer.close();
                }
            }

            this.uniformBuffers = null;
        }

        this.nextUniformIndex = 0;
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

    @Environment(EnvType.CLIENT)
    private record DrawCall(RenderPipeline pipeline, GpuTextureView view, GpuBuffer uniformBuffer, FilterMode filterMode, boolean mipmaps) {
    }
}
