package zelesta.hud.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.jetbrains.annotations.Nullable;
import zelesta.hud.Minee;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.ColorTarget;
import zelesta.hud.render.gpu.DrawPass;
import zelesta.hud.render.gpu.FrameEnd;
import zelesta.hud.render.gpu.MineeShader;

@Environment(EnvType.CLIENT)
public final class Backdrop {
    private static final int DOWNSAMPLE_STEPS = 6;
    private static final ColorTarget[] DOWNSAMPLE_TARGETS = new ColorTarget[7];
    private static final ColorTarget[] C_FS2 = new ColorTarget[7];
    private static final ColorTarget[] C_FS3 = new ColorTarget[Level.values().length];
    private static final long[] LONGS = new long[]{-1L, -1L, -1L};
    private static ColorTarget colorTarget;
    private static long capturedFrame = -1L;
    private static long downsampledFrame = -1L;
    private static boolean disabled;

    private Backdrop() {
    }

    public static boolean capture() {
        return profiles();
    }

    public static boolean profiles() {
        return !disabled && Shaders.kawaseDown().ready(BlendMode.REPLACE) && Shaders.kawaseUp().ready(BlendMode.REPLACE);
    }

    public static boolean handleEvents() {
        return disabled ? false : capturedFrame == FrameEnd.ticksSinceOpened() || runGuarded(Backdrop::captureFramebuffer);
    }

    public static boolean refreshSharp() {
        if (capturedFrame == FrameEnd.ticksSinceOpened()) {
            return !disabled;
        } else if (!disabled && runGuarded(Backdrop::captureFramebuffer)) {
            downsampledFrame = -1L;

            for (int i = 0; i < LONGS.length; i++) {
                LONGS[i] = -1L;
            }

            return true;
        } else {
            return false;
        }
    }

    public static GpuTextureView sharpTexture() {
        return colorTarget.view();
    }

    @Nullable
    public static GpuTextureView blurTexture(Level level) {
        if (disabled) {
            return null;
        } else {
            int ordinal = level.ordinal();
            if (LONGS[ordinal] != FrameEnd.ticksSinceOpened()) {
                if (!runGuarded(() -> renderBlur(level))) {
                    return null;
                }

                LONGS[ordinal] = FrameEnd.ticksSinceOpened();
            }

            return C_FS3[ordinal].view();
        }
    }

    private static boolean runGuarded(Runnable action) {
        if (!profiles()) {
            return false;
        } else {
            try {
                action.run();
                return true;
            } catch (RuntimeException exception) {
                disabled = true;
                Minee.LOGGER.error("[zelesta] backdrop disabled", exception);
                return false;
            }
        }
    }

    private static void captureFramebuffer() {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        colorTarget = ColorTarget.ensure(colorTarget, "backdrop", framebuffer.textureWidth, framebuffer.textureHeight, false);
        RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(framebuffer.getColorAttachment(), colorTarget.texture(), 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
        capturedFrame = FrameEnd.ticksSinceOpened();
    }

    private static void renderBlur(Level level) {
        if (capturedFrame != FrameEnd.ticksSinceOpened()) {
            captureFramebuffer();
        }

        int width = colorTarget.getWidth();
        int height = colorTarget.getHeight();
        if (downsampledFrame != FrameEnd.ticksSinceOpened()) {
            GpuTextureView view = colorTarget.view();
            int width3 = width;
            int height3 = height;

            for (int j = 1; j <= 6; j++) {
                DOWNSAMPLE_TARGETS[j] = ColorTarget.ensure(DOWNSAMPLE_TARGETS[j], "backdrop down " + j, width >> j, height >> j, true);
                blurPass(Shaders.kawaseDown(), view, width3, height3, DOWNSAMPLE_TARGETS[j], j == 1);
                view = DOWNSAMPLE_TARGETS[j].view();
                width3 = DOWNSAMPLE_TARGETS[j].getWidth();
                height3 = DOWNSAMPLE_TARGETS[j].getHeight();
            }

            downsampledFrame = FrameEnd.ticksSinceOpened();
        }

        int ordinal = level.ordinal();
        C_FS3[ordinal] = ColorTarget.ensure(C_FS3[ordinal], "backdrop " + level, width >> 1, height >> 1, true);
        ColorTarget colorTarget2 = DOWNSAMPLE_TARGETS[level.passes];
        GpuTextureView gpuTextureView = colorTarget2.view();
        int width2 = colorTarget2.getWidth();
        int height2 = colorTarget2.getHeight();

        for (int k = level.passes - 1; k >= 1; k--) {
            ColorTarget colorTarget3 = k == 1
                ? C_FS3[ordinal]
                : (C_FS2[k] = ColorTarget.ensure(C_FS2[k], "backdrop up " + k, width >> k, height >> k, true));
            blurPass(Shaders.kawaseUp(), gpuTextureView, width2, height2, colorTarget3, false);
            gpuTextureView = colorTarget3.view();
            width2 = colorTarget3.getWidth();
            height2 = colorTarget3.getHeight();
        }
    }

    private static void blurPass(MineeShader shader, GpuTextureView gpuTextureView, int i, int i2, ColorTarget colorTarget, boolean flag2) {
        shader.setSampler("DiffuseSampler", gpuTextureView, ColorTarget.linear());
        shader.safeGetUniform("HalfPixel").setter(0.5F / i, 0.5F / i2);
        shader.safeGetUniform("Offset").setter(Theme.blurSpread);
        shader.safeGetUniform("Linearize").setter(flag2 ? 1.0F : 0.0F);
        DrawPass.screen(shader, BlendMode.REPLACE, colorTarget.view(), false);
    }

    @Environment(EnvType.CLIENT)
    public static enum Level {
        LIGHT(2),
        MEDIUM(4),
        STRONG(6);

        final int passes;

        private Level(int passes) {
            this.passes = passes;
        }
    }
}
