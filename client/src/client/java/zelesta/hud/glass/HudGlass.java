package zelesta.hud.glass;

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
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import org.lwjgl.system.MemoryStack;
import zelesta.hud.Minee;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.ColorTarget;
import zelesta.hud.render.gpu.DrawPass;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.style.Corners;
import zelesta.topka.other.utils.render.DrawBatcher;
import zelesta.topka.other.utils.render.GpuCompat;
import zelesta.topka.other.utils.render.SceneSnapshot;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;

@Environment(EnvType.CLIENT)
public final class HudGlass {
    private static final int MAX_PANELS = 64;
    private static final int BLUR_LEVELS = 5;
    private static final float BLUR_OFFSET = 1.25F;
    private static final float REGION_PADDING = 4.0F;
    private static final float[] PANEL_RECTS = new float[256];
    private static final float[] PANEL_RADII = new float[256];
    private static final float[] PANEL_ALPHAS = new float[64];
    private static final float[] PANEL_SMOOTHING = new float[64];
    private static final List<GpuBuffer> UNIFORM_BUFFERS = new ArrayList<>();
    private static final ColorTarget[] BLUR_TARGETS = new ColorTarget[5];
    private static final List<PanelCluster> CLUSTERS = new ArrayList<>();
    private static final int REGION_UNIFORM_SIZE = 16;
    private static final int PANELS_UNIFORM_SIZE = 3088;
    private static final ByteBuffer UNIFORM_DATA = ByteBuffer.allocateDirect(PANELS_UNIFORM_SIZE).order(ByteOrder.nativeOrder());
    private static int panelCount;
    private static int panelsOffset;
    private static RenderPipeline glassPipeline;
    private static GpuBuffer vertexBuffer;
    private static MineeShader mineeShader;
    private static long blurredFrame = -1L;
    private static GpuTextureView blurSource;
    private static boolean blurReady;
    private static boolean disabled;
    private static boolean fallbackWarned;

    private HudGlass() {
    }

    public static void request(DrawContext context, float f, float f2, float f3, float f4, Corners corners) {
        Matrix3x2fStack matrices = context.getMatrices();
        float m00 = matrices.m00();
        float m11 = matrices.m11();
        float f5 = m11 * ZelestaHud.glassRadius(f3, f4) / 8.0F;
        request(
            matrices.m20() + f * m00,
            matrices.m21() + f2 * m11,
            f3 * m00,
            f4 * m11,
            corners.topLeft().radius() * f5,
            corners.topRight().radius() * f5,
            corners.bottomRight().radius() * f5,
            corners.bottomLeft().radius() * f5,
            1.0F,
            0.0F
        );
    }

    public static void request(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        request(f, f2, f3, f4, f5, f5, f5, f5, f6, f7);
    }

    public static void request(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10
    ) {
        if (!(f9 <= 0.004F) && !(f3 <= 0.5F) && !(f4 <= 0.5F)) {
            if (panelCount >= 64) {
                flush();
            }

            int i = panelCount++;
            int i2 = i * 4;
            PANEL_RECTS[i2] = f;
            PANEL_RECTS[i2 + 1] = f2;
            PANEL_RECTS[i2 + 2] = f3;
            PANEL_RECTS[i2 + 3] = f4;
            float f11 = Math.min(f3, f4) * 0.5F;
            PANEL_RADII[i2] = Math.clamp(f5, 0.0F, f11);
            PANEL_RADII[i2 + 1] = Math.clamp(f6, 0.0F, f11);
            PANEL_RADII[i2 + 2] = Math.clamp(f7, 0.0F, f11);
            PANEL_RADII[i2 + 3] = Math.clamp(f8, 0.0F, f11);
            PANEL_ALPHAS[i] = Math.min(f9, 1.0F);
            PANEL_SMOOTHING[i] = Math.max(f10, 0.0F);
        }
    }

    public static void flush() {
        if (panelCount != 0) {
            int panelCount2 = panelCount;
            panelCount = 0;
            DrawBatcher.flushPending();
            boolean flag4 = false;

            try {
                flag4 = !disabled && renderPanels(panelCount2);
            } catch (RuntimeException exception) {
                disabled = true;
                Minee.LOGGER.error("[zelesta] hud glass disabled", exception);
            }

            if (!flag4) {
                if (!fallbackWarned) {
                    fallbackWarned = true;
                    Minee.LOGGER.warn("[zelesta] hud glass pipeline unavailable, panels use the smoke fallback");
                }

                drawFallback(panelCount2);
            }
        }
    }

    public static void close() {
        for (int i = 0; i < 5; i++) {
            if (BLUR_TARGETS[i] != null) {
                BLUR_TARGETS[i].close();
                BLUR_TARGETS[i] = null;
            }
        }

        UNIFORM_BUFFERS.forEach(GpuBuffer::close);
        UNIFORM_BUFFERS.clear();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }

        blurSource = null;
        blurredFrame = -1L;
        blurReady = false;
        glassPipeline = null;
        panelCount = 0;
    }

    private static boolean renderPanels(int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && ensure()) {
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer != null && framebuffer.getColorAttachmentView() != null) {
                int textureWidth = framebuffer.textureWidth;
                int textureHeight = framebuffer.textureHeight;
                float scaleFactor = client.getWindow().getScaleFactor();
                float f = textureWidth / scaleFactor;
                float f2 = textureHeight / scaleFactor;
                if (textureWidth > 0 && textureHeight > 0 && !(f <= 0.0F) && !(f2 <= 0.0F)) {
                    GpuTextureView ensureSnapshot = SceneSnapshot.ensureSnapshot(client);
                    if (ensureSnapshot == null) {
                        return false;
                    } else if (!updateBlur(ensureSnapshot, textureWidth, textureHeight)) {
                        return false;
                    } else {
                        clusterPanels(i);
                        if (CLUSTERS.isEmpty()) {
                            return false;
                        } else {
                            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                            int i4 = 0;

                            for (PanelCluster helper : CLUSTERS) {
                                if (writeClusterUniforms(commandEncoder, helper, i4, f, f2)) {
                                    i4++;
                                }
                            }

                            if (i4 == 0) {
                                return false;
                            } else {
                                draw(commandEncoder, framebuffer, i4);
                                return true;
                            }
                        }
                    }
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static void drawFallback(int i) {
        for (int j = 0; j < i; j++) {
            int i2 = j * 4;
            requestFallbackGlass(
                PANEL_RECTS[i2],
                PANEL_RECTS[i2 + 1],
                PANEL_RECTS[i2 + 2],
                PANEL_RECTS[i2 + 3],
                PANEL_RADII[i2],
                PANEL_RADII[i2 + 1],
                PANEL_RADII[i2 + 2],
                PANEL_RADII[i2 + 3],
                PANEL_ALPHAS[j],
                PANEL_SMOOTHING[j]
            );
        }
    }

    private static void requestFallbackGlass(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float alpha, float smoothing
    ) {
        float f11 = Math.min(Math.min(f5, f6), Math.min(f7, f8));
        TintGlassPipeline.requestGlass(
            ViewportScale.fromGui(f),
            ViewportScale.fromGui(f2),
            ViewportScale.fromGui(f3),
            ViewportScale.fromGui(f4),
            ViewportScale.fromGui(f11),
            40.0F,
            alpha,
            smoothing,
            0.098F,
            0.098F,
            0.11F,
            0.86F
        );
    }

    private static boolean updateBlur(GpuTextureView view, int i, int i2) {
        long frameToken = SceneSnapshot.getFrameToken();
        if (blurredFrame == frameToken && blurSource == view) {
            return blurReady;
        } else {
            blurredFrame = frameToken;
            blurSource = view;
            blurReady = false;

            for (int j = 0; j < 5; j++) {
                BLUR_TARGETS[j] = ColorTarget.ensure(BLUR_TARGETS[j], "hud glass blur " + j, i >> j, i2 >> j, false);
            }

            boolean blurReady2;
            try {
                boolean blurReady3 = blurPass(view, BLUR_TARGETS[1], false);

                for (int k = 2; blurReady3 && k < 5; k++) {
                    blurReady3 = blurPass(BLUR_TARGETS[k - 1].view(), BLUR_TARGETS[k], false);
                }

                for (int l = 3; blurReady3 && l >= 0; l--) {
                    blurReady3 = blurPass(BLUR_TARGETS[l + 1].view(), BLUR_TARGETS[l], true);
                }

                blurReady = blurReady3;
                blurReady2 = blurReady;
            } finally {
                mineeShader.clearSamplers();
            }

            return blurReady2;
        }
    }

    private static boolean blurPass(GpuTextureView view, ColorTarget colorTarget, boolean flag4) {
        mineeShader.setSampler("DiffuseSampler", view, linearSampler());
        mineeShader.safeGetUniform("Kernel").setter(BLUR_OFFSET / colorTarget.getWidth(), BLUR_OFFSET / colorTarget.getHeight(), flag4 ? 1.0F : 0.0F);
        return DrawPass.screen(mineeShader, BlendMode.REPLACE, colorTarget.view(), false);
    }

    private static GpuSampler linearSampler() {
        return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }

    private static void clusterPanels(int i) {
        CLUSTERS.clear();

        for (int j = 0; j < i; j++) {
            PanelCluster helper = new PanelCluster(j);
            boolean flag4 = true;

            while (flag4) {
                flag4 = false;

                for (int k = CLUSTERS.size() - 1; k >= 0; k--) {
                    if (helper.isNear(CLUSTERS.get(k), 8.0F)) {
                        helper.merge(CLUSTERS.remove(k));
                        flag4 = true;
                    }
                }
            }

            CLUSTERS.add(helper);
        }
    }

    private static boolean writeClusterUniforms(CommandEncoder commandEncoder, PanelCluster helper, int i, float f, float f2) {
        float f3 = REGION_PADDING + helper.smoothing;
        float f4 = Math.max(0.0F, helper.minX - f3);
        float f5 = Math.max(0.0F, helper.minY - f3);
        float f6 = Math.min(f, helper.maxX + f3);
        float f7 = Math.min(f2, helper.maxY + f3);
        if (!(f6 <= f4) && !(f7 <= f5)) {
            GpuBuffer gpuBuffer = uniform(i);
            UNIFORM_DATA.clear();
            putVec4(UNIFORM_DATA, f4 / f, 1.0F - f5 / f2, f6 / f, 1.0F - f7 / f2);
            UNIFORM_DATA.flip();
            commandEncoder.writeToBuffer(regionSlice(gpuBuffer), UNIFORM_DATA);
            UNIFORM_DATA.clear();
            putVec4(UNIFORM_DATA, f, f2, Long.bitCount(helper.panelMask), 0.0F);
            putRects(UNIFORM_DATA, helper.panelMask);
            putRadii(UNIFORM_DATA, helper.panelMask);
            putStyles(UNIFORM_DATA, helper.panelMask);
            UNIFORM_DATA.flip();
            commandEncoder.writeToBuffer(panelsSlice(gpuBuffer), UNIFORM_DATA);
            return true;
        } else {
            return false;
        }
    }

    private static void putRects(ByteBuffer byteBuffer, long l) {
        int i = 0;

        for (long l2 = l; l2 != 0L; l2 &= l2 - 1L) {
            int i2 = Long.numberOfTrailingZeros(l2) * 4;
            putVec4(byteBuffer, PANEL_RECTS[i2], PANEL_RECTS[i2 + 1], PANEL_RECTS[i2 + 2], PANEL_RECTS[i2 + 3]);
            i++;
        }

        padVectors(byteBuffer, i);
    }

    private static void putRadii(ByteBuffer byteBuffer, long l) {
        int i = 0;

        for (long l2 = l; l2 != 0L; l2 &= l2 - 1L) {
            int i2 = Long.numberOfTrailingZeros(l2) * 4;
            putVec4(byteBuffer, PANEL_RADII[i2], PANEL_RADII[i2 + 1], PANEL_RADII[i2 + 2], PANEL_RADII[i2 + 3]);
            i++;
        }

        padVectors(byteBuffer, i);
    }

    private static void putStyles(ByteBuffer byteBuffer, long l) {
        int i = 0;

        for (long l2 = l; l2 != 0L; l2 &= l2 - 1L) {
            int i2 = Long.numberOfTrailingZeros(l2);
            putVec4(byteBuffer, PANEL_SMOOTHING[i2], PANEL_ALPHAS[i2], 0.0F, 0.0F);
            i++;
        }

        padVectors(byteBuffer, i);
    }

    private static void padVectors(ByteBuffer byteBuffer, int i) {
        for (int j = i; j < 64; j++) {
            putVec4(byteBuffer, 0.0F, 0.0F, 0.0F, 0.0F);
        }
    }

    private static void putVec4(ByteBuffer byteBuffer, float f, float f2, float f3, float f4) {
        byteBuffer.putFloat(f).putFloat(f2).putFloat(f3).putFloat(f4);
    }

    private static void draw(CommandEncoder commandEncoder, Framebuffer framebuffer, int i) {
        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:hud_glass", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            ScissorUtil.apply(renderPass);
            renderPass.setPipeline(glassPipeline);
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.bindTexture("Sampler0", BLUR_TARGETS[0].view(), linearSampler());

            for (int j = 0; j < i; j++) {
                GpuBuffer gpuBuffer = UNIFORM_BUFFERS.get(j);
                renderPass.setUniform("GlassRegion", regionSlice(gpuBuffer));
                renderPass.setUniform("GlassPanels", panelsSlice(gpuBuffer));
                renderPass.draw(0, 6);
            }
        }
    }

    private static GpuBuffer uniform(int i) {
        while (UNIFORM_BUFFERS.size() <= i) {
            int i2 = UNIFORM_BUFFERS.size();
            UNIFORM_BUFFERS.add(RenderSystem.getDevice().createBuffer(() -> "client:hud_glass_uniforms_" + i2, 136, panelsOffset + PANELS_UNIFORM_SIZE));
        }

        return UNIFORM_BUFFERS.get(i);
    }

    private static GpuBufferSlice regionSlice(GpuBuffer gpuBuffer) {
        return gpuBuffer.slice(0L, 16L);
    }

    private static GpuBufferSlice panelsSlice(GpuBuffer gpuBuffer) {
        return gpuBuffer.slice(panelsOffset, 3088L);
    }

    private static boolean ensure() {
        if (glassPipeline != null) {
            return RenderSystem.getDevice().precompilePipeline(glassPipeline).isValid();
        } else if (disabled) {
            return false;
        } else {
            try {
                mineeShader = MineeShader.create("glass_blur", VertexFormats.POSITION, DrawMode.QUADS);
                glassPipeline = RenderPipelines.register(
                    RenderPipeline.builder()
                        .withLocation(Identifier.of("client", "pipeline/hud_glass"))
                        .withVertexShader(Identifier.of("client", "core/hud_glass"))
                        .withFragmentShader(Identifier.of("client", "core/hud_glass"))
                        .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
                        .withUniform("GlassRegion", UniformType.UNIFORM_BUFFER)
                        .withUniform("GlassPanels", UniformType.UNIFORM_BUFFER)
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .build()
                );
                GpuCompat.logOnce();
                panelsOffset = GpuCompat.safeUniformStride(REGION_UNIFORM_SIZE);

                try (MemoryStack stackPush = MemoryStack.stackPush()) {
                    ByteBuffer flip = stackPush.malloc(4).putInt(0).flip();
                    vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hud_glass_vertex", 32, flip);
                }

                return RenderSystem.getDevice().precompilePipeline(glassPipeline).isValid();
            } catch (RuntimeException exception) {
                disabled = true;
                Minee.LOGGER.error("[zelesta] hud glass disabled", exception);
                return false;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class PanelCluster {
        private long panelMask;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;
        private float smoothing;

        private PanelCluster(int i) {
            this.panelMask = 1L << i;
            int i2 = i * 4;
            this.minX = HudGlass.PANEL_RECTS[i2];
            this.minY = HudGlass.PANEL_RECTS[i2 + 1];
            this.maxX = HudGlass.PANEL_RECTS[i2] + HudGlass.PANEL_RECTS[i2 + 2];
            this.maxY = HudGlass.PANEL_RECTS[i2 + 1] + HudGlass.PANEL_RECTS[i2 + 3];
            this.smoothing = HudGlass.PANEL_SMOOTHING[i];
        }

        private boolean isNear(PanelCluster helper, float f) {
            f += Math.max(this.smoothing, helper.smoothing);
            return this.minX - f < helper.maxX
                && helper.minX - f < this.maxX
                && this.minY - f < helper.maxY
                && helper.minY - f < this.maxY;
        }

        private void merge(PanelCluster helper) {
            this.panelMask = this.panelMask | helper.panelMask;
            this.minX = Math.min(this.minX, helper.minX);
            this.minY = Math.min(this.minY, helper.minY);
            this.maxX = Math.max(this.maxX, helper.maxX);
            this.maxY = Math.max(this.maxY, helper.maxY);
            this.smoothing = Math.max(this.smoothing, helper.smoothing);
        }
    }
}
