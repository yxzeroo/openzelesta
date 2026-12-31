package zelesta.topka.other.utils.render.shader;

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
import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class ScanWorldPass {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/scanworld_composite");
    private static final Identifier SHADER_ID = Identifier.of("client", "core/scanworld_composite");
    private static final BlendFunction BLEND_FUNCTION = new BlendFunction(
        SourceFactor.ONE, DestFactor.ONE, SourceFactor.ONE, DestFactor.ONE
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(SHADER_ID)
            .withFragmentShader(SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("ScanData", UniformType.UNIFORM_BUFFER)
            .withSampler("DepthSampler")
            .withBlend(BLEND_FUNCTION)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int UNIFORM_BYTES = 256;
    private static final int UNIFORM_BUFFER_COUNT = 16;
    private GpuBuffer[] uniformBuffers;
    private int nextUniformIndex;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:scanworld_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffers = new GpuBuffer[16];
            this.initialized = true;
        }
    }

    private GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = this.uniformBuffers[this.nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex = this.nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:scanworld_uniform_" + nextUniformIndex, 136, 256L);
            this.uniformBuffers[this.nextUniformIndex] = buffer;
        }

        this.nextUniformIndex = (this.nextUniformIndex + 1) % 16;
        return buffer;
    }

    public void render(
        GpuTextureView colorAttachment,
        GpuTextureView gpuTextureView,
        int i,
        int i2,
        Vec3d vec,
        Vec3d vec2,
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        float f,
        float f2,
        float f3,
        Color color,
        Color color2,
        Color color3,
        Color color4
    ) {
        this.ensureInitialized();
        this.writeUniforms(i, i2, vec, vec2, matrix4f, matrix4f2, f, f2, f3, color, color2, color3, color4);
        GpuBuffer buffer = this.nextUniformBuffer();
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.writeToBuffer(buffer.slice(0L, this.uniformData.remaining()), this.uniformData);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:scanworld_pass", colorAttachment, OptionalInt.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("DepthSampler", gpuTextureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", slice);
            renderPass.setUniform("ScanData", buffer);
            renderPass.draw(0, 6);
        }
    }

    private void writeUniforms(
        int i,
        int i2,
        Vec3d vec,
        Vec3d vec2,
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        float f,
        float f2,
        float f3,
        Color color,
        Color color2,
        Color color3,
        Color color4
    ) {
        this.uniformData.clear();
        putMatrix(this.uniformData, matrix4f);
        putMatrix(this.uniformData, matrix4f2);
        this.uniformData.putFloat((float)vec.x);
        this.uniformData.putFloat((float)vec.y);
        this.uniformData.putFloat((float)vec.z);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat((float)vec2.x);
        this.uniformData.putFloat((float)vec2.y);
        this.uniformData.putFloat((float)vec2.z);
        this.uniformData.putFloat(f);
        putColor(this.uniformData, color);
        putColor(this.uniformData, color2);
        putColor(this.uniformData, color3);
        putColor(this.uniformData, color4);
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(f2);
        this.uniformData.putFloat((float)(System.currentTimeMillis() % 1000000L) / 1000.0F);
        this.uniformData.putFloat(f3);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.putFloat(0.0F);
        this.uniformData.flip();
    }

    private static void putColor(ByteBuffer byteBuffer, Color color) {
        byteBuffer.putFloat(color.getRed() / 255.0F);
        byteBuffer.putFloat(color.getGreen() / 255.0F);
        byteBuffer.putFloat(color.getBlue() / 255.0F);
        byteBuffer.putFloat(color.getAlpha() / 255.0F);
    }

    private static void putMatrix(ByteBuffer byteBuffer, Matrix4f matrix4f) {
        byteBuffer.putFloat(matrix4f.m00()).putFloat(matrix4f.m01()).putFloat(matrix4f.m02()).putFloat(matrix4f.m03());
        byteBuffer.putFloat(matrix4f.m10()).putFloat(matrix4f.m11()).putFloat(matrix4f.m12()).putFloat(matrix4f.m13());
        byteBuffer.putFloat(matrix4f.m20()).putFloat(matrix4f.m21()).putFloat(matrix4f.m22()).putFloat(matrix4f.m23());
        byteBuffer.putFloat(matrix4f.m30()).putFloat(matrix4f.m31()).putFloat(matrix4f.m32()).putFloat(matrix4f.m33());
    }

    public void close() {
        if (this.uniformBuffers != null) {
            for (int i = 0; i < this.uniformBuffers.length; i++) {
                if (this.uniformBuffers[i] != null) {
                    this.uniformBuffers[i].close();
                    this.uniformBuffers[i] = null;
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
}
