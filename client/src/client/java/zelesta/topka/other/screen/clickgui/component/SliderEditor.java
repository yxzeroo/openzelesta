package zelesta.topka.other.screen.clickgui.component;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class SliderEditor {
    private final Spring focusSpring = new Spring(0.0, 0.24, 0.72);
    private final Spring hoverSpring = new Spring(0.0, 0.2, 1.0);
    private String formattedValue = "";
    private String draft = "";
    private float formattedFor = Float.NaN;
    private float formatIncrement = Float.NaN;
    private String format;
    private boolean focused;
    private boolean allSelected;
    private boolean invalid;
    private float boxX;
    private float boxY;
    private float boxWidth;
    private float boxHeight;

    float render(float formattedFor, float formatIncrement, float f3, float f4, float f5, float f6, float f7, float f8, boolean flag3) {
        if (formatIncrement != this.formatIncrement) {
            this.format = "%." + (formatIncrement > 0.0F ? Math.max(0, new BigDecimal(Float.toString(formatIncrement)).stripTrailingZeros().scale()) : 3) + "f";
            this.formatIncrement = formatIncrement;
            this.formattedFor = Float.NaN;
        }

        if (formattedFor != this.formattedFor) {
            this.formattedValue = String.format(Locale.ROOT, this.format, formattedFor);
            this.formattedFor = formattedFor;
        }

        String text4 = this.focused ? this.draft : this.formattedValue;
        float f9 = 8.4F * f8;
        float width = Fonts.sf_medium.getWidth(text4, f9);
        float f10 = 3.0F * f8;
        float f11 = 3.0F * f8;
        this.boxHeight = 11.0F * f8;
        this.boxY = f4 + 0.5F * f8;
        this.boxWidth = Math.max(width, 5.0F * f8) + f10 + f11;
        this.boxX = f3 + f11 - this.boxWidth;
        boolean isHovered = this.isHovered(f5, f6);
        float f12 = Math.clamp(this.focusSpring.setOwner(this.focused ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        float f13 = Math.clamp(this.hoverSpring.setOwner(isHovered && !this.focused ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        float f14 = f3 - width;
        if (f12 > 0.01F) {
            float f15 = f3 - Math.max(width, 5.0F * f8) - f10 * f12;
            float f16 = f3 + f11 * f12;
            int i2 = this.invalid ? -38045 : 352321535;
            FramePalette.card(f15, this.boxY, f16 - f15, this.boxHeight, -1946157056, i2, f8, f7 * f12);
            if (this.focused && this.allSelected && width > 0.0F) {
                Draw2D.rect(
                    f14 - 0.8F * f8,
                    this.boxY + 2.0F * f8,
                    width + 1.6F * f8,
                    this.boxHeight - 4.0F * f8,
                    FramePalette.tint(1090519039, f7 * f12),
                    1.5F * f8
                );
            } else if (this.focused && System.currentTimeMillis() % 1000L < 500L) {
                Draw2D.rect(
                    f3 + 0.5F * f8,
                    this.boxY + 2.2F * f8,
                    0.6F * f8,
                    this.boxHeight - 4.4F * f8,
                    FramePalette.tint(-1, f7 * f12)
                );
            }
        }

        int i3 = FramePalette.tint(FramePalette.mix(FramePalette.mix(-1107296257, -1, f13), -1, f12), f7);
        Fonts.sf_medium.draw(text4, f14, FramePalette.capY(Fonts.sf_medium, this.boxY + this.boxHeight / 2.0F, f9), f9, i3);
        if (f13 > 0.01F) {
            Draw2D.rect(
                f14, this.boxY + this.boxHeight - 1.2F * f8, width * f13, 0.5F * f8, FramePalette.tint(-1929379841, f7 * f13)
            );
        }

        return f3 - Math.max(width, 5.0F * f8) - f10 * f12;
    }

    private boolean isHovered(float f, float f2) {
        return this.boxWidth > 0.0F && MathUtil.isHovered(f, f2, this.boxX, this.boxY, this.boxWidth, this.boxHeight);
    }

    boolean click(float f, float f2) {
        if (!this.isHovered(f, f2)) {
            return false;
        } else if (this.focused) {
            return true;
        } else {
            this.draft = this.formattedValue;
            this.focused = true;
            this.allSelected = true;
            this.invalid = false;
            GuiSounds.editStart();
            return true;
        }
    }

    boolean focused() {
        return this.focused;
    }

    void cancel() {
        this.focused = false;
        this.invalid = false;
    }

    void finish(DoubleConsumer doubleConsumer) {
        if (this.focused) {
            if (!this.allSelected) {
                Double doubleValue = this.parseDraft();
                if (doubleValue != null) {
                    doubleConsumer.accept(doubleValue);
                }
            }

            this.cancel();
        }
    }

    private Double parseDraft() {
        try {
            double doubleValue = Double.parseDouble(this.draft);
            return Double.isFinite(doubleValue) ? doubleValue : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    boolean keyPressed(int i, DoubleConsumer doubleConsumer) {
        if (!this.focused) {
            return false;
        } else {
            if (i == 256) {
                this.cancel();
            } else if (i != 257 && i != 335) {
                if (i == 259 || i == 261) {
                    if (this.allSelected || i == 261) {
                        this.draft = "";
                    } else if (!this.draft.isEmpty()) {
                        this.draft = this.draft.substring(0, this.draft.length() - 1);
                    }

                    this.allSelected = false;
                    this.invalid = false;
                }
            } else {
                if (!this.allSelected && this.parseDraft() == null) {
                    this.invalid = true;
                    return true;
                }

                this.finish(doubleConsumer);
            }

            return true;
        }
    }

    boolean charTyped(char c) {
        if (!this.focused) {
            return false;
        } else {
            if (c >= '0' && c <= '9' || c == '.' || c == ',' || c == '-') {
                if (this.allSelected) {
                    this.draft = "";
                }

                this.allSelected = false;
                if (this.draft.length() < 12) {
                    this.draft = this.draft + (c == ',' ? '.' : c);
                }

                this.invalid = false;
            }

            return true;
        }
    }

    static float snap(double d, float f, float f2, float f3, float f4) {
        double d2 = Math.clamp(d, (double)f, (double)f2);
        if (f4 > 0.0F && d2 > f && d2 < f2) {
            d2 = f3 + (double)Math.round((d2 - f3) / f4) * f4;
        }

        return (float)Math.clamp(d2, (double)f, (double)f2);
    }
}
