package zelesta.topka.other.boot;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public final class BootScreen {
    private static final int BACKGROUND_COLOR = 855309;
    private static final int LOGO_COLOR = 15592943;
    private static final int TRACK_COLOR = 2368551;
    private static final float MAX_FRAME_MILLIS = 34.0F;
    private static final int WARMUP_FRAMES = 4;
    static final long SETTLE_NANOS = 2000000000L;
    private static final float BAR_DELAY_MILLIS = 1000.0F;
    private static final float BAR_FADE_MILLIS = 200.0F;
    private static final float FINISH_DELAY_MILLIS = 200.0F;
    private static final float FINISH_FILL_MILLIS = 1200.0F;
    private static final float MAX_LOADING_PROGRESS = 0.85F;
    private static final float GLOW_ALPHA = 0.3F;
    private static final BootClock CLOCK = new BootClock(SETTLE_NANOS);
    private static float shownProgress;
    private static float progressAtFinish = -1.0F;
    private static float finishStartMillis;
    private static float filledAtMillis = -1.0F;
    static final float LAUNCH_AT = 650.0F;
    static final float LAUNCH_MS = 650.0F;
    static final float REVEAL_AT = 1050.0F;
    static final float REVEAL_MS = 500.0F;
    static final float INTRO_END = 1550.0F;
    static final float KISS_AT = 1360.0F;
    static final float LEAVE_AT = 1750.0F;
    static final float FAREWELL_END = 2450.0F;

    private BootScreen() {
    }

    public static void loading(DrawContext context, float f, float f2, boolean flag) {
        background(context, f);
        if (!flag || BootState.introOn()) {
            pushPixelSpace(context);
            if (flag) {
                BootArt.preload(barHeight(framebufferHeight()));
                if (CLOCK.advance() >= 1000.0F) {
                    float f3 = clamp01(f2) * MAX_LOADING_PROGRESS;
                    shownProgress = Math.max(shownProgress, shownProgress + (f3 - shownProgress) * (1.0F - (float)Math.exp(-CLOCK.deltaMillis / 160.0F)));
                }

                drawLoadingIntro(context, CLOCK.elapsedMillis);
            } else {
                drawProgressBar(context, f2, f);
            }

            popPixelSpace(context);
        }
    }

    static float introFrame() {
        float advance = CLOCK.advance();
        if (progressAtFinish < 0.0F) {
            progressAtFinish = shownProgress;
            finishStartMillis = Math.max(advance, 1000.0F) + 200.0F;
        }

        float f = smooth((advance - finishStartMillis) / FINISH_FILL_MILLIS);
        shownProgress = progressAtFinish + (1.0F - progressAtFinish) * f;
        if (filledAtMillis < 0.0F && f >= 1.0F) {
            filledAtMillis = advance;
        }

        return filledAtMillis < 0.0F ? -1.0F : advance - filledAtMillis;
    }

    private static void drawLoadingIntro(DrawContext context, float f) {
        drawLogo(context, entryPose(framebufferWidth(), framebufferHeight(), f / 1000.0F), smooth(f / 300.0F));
        drawProgressBar(context, shownProgress, smooth((f - 1000.0F) / 200.0F));
    }

    static void intro(DrawContext context, float f) {
        pushPixelSpace(context);
        if (f < 0.0F) {
            drawLoadingIntro(context, CLOCK.elapsedMillis);
        } else {
            drawProgressBar(context, shownProgress, 1.0F - smooth((f - 350.0F) / 250.0F));
            drawExit(context, (f - 650.0F) / 650.0F, 1.0F, 1.0F);
        }

        popPixelSpace(context);
    }

    static void farewell(DrawContext context, float f) {
        pushPixelSpace(context);
        if (f < LEAVE_AT) {
            float pulse2 = pulse((f - KISS_AT) / 420.0F);
            Pose data = entryPose(framebufferWidth(), framebufferHeight(), (f - 100.0F) / 850.0F);
            drawLogo(
                context,
                new Pose(data.x, data.y, data.size * (1.0F + 0.05F * pulse2 * pulse2), data.angle),
                smooth((f - 100.0F) / 300.0F)
            );
        } else {
            drawExit(context, (f - LEAVE_AT) / 650.0F, -1.0F, 1.0F);
        }

        popPixelSpace(context);
    }

    private static Pose restingPose(float f, float f2) {
        return new Pose(f / 2.0F, f2 * 0.46F, Math.min(f * 0.16F, f2 * 0.27F), 0.0F);
    }

    private static Pose entryPose(float f, float f2, float f3) {
        Pose data = restingPose(f, f2);
        float f4 = 1.0F - (float)Math.pow(1.0F - clamp01(f3), 3.4F);
        float x = bezier(-0.5F * data.size, 0.22F * f, data.x, f4);
        float y = bezier(f2 + 0.5F * data.size, data.y, data.y, f4);
        return new Pose(x, y, data.size, -0.38F * (1.0F - f4));
    }

    private static void drawExit(DrawContext context, float f, float f2, float f3) {
        float framebufferWidth2 = framebufferWidth();
        float framebufferHeight2 = framebufferHeight();
        Pose data = restingPose(framebufferWidth2, framebufferHeight2);
        float f6 = clamp01(f);
        float f7 = f6 * f6 * f6;
        float x = data.x + (framebufferWidth2 / 2.0F + data.size) * f7;
        float y = data.y - 0.22F * framebufferHeight2 * f7 * f6 * f2;
        drawLogo(context, new Pose(x, y, data.size, 0.55F * f7 * f2), f3 * (1.0F - smooth((f6 - 0.55F) / 0.45F)));
    }

    private static void drawLogo(DrawContext context, Pose data, float f) {
        BootArt.glow(context, data.x, data.y, data.size, data.angle, color(LOGO_COLOR, GLOW_ALPHA * f));
        BootArt.mark(context, data.x, data.y, data.size, data.angle, color(LOGO_COLOR, f));
    }

    private static int barHeight(float f) {
        return Math.max(10, Math.round(f * 0.0095F)) & -2;
    }

    private static void drawProgressBar(DrawContext context, float f, float f2) {
        if (!(f2 <= 0.0F)) {
            float framebufferWidth2 = framebufferWidth();
            float framebufferHeight2 = framebufferHeight();
            Pose data = restingPose(framebufferWidth2, framebufferHeight2);
            float f5 = Math.round(data.size * 0.75F) * 2.0F;
            int height = barHeight(framebufferHeight2);
            float f6 = Math.round((framebufferWidth2 - f5) / 2.0F);
            float f7 = Math.round(data.y + data.size * 0.44F);
            BootArt.capsule(context, f6, f7, f5, height, color(TRACK_COLOR, f2));
            float f8 = clamp01(f);
            if (!(f8 <= 0.001F)) {
                float f9 = Math.max((float)height, f5 * f8);
                BootArt.halo(context, f6, f7, f9, height, color(LOGO_COLOR, (0.14F + 0.32F * f8) * f2));
                BootArt.capsule(context, f6, f7, f9, height, color(LOGO_COLOR, f2));
            }
        }
    }

    private static void pushPixelSpace(DrawContext context) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.scale(1.0F / MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    private static void popPixelSpace(DrawContext context) {
        context.getMatrices().popMatrix();
    }

    private static float framebufferWidth() {
        return MinecraftClient.getInstance().getWindow().getFramebufferWidth();
    }

    private static float framebufferHeight() {
        return MinecraftClient.getInstance().getWindow().getFramebufferHeight();
    }

    static void background(DrawContext context, float f) {
        if (f > 0.0F) {
            context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), color(BACKGROUND_COLOR, f));
        }
    }

    private static float bezier(float f, float f2, float f3, float f4) {
        float f5 = 1.0F - f4;
        return f5 * f5 * f + 2.0F * f5 * f4 * f2 + f4 * f4 * f3;
    }

    private static float pulse(float f) {
        return !(f <= 0.0F) && !(f >= 1.0F) ? (float)Math.sin(f * Math.PI) : 0.0F;
    }

    static float smooth(float f) {
        float f2 = clamp01(f);
        return f2 * f2 * (3.0F - 2.0F * f2);
    }

    private static float clamp01(float f) {
        return Math.clamp(f, 0.0F, 1.0F);
    }

    static int color(int i, float f) {
        return Math.round(clamp01(f) * 255.0F) << 24 | i;
    }

    @Environment(EnvType.CLIENT)
    private record Pose(float x, float y, float size, float angle) {
    }

    @Environment(EnvType.CLIENT)
    static final class BootClock {
        private final long warmupNanos;
        private long startNanos = -1L;
        private long lastFrameNanos = -1L;
        private int smoothFrames;
        private float elapsedMillis;
        private float deltaMillis;

        BootClock(long warmupNanos) {
            this.warmupNanos = warmupNanos;
        }

        float advance() {
            long nanoTime = System.nanoTime();
            this.deltaMillis = this.lastFrameNanos < 0L ? 0.0F : Math.min((float)(nanoTime - this.lastFrameNanos) / 1000000.0F, 34.0F);
            this.lastFrameNanos = nanoTime;
            if (this.startNanos < 0L) {
                this.startNanos = nanoTime;
            }

            if (this.smoothFrames < 4) {
                this.smoothFrames = this.deltaMillis > 0.0F && this.deltaMillis < 34.0F ? this.smoothFrames + 1 : 0;
                if (this.smoothFrames < 4 && nanoTime - this.startNanos < this.warmupNanos) {
                    this.deltaMillis = 0.0F;
                } else {
                    this.smoothFrames = 4;
                }
            }

            this.elapsedMillis = this.elapsedMillis + this.deltaMillis;
            return this.elapsedMillis;
        }
    }
}
