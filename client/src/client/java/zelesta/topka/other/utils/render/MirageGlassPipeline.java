package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class MirageGlassPipeline {
    private static final int UNIFORM_BYTES = 80;
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/mirage_glass");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/mirage_glass");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/mirage_glass");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("MirageGlassData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int MAX_PANELS = 64;
    private static final PendingPanel[] PENDING_PANELS = new PendingPanel[64];
    private static final GpuBuffer[] BATCH_BUFFERS = new GpuBuffer[64];
    private static int pendingCount = 0;
    private static GpuBuffer[] uniformBuffers;
    private static int nextUniformIndex;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static boolean initialized;
    public static final float PANEL_BLUR = 14.0F;
    public static final float PANEL_DISTORTION = 8.0F;
    public static final int PANEL_TINT = 1250857904;

    public static void markNewFrame() {
        SceneSnapshot.markNewFrame();
    }

    private MirageGlassPipeline() {
    }

    private static void ensureInitialized() {
        if (!initialized) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:mirage_glass_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            uniformBuffers = new GpuBuffer[64];

            for (int i = 0; i < 64; i++) {
                PENDING_PANELS[i] = new PendingPanel();
            }

            initialized = true;
        }
    }

    private static GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = uniformBuffers[nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex2 = nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:mirage_glass_uniform_" + nextUniformIndex2, 136, 80L);
            uniformBuffers[nextUniformIndex] = buffer;
        }

        nextUniformIndex = (nextUniformIndex + 1) % uniformBuffers.length;
        return buffer;
    }

    public static void requestGlass(
        float x, float y, float width, float height, float radius, float blur, float distortion, float shine, int tintColor, float alpha
    ) {
        if (!(alpha <= 0.01F) && !(width <= 0.5F) && !(height <= 0.5F)) {
            ensureInitialized();
            if (pendingCount >= 64) {
                flush();
            }

            PendingPanel helper = PENDING_PANELS[pendingCount++];
            helper.x = x;
            helper.y = y;
            helper.width = width;
            helper.height = height;
            helper.radius = radius;
            helper.blur = blur;
            helper.distortion = distortion;
            helper.shine = shine;
            helper.tintColor = tintColor;
            helper.alpha = alpha;
        }
    }

    public static void requestPanel(float f, float f2, float width, float height, float radius, float alpha) {
        requestGlass(f, f2, width, height, radius, 14.0F, 8.0F, 0.0F, PANEL_TINT, alpha);
    }

    public static void drawPanel(float f, float f2, float width, float height, float radius, float alpha) {
        draw(f, f2, width, height, radius, 14.0F, 8.0F, 0.0F, PANEL_TINT, alpha);
    }

    public static void draw(
        float f, float f2, float width, float height, float radius, float blur, float distortion, float shine, int tintColor, float alpha
    ) {
        DrawBatcher.flushPending();
        requestGlass(f, f2, width, height, radius, blur, distortion, shine, tintColor, alpha);
        flush();
    }

    static boolean hasPending() {
        return pendingCount > 0;
    }

    public static void flush() {
        if (pendingCount != 0) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getFramebuffer() != null && client.getFramebuffer().getColorAttachment() != null) {
                GpuTextureView gpuTextureView = SceneSnapshot.ensureSnapshot(client);
                if (gpuTextureView == null) {
                    pendingCount = 0;
                } else {
                    ensureInitialized();
                    int textureWidth = client.getFramebuffer().textureWidth;
                    int textureHeight = client.getFramebuffer().textureHeight;
                    float f = textureWidth / 2.0F;
                    float f2 = textureHeight / 2.0F;
                    float f3 = (float)(System.currentTimeMillis() % 1000000L) / 1000.0F;
                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

                    for (int j = 0; j < pendingCount; j++) {
                        PendingPanel helper = PENDING_PANELS[j];
                        float f4 = (helper.tintColor >> 24 & 0xFF) / 255.0F;
                        float f5 = (helper.tintColor >> 16 & 0xFF) / 255.0F;
                        float f6 = (helper.tintColor >> 8 & 0xFF) / 255.0F;
                        float f7 = (helper.tintColor & 0xFF) / 255.0F;
                        uniformData.clear();
                        uniformData.putFloat(helper.x).putFloat(helper.y).putFloat(helper.width).putFloat(helper.height);
                        uniformData.putFloat(f).putFloat(f2).putFloat(textureWidth).putFloat(textureHeight);
                        uniformData.putFloat(helper.radius).putFloat(helper.blur).putFloat(helper.distortion).putFloat(helper.shine);
                        uniformData.putFloat(f5).putFloat(f6).putFloat(f7).putFloat(f4);
                        uniformData.putFloat(helper.alpha).putFloat(0.0F).putFloat(f3).putFloat(0.0F);
                        uniformData.flip();
                        GpuBuffer uniformBuffer = nextUniformBuffer();
                        commandEncoder.writeToBuffer(uniformBuffer.slice(0L, uniformData.remaining()), uniformData);
                        BATCH_BUFFERS[j] = uniformBuffer;
                    }

                    GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                        .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                    GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

                    try (RenderPass renderPass = commandEncoder.createRenderPass(
                            () -> "client:mirage_glass_pass",
                            client.getFramebuffer().getColorAttachmentView(),
                            OptionalInt.empty(),
                            client.getFramebuffer().getDepthAttachmentView(),
                            OptionalDouble.empty()
                        )) {
                        ScissorUtil.apply(renderPass);
                        renderPass.setPipeline(PIPELINE);
                        renderPass.setVertexBuffer(0, vertexBuffer);
                        renderPass.bindTexture("Sampler0", gpuTextureView, sampler);
                        RenderSystem.bindDefaultUniforms(renderPass);
                        renderPass.setUniform("DynamicTransforms", slice);

                        for (int k = 0; k < pendingCount; k++) {
                            renderPass.setUniform("MirageGlassData", BATCH_BUFFERS[k]);
                            renderPass.draw(0, 6);
                            BATCH_BUFFERS[k] = null;
                        }
                    } finally {
                        pendingCount = 0;
                    }
                }
            } else {
                pendingCount = 0;
            }
        }
    }

    public static void close() {
        pendingCount = 0;

        for (int i = 0; i < 64; i++) {
            BATCH_BUFFERS[i] = null;
        }

        if (uniformBuffers != null) {
            for (GpuBuffer uniformBuffer : uniformBuffers) {
                if (uniformBuffer != null) {
                    uniformBuffer.close();
                }
            }

            uniformBuffers = null;
        }

        nextUniformIndex = 0;
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }

        if (uniformData != null) {
            MemoryUtil.memFree(uniformData);
            uniformData = null;
        }

        initialized = false;
    }

    @Environment(EnvType.CLIENT)
    private static final class PendingPanel {
        float x;
        float y;
        float width;
        float height;
        float radius;
        float blur;
        float distortion;
        float shine;
        int tintColor;
        float alpha;
    }
}
