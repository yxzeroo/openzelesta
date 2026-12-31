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
public class BurnTrailRenderer {
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
        SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO
    );
    private static final BlendFunction ADDITIVE_BLEND = new BlendFunction(
        SourceFactor.ONE, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/burn_glow"))
            .withVertexShader(Identifier.of("client", "core/burn_glow"))
            .withFragmentShader(Identifier.of("client", "core/burn_glow"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
            .withSampler("HandSampler")
            .withSampler("MaskSampler")
            .withBlend(REPLACE_BLEND)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline TRAIL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/burn_trail"))
            .withVertexShader(Identifier.of("client", "core/burn_trail"))
            .withFragmentShader(Identifier.of("client", "core/burn_trail"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
            .withSampler("TrailSampler")
            .withSampler("GlowSampler")
            .withSampler("HandSampler")
            .withSampler("MaskSampler")
            .withBlend(REPLACE_BLEND)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline COMPOSITE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/burn_composite"))
            .withVertexShader(Identifier.of("client", "core/burn_composite"))
            .withFragmentShader(Identifier.of("client", "core/burn_composite"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("BurnData", UniformType.UNIFORM_BUFFER)
            .withSampler("MaskSampler")
            .withSampler("GlowSampler")
            .withSampler("TrailSampler")
            .withBlend(ADDITIVE_BLEND)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int UNIFORM_BYTES = 64;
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
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:burn_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.initialized = true;
        }
    }

    public void updateUniforms(
        int i,
        int i2,
        boolean flag2,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int i3,
        float f9
    ) {
        this.ensureInitialized();
        this.uniformData.clear();
        float f10 = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(f10);
        this.uniformData.putFloat(flag2 ? 1.0F : 0.0F);
        this.uniformData.putFloat(f);
        this.uniformData.putFloat(f2);
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(f4);
        this.uniformData.putFloat(f5);
        this.uniformData.putFloat(f6);
        this.uniformData.putFloat(f7);
        this.uniformData.putFloat(f8);
        this.uniformData.putFloat((i3 >> 16 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 >> 8 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 & 0xFF) / 255.0F);
        this.uniformData.putFloat(f9);
        this.uniformData.flip();
        int remaining = this.uniformData.remaining();
        if (this.uniformBuffer == null || this.uniformBuffer.size() < remaining) {
            if (this.uniformBuffer != null) {
                this.uniformBuffer.close();
            }

            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:burn_uniform", 136, remaining);
        }

        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
    }

    public void renderGlow(GpuTextureView colorAttachment, GpuTextureView gpuTextureView, GpuTextureView gpuTextureView2) {
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:burn_glow_pass", colorAttachment, OptionalInt.of(0))) {
            renderPass.setPipeline(GLOW_PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("HandSampler", gpuTextureView, sampler);
            renderPass.bindTexture("MaskSampler", gpuTextureView2, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("BurnData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    public void renderTrail(GpuTextureView colorAttachment, GpuTextureView gpuTextureView, GpuTextureView gpuTextureView2, GpuTextureView gpuTextureView3, GpuTextureView gpuTextureView4) {
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:burn_trail_pass", colorAttachment, OptionalInt.of(0))) {
            renderPass.setPipeline(TRAIL_PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("TrailSampler", gpuTextureView, sampler);
            renderPass.bindTexture("GlowSampler", gpuTextureView2, sampler);
            renderPass.bindTexture("HandSampler", gpuTextureView3, sampler);
            renderPass.bindTexture("MaskSampler", gpuTextureView4, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("BurnData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    public void composite(GpuTextureView colorAttachment, GpuTextureView gpuTextureView, GpuTextureView gpuTextureView2, GpuTextureView gpuTextureView3) {
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:burn_composite_pass", colorAttachment, OptionalInt.empty())) {
            renderPass.setPipeline(COMPOSITE_PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("MaskSampler", gpuTextureView, sampler);
            renderPass.bindTexture("GlowSampler", gpuTextureView2, sampler);
            renderPass.bindTexture("TrailSampler", gpuTextureView3, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("BurnData", this.uniformBuffer);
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
