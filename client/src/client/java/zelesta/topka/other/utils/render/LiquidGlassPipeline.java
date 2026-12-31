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
public class LiquidGlassPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/liquid_glass");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/liquid_glass");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/liquid_glass");
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final int UNIFORM_BYTES = 160;
    private static final int UNIFORM_BUFFER_COUNT = 16;
    private static final long LONG_10 = 10L;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("LiquidGlassData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static GpuBuffer[] uniformBuffers;
    private static int nextUniformIndex = 0;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static boolean initialized;

    public static void markNewFrame() {
        SceneSnapshot.markNewFrame();
    }

    private static void ensureInitialized() {
        if (!initialized) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:liquid_glass_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            uniformBuffers = new GpuBuffer[16];
            initialized = true;
        }
    }

    private static GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = uniformBuffers[nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex2 = nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:liquid_glass_uniform_" + nextUniformIndex2, 136, 160L);
            uniformBuffers[nextUniformIndex] = buffer;
        }

        nextUniformIndex = (nextUniformIndex + 1) % 16;
        return buffer;
    }

    public static void draw(float f, float f2, float f3, float f4, float f5, int i, float f6) {
        draw(f, f2, f3, f4, new float[]{f5, f5, f5, f5}, i, f6, 12.0F, 3.0F, 4.0F, 3.0F, 2.5F);
    }

    public static void draw(
        float f,
        float f2,
        float f3,
        float f4,
        float[] floats,
        int i,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10
    ) {
        float f11 = Math.max(f8, 4.0F);
        drawGlass(
            f - f11,
            f2 - f11,
            f3 + f11 * 2.0F,
            f4 + f11 * 2.0F,
            f,
            f2,
            f3,
            f4,
            f,
            f2,
            f3,
            f4,
            floats,
            i,
            f5,
            f6,
            f7,
            f8,
            f9,
            f10,
            0.0F,
            1
        );
    }

    public static void drawMerged(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        int i,
        float f10,
        float f11,
        float f12,
        float f13,
        float f14,
        float f15,
        float f16
    ) {
        float f17 = Math.max(0.0F, f16);
        float f18 = Math.min(f, f5) - f17;
        float f19 = Math.min(f2, f6) - f17;
        float f20 = Math.max(f + f3, f5 + f7) + f17;
        float f21 = Math.max(f2 + f4, f6 + f8) + f17;
        drawGlass(
            f18,
            f19,
            f20 - f18,
            f21 - f19,
            f,
            f2,
            f3,
            f4,
            f5,
            f6,
            f7,
            f8,
            new float[]{f9, f9, f9, f9},
            i,
            f10,
            f11,
            f12,
            f13,
            f14,
            f15,
            f16,
            2
        );
    }

    private static void drawGlass(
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
        float f12,
        float[] floats,
        int i,
        float f13,
        float f14,
        float f15,
        float f16,
        float f17,
        float f18,
        float f19,
        int i2
    ) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && !(f13 <= 0.01F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                GpuTextureView gpuTextureView = SceneSnapshot.ensureSnapshot(client);
                if (gpuTextureView != null) {
                    ensureInitialized();
                    float textureWidth = client.getFramebuffer().textureWidth;
                    float textureHeight = client.getFramebuffer().textureHeight;
                    boolean inOverlayMode = Render2D.inOverlayMode;
                    float f22 = inOverlayMode ? textureWidth / 2.0F : client.getWindow().getScaledWidth();
                    float f23 = inOverlayMode ? textureHeight / 2.0F : client.getWindow().getScaledHeight();
                    float f24 = inOverlayMode ? 2.0F : (f22 > 0.0F ? textureWidth / f22 : 1.0F);
                    uniformData.clear();
                    uniformData.putFloat(f);
                    uniformData.putFloat(f2);
                    uniformData.putFloat(f3);
                    uniformData.putFloat(f4);
                    uniformData.putFloat(f22);
                    uniformData.putFloat(f23);
                    uniformData.putFloat(f24);
                    uniformData.putFloat(f13);
                    uniformData.putFloat(textureWidth);
                    uniformData.putFloat(textureHeight);
                    uniformData.putFloat(0.0F);
                    uniformData.putFloat(0.0F);
                    uniformData.putFloat(Math.max(0.0F, floats[0]));
                    uniformData.putFloat(Math.max(0.0F, floats[1]));
                    uniformData.putFloat(Math.max(0.0F, floats[2]));
                    uniformData.putFloat(Math.max(0.0F, floats[3]));
                    uniformData.putFloat(0.0F);
                    uniformData.putFloat(0.0F);
                    uniformData.putFloat(0.0F);
                    uniformData.putFloat(0.0F);
                    float f25 = (i >> 24 & 0xFF) / 255.0F;
                    float f26 = (i >> 16 & 0xFF) / 255.0F;
                    float f27 = (i >> 8 & 0xFF) / 255.0F;
                    float f28 = (i & 0xFF) / 255.0F;
                    uniformData.putFloat(f26);
                    uniformData.putFloat(f27);
                    uniformData.putFloat(f28);
                    uniformData.putFloat(f25);
                    uniformData.putFloat(Math.max(0.0F, f14));
                    uniformData.putFloat(Math.max(0.0F, f15));
                    uniformData.putFloat(Math.max(0.0F, f16));
                    uniformData.putFloat(Math.max(0.0F, f17));
                    uniformData.putFloat(f5);
                    uniformData.putFloat(f6);
                    uniformData.putFloat(f7);
                    uniformData.putFloat(f8);
                    uniformData.putFloat(i2 > 1 ? f9 : f5);
                    uniformData.putFloat(i2 > 1 ? f10 : f6);
                    uniformData.putFloat(i2 > 1 ? f11 : f7);
                    uniformData.putFloat(i2 > 1 ? f12 : f8);
                    uniformData.putFloat(i2 >= 2 ? 2.0F : 1.0F);
                    uniformData.putFloat(Math.max(0.0F, f19));
                    uniformData.putFloat(Math.max(0.0F, f18));
                    uniformData.putFloat((float)(System.currentTimeMillis() % 1000000L) / 1000.0F);
                    uniformData.flip();
                    GpuBuffer buffer = nextUniformBuffer();
                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                    commandEncoder.writeToBuffer(buffer.slice(0L, uniformData.remaining()), uniformData);
                    GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                        .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                    GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

                    try (RenderPass renderPass = commandEncoder.createRenderPass(
                            () -> "client:liquid_glass_pass",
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
                        renderPass.setUniform("LiquidGlassData", buffer);
                        renderPass.draw(0, 6);
                    }
                }
            }
        }
    }

    public void close() {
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
}
