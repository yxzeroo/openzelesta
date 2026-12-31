package zelesta.topka.other.utils.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.other.utils.colors.ColorFormatter;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ClientFont {
    private final String name;

    public ClientFont(String name) {
        this.name = name;
    }

    public boolean hasGlyph(int i) {
        Font font = Client.get().render2D().getFontRenderer().getFont(this.name);
        if (font == null) {
            return false;
        } else {
            font.ensureLoaded();
            return FontPipeline.displays(font, i);
        }
    }

    public void draw(String text, float f, float f2, float f3, int i) {
        Client.get().render2D().getFontRenderer().drawText(this.name, text, f, f2, f3, i);
    }

    public void drawCentered(String text, float f, float f2, float f3, int i) {
        Client.get().render2D().getFontRenderer().drawCenteredText(this.name, text, f, f2, f3, i);
    }

    public void drawCenterGradient(String text, float f, float f2, float f3, int i, int i2) {
        this.drawGradient(text, f - this.getWidth(text, f3) / 2.0F, f2, i, i2, f3);
    }

    public void drawGradient(String text, float f, float f2, int i, int i2, float f3) {
        this.drawGradient(text, f, f2, i, i2, f3, 8);
    }

    public void drawGradient(String text, float f, float f2, int i, int i2, float f3, int i3) {
        StringBuilder builder = new StringBuilder(text.length() * 12);

        for (int j = 0; j < text.length(); j++) {
            char c = text.charAt(j);
            builder.append(ColorFormatter.getColor(ColorUtil.fade(i3, j * i3, i, i2))).append(c);
        }

        this.draw(builder.toString(), f, f2, f3, -1);
    }

    public void drawGradientB(String text, float f, float f2, int i, int i2, float f3) {
        if (text != null && !text.isEmpty()) {
            int i3 = text.length();
            if (i3 == 1) {
                this.draw(ColorFormatter.getColor(i) + text, f, f2, f3, -1);
            } else {
                int i4 = i >> 24 & 0xFF;
                int i5 = i >> 16 & 0xFF;
                int i6 = i >> 8 & 0xFF;
                int i7 = i & 0xFF;
                int i8 = i2 >> 24 & 0xFF;
                int i9 = i2 >> 16 & 0xFF;
                int i10 = i2 >> 8 & 0xFF;
                int i11 = i2 & 0xFF;
                float f4 = 1.0F / (i3 - 1);
                StringBuilder builder = new StringBuilder(i3 * 12);

                for (int j = 0; j < i3; j++) {
                    float f5 = j * f4;
                    f5 = 0.5F - 0.5F * (float)Math.cos(Math.PI * f5);
                    int i12 = i4 + Math.round((i8 - i4) * f5);
                    int i13 = i5 + Math.round((i9 - i5) * f5);
                    int i14 = i6 + Math.round((i10 - i6) * f5);
                    int i15 = i7 + Math.round((i11 - i7) * f5);
                    int i16 = i12 << 24 | i13 << 16 | i14 << 8 | i15;
                    builder.append(ColorFormatter.getColor(i16)).append(text.charAt(j));
                }

                this.draw(builder.toString(), f, f2, f3, -1);
            }
        }
    }

    public void drawGRS(CharSequence charSequence, double d, double d2, int i, int i2, float f) {
        if (charSequence != null) {
            int i3 = charSequence.length();
            if (i3 != 0) {
                float f2 = 0.0F;
                boolean flag = i3 == 1;
                float f3 = flag ? 0.0F : 1.0F / (i3 - 1);
                int i4 = i >>> 24 & 0xFF;
                int i5 = i >>> 16 & 0xFF;
                int i6 = i >>> 8 & 0xFF;
                int i7 = i & 0xFF;
                int i8 = i2 >>> 24 & 0xFF;
                int i9 = i2 >>> 16 & 0xFF;
                int i10 = i2 >>> 8 & 0xFF;
                int i11 = i2 & 0xFF;
                StringBuilder builder = new StringBuilder(1);
                builder.append('\u0000');

                for (int j = 0; j < i3; j++) {
                    char c = charSequence.charAt(j);
                    float f4 = flag ? 0.0F : j * f3;
                    int i12 = i4 + Math.round((i8 - i4) * f4);
                    int i13 = i5 + Math.round((i9 - i5) * f4);
                    int i14 = i6 + Math.round((i10 - i6) * f4);
                    int i15 = i7 + Math.round((i11 - i7) * f4);
                    int i16 = (i12 & 0xFF) << 24 | (i13 & 0xFF) << 16 | (i14 & 0xFF) << 8 | i15 & 0xFF;
                    builder.setCharAt(0, c);
                    String text = ColorFormatter.getColor(i16) + builder;
                    this.draw(text, (float)(d + f2), (float)d2, f, -1);
                    f2 += this.getWidth(text, f);
                }
            }
        }
    }

    public float getWidth(String text, float f) {
        return Client.get().render2D().getFontRenderer().getTextWidth(this.name, text, f);
    }

    public String fit(String text, float f, float f2) {
        if (text != null && !text.isEmpty() && !(f2 <= 0.0F)) {
            if (this.getWidth(text, f) <= f2) {
                return text;
            } else {
                int i = 0;
                int i2 = text.length();

                while (i < i2) {
                    int i3 = i + i2 + 1 >>> 1;
                    if (this.getWidth(text.substring(0, i3) + "...", f) <= f2) {
                        i = i3;
                    } else {
                        i2 = i3 - 1;
                    }
                }

                return i <= 0 ? "" : text.substring(0, i) + "...";
            }
        } else {
            return "";
        }
    }

    public void drawFadingText(String text, float f, float f2, float f3, int i, float f4) {
        Client.get().render2D().getFontRenderer().drawTextFading(this.name, text, f, f2, f4, f3, i);
    }

    public void drawFadingTextReverse(String text, float f, float f2, float f3, int i, float f4) {
        Client.get().render2D().getFontRenderer().drawTextFadingReverse(this.name, text, f, f2, f4, f3, i);
    }

    public void drawWrappedText(String text, float f, float f2, float f3, int i, float f4) {
        String[] strings = text.split(" ");
        StringBuilder builder = new StringBuilder();
        float f5 = f2;

        for (String text2 : strings) {
            String text3 = builder.length() == 0 ? text2 : builder + " " + text2;
            float width = this.getWidth(text3, f4);
            if (width > f3) {
                this.draw(builder.toString(), f, f5, f4, i);
                builder = new StringBuilder(text2);
                f5 += this.getHeight(f4);
            } else {
                builder = new StringBuilder(text3);
            }
        }

        if (builder.length() > 0) {
            this.draw(builder.toString(), f, f5, f4, i);
        }
    }

    public float getWrappedHeight(String text, float f, float f2) {
        if (text != null && !text.isEmpty()) {
            String[] strings = text.split(" ");
            StringBuilder builder = new StringBuilder();
            int i = 1;

            for (String text2 : strings) {
                String text3 = builder.length() == 0 ? text2 : builder + " " + text2;
                if (this.getWidth(text3, f2) > f) {
                    builder = new StringBuilder(text2);
                    i++;
                } else {
                    builder = new StringBuilder(text3);
                }
            }

            return i * this.getHeight(f2);
        } else {
            return 0.0F;
        }
    }

    public void drawRightAlignFadeLeft(String text, float f, float f2, float f3, int i, float f4) {
        Client.get().render2D().getFontRenderer().drawTextRightAlignFadeLeft(this.name, text, f, f2, f4, f3, i);
    }

    public float getInkCenterY(String text, float f) {
        return Client.get().render2D().getFontRenderer().getInkCenterY(this.name, text, f);
    }

    public float getHeight(float f) {
        return Client.get().render2D().getFontRenderer().getLineHeight(this.name, f);
    }

    public String getName() {
        return this.name;
    }
}
