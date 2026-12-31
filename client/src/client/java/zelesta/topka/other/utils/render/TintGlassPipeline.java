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
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.other.screen.clickgui.GuiGlass;

@Environment(EnvType.CLIENT)
public final class TintGlassPipeline {
    private static final int MAX_PANES = 64;
    private static final int UNIFORM_BYTES = 4256;
    private static final int BLUR_UNIFORM_BYTES = 256;
    private static final int BLUR_DOWNSCALE = 2;
    private static final float BLUR_PADDING = 32.0F;
    private static final float OPAQUE_ALPHA = 1.0F;
    private static final float NO_EFFECT = 0.0F;
    private static final int MATRIX_BYTES = 64;
    private static final float SMOKE_ALPHA = 0.35F;
    private static final float SMOKE_STRENGTH = 1.5F;
    private static RenderPipeline glassPipeline;
    private static RenderPipeline blurPipeline;
    private static final List<GpuBuffer> UNIFORM_BUFFERS = new ArrayList<>();
    private static GpuBuffer uniformBuffer;
    private static GpuBuffer verticalBlurUniformBuffer;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static GpuTexture blurTexture;
    private static GpuTextureView blurTextureView;
    private static GpuTexture verticalBlurTexture;
    private static GpuTextureView verticalBlurView;
    private static int sourceWidth;
    private static int sourceHeight;
    private static int blurWidth;
    private static int blurHeight;
    private static boolean initialized;
    private static long frameToken = -1L;
    private static float frameBlurRadius;
    private static final List<Pane> PENDING_PANES = new ArrayList<>();

    public static void markNewFrame() {
        SceneSnapshot.markNewFrame();
    }

    private TintGlassPipeline() {
    }

    public static void requestGlass(
        float x,
        float y,
        float width,
        float height,
        float f,
        float blurRadius,
        float alpha,
        float smoothing,
        float red,
        float green,
        float blue,
        float tintAlpha
    ) {
        if (!(alpha <= 0.001F) && !(width <= 0.0F) && !(height <= 0.0F)) {
            if (PENDING_PANES.size() >= 64) {
                flush();
            }

            float topLeft = Math.min(f, Math.min(width, height) * 0.5F);
            PENDING_PANES.add(
                new Pane(
                    x, y, width, height, topLeft, topLeft, topLeft, topLeft, blurRadius, alpha, smoothing, red, green, blue, tintAlpha, 0.0F
                )
            );
        }
    }

    public static void requestGlass(
        float x,
        float y,
        float width,
        float height,
        float topLeft,
        float topRight,
        float bottomRight,
        float bottomLeft,
        float blurRadius,
        float alpha,
        float smoothing,
        float red,
        float green,
        float blue,
        float tintAlpha
    ) {
        if (!(alpha <= 0.001F) && !(width <= 0.0F) && !(height <= 0.0F)) {
            if (PENDING_PANES.size() >= 64) {
                flush();
            }

            PENDING_PANES.add(
                new Pane(
                    x, y, width, height, topLeft, topRight, bottomRight, bottomLeft, blurRadius, alpha, smoothing, red, green, blue, tintAlpha, 0.0F
                )
            );
        }
    }

    public static void requestMultiplyGlass(
        float x,
        float y,
        float width,
        float height,
        float f,
        float f2,
        float f3,
        float f4,
        float blurRadius,
        float alpha,
        float smoothing,
        float red,
        float green,
        float blue
    ) {
        if (!(alpha <= 0.001F) && !(width <= 0.0F) && !(height <= 0.0F)) {
            if (PENDING_PANES.size() >= 64) {
                flush();
            }

            float f5 = Math.min(width, height) * 0.5F;
            PENDING_PANES.add(
                new Pane(
                    x,
                    y,
                    width,
                    height,
                    Math.min(f, f5),
                    Math.min(f2, f5),
                    Math.min(f3, f5),
                    Math.min(f4, f5),
                    blurRadius,
                    alpha,
                    smoothing,
                    red,
                    green,
                    blue,
                    1.0F,
                    1.0F
                )
            );
        }
    }

    public static void requestGlass(
        float f, float f2, float width, float height, float f5, float blurRadius, float alpha, float smoothing, float tintAlpha
    ) {
        requestGlass(f, f2, width, height, f5, blurRadius, alpha, smoothing, 0.0F, 0.0F, 0.0F, tintAlpha);
    }

    static boolean hasPending() {
        return !PENDING_PANES.isEmpty();
    }

    public static void flush() {
        drawPending(0, 0.0F);
    }

    public static void drawWindow(
        float f, float f2, float width, float height, float f5, float blurRadius, float alpha, int i, int i2, float tintAlpha, float f9
    ) {
        flush();
        requestGlass(
            f,
            f2,
            width,
            height,
            f5,
            blurRadius,
            alpha,
            0.0F,
            (i >> 16 & 0xFF) / 255.0F,
            (i >> 8 & 0xFF) / 255.0F,
            (i & 0xFF) / 255.0F,
            tintAlpha
        );
        drawPending(i2, f9);
    }

    private static void drawPending(int i, float f) {
        if (!PENDING_PANES.isEmpty()) {
            DrawBatcher.flushPending();
            ensureInitialized();
            if (glassPipeline != null && blurPipeline != null && uniformBuffer != null && verticalBlurUniformBuffer != null && vertexBuffer != null) {
                MinecraftClient client = MinecraftClient.getInstance();
                Framebuffer framebuffer = client.getFramebuffer();
                if (framebuffer != null && framebuffer.getColorAttachment() != null) {
                    int textureWidth = framebuffer.textureWidth;
                    int textureHeight = framebuffer.textureHeight;
                    if (textureWidth > 0 && textureHeight > 0) {
                        GpuTextureView ensureSnapshot = SceneSnapshot.ensureSnapshot(client);
                        if (ensureSnapshot == null) {
                            PENDING_PANES.clear();
                        } else {
                            int width = Math.max(1, textureWidth / 2);
                            int height = Math.max(1, textureHeight / 2);
                            ensureBlurTextures(width, height);
                            int i6 = textureWidth / 2;
                            int i7 = textureHeight / 2;
                            Matrix4f matrix4f = new Matrix4f().setOrtho(0.0F, i6, i7, 0.0F, -1000.0F, 1000.0F);
                            GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
                            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

                            try {
                                float frameBlurRadius2 = 0.0F;
                                float f3 = 0.0F;

                                for (int j = 0; j < PENDING_PANES.size(); j++) {
                                    frameBlurRadius2 = Math.max(frameBlurRadius2, PENDING_PANES.get(j).blurRadius());
                                    f3 = Math.max(f3, Math.abs(PENDING_PANES.get(j).smoothing()));
                                }

                                float f4 = frameBlurRadius2 + 4.0F;
                                List<Region> helpers = mergeRegions(PENDING_PANES, 2.0F * (f4 + f3));
                                GpuTextureView gpuTextureView = ensureSnapshot;
                                if (frameBlurRadius2 > 0.5F) {
                                    if (frameToken != SceneSnapshot.getFrameToken()) {
                                        frameBlurRadius = frameBlurRadius2;
                                        frameToken = SceneSnapshot.getFrameToken();
                                    }

                                    blurBackdrop(commandEncoder, ensureSnapshot, gpuSampler, width, height, frameBlurRadius, helpers, f4 + BLUR_PADDING);
                                    if (verticalBlurView != null) {
                                        gpuTextureView = verticalBlurView;
                                    }
                                }

                                int i8 = 0;

                                for (Region helper : helpers) {
                                    if (writeGlassUniform(
                                        commandEncoder, glassUniform(i8), matrix4f, i6, i7, PENDING_PANES, helper, f4, f3, i, f
                                    )) {
                                        i8++;
                                    }
                                }

                                drawGlassPass(commandEncoder, framebuffer, gpuTextureView, gpuSampler, i8);
                            } catch (Exception ignored) {
                            } finally {
                                PENDING_PANES.clear();
                            }
                        }
                    } else {
                        PENDING_PANES.clear();
                    }
                } else {
                    PENDING_PANES.clear();
                }
            } else {
                PENDING_PANES.clear();
            }
        }
    }

    private static List<Region> mergeRegions(List<Pane> datas, float f) {
        List<Region> helpers = new ArrayList<>();

        for (int i = 0; i < datas.size(); i++) {
            Region helper = new Region(i, datas.get(i));
            boolean flag2 = true;

            while (flag2) {
                flag2 = false;

                for (int j = helpers.size() - 1; j >= 0; j--) {
                    if (helper.isNear(helpers.get(j), f)) {
                        helper.merge(helpers.remove(j));
                        flag2 = true;
                    }
                }
            }

            helpers.add(helper);
        }

        return helpers;
    }

    private static GpuBuffer glassUniform(int i) {
        while (UNIFORM_BUFFERS.size() <= i) {
            int i2 = UNIFORM_BUFFERS.size();
            UNIFORM_BUFFERS.add(RenderSystem.getDevice().createBuffer(() -> "client:tint_glass_uniforms_" + i2, 136, 4256L));
        }

        return UNIFORM_BUFFERS.get(i);
    }

    private static boolean writeGlassUniform(
        CommandEncoder commandEncoder,
        GpuBuffer gpuBuffer,
        Matrix4f matrix4f,
        int i,
        int i2,
        List<Pane> datas,
        Region helper,
        float f,
        float f2,
        int i3,
        float f3
    ) {
        float f4 = Math.max(0.0F, helper.minX - f);
        float f5 = Math.max(0.0F, helper.minY - f);
        float f6 = Math.min((float)i, helper.maxX + f) - f4;
        float f7 = Math.min((float)i2, helper.maxY + f) - f5;
        if (!(f6 <= 0.0F) && !(f7 <= 0.0F)) {
            ByteBuffer source = ensureStagingBuffer(UNIFORM_BYTES);
            source.clear();
            matrix4f.get(source);
            source.position(64);
            source.putFloat(f4).putFloat(f5).putFloat(f6).putFloat(f7);
            source.putFloat(i).putFloat(i2).putFloat(1.0F / i).putFloat(1.0F / i2);
            boolean smokeGlass = GuiGlass.isSmokeGlass();
            boolean flag2 = !smokeGlass && GuiGlass.hasGlassOutline();
            source.putFloat(smokeGlass ? 0.35F : 1.0F).putFloat(f2).putFloat(0.0F).putFloat(9.0F);
            source.putFloat(Long.bitCount(helper.paneMask)).putFloat(1.0F).putFloat(0.0F).putFloat(flag2 ? 1.0F : 0.0F);
            source.putFloat(1.0F).putFloat(1.0F).putFloat(smokeGlass ? 0.0F : 0.35F).putFloat(smokeGlass ? SMOKE_STRENGTH : 0.0F);
            putVec4(source, (i3 >> 16 & 0xFF) / 255.0F, (i3 >> 8 & 0xFF) / 255.0F, (i3 & 0xFF) / 255.0F, f3);
            long paneMask = helper.paneMask;
            putPaneVectors(source, datas, paneMask, data -> putVec4(source, data.x(), data.y(), data.width(), data.height()));
            putPaneVectors(source, datas, paneMask, data2 -> putVec4(source, data2.multiply(), data2.blurRadius(), data2.alpha(), data2.smoothing()));
            putPaneVectors(source, datas, paneMask, data3 -> putVec4(source, data3.red(), data3.green(), data3.blue(), data3.tintAlpha()));
            putPaneVectors(source, datas, paneMask, data4 -> putVec4(source, data4.topLeft(), data4.topRight(), data4.bottomRight(), data4.bottomLeft()));
            source.flip();
            commandEncoder.writeToBuffer(gpuBuffer.slice(0L, source.remaining()), source);
            return true;
        } else {
            return false;
        }
    }

    private static void drawGlassPass(CommandEncoder commandEncoder, Framebuffer framebuffer, GpuTextureView gpuTextureView, GpuSampler sampler, int i) {
        if (i != 0) {
            try (RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "client:tint_glass_pass",
                    framebuffer.getColorAttachmentView(),
                    OptionalInt.empty(),
                    framebuffer.getDepthAttachmentView(),
                    OptionalDouble.empty()
                )) {
                ScissorUtil.apply(renderPass);
                renderPass.setPipeline(glassPipeline);
                renderPass.setVertexBuffer(0, vertexBuffer);
                renderPass.bindTexture("Sampler0", gpuTextureView, sampler);

                for (int j = 0; j < i; j++) {
                    renderPass.setUniform("Uniforms", UNIFORM_BUFFERS.get(j));
                    renderPass.draw(0, 6);
                }
            }
        }
    }

    private static void putPaneVectors(ByteBuffer byteBuffer, List<Pane> datas, long l, Consumer<Pane> consumer) {
        int i = 0;

        for (long l2 = l; l2 != 0L; l2 &= l2 - 1L) {
            consumer.accept(datas.get(Long.numberOfTrailingZeros(l2)));
            i++;
        }

        while (i < 64) {
            putVec4(byteBuffer, 0.0F, 0.0F, 0.0F, 0.0F);
            i++;
        }
    }

    private static void putVec4(ByteBuffer byteBuffer, float f, float f2, float f3, float f4) {
        byteBuffer.putFloat(f).putFloat(f2).putFloat(f3).putFloat(f4);
    }

    private static ByteBuffer ensureStagingBuffer(int i) {
        if (uniformData == null || uniformData.capacity() < i) {
            if (uniformData != null) {
                MemoryUtil.memFree(uniformData);
            }

            uniformData = MemoryUtil.memAlloc(i);
        }

        return uniformData;
    }

    private static void ensureBlurTextures(int width, int height) {
        if (blurTexture == null || verticalBlurTexture == null || width != blurWidth || height != blurHeight) {
            closeBlurTextures();
            int usage = 12;
            blurTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:tint_blur_sep_a", usage, TextureFormat.RGBA8, width, height, 1, 1);
            blurTextureView = RenderSystem.getDevice().createTextureView(blurTexture);
            verticalBlurTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:tint_blur_sep_b", usage, TextureFormat.RGBA8, width, height, 1, 1);
            verticalBlurView = RenderSystem.getDevice().createTextureView(verticalBlurTexture);
            blurWidth = width;
            blurHeight = height;
        }
    }

    private static void closeBlurTextures() {
        if (blurTextureView != null) {
            blurTextureView.close();
            blurTextureView = null;
        }

        if (verticalBlurView != null) {
            verticalBlurView.close();
            verticalBlurView = null;
        }

        if (blurTexture != null) {
            blurTexture.close();
            blurTexture = null;
        }

        if (verticalBlurTexture != null) {
            verticalBlurTexture.close();
            verticalBlurTexture = null;
        }
    }

    private static void blurBackdrop(
        CommandEncoder commandEncoder,
        GpuTextureView gpuTextureView,
        GpuSampler gpuSampler,
        int i,
        int i2,
        float f,
        List<Region> helpers,
        float f2
    ) {
        if (blurPipeline != null && uniformBuffer != null && verticalBlurUniformBuffer != null && blurTextureView != null && verticalBlurView != null) {
            float f3 = Math.max(f, 0.0F) / 2.0F;
            if (f3 < 0.5F) {
                f3 = 0.5F;
            }

            int i3 = (int)Math.ceil(f3) + 1;
            blurSeparable(commandEncoder, gpuTextureView, blurTextureView, gpuSampler, i, i2, f3, 1.0F, 0.0F, uniformBuffer, helpers, f2, i3);
            blurSeparable(commandEncoder, blurTextureView, verticalBlurView, gpuSampler, i, i2, f3, 0.0F, 1.0F, verticalBlurUniformBuffer, helpers, f2, 0);
        }
    }

    private static void blurSeparable(
        CommandEncoder commandEncoder,
        GpuTextureView gpuTextureView,
        GpuTextureView colorAttachment,
        GpuSampler sampler,
        int i,
        int i2,
        float f,
        float f2,
        float f3,
        GpuBuffer buffer,
        List<Region> helpers,
        float f4,
        int i3
    ) {
        ByteBuffer source = ensureStagingBuffer(BLUR_UNIFORM_BYTES);
        source.clear();
        source.putFloat(1.0F / i).putFloat(1.0F / i2).putFloat(f2).putFloat(f3);
        source.putFloat(f).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        source.flip();
        commandEncoder.writeToBuffer(buffer.slice(0L, source.remaining()), source);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:tint_separable_blur", colorAttachment, OptionalInt.empty())) {
            renderPass.setPipeline(blurPipeline);
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.setUniform("Uniforms", buffer);
            renderPass.bindTexture("Sampler0", gpuTextureView, sampler);

            for (Region helper : helpers) {
                int x = Math.clamp((long)((int)Math.floor(helper.minX - f4)), 0, i);
                int i4 = Math.clamp((long)((int)Math.ceil(helper.maxX + f4)), 0, i);
                int i5 = Math.clamp((long)((int)Math.floor(helper.minY - f4) - i3), 0, i2);
                int i6 = Math.clamp((long)((int)Math.ceil(helper.maxY + f4) + i3), 0, i2);
                if (i4 > x && i6 > i5) {
                    renderPass.enableScissor(x, i2 - i6, i4 - x, i6 - i5);
                    renderPass.draw(0, 6);
                }
            }
        }
    }

    private static void ensureInitialized() {
        if (!initialized) {
            try {
                blurPipeline = RenderPipelines.register(
                    RenderPipeline.builder()
                        .withLocation(Identifier.of("client", "pipeline/blur_separable"))
                        .withVertexShader(Identifier.of("client", "core/blur_separable"))
                        .withFragmentShader(Identifier.of("client", "core/blur_separable"))
                        .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
                        .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build()
                );
                glassPipeline = RenderPipelines.register(
                    RenderPipeline.builder()
                        .withLocation(Identifier.of("client", "pipeline/tint_glass"))
                        .withVertexShader(Identifier.of("client", "core/tint_glass"))
                        .withFragmentShader(Identifier.of("client", "core/tint_glass"))
                        .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
                        .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build()
                );
                uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:tint_separable_blur_h", 136, 256L);
                verticalBlurUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:tint_separable_blur_v", 136, 256L);
                ByteBuffer data = MemoryUtil.memAlloc(4);
                data.putInt(0);
                data.flip();
                vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:tint_dummy_vertex", 32, data);
                MemoryUtil.memFree(data);
                ensureStagingBuffer(UNIFORM_BYTES);
                initialized = true;
            } catch (Exception ignored) {
            }
        }
    }

    public static void shutdown() {
        for (GpuBuffer gpuBuffer : UNIFORM_BUFFERS) {
            gpuBuffer.close();
        }

        UNIFORM_BUFFERS.clear();
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }

        if (verticalBlurUniformBuffer != null) {
            verticalBlurUniformBuffer.close();
            verticalBlurUniformBuffer = null;
        }

        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }

        closeBlurTextures();
        if (uniformData != null) {
            MemoryUtil.memFree(uniformData);
            uniformData = null;
        }

        PENDING_PANES.clear();
        sourceWidth = 0;
        sourceHeight = 0;
        blurWidth = 0;
        blurHeight = 0;
        initialized = false;
    }

    @Environment(EnvType.CLIENT)
    private record Pane(
        float x,
        float y,
        float width,
        float height,
        float topLeft,
        float topRight,
        float bottomRight,
        float bottomLeft,
        float blurRadius,
        float alpha,
        float smoothing,
        float red,
        float green,
        float blue,
        float tintAlpha,
        float multiply
    ) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Region {
        private long paneMask;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;

        private Region(int i, Pane data) {
            this.paneMask = 1L << i;
            this.minX = data.x();
            this.minY = data.y();
            this.maxX = data.x() + data.width();
            this.maxY = data.y() + data.height();
        }

        private boolean isNear(Region helper, float f) {
            return this.minX - f < helper.maxX
                && helper.minX - f < this.maxX
                && this.minY - f < helper.maxY
                && helper.minY - f < this.maxY;
        }

        private void merge(Region helper) {
            this.paneMask = this.paneMask | helper.paneMask;
            this.minX = Math.min(this.minX, helper.minX);
            this.minY = Math.min(this.minY, helper.minY);
            this.maxX = Math.max(this.maxX, helper.maxX);
            this.maxY = Math.max(this.maxY, helper.maxY);
        }
    }
}
