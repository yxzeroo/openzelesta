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
public class MaskPass {
    private final boolean keepColor;
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/mask_diff");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/mask_diff");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/mask_diff");
    private static final BlendFunction BLEND_FUNCTION = new BlendFunction(
        SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("MaskData", UniformType.UNIFORM_BUFFER)
            .withSampler("BeforeSampler")
            .withSampler("AfterSampler")
            .withSampler("DepthBeforeSampler")
            .withSampler("DepthAfterSampler")
            .withBlend(BLEND_FUNCTION)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int UNIFORM_BYTES = 32;
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;

    public MaskPass() {
        this(false);
    }

    public MaskPass(boolean keepColor) {
        this.keepColor = keepColor;
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(32);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:mask_diff_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.initialized = true;
        }
    }

    public void createMask(
        GpuTextureView gpuTextureView, GpuTextureView gpuTextureView2, GpuTextureView gpuTextureView3, GpuTextureView gpuTextureView4, GpuTextureView gpuTextureView5, int i, int i2
    ) {
        this.createMask(gpuTextureView, gpuTextureView2, gpuTextureView3, gpuTextureView4, gpuTextureView5, i, i2, 0, false, 0.0F);
    }

    public void createMask(
        GpuTextureView colorAttachment,
        GpuTextureView gpuTextureView,
        GpuTextureView gpuTextureView2,
        GpuTextureView gpuTextureView3,
        GpuTextureView gpuTextureView4,
        int i,
        int i2,
        int i3,
        boolean flag3,
        float f
    ) {
        this.ensureInitialized();
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler sampler2 = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        this.writeUniforms(i, i2, i3, flag3, f);
        int remaining = this.uniformData.remaining();
        if (this.uniformBuffer == null || this.uniformBuffer.size() < remaining) {
            if (this.uniformBuffer != null) {
                this.uniformBuffer.close();
            }

            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:mask_diff_uniform", 136, remaining);
        }

        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:mask_diff_pass", colorAttachment, OptionalInt.of(0))) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("BeforeSampler", gpuTextureView, sampler);
            renderPass.bindTexture("AfterSampler", gpuTextureView2, sampler);
            renderPass.bindTexture("DepthBeforeSampler", gpuTextureView3, sampler2);
            renderPass.bindTexture("DepthAfterSampler", gpuTextureView4, sampler2);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("MaskData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    private void writeUniforms(int i, int i2, int i3, boolean flag3, float f) {
        this.uniformData.clear();
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(this.keepColor ? 1.0F : 0.0F);
        this.uniformData.putFloat(flag3 ? 1.0F : 0.0F);
        this.uniformData.putFloat((i3 >> 16 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 >> 8 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i3 & 0xFF) / 255.0F);
        this.uniformData.putFloat(f);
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
