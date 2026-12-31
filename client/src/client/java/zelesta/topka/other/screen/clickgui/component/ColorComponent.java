package zelesta.topka.other.screen.clickgui.component;

import java.awt.Color;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class ColorComponent extends SettingComponent {
    private final ColorSetting colorSetting;
    private final Spring expandSpring = new Spring(0.0, 0.3, 1.0);
    private boolean expanded;
    private float hue;
    private float saturation;
    private float brightness;
    private float alpha = 1.0F;
    private boolean draggingArea;
    private boolean draggingHue;
    private boolean draggingAlpha;
    private static final float BAR_HEIGHT = 5.0F;
    private static final float PICKER_HEIGHT = 82.0F;

    public ColorComponent(ColorSetting colorSetting) {
        super(colorSetting);
        this.colorSetting = colorSetting;
        this.readColor();
    }

    private void readColor() {
        int colorSetting = this.colorSetting.getValue();
        int i2 = colorSetting >> 24 & 0xFF;
        int i3 = colorSetting >> 16 & 0xFF;
        int i4 = colorSetting >> 8 & 0xFF;
        int i5 = colorSetting & 0xFF;
        float[] floats = Color.RGBtoHSB(i3, i4, i5, null);
        this.hue = floats[0];
        this.saturation = floats[1];
        this.brightness = floats[2];
        this.alpha = i2 / 255.0F;
    }

    private void writeColor() {
        int i = Color.HSBtoRGB(this.hue, this.saturation, this.brightness) & 16777215;
        int i2 = Math.round(this.alpha * 255.0F) & 0xFF;
        this.colorSetting.set(i2 << 24 | i);
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    private float padding(float f) {
        return 4.0F * f;
    }

    private float areaX(float f) {
        return this.lastX + this.padding(f);
    }

    private float areaY(float f) {
        return this.lastY + 18.8F * f + this.padding(f);
    }

    private float areaWidth(float f) {
        return this.lastWidth - 2.0F * this.padding(f);
    }

    private float areaHeight(float f) {
        return 52.0F * f;
    }

    private float hueBarY(float f) {
        return this.areaY(f) + this.areaHeight(f) + 6.0F * f;
    }

    private float alphaBarY(float f) {
        return this.hueBarY(f) + 11.0F * f;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag4) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        float f5 = Math.clamp(this.expandSpring.setOwner(this.expanded ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        float f6 = 18.8F * f4;
        this.lastHeight = f6 + (82.0F * f4 + 3.0F * f4) * f5;
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, f6);
        float f7 = lastY + f6 / 2.0F;
        float f8 = 8.7F * f4;
        float f9 = lastX + lastWidth - f8;
        int colorSetting = this.colorSetting.getValue();
        Draw2D.roundedWidget(
            f9, f7 - f8 / 2.0F, f8, f8, f8 / 2.0F, FramePalette.tint(colorSetting, f3), FramePalette.tint(352321535, f3)
        );
        String text = String.format(Locale.ROOT, "#%06X", colorSetting & 16777215);
        float f10 = 8.4F * f4;
        float f11 = f9 - 5.0F * f4;
        FramePalette.right(
            Fonts.sf_medium, text, f11, f7, f10, FramePalette.tint(FramePalette.mix(-1962934273, -1, hovered ? 1.0F : 0.0F), f3)
        );
        FramePalette.label(
            Fonts.sf_medium,
            this.colorSetting.getName(),
            lastX,
            f7,
            8.6F * f4,
            f11 - Fonts.sf_medium.getWidth(text, f10) - lastX - 6.0F * f4,
            FramePalette.tint(hovered ? -1 : -1107296257, f3)
        );
        if (f5 > 0.02F) {
            float f12 = f3 * f5;
            ScissorUtil.enable(lastX, lastY + f6, lastWidth, 82.0F * f4 * f5 + f4);
            FramePalette.card(lastX, lastY + f6, lastWidth, 82.0F * f4, -1946157056, 352321535, f4, f12);
            float areaX = this.areaX(f4);
            float areaY = this.areaY(f4);
            float areaWidth = this.areaWidth(f4);
            float areaHeight = this.areaHeight(f4);
            int i2 = Color.HSBtoRGB(this.hue, 1.0F, 1.0F);
            Draw2D.gradientRect(
                areaX,
                areaY,
                areaWidth,
                areaHeight,
                new int[]{
                    FramePalette.tint(-1, f12),
                    FramePalette.tint(i2 | 0xFF000000, f12),
                    FramePalette.tint(-16777216, f12),
                    FramePalette.tint(-16777216, f12)
                },
                3.5F * f4
            );
            float f17 = areaX + areaWidth * this.saturation;
            float f18 = areaY + areaHeight * (1.0F - this.brightness);
            Draw2D.circle(f17, f18, 3.4F * f4, FramePalette.tint(Integer.MIN_VALUE, f12));
            Draw2D.circle(f17, f18, 2.7F * f4, FramePalette.tint(-1, f12));
            Draw2D.circle(f17, f18, 1.9F * f4, FramePalette.tint(colorSetting | 0xFF000000, f12));
            float f19 = 5.0F * f4;
            float hueBarY = this.hueBarY(f4);
            float f21 = areaWidth / 6.0F;
            int[] ints = new int[]{-65536, -256, -16711936, -16711681, -16776961, -65281, -65536};

            for (int j = 0; j < 6; j++) {
                float f22 = j == 0 ? f19 / 2.0F : 0.0F;
                float f23 = j == 5 ? f19 / 2.0F : 0.0F;
                Draw2D.gradientRect(
                    areaX + j * f21,
                    hueBarY,
                    f21 + (j < 5 ? 0.5F : 0.0F),
                    f19,
                    new int[]{
                        FramePalette.tint(ints[j], f12),
                        FramePalette.tint(ints[j + 1], f12),
                        FramePalette.tint(ints[j + 1], f12),
                        FramePalette.tint(ints[j], f12)
                    },
                    f22,
                    f23,
                    f23,
                    f22
                );
            }

            drawKnob(areaX + areaWidth * this.hue, hueBarY + f19 / 2.0F, f4, f12);
            float alphaBarY = this.alphaBarY(f4);
            int i3 = colorSetting | 0xFF000000;
            Draw2D.gradientLR(
                areaX, alphaBarY, areaWidth, f19, FramePalette.tint(i3, 0.08F * f12), FramePalette.tint(i3, f12), f19 / 2.0F
            );
            FramePalette.rim(areaX, alphaBarY, areaWidth, f19, f19 / 2.0F, 352321535, f12);
            drawKnob(areaX + areaWidth * this.alpha, alphaBarY + f19 / 2.0F, f4, f12);
            ScissorUtil.disable();
        }

        return this.lastHeight;
    }

    private static void drawKnob(float f, float f2, float f3, float f4) {
        float f5 = 3.6F * f3;
        Draw2D.circle(f, f2, f5 + 0.8F * f3, FramePalette.tint(1493172224, f4));
        Draw2D.circle(f, f2, f5, FramePalette.tint(-1, f4));
    }

    private void dragSaturationBrightness(float f, float f2, float f3) {
        float saturation = Math.clamp((f - this.areaX(f3)) / this.areaWidth(f3), 0.0F, 1.0F);
        float brightness = Math.clamp(1.0F - (f2 - this.areaY(f3)) / this.areaHeight(f3), 0.0F, 1.0F);
        if (Math.abs(saturation - this.saturation) >= 0.004F || Math.abs(brightness - this.brightness) >= 0.004F) {
            GuiSounds.colorTick((saturation + brightness) * 0.5F);
        }

        this.saturation = saturation;
        this.brightness = brightness;
        this.writeColor();
    }

    private void dragHue(float f, float f2) {
        float hue = Math.clamp((f - this.areaX(f2)) / this.areaWidth(f2), 0.0F, 1.0F);
        if (Math.abs(hue - this.hue) >= 0.004F) {
            GuiSounds.colorTick(hue);
        }

        this.hue = hue;
        this.writeColor();
    }

    private void dragAlpha(float f, float f2) {
        float alpha = Math.clamp((f - this.areaX(f2)) / this.areaWidth(f2), 0.0F, 1.0F);
        if (Math.abs(alpha - this.alpha) >= 0.004F) {
            GuiSounds.colorTick(alpha);
        }

        this.alpha = alpha;
        this.writeColor();
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else if (MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, 18.8F * f3)) {
            this.expanded = !this.expanded;
            if (this.expanded) {
                this.readColor();
            }

            GuiSounds.expand(this.expanded);
            return true;
        } else if (!this.expanded) {
            return false;
        } else {
            float f4 = 3.0F * f3;
            if (MathUtil.isHovered(
                f,
                f2,
                this.areaX(f3) - f4,
                this.areaY(f3) - f4,
                this.areaWidth(f3) + 2.0F * f4,
                this.areaHeight(f3) + 2.0F * f4
            )) {
                this.draggingArea = true;
                this.dragSaturationBrightness(f, f2, f3);
                return true;
            } else if (MathUtil.isHovered(
                f,
                f2,
                this.areaX(f3) - f4,
                this.hueBarY(f3) - f4,
                this.areaWidth(f3) + 2.0F * f4,
                5.0F * f3 + 2.0F * f4
            )) {
                this.draggingHue = true;
                this.dragHue(f, f3);
                return true;
            } else if (MathUtil.isHovered(
                f,
                f2,
                this.areaX(f3) - f4,
                this.alphaBarY(f3) - f4,
                this.areaWidth(f3) + 2.0F * f4,
                5.0F * f3 + 2.0F * f4
            )) {
                this.draggingAlpha = true;
                this.dragAlpha(f, f3);
                return true;
            } else {
                return MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight);
            }
        }
    }

    @Override
    public boolean mouseDragged(float f, float f2, float f3) {
        if (this.draggingArea) {
            this.dragSaturationBrightness(f, f2, f3);
            return true;
        } else if (this.draggingHue) {
            this.dragHue(f, f3);
            return true;
        } else if (this.draggingAlpha) {
            this.dragAlpha(f, f3);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean mouseReleased(int i) {
        if (i == 0) {
            this.draggingArea = false;
            this.draggingHue = false;
            this.draggingAlpha = false;
            return true;
        } else {
            return false;
        }
    }
}
