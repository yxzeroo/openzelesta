package zelesta.topka.other.screen.clickgui;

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
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import zelesta.engine.Client;

@Environment(EnvType.CLIENT)
public final class ThemeTransition {
    private static final long DURATION_MILLIS = 2800L;
    private static final long STYLE_DURATION_MILLIS = 1500L;
    private static final int UNIFORM_SIZE = 64;
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final RenderPipeline INFECT_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/theme_infect"))
            .withVertexShader(Identifier.of("client", "core/shockwave"))
            .withFragmentShader(Identifier.of("client", "core/theme_infect"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("InfectData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static boolean active = false;
    private static long startMillis = 0L;
    private static float originX = 0.0F;
    private static float originY = 0.0F;
    private static int edgeColor = 0;
    private static boolean showEdge = true;
    private static long durationMillis = 2800L;
    private static float[] activeRect;
    private static float[] pendingRect;
    private static float liveOriginX;
    private static float liveOriginY;
    private static GpuBuffer uniformBuffer;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static GpuTexture snapshotTexture;
    private static GpuTextureView snapshotTextureView;
    private static GpuTexture newFrameTexture;
    private static GpuTextureView newFrameView;
    private static int frameWidth;
    private static int frameHeight;

    private ThemeTransition() {
    }

    public static void start(float f, float f2, int i) {
        capture(f, f2, i, true);
    }

    public static void keepLive(float f, float f2, float f3, float f4, float liveOriginX2, float liveOriginY2) {
        pendingRect = new float[]{f, f2, f3, f4};
        liveOriginX = liveOriginX2;
        liveOriginY = liveOriginY2;
    }

    public static void startStyle() {
        MinecraftClient client = MinecraftClient.getInstance();
        float[] amountArray = pendingRect;
        pendingRect = null;
        if (amountArray != null) {
            capture(liveOriginX, liveOriginY, 0, false);
        } else {
            capture(client.getWindow().getScaledWidth() / 2.0F, client.getWindow().getScaledHeight() / 2.0F, 0, false);
        }

        activeRect = amountArray;
        durationMillis = STYLE_DURATION_MILLIS;
    }

    private static void capture(float originX2, float originY2, int edgeColor2, boolean showEdge2) {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer != null && framebuffer.getColorAttachment() != null) {
            int width = framebuffer.textureWidth;
            int height = framebuffer.textureHeight;
            if (width > 0 && height > 0) {
                ensureResources(width, height);
                RenderSystem.getDevice()
                    .createCommandEncoder()
                    .copyTextureToTexture(framebuffer.getColorAttachment(), snapshotTexture, 0, 0, 0, 0, 0, width, height);
                originX = originX2;
                originY = originY2;
                edgeColor = edgeColor2;
                showEdge = showEdge2;
                activeRect = null;
                durationMillis = 2800L;
                startMillis = System.currentTimeMillis();
                active = true;
            }
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static void render() {
        if (active) {
            float f = (float)(System.currentTimeMillis() - startMillis) / (float)durationMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer framebuffer = client.getFramebuffer();
            if (!(f >= 1.0F)
                && framebuffer != null
                && framebuffer.getColorAttachment() != null
                && framebuffer.textureWidth == frameWidth
                && framebuffer.textureHeight == frameHeight) {
                Client.get().render2D().flushAll();
                float scaleFactor = client.getWindow().getScaleFactor();
                uniformData.clear();
                uniformData.putFloat(frameWidth).putFloat(frameHeight).putFloat(f).putFloat((float)(System.currentTimeMillis() - startMillis) / 1000.0F);
                uniformData.putFloat(originX * scaleFactor)
                    .putFloat(frameHeight - originY * scaleFactor)
                    .putFloat((float)Math.hypot(frameWidth, frameHeight))
                    .putFloat(scaleFactor);
                uniformData.putFloat((edgeColor >> 16 & 0xFF) / 255.0F)
                    .putFloat((edgeColor >> 8 & 0xFF) / 255.0F)
                    .putFloat((edgeColor & 0xFF) / 255.0F)
                    .putFloat(showEdge ? 1.0F : 0.0F);
                if (activeRect != null) {
                    uniformData.putFloat(activeRect[0] * scaleFactor)
                        .putFloat(frameHeight - (activeRect[1] + activeRect[3]) * scaleFactor)
                        .putFloat((activeRect[0] + activeRect[2]) * scaleFactor)
                        .putFloat(frameHeight - activeRect[1] * scaleFactor);
                } else {
                    uniformData.putFloat(0.0F).putFloat(0.0F).putFloat(-1.0F).putFloat(-1.0F);
                }

                uniformData.flip();
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), newFrameTexture, 0, 0, 0, 0, 0, frameWidth, frameHeight);
                commandEncoder.writeToBuffer(uniformBuffer.slice(), uniformData);
                GpuBufferSlice slice = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

                try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "client:theme_infect_pass",
                        framebuffer.getColorAttachmentView(),
                        OptionalInt.empty(),
                        framebuffer.getDepthAttachmentView(),
                        OptionalDouble.empty()
                    )) {
                    renderPass.setPipeline(INFECT_PIPELINE);
                    renderPass.setVertexBuffer(0, vertexBuffer);
                    renderPass.bindTexture("Sampler0", snapshotTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                    renderPass.bindTexture("Sampler1", newFrameView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.setUniform("InfectData", uniformBuffer);
                    renderPass.draw(0, 6);
                }
            } else {
                active = false;
            }
        }
    }

    private static void ensureResources(int width, int height) {
        if (uniformBuffer == null) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:theme_infect_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:theme_infect_uniform", 136, 64L);
        }

        if (snapshotTexture == null || width != frameWidth || height != frameHeight) {
            if (snapshotTexture != null) {
                snapshotTextureView.close();
                snapshotTexture.close();
                newFrameView.close();
                newFrameTexture.close();
            }

            snapshotTexture = createFrameTexture("client:theme_infect_old", width, height);
            snapshotTextureView = RenderSystem.getDevice().createTextureView(snapshotTexture);
            newFrameTexture = createFrameTexture("client:theme_infect_new", width, height);
            newFrameView = RenderSystem.getDevice().createTextureView(newFrameTexture);
            frameWidth = width;
            frameHeight = height;
        }
    }

    private static GpuTexture createFrameTexture(String text, int width, int height) {
        return RenderSystem.getDevice().createTexture(() -> text, 5, TextureFormat.RGBA8, width, height, 1, 1);
    }
}
