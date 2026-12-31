package zelesta.topka.features.cosmetic.preview;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.other.utils.render.DrawBatcher;

@Environment(EnvType.CLIENT)
public final class CapePreviewPipeline implements DrawBatcher.Owner {
    public static final CapePreviewPipeline INSTANCE = new CapePreviewPipeline();
    private static final float FLOAT_2_0 = 2.0F;
    private static final int VERTEX_BYTES = 24;
    private static final int QUAD_BYTES = 96;
    private static final int UNIFORM_BYTES = 80;
    private static final int INITIAL_QUADS = 2048;
    public static final RenderPipeline TEXTURED = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(CosmeticResources.id("pipeline/cosmetic_preview"))
            .withVertexShader(Identifier.of("client", "core/cosmetic_preview"))
            .withFragmentShader(Identifier.of("client", "core/cosmetic_preview"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withUniform("PreviewData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .build()
    );
    public static final RenderPipeline STARFIELD = registerPipeline("cape_starfield");
    public static final RenderPipeline HOLY = registerPipeline("cape_holy");
    private final List<DrawCall> drawCalls = new ArrayList<>();
    private final List<AbstractTexture> drawTextures = new ArrayList<>();
    private final Matrix4f projectionMatrix = new Matrix4f();
    private ByteBuffer vertexData = MemoryUtil.memAlloc(196608);
    private final ByteBuffer uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
    private GpuBuffer vertexBuffer;
    private GpuBuffer uniformBuffer;
    private RenderPipeline batchPipeline;
    private Identifier batchTexture;
    private int batchStart;
    private int quadCount;

    private CapePreviewPipeline() {
    }

    private static RenderPipeline registerPipeline(String text) {
        return RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(CosmeticResources.id("pipeline/preview_" + text))
                .withVertexShader(CosmeticResources.id("core/preview_cape"))
                .withFragmentShader(CosmeticResources.id("core/" + text))
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
                .withUniform("PreviewData", UniformType.UNIFORM_BUFFER)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(true)
                .withCull(false)
                .build()
        );
    }

    public void quad(RenderPipeline renderPipeline, Identifier batchTexture, float[] floats, int i) {
        if (renderPipeline != this.batchPipeline || batchTexture != null && !batchTexture.equals(this.batchTexture)) {
            this.endBatch();
            this.batchPipeline = renderPipeline;
            this.batchTexture = batchTexture;
            this.batchStart = this.quadCount;
        }

        if (this.vertexData.remaining() < 96) {
            this.vertexData = MemoryUtil.memRealloc(this.vertexData, this.vertexData.capacity() * 2);
        }

        for (int j = 0; j < 4; j++) {
            int i2 = j * 5;
            this.vertexData
                .putFloat(floats[i2])
                .putFloat(floats[i2 + 1])
                .putFloat(floats[i2 + 2])
                .putFloat(floats[i2 + 3])
                .putFloat(floats[i2 + 4])
                .put((byte)(i >> 16))
                .put((byte)(i >> 8))
                .put((byte)i)
                .put((byte)(i >>> VERTEX_BYTES));
        }

        this.quadCount++;
    }

    public void submit() {
        this.endBatch();
        if (!this.drawCalls.isEmpty()) {
            if (DrawBatcher.isEnabled()) {
                DrawBatcher.register(this);
            } else {
                DrawBatcher.flushPending();
                DrawBatcher.drawImmediate(this);
            }
        }
    }

    private void endBatch() {
        if (this.batchPipeline != null && this.quadCount > this.batchStart) {
            this.drawCalls.add(new DrawCall(this.batchPipeline, this.batchTexture, this.batchStart, this.quadCount - this.batchStart));
        }

        this.batchPipeline = null;
        this.batchTexture = null;
        this.batchStart = this.quadCount;
    }

    @Override
    public int batchLayer() {
        return 2;
    }

    @Override
    public void uploadBatch(CommandEncoder commandEncoder) {
        int length = this.quadCount * 96;
        if (this.vertexBuffer == null || this.vertexBuffer.size() < length) {
            if (this.vertexBuffer != null) {
                this.vertexBuffer.close();
            }

            this.vertexBuffer = RenderSystem.getDevice()
                .createBuffer(() -> "zelesta:cosmetic_preview_vertices", 40, this.vertexData.capacity());
        }

        if (this.uniformBuffer == null) {
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "zelesta:cosmetic_preview_uniform", 136, 80L);
        }

        MinecraftClient client = MinecraftClient.getInstance();
        commandEncoder.clearDepthTexture(client.getFramebuffer().getDepthAttachment(), 1.0);
        this.drawTextures.clear();

        for (DrawCall drawCall : this.drawCalls) {
            this.drawTextures.add(drawCall.texture() == null ? null : client.getTextureManager().getTexture(drawCall.texture()));
        }

        this.projectionMatrix
            .setOrtho(
                0.0F,
                client.getWindow().getFramebufferWidth() / 2.0F,
                client.getWindow().getFramebufferHeight() / 2.0F,
                0.0F,
                -1000.0F,
                1000.0F
            );
        this.uniformData.clear();
        this.projectionMatrix.get(this.uniformData);
        this.uniformData.position(64);
        this.uniformData.putFloat(1.0F).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        this.uniformData.flip();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(0L, 80L), this.uniformData);
        ByteBuffer duplicate = this.vertexData.duplicate();
        duplicate.flip();
        commandEncoder.writeToBuffer(this.vertexBuffer.slice(0L, length), duplicate);
    }

    @Override
    public void drawBatch(RenderPass renderPass) {
        ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
        GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(this.quadCount * 6);

        for (int i = 0; i < this.drawCalls.size(); i++) {
            DrawCall drawCall = this.drawCalls.get(i);
            renderPass.setPipeline(drawCall.pipeline());
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
            renderPass.setUniform("PreviewData", this.uniformBuffer);
            AbstractTexture abstractTexture = this.drawTextures.get(i);
            if (abstractTexture != null) {
                GpuTextureView glTextureView = abstractTexture.getGlTextureView();
                if (glTextureView != null && !glTextureView.isClosed()) {
                    renderPass.bindTexture("Sampler0", glTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                    renderPass.drawIndexed(0, drawCall.firstQuad() * 6, drawCall.quadCount() * 6, 1);
                }
            }
        }
    }

    @Override
    public void discardBatch() {
        this.drawCalls.clear();
        this.drawTextures.clear();
        this.vertexData.clear();
        this.quadCount = 0;
        this.batchPipeline = null;
        this.batchTexture = null;
        this.batchStart = 0;
    }

    @Environment(EnvType.CLIENT)
    private record DrawCall(RenderPipeline pipeline, Identifier texture, int firstQuad, int quadCount) {
    }
}
