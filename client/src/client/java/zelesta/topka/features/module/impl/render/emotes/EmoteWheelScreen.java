package zelesta.topka.features.module.impl.render.emotes;

import java.util.Arrays;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.impl.render.Emotes;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.DrawBatcher;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class EmoteWheelScreen extends Screen {
    private static final float OPEN_SECONDS = 0.34F;
    private static final float CLOSE_SECONDS = 0.18F;
    private static final float CARD_STAGGER = 0.045F;
    private static final float CARD_WIDTH = 52.0F;
    private static final float CARD_HEIGHT = 58.0F;
    private static final float HOVER_SMOOTHING = 16.0F;
    private static final float POINTER_SMOOTHING = 14.0F;
    private static final float MIN_RING_RADIUS = 105.0F;
    private static final float CARD_SPACING = 1.05F;
    private static final float SCREEN_MARGIN = 12.0F;
    private static final float OUTER_SELECT_FACTOR = 1.55F;
    private static final float POP_SECONDS = 0.45F;
    private static final float PREVIEW_WIDTH = 64.0F;
    private static final float PREVIEW_HEIGHT = 96.0F;
    private static final float PREVIEW_SIZE = 40.0F;
    private static final float HUB_RADIUS = 60.0F;
    private static final int RING_DOT_COUNT = 64;
    private static final int TRAIL_DOT_COUNT = 10;
    private static final int HUB_ARC_COUNT = 3;
    private static final int EQUALIZER_BAR_COUNT = 3;
    private static final int SPARKLE_COUNT = 40;
    private static final int HOTKEY_COUNT = 9;
    private static final int INT_NEG_9745877 = -9745877;
    private static final int INT_NEG_2509750 = -2509750;
    private static final int INT_NEG_5878273 = -5878273;
    private static final int INT_NEG_1183755 = -1183755;
    private static final int INT_NEG_28728 = -28728;
    private static final int INT_NEG_874572 = -874572;
    private static final int INT_NEG_2607829 = -2607829;
    private static final int INT_NEG_4046890 = -4046890;
    private final Emotes emotes;
    private final Emote[] wheelEmotes = Emote.values();
    private final float[] hoverProgresses = new float[this.wheelEmotes.length];
    private final float[] playProgresses = new float[this.wheelEmotes.length];
    private final float[][] particleSeeds = new float[40][4];
    private final EmotePose emotePose = new EmotePose();
    private int hovered = -1;
    private float openProgress;
    private boolean closing;
    private float titleAlpha;
    private int titleIndex = -1;
    private float previewStartedAt;
    private float pointerAngle = -90.0F;
    private float pointerStrength;
    private float elapsed;
    private long lastFrameNanos = System.nanoTime();

    public EmoteWheelScreen(Emotes emotes) {
        super(Text.literal("Emotes Wheel"));
        this.emotes = emotes;
        Arrays.fill(this.playProgresses, 1.0F);
        Random random = new Random(7L);

        for (float[] particleSeed : this.particleSeeds) {
            for (int i = 0; i < particleSeed.length; i++) {
                particleSeed[i] = random.nextFloat();
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void applyBlur(DrawContext context) {
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void close() {
        this.closing = true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.client != null && this.client.player != null) {
            long nanoTime = System.nanoTime();
            float f = MathHelper.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
            this.lastFrameNanos = nanoTime;
            this.elapsed += f;
            this.openProgress = MathHelper.clamp(this.openProgress + (this.closing ? -f / CLOSE_SECONDS : f / OPEN_SECONDS), 0.0F, 1.0F);
            if (this.closing && this.openProgress <= 0.0F) {
                super.close();
            } else {
                float enterWindowScale = ViewportScale.enterWindowScale();
                DrawBatcher.setEnabled(true);

                try {
                    this.renderWheel(context, mouseX, mouseY, f);
                } finally {
                    DrawBatcher.setEnabled(false);
                    ViewportScale.restore(enterWindowScale);
                }
            }
        } else {
            super.close();
        }
    }

    private void renderWheel(DrawContext context, int i, int i2, float f) {
        float f2 = this.width * 0.5F;
        float f3 = this.height * 0.5F;
        int length = this.wheelEmotes.length;
        float wheelScale = this.wheelScale(length);
        float f5 = ringRadius(length) * wheelScale;
        float f6 = this.closing ? this.openProgress : easeOutCubic(this.openProgress);
        context.fill(0, 0, this.width, this.height, ColorUtil.replAlpha(-16777216, 0.36F * f6));
        this.drawSparkles(f6);
        int hovered = this.hovered;
        this.updateHovered(i, i2, f2, f3, wheelScale, f5, length);
        if (this.hovered >= 0 && this.hovered != hovered) {
            this.playProgresses[this.hovered] = 0.0F;
        }

        float f7 = 1.0F - (float)Math.exp(-f * 16.0F);
        this.updatePointer(f2, f3, i, i2, f);
        this.drawRing(f2, f3, f5 * 0.7F, wheelScale, f6);
        float f8 = Math.min(CARD_STAGGER, 0.5F / length);

        for (int j = 0; j < length; j++) {
            this.hoverProgresses[j] += ((j == this.hovered ? 1.0F : 0.0F) - this.hoverProgresses[j]) * f7;
            this.playProgresses[j] = Math.min(1.0F, this.playProgresses[j] + f / 0.45F);
            float f9 = this.closing
                ? this.openProgress
                : easeOutBack(MathHelper.clamp((this.openProgress - j * f8) / (1.0F - f8 * length), 0.0F, 1.0F));
            this.drawCard(j, length, f2, f3, f5, wheelScale, f9, f6);
        }

        this.drawHub(context, f2, f3, i, i2, wheelScale, f, f6);
    }

    private static float ringRadius(int i) {
        float f = 54.6F / (2.0F * MathHelper.sin((float) Math.PI / i));
        return Math.max(MIN_RING_RADIUS, f);
    }

    private float wheelScale(int i) {
        float f = this.height * 0.5F - 12.0F;
        return Math.min(this.emotes.panelScale.getValue(), f / (ringRadius(i) + 29.0F));
    }

    private static float cardAngle(int i, int i2) {
        return -90.0F + i * (360.0F / i2);
    }

    private void updateHovered(int i, int i2, float f, float f2, float f3, float f4, int i3) {
        this.hovered = -1;
        if (!(this.openProgress < 0.55F) && !this.closing) {
            float f5 = i - f;
            float f6 = i2 - f2;
            double d = Math.sqrt(f5 * f5 + f6 * f6);
            if (!(d < 30.0F * f3) && !(d > f4 * OUTER_SELECT_FACTOR)) {
                float degrees = (float)Math.toDegrees(Math.atan2(f6, f5));

                for (int j = 0; j < i3; j++) {
                    if (Math.abs(MathHelper.wrapDegrees(degrees - cardAngle(j, i3))) <= 180.0F / i3) {
                        this.hovered = j;
                        return;
                    }
                }
            }
        }
    }

    private void updatePointer(float f, float f2, int i, int i2, float f3) {
        float f4 = this.hovered >= 0
            ? cardAngle(this.hovered, this.wheelEmotes.length)
            : (float)Math.toDegrees(Math.atan2(i2 - f2, i - f));
        float f5 = 1.0F - (float)Math.exp(-f3 * 14.0F);
        this.pointerAngle = this.pointerAngle + MathHelper.wrapDegrees(f4 - this.pointerAngle) * f5;
        this.pointerStrength = this.pointerStrength + ((this.hovered >= 0 ? 1.0F : 0.0F) - this.pointerStrength) * f5;
    }

    private void drawSparkles(float f) {
        float f2 = this.height + 20.0F;

        for (int i = 0; i < 40; i++) {
            float[] floats = this.particleSeeds[i];
            float f3 = 8.0F + 16.0F * floats[1];
            float f4 = this.height + 10.0F - (this.elapsed * f3 + floats[2] * f2) % f2;
            float f5 = floats[0] * this.width + MathHelper.sin(this.elapsed * 0.8F + i) * 6.0F;
            float f6 = 1.0F + 2.0F * floats[3];
            float f7 = 0.5F + 0.5F * MathHelper.sin(this.elapsed * (1.5F + floats[3] * 2.0F) + i);
            RenderUtil.Shapes.rect(
                f5 - f6 * 0.5F,
                f4 - f6 * 0.5F,
                f6,
                f6,
                ColorUtil.replAlpha(ColorUtil.getClientColor1(i), (0.1F + 0.3F * f7) * f),
                f6 * 0.5F
            );
        }
    }

    private void drawRing(float f, float f2, float f3, float f4, float f5) {
        float f6 = f3 + MathHelper.sin(this.elapsed * 1.8F) * 2.0F * f4;
        float f7 = this.elapsed * 9.0F;

        for (int i = 0; i < RING_DOT_COUNT; i++) {
            float f8 = f7 + i * 5.625F;
            float f9 = Math.max(0.0F, 1.0F - Math.abs(MathHelper.wrapDegrees(f8 - this.pointerAngle)) / 40.0F);
            float f10 = f9 * f9 * (0.25F + 0.75F * this.pointerStrength);
            float f11 = (1.2F + 2.0F * f10) * f4;
            int i2 = ColorUtil.interpolateColor(-1, ColorUtil.getClientColor1(i), f10);
            drawDotOnRing(f, f2, f6, f8, f11, ColorUtil.replAlpha(i2, (0.1F + 0.75F * f10) * f5));
        }

        for (int j = 0; j < 10; j++) {
            float f12 = j / 10.0F;
            float f13 = (5.0F + 3.0F * this.pointerStrength) * (1.0F - f12 * 0.8F) * f4;
            float f14 = (0.35F + 0.65F * this.pointerStrength) * (1.0F - f12) * f5;
            drawDotOnRing(
                f, f2, f6, this.pointerAngle - j * 3.2F, f13, ColorUtil.replAlpha(ColorUtil.getClientColor1(j + 1), f14)
            );
        }
    }

    private static void drawDotOnRing(float f, float f2, float f3, float f4, float f5, int i) {
        float value = f4 * (float) (Math.PI / 180.0);
        float f6 = f + MathHelper.cos(value) * f3;
        float f7 = f2 + MathHelper.sin(value) * f3;
        RenderUtil.Shapes.rect(f6 - f5 * 0.5F, f7 - f5 * 0.5F, f5, f5, i, f5 * 0.5F);
    }

    private void drawCard(int i, int i2, float f, float f2, float f3, float f4, float f5, float f6) {
        float f7 = this.hoverProgresses[i];
        float value = Math.max(f5, 0.0F);
        float f8 = MathHelper.clamp(value, 0.0F, 1.0F) * f6;
        if (!(f8 <= 0.01F)) {
            float value2 = cardAngle(i, i2) * (float) (Math.PI / 180.0);
            float f9 = MathHelper.sin(this.elapsed * 2.4F - i * ((float) (Math.PI * 2) / i2) * 2.0F) * 1.5F * f4;
            float f10 = f3 * (0.35F + 0.65F * value) + 6.0F * f7 * f4 + f9 * (1.0F - f7);
            float f11 = f + MathHelper.cos(value2) * f10;
            float f12 = f2 + MathHelper.sin(value2) * f10;
            float f13 = value * (1.0F + 0.14F * f7) * f4;
            float f14 = CARD_WIDTH * f13;
            float f15 = CARD_HEIGHT * f13;
            float f16 = f11 - f14 * 0.5F;
            float f17 = f12 - f15 * 0.5F;
            int clientColor = ColorUtil.getClientColor1(i + 1);
            if (this.playProgresses[i] < 1.0F) {
                float f18 = easeOutCubic(this.playProgresses[i]);
                float f19 = f14 + 22.0F * f18 * f4;
                float f20 = f15 + 22.0F * f18 * f4;
                RenderUtil.Shapes.outline(
                    f11 - f19 * 0.5F,
                    f12 - f20 * 0.5F,
                    f19,
                    f20,
                    1.0F,
                    ColorUtil.replAlpha(clientColor, (1.0F - this.playProgresses[i]) * 0.8F * f8),
                    10.0F * f13 + 8.0F * f18 * f4
                );
            }

            float f21 = 8.0F * f13;
            float f22 = (0.75F + 0.15F * f7) * f8;
            int i3 = ColorUtil.replAlpha(ColorUtil.interpolateColor(-15000281, clientColor, 0.12F + 0.25F * f7), f22);
            int i4 = ColorUtil.replAlpha(-15790058, f22);
            RenderUtil.Shapes.gradientRect(f16, f17, f14, f15, new int[]{i3, i3, i4, i4}, f21);
            RenderUtil.Shapes.outline(
                f16,
                f17,
                f14,
                f15,
                1.0F + 0.5F * f7,
                ColorUtil.replAlpha(ColorUtil.interpolateColor(-1, clientColor, f7), (0.07F + 0.93F * f7) * f8),
                f21
            );
            if (f7 > 0.02F) {
                float f23 = f14 * 0.5F * f7;
                RenderUtil.Shapes.rect(
                    f11 - f23 * 0.5F,
                    f17 + 2.0F * f13,
                    f23,
                    1.5F * f13,
                    ColorUtil.replAlpha(clientColor, f7 * f8),
                    0.75F * f13
                );
            }

            this.drawFigure(i, f11, f12 + 1.0F * f13, f13, f7, clientColor, f8);
            this.drawEqualizer(i, f16 + f14 - 5.0F * f13, f17 + 11.0F * f13, f13, f7, clientColor, f8);
            if (i < 9) {
                float f24 = 9.0F * f13;
                float f25 = f16 + 4.0F * f13;
                float f26 = f17 + 4.0F * f13;
                RenderUtil.Shapes.rect(
                    f25,
                    f26,
                    f24,
                    f24,
                    ColorUtil.replAlpha(ColorUtil.interpolateColor(-14013122, clientColor, f7), (0.8F + 0.2F * f7) * f8),
                    2.5F * f13
                );
                Fonts.sf_bold
                    .drawCentered(
                        String.valueOf(i + 1),
                        f25 + f24 * 0.5F,
                        f26 + 1.5F * f13,
                        5.0F * f13,
                        ColorUtil.replAlpha(-1, (0.6F + 0.4F * f7) * f8)
                    );
            }

            int i5 = ColorUtil.interpolateColor(-3351075, -1, f7);
            Fonts.sf_medium
                .drawCentered(
                    this.wheelEmotes[i].getTitle(), f11, f12 + 16.0F * f13, 5.5F * f13, ColorUtil.replAlpha(i5, f8)
                );
        }
    }

    private void drawFigure(int i, float f, float f2, float f3, float f4, int i2, float f5) {
        EmotePose emotePose = this.emotePose;
        emotePose.reset();
        float f6 = this.elapsed * this.emotes.speed.getValue() + i * 0.37F;
        this.wheelEmotes[i].apply(emotePose, f6);
        float f7 = 0.62F * f3;
        float f8 = f + MathHelper.clamp(emotePose.rootX, -4.0F, 4.0F) * f7;
        EmoteProp prop = this.wheelEmotes[i].getProp();
        float f9 = f2 - MathHelper.clamp(emotePose.rootUp - prop.getSeat(), -4.0F, 6.0F) * f7;
        float f10 = f9 - 12.0F * f7;
        float f11 = Math.abs(MathHelper.cos(emotePose.bodyYaw + emotePose.rootYaw));
        int i3 = ColorUtil.replAlpha(ColorUtil.interpolateColor(-6380619, i2, f4), (0.7F + 0.3F * f4) * f5);
        int i4 = ColorUtil.replAlpha(ColorUtil.interpolateColor(-2433560, -1, f4), f5);
        float f12 = (prop == EmoteProp.BEAR ? 26.0F : (prop != EmoteProp.PIG && prop != EmoteProp.CARPET ? 14.0F : 20.0F)) * f7;
        RenderUtil.Shapes.rect(
            f - f12 * 0.5F, f2 + 11.0F * f7, f12, 2.5F * f7, ColorUtil.replAlpha(-16777216, 0.35F * f5), 1.25F * f7
        );
        if (prop == EmoteProp.BEAR) {
            this.drawMount(f, f2, f7, f5, -1183755, 22.0F, 7.0F, 6.0F);
        } else if (prop == EmoteProp.PIG) {
            this.drawMount(f, f2, f7, f5, -874572, 16.0F, 6.0F, 5.0F);
        } else if (prop == EmoteProp.TNT && EmotesAnimator.tntVisible(f6)) {
            float f13 = 10.0F * f7;
            RenderUtil.Shapes.rect(f8 - f13 * 0.5F, f9 + 0.5F * f7, f13, f13, ColorUtil.replAlpha(-2607829, f5), f7);
            RenderUtil.Shapes.rect(
                f8 - f13 * 0.5F, f9 + 4.0F * f7, f13, 3.0F * f7, ColorUtil.replAlpha(-1183755, f5), 0.0F
            );
        }

        drawLimb(f8 - 1.9F * f7, f9, emotePose.rightLegPitch, emotePose.rightLegYaw, emotePose.rightLegRoll, 12.0F * f7, 3.6F * f7, i3);
        drawLimb(f8 + 1.9F * f7, f9, emotePose.leftLegPitch, emotePose.leftLegYaw, emotePose.leftLegRoll, 12.0F * f7, 3.6F * f7, i3);
        if (prop == EmoteProp.BROOM) {
            drawDottedLine(
                f8 - 12.0F * f7,
                f9 + 1.5F * f7,
                f8 + 9.0F * f7,
                f9 - 0.5F * f7,
                1.6F * f7,
                ColorUtil.replAlpha(-9745877, f5)
            );
            drawDottedLine(
                f8 + 9.0F * f7,
                f9 - 0.5F * f7,
                f8 + 14.0F * f7,
                f9 - 1.0F * f7,
                4.0F * f7,
                ColorUtil.replAlpha(-2509750, f5)
            );
            float f14 = (2.2F + MathHelper.sin(this.elapsed * 6.0F) * 0.5F) * f7;
            RenderUtil.Shapes.rect(
                f8 - 13.0F * f7 - f14,
                f9 + 1.6F * f7 - f14,
                f14 * 2.0F,
                f14 * 2.0F,
                ColorUtil.replAlpha(-5878273, f5),
                f14
            );
        } else if (prop == EmoteProp.HOBBY_HORSE) {
            drawDottedLine(
                f8 + 5.0F * f7,
                f9 + 11.0F * f7,
                f8 - 7.0F * f7,
                f9 - 7.0F * f7,
                1.4F * f7,
                ColorUtil.replAlpha(-9745877, f5)
            );
            RenderUtil.Shapes.rect(
                f8 - 11.0F * f7, f9 - 11.0F * f7, 6.0F * f7, 4.5F * f7, ColorUtil.replAlpha(-1183755, f5), 1.5F * f7
            );
            RenderUtil.Shapes.rect(
                f8 - 7.5F * f7, f9 - 8.0F * f7, 2.0F * f7, 2.0F * f7, ColorUtil.replAlpha(-28728, f5), f7
            );
        } else if (prop == EmoteProp.CARPET) {
            int i5 = ColorUtil.replAlpha(-4046890, f5);

            for (int j = 0; j <= 10; j++) {
                float f15 = MathHelper.sin(f6 * 5.0F - j * 0.9F) * 0.8F * f7;
                RenderUtil.Shapes.rect(
                    f8 + (j * 2.0F - 11.0F) * f7, f9 + 1.5F * f7 + f15, 2.4F * f7, 1.6F * f7, i5, 0.5F * f7
                );
            }
        }

        float f16 = Math.max(4.0F, 8.0F * f11) * f7;
        float f17 = MathHelper.sin(emotePose.bodyRoll) * 6.0F * f7;
        RenderUtil.Shapes.rect(f8 + f17 - f16 * 0.5F, f10, f16, 12.0F * f7, i3, 1.5F * f7);
        if (prop == EmoteProp.GUITAR) {
            float f18 = EmotesAnimator.guitarLift(f6) * 10.0F * f7;
            drawDottedLine(
                f8,
                f10 + 9.0F * f7,
                f8 + 10.0F * f7,
                f10 + 2.0F * f7 - f18,
                1.4F * f7,
                ColorUtil.replAlpha(-9745877, f5)
            );
            RenderUtil.Shapes.rect(
                f8 - 5.0F * f7, f10 + 6.0F * f7, 8.0F * f7, 6.5F * f7, ColorUtil.replAlpha(-2509750, f5), 2.5F * f7
            );
            RenderUtil.Shapes.rect(
                f8 - 1.8F * f7, f10 + 8.2F * f7, 2.0F * f7, 2.0F * f7, ColorUtil.replAlpha(-15461092, f5), f7
            );
        }

        float f19 = Math.max(2.5F, 5.0F * f11) * f7;
        float f20 = f10 + 2.0F * f7;
        drawLimb(f8 - f19, f20, emotePose.rightArmPitch, emotePose.rightArmYaw, emotePose.rightArmRoll, 10.0F * f7, 3.2F * f7, i3);
        drawLimb(f8 + f19, f20, emotePose.leftArmPitch, emotePose.leftArmYaw, emotePose.leftArmRoll, 10.0F * f7, 3.2F * f7, i3);
        float f21 = 8.0F * f7;
        float f22 = f8 + MathHelper.sin(emotePose.headRoll) * 4.0F * f7;
        float f23 = f10 - MathHelper.cos(emotePose.headRoll) * 4.0F * f7;
        RenderUtil.Shapes.rect(f22 - f21 * 0.5F, f23 - f21 * 0.5F, f21, f21, i4, 2.0F * f7);
        float value = emotePose.headYaw + emotePose.rootYaw;
        if (Math.abs(value) < 1.3F) {
            float f24 = 1.4F * f7;
            float f25 = f22 + MathHelper.sin(value) * 2.2F * f7;
            float f26 = f23 + (MathHelper.sin(emotePose.headPitch) * 2.0F - 0.2F) * f7;
            int i6 = ColorUtil.replAlpha(-15461092, f5);
            float f27 = 1.7F * MathHelper.cos(value) * f7;
            RenderUtil.Shapes.rect(f25 - f27 - f24 * 0.5F, f26 - f24 * 0.5F, f24, f24, i6, f24 * 0.5F);
            RenderUtil.Shapes.rect(f25 + f27 - f24 * 0.5F, f26 - f24 * 0.5F, f24, f24, i6, f24 * 0.5F);
        }
    }

    private static void drawLimb(float f, float f2, float value, float value2, float value3, float f3, float f4, int i) {
        float f5 = MathHelper.cos(value);
        float f6 = MathHelper.sin(value) * MathHelper.sin(value2);
        float f7 = f6 * MathHelper.cos(value3) - f5 * MathHelper.sin(value3);
        float f8 = f6 * MathHelper.sin(value3) + f5 * MathHelper.cos(value3);
        drawDottedLine(f, f2, f + f7 * f3, f2 + f8 * f3, f4, i);
    }

    private static void drawDottedLine(float f, float f2, float f3, float f4, float f5, int i) {
        float f6 = f3 - f;
        float f7 = f4 - f2;
        int i2 = Math.max(1, (int)Math.ceil(Math.sqrt(f6 * f6 + f7 * f7) / (f5 * 0.5F)));

        for (int j = 0; j <= i2; j++) {
            float f8 = f + f6 * j / i2;
            float f9 = f2 + f7 * j / i2;
            RenderUtil.Shapes.rect(f8 - f5 * 0.5F, f9 - f5 * 0.5F, f5, f5, i, f5 * 0.5F);
        }
    }

    private void drawMount(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7) {
        int i2 = ColorUtil.replAlpha(i, f4);
        float f8 = MathHelper.sin(this.elapsed * 7.0F) * 1.2F * f3;
        float f9 = f5 * f3;
        float f10 = f2 + (f6 - 1.0F) * f3;
        float f11 = (f5 - 4.0F) / 3.0F;
        RenderUtil.Shapes.rect(f - f9 * 0.5F, f2 + 0.5F * f3, f9, f6 * f3, i2, 3.0F * f3);

        for (int j = 0; j < 4; j++) {
            float f12 = f + (-f5 * 0.5F + 0.5F + j * f11) * f3;
            float f13 = Math.max(0.0F, j % 2 == 0 ? f8 : -f8);
            RenderUtil.Shapes.rect(f12, f10 - f13, 3.0F * f3, f2 + 11.0F * f3 - f10, i2, f3);
        }

        float f14 = f7 * f3;
        RenderUtil.Shapes.rect(f - f9 * 0.5F - f14 * 0.6F, f2 - 1.0F * f3 + f8 * 0.5F, f14, f14, i2, 2.0F * f3);
    }

    private void drawEqualizer(int i, float f, float f2, float f3, float f4, int i2, float f5) {
        float f6 = 1.5F * f3;
        float f7 = 1.0F * f3;
        float f8 = (4.0F + 3.0F * f4) * f3;
        float f9 = f - 3.0F * f6 - 2.0F * f7;
        float f10 = 4.0F + 6.0F * f4;
        int i3 = ColorUtil.replAlpha(ColorUtil.interpolateColor(-10591629, i2, f4), (0.55F + 0.45F * f4) * f5);

        for (int j = 0; j < 3; j++) {
            float f11 = 0.3F + 0.7F * Math.abs(MathHelper.sin(this.elapsed * (f10 + j * 1.7F) + i * 1.3F + j));
            float f12 = Math.max(f6, f8 * f11);
            RenderUtil.Shapes.rect(f9 + j * (f6 + f7), f2 - f12, f6, f12, i3, f6 * 0.5F);
        }
    }

    private void drawHub(DrawContext context, float f, float f2, int i, int i2, float f3, float f4, float f5) {
        float f6 = 1.0F - (float)Math.exp(-f4 * 18.0F);
        if (this.hovered != this.titleIndex) {
            this.titleAlpha = this.titleAlpha + (0.0F - this.titleAlpha) * f6;
            if (this.titleAlpha < 0.05F) {
                this.titleIndex = this.hovered;
                this.previewStartedAt = this.elapsed;
            }
        } else {
            this.titleAlpha = this.titleAlpha + (1.0F - this.titleAlpha) * f6;
        }

        float f7 = easeOutBack(MathHelper.clamp(this.openProgress * 1.4F, 0.0F, 1.0F));
        float f8 = f2 - 14.0F * f3;
        int i3 = this.titleIndex >= 0 ? ColorUtil.getClientColor1(this.titleIndex + 1) : -1;
        this.drawHubCircle(f, f8, f3 * f7, i3, f5);
        this.drawPreview(context, f, f8, i, i2, f3, f7);
        this.drawTitle(f, f2 + 44.0F * f3, f3, f7, i3, f5);
    }

    private void drawHubCircle(float f, float f2, float f3, int i, float f4) {
        float f5 = (60.0F + MathHelper.sin(this.elapsed * 2.6F) * 2.5F) * f3;
        float f6 = f5 * 2.0F;
        RenderUtil.Shapes.rect(f - f5, f2 - f5, f6, f6, ColorUtil.replAlpha(-15461092, 0.55F * f4), f5);
        RenderUtil.Shapes.outline(
            f - f5, f2 - f5, f6, f6, 1.0F, ColorUtil.replAlpha(i, (0.15F + 0.35F * this.titleAlpha) * f4), f5
        );

        for (int j = 0; j < 3; j++) {
            drawDotOnRing(
                f,
                f2,
                f5,
                -this.elapsed * 70.0F + j * 120.0F,
                3.0F * f3,
                ColorUtil.replAlpha(ColorUtil.getClientColor1(j * 4), (0.4F + 0.5F * this.titleAlpha) * f4)
            );
        }
    }

    private void drawPreview(DrawContext context, float f, float f2, int i, int i2, float f3, float f4) {
        int size = (int)(40.0F * f3 * f4);
        if (size > 0) {
            int i3 = (int)(32.0F * f3);
            int i4 = (int)(48.0F * f3);
            int i5 = (int)f;
            int i6 = (int)f2;
            float mouseX = this.emotes.previewRotation.getValue() ? f + MathHelper.sin(this.elapsed * 1.3F) * 60.0F * f3 : i;
            float mouseY = this.emotes.previewRotation.getValue() ? f2 - 10.0F * f3 : i2;
            Emotes.previewEmote = this.titleIndex >= 0 ? this.wheelEmotes[this.titleIndex] : null;
            Emotes.previewTime = (this.elapsed - this.previewStartedAt) * this.emotes.speed.getValue();
            InventoryScreen.drawEntity(
                context, i5 - i3, i6 - i4, i5 + i3, i6 + i4, size, 0.0625F, mouseX, mouseY, this.client.player
            );
            Emotes.previewEmote = null;
        }
    }

    private void drawTitle(float f, float f2, float f3, float f4, int i, float f5) {
        String text = this.titleIndex >= 0 ? this.wheelEmotes[this.titleIndex].getTitle() : "EMOTES";
        String text2 = this.titleIndex < 0 ? "Pick an emote" : (this.titleIndex < 9 ? "Click or press " + (this.titleIndex + 1) : "Click to play");
        float f6 = 7.0F * f3 * f4;
        float f7 = Math.max(PREVIEW_WIDTH * f3, Fonts.sf_bold.getWidth(text, f6) + 20.0F * f3) * f4;
        float f8 = 26.0F * f3 * f4;
        RenderUtil.Shapes.rect(
            f - f7 * 0.5F, f2 - f8 * 0.5F, f7, f8, ColorUtil.replAlpha(-15461092, 0.87F * f5), f8 * 0.5F
        );
        RenderUtil.Shapes.outline(
            f - f7 * 0.5F,
            f2 - f8 * 0.5F,
            f7,
            f8,
            1.0F,
            ColorUtil.replAlpha(ColorUtil.interpolateColor(-1, i, this.titleAlpha), (0.2F + 0.4F * this.titleAlpha) * f5),
            f8 * 0.5F
        );
        float f9 = (1.0F - this.titleAlpha) * 3.0F;
        Fonts.sf_bold.drawCentered(text, f, f2 - 7.5F * f3 * f4 + f9, f6, ColorUtil.replAlpha(-1, this.titleAlpha * f5));
        Fonts.sf_medium
            .drawCentered(
                text2, f, f2 + 1.5F * f3 * f4 + f9, 4.5F * f3 * f4, ColorUtil.replAlpha(-4670261, this.titleAlpha * f5)
            );
    }

    private static float easeOutCubic(float f) {
        float f2 = 1.0F - f;
        return 1.0F - f2 * f2 * f2;
    }

    private static float easeOutBack(float f) {
        float f2 = 1.70158F;
        float f3 = f2 + 1.0F;
        float f4 = f - 1.0F;
        return 1.0F + f3 * f4 * f4 * f4 + f2 * f4 * f4;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (this.closing) {
            return true;
        } else {
            int button = click.button();
            if (button == 1) {
                this.close();
                return true;
            } else if (button == 0 && this.hovered >= 0) {
                this.emotes.playEmote(this.wheelEmotes[this.hovered]);
                this.close();
                return true;
            } else {
                return super.mouseClicked(click, doubled);
            }
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (this.closing) {
            return true;
        } else {
            int key = input.key();
            if (key == 256) {
                this.close();
                return true;
            } else {
                int i = key - 49;
                if (i >= 0 && i < Math.min(9, this.wheelEmotes.length)) {
                    this.emotes.playEmote(this.wheelEmotes[i]);
                    this.close();
                    return true;
                } else {
                    return super.keyPressed(input);
                }
            }
        }
    }
}
