package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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
public class GlassCompositor {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/glass_composite");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/glass_composite");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/glass_composite");
    private static final BlendFunction BLEND_FUNCTION = new BlendFunction(
        SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("GlassData", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneSampler")
            .withSampler("BlurSampler")
            .withSampler("MaskSampler")
            .withBlend(BLEND_FUNCTION)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int UNIFORM_BYTES = 80;
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:glass_composite_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.initialized = true;
        }
    }

    public void composite(
        GpuTextureView colorAttachment,
        GpuTextureView gpuTextureView,
        GpuTextureView gpuTextureView2,
        GpuTextureView gpuTextureView3,
        int i,
        int i2,
        float f,
        boolean flag2,
        int i3,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11
    ) {
        this.ensureInitialized();
        this.writeUniforms(i, i2, f, flag2, i3, f2, f3, f4, f5, f6, f7, f8, f9, f10, f11);
        int remaining = this.uniformData.remaining();
        if (this.uniformBuffer == null || this.uniformBuffer.size() < remaining) {
            if (this.uniformBuffer != null) {
                this.uniformBuffer.close();
            }

            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:glass_composite_uniform", 136, remaining);
        }

        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:glass_composite_pass", colorAttachment, OptionalInt.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("SceneSampler", gpuTextureView, sampler);
            renderPass.bindTexture("BlurSampler", gpuTextureView2, sampler);
            renderPass.bindTexture("MaskSampler", gpuTextureView3, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("GlassData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    private void writeUniforms(
        int i,
        int i2,
        float f,
        boolean flag2,
        int i3,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11
    ) {
        this.uniformData.clear();
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(f);
        this.uniformData.putFloat(flag2 ? 1.0F : 0.0F);
        float f12 = (i3 >> 24 & 0xFF) / 255.0F;
        float f13 = (i3 >> 16 & 0xFF) / 255.0F;
        float f14 = (i3 >> 8 & 0xFF) / 255.0F;
        float f15 = (i3 & 0xFF) / 255.0F;
        this.uniformData.putFloat(f13);
        this.uniformData.putFloat(f14);
        this.uniformData.putFloat(f15);
        this.uniformData.putFloat(f12);
        this.uniformData.putFloat(f2);
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(f4);
        this.uniformData.putFloat(0.0F);
        float f16 = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
        this.uniformData.putFloat(f16);
        this.uniformData.putFloat(f5);
        this.uniformData.putFloat(f6);
        this.uniformData.putFloat(f7);
        this.uniformData.putFloat(f8);
        this.uniformData.putFloat(f9);
        this.uniformData.putFloat(f10);
        this.uniformData.putFloat(f11);
        this.uniformData.flip();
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
