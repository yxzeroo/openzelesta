package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.List;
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
public class ShockwavePipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/shockwave");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/shockwave");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/shockwave");
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final int UNIFORM_BYTES = 272;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("ShockwaveData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneTextureView;
    private ByteBuffer uniformData;
    private int textureWidth;
    private int textureHeight;
    private boolean initialized;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shockwave_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shockwave_uniform", 136, 272L);
            this.initialized = true;
        }
    }

    private void ensureSceneTexture(int width, int height) {
        if (this.sceneTexture == null || width != this.textureWidth || height != this.textureHeight) {
            if (this.sceneTextureView != null) {
                this.sceneTextureView.close();
                this.sceneTextureView = null;
            }

            if (this.sceneTexture != null) {
                this.sceneTexture.close();
                this.sceneTexture = null;
            }

            this.sceneTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:shockwave_scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.textureWidth = width;
            this.textureHeight = height;
        }
    }

    public void draw(List<Shockwave> datas) {
        this.draw(datas, 0.0F);
    }

    public void draw(List<Shockwave> datas, float f) {
        if (datas != null && (!datas.isEmpty() || !(f <= 0.0F))) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getFramebuffer() != null) {
                if (client.getFramebuffer().getColorAttachment() != null) {
                    this.ensureInitialized();
                    int width = client.getFramebuffer().textureWidth;
                    int height = client.getFramebuffer().textureHeight;
                    if (width > 0 && height > 0) {
                        this.ensureSceneTexture(width, height);
                        DrawBatcher.flushPending();
                        this.uniformData.clear();
                        this.uniformData.putFloat(width);
                        this.uniformData.putFloat(height);
                        this.uniformData.putFloat(Math.min(datas.size(), 8));
                        this.uniformData.putFloat(f);

                        for (int i = 0; i < 8; i++) {
                            if (i < datas.size()) {
                                Shockwave data = datas.get(i);
                                this.uniformData.putFloat(data.originX());
                                this.uniformData.putFloat(data.originY());
                                this.uniformData.putFloat(data.radius());
                                this.uniformData.putFloat(data.thickness());
                                this.uniformData.putFloat(data.strength());
                                this.uniformData.putFloat(data.chroma());
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                            } else {
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                                this.uniformData.putFloat(0.0F);
                            }
                        }

                        this.uniformData.flip();
                        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                        commandEncoder.copyTextureToTexture(client.getFramebuffer().getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, width, height);
                        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
                        GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                            .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

                        try (RenderPass renderPass = commandEncoder.createRenderPass(
                                () -> "client:shockwave_pass",
                                client.getFramebuffer().getColorAttachmentView(),
                                OptionalInt.empty(),
                                client.getFramebuffer().getDepthAttachmentView(),
                                OptionalDouble.empty()
                            )) {
                            ScissorUtil.apply(renderPass);
                            renderPass.setPipeline(PIPELINE);
                            renderPass.setVertexBuffer(0, this.vertexBuffer);
                            renderPass.bindTexture("Sampler0", this.sceneTextureView, sampler);
                            RenderSystem.bindDefaultUniforms(renderPass);
                            renderPass.setUniform("DynamicTransforms", slice);
                            renderPass.setUniform("ShockwaveData", this.uniformBuffer);
                            renderPass.draw(0, 6);
                        }
                    }
                }
            }
        }
    }

    public void close() {
        if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
        }

        if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
        }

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

        this.textureWidth = 0;
        this.textureHeight = 0;
        this.initialized = false;
    }

    @Environment(EnvType.CLIENT)
    public record Shockwave(float originX, float originY, float radius, float thickness, float strength, float chroma) {
    }
}
