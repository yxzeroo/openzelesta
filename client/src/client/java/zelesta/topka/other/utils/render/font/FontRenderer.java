package zelesta.topka.other.utils.render.font;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.other.utils.render.ViewportScale;

@Environment(EnvType.CLIENT)
public class FontRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/FontRenderer");
    private final FontPipeline fontPipeline;
    private final Map<String, Font> fonts;
    private boolean initialized = false;

    public FontRenderer() {
        this.fontPipeline = new FontPipeline();
        this.fonts = new HashMap<>();
    }

    public void loadFont(String text, String text2) {
        Identifier identifier = Identifier.of("client", "fonts/" + text2 + ".json");
        Identifier textureId = Identifier.of("client", "fonts/" + text2 + ".png");
        Font font = new Font(identifier, textureId);
        this.fonts.put(text, font);
        LOGGER.info("Registered font: {} -> {}", text, text2);
    }

    public void loadAllFonts(Map<String, String> map2) {
        for (Entry<String, String> entry : map2.entrySet()) {
            this.loadFont(entry.getKey(), entry.getValue());
        }
    }

    public void initialize() {
        if (!this.initialized) {
            LOGGER.info("Initializing {} fonts...", this.fonts.size());
            long currentTimeMillis = System.currentTimeMillis();

            for (Entry<String, Font> entry : this.fonts.entrySet()) {
                entry.getValue().forceLoad();
            }

            this.initialized = true;
            LOGGER.info("All fonts initialized in {}ms", System.currentTimeMillis() - currentTimeMillis);
        }
    }

    public boolean isInitialized() {
        return this.initialized;
    }

    public Font getFont(String text) {
        return this.fonts.get(text);
    }

    public void setGradientEnd(int gradientEnd) {
        this.fontPipeline.setGradientEnd(gradientEnd);
    }

    public void drawText(String text, String text2, float f, float f2, float f3, int i) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f4 = ViewportScale.get();
            this.fontPipeline.drawText(font, text2, f * f4, f2 * f4, f3 * f4, i, 0.0F, 0, 0.0F);
        }
    }

    public void drawText(String text, String text2, float f, float f2, float f3, int i, float f4) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            this.fontPipeline.drawText(font, text2, f * f5, f2 * f5, f3 * f5, i, 0.0F, 0, f4);
        }
    }

    public void drawTextWithOutline(String text, String text2, float f, float f2, float f3, int i, float f4, int outlineColor) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            this.fontPipeline.drawText(font, text2, f * f5, f2 * f5, f3 * f5, i, f4 * f5, outlineColor, 0.0F);
        }
    }

    public void drawTextWithOutline(
        String text, String text2, float f, float f2, float f3, int i, float f4, int outlineColor, float f5
    ) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f6 = ViewportScale.get();
            this.fontPipeline.drawText(font, text2, f * f6, f2 * f6, f3 * f6, i, f4 * f6, outlineColor, f5);
        }
    }

    public void drawTextFading(String text, String text2, float f, float f2, float f3, float f4, int i) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            this.fontPipeline.drawTextFading(font, text2, f * f5, f2 * f5, f3 * f5, f4 * f5, i);
        }
    }

    public void drawTextFadingReverse(String text, String text2, float f, float f2, float f3, float f4, int i) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            this.fontPipeline.drawTextFadingReverse(font, text2, f * f5, f2 * f5, f3 * f5, f4 * f5, i);
        }
    }

    public void drawTextRightAlignFadeLeft(String text, String text2, float f, float f2, float f3, float f4, int i) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            this.fontPipeline.drawTextRightAlignFadeLeft(font, text2, f * f5, f2 * f5, f3 * f5, f4 * f5, i);
        }
    }

    public void drawCenteredText(String text, String text2, float f, float f2, float f3, int i) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f4 = ViewportScale.get();
            float f5 = f3 * f4;
            float textWidth = this.fontPipeline.getTextWidth(font, text2, f5);
            this.fontPipeline.drawText(font, text2, f * f4 - textWidth / 2.0F, f2 * f4, f5, i, 0.0F, 0, 0.0F);
        }
    }

    public void drawCenteredText(String text, String text2, float f, float f2, float f3, int i, float f4) {
        Font font = this.fonts.get(text);
        if (font != null) {
            float f5 = ViewportScale.get();
            float f6 = f3 * f5;
            float textWidth = this.fontPipeline.getTextWidth(font, text2, f6);
            float textHeight = this.fontPipeline.getTextHeight(font, text2, f6);
            float f7 = f * f5;
            float f8 = f2 * f5 + textHeight / 2.0F;
            this.fontPipeline
                .drawTextRotatedAroundPoint(font, text2, f * f5 - textWidth / 2.0F, f2 * f5, f6, i, 0.0F, 0, f4, f7, f8);
        }
    }

    public float getTextWidth(String text, String text2, float f) {
        Font font = this.fonts.get(text);
        return font == null ? 0.0F : this.fontPipeline.getTextWidth(font, text2, f);
    }

    public float getInkCenterY(String text, String text2, float f) {
        Font font = this.fonts.get(text);
        if (font != null && !text2.isEmpty()) {
            float maxValue = Float.MAX_VALUE;
            float f2 = -Float.MAX_VALUE;
            int i = 0;

            while (i < text2.length()) {
                int i2 = text2.codePointAt(i);
                i += Character.charCount(i2);
                Glyph glyph = font.getGlyph(FontPipeline.displayCodePoint(i2));
                if (glyph != null && !(glyph.height <= 0.0F)) {
                    maxValue = Math.min(maxValue, glyph.yOffset);
                    f2 = Math.max(f2, glyph.yOffset + glyph.height);
                }
            }

            return maxValue > f2 ? f / 2.0F : (maxValue + f2) / 2.0F * (f / font.getFontSize());
        } else {
            return f / 2.0F;
        }
    }

    public float getLineHeight(String text, float f) {
        Font font = this.fonts.get(text);
        return font == null ? f : font.getLineHeight() / font.getFontSize() * f;
    }

    public void flush() {
        this.fontPipeline.flush();
    }

    public void close() {
        this.fontPipeline.close();

        for (Font font : this.fonts.values()) {
            if (font != null) {
                font.close();
            }
        }

        this.fonts.clear();
        this.initialized = false;
    }
}
