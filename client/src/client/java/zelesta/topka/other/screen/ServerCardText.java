package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextHandler;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;
import org.joml.Matrix3x2fStack;
import zelesta.topka.other.utils.render.font.ClientFont;

@Environment(EnvType.CLIENT)
final class ServerCardText {
    private static final StyleSpriteSource MINECRAFT_FONT = new Font(Identifier.of("zelesta", "minecraft"));
    private final TextRenderer textRenderer;
    private final TextHandler textHandler;
    private final ClientFont clientFont;
    private final float fontSize;
    private final float vanillaScale;

    ServerCardText(TextRenderer textRenderer, ClientFont clientFont, float fontSize) {
        this.textRenderer = textRenderer;
        this.clientFont = clientFont;
        this.fontSize = fontSize;
        this.vanillaScale = fontSize * 0.1F;
        this.textHandler = new TextHandler((i, style) -> {
            String text = Character.toString(i);
            Style renderStyle = this.resolveRenderStyle(i, style);
            return renderStyle == null ? clientFont.getWidth(text, fontSize) : this.vanillaWidth(text, renderStyle);
        });
    }

    List<OrderedText> lines(StringVisitable stringVisitable, float f, int i) {
        int maxWidth = (int)f;
        if (maxWidth < 1) {
            return List.of();
        } else {
            List<StringVisitable> texts = this.textHandler.wrapLines(stripIndent(stringVisitable), maxWidth, Style.EMPTY);
            if (texts.size() <= i) {
                return Language.getInstance().reorder(texts);
            } else {
                List<StringVisitable> texts2 = new ArrayList<>(texts.subList(0, i));
                int width = maxWidth - (int)Math.ceil(this.textHandler.getWidth("…"));
                if (width >= 0) {
                    StringVisitable visitables = this.textHandler.trimToWidth(texts2.getLast(), width, Style.EMPTY);
                    texts2.set(i - 1, StringVisitable.concat(visitables, StringVisitable.plain("…")));
                }

                return Language.getInstance().reorder(texts2);
            }
        }
    }

    private static StringVisitable stripIndent(StringVisitable stringVisitable) {
        List<StringVisitable> visitables = new ArrayList<>();
        boolean[] flags = new boolean[]{true};
        stringVisitable.visit((style, text) -> {
            String[] strings = text.split("\n", -1);

            for (int i = 0; i < strings.length; i++) {
                if (i > 0) {
                    visitables.add(StringVisitable.plain("\n"));
                    flags[0] = true;
                }

                String string = flags[0] ? strings[i].stripLeading() : strings[i];
                if (!string.isEmpty()) {
                    visitables.add(StringVisitable.styled(string, style));
                    flags[0] = false;
                }
            }

            return Optional.empty();
        }, Style.EMPTY);
        return StringVisitable.concat(visitables);
    }

    void draw(DrawContext context, MainMenuScreen.Area area, OrderedText text, float f, float f2, int i) {
        if (i >>> 24 != 0) {
            List<Run> lines = new ArrayList<>();
            StringBuilder builder = new StringBuilder();
            text.accept((i2, style, i3) -> {
                Style renderStyle = this.resolveRenderStyle(i3, style);
                int color = style.getColor() == null ? i : i & 0xFF000000 | style.getColor().getRgb();
                Run line = lines.isEmpty() ? null : lines.getLast();
                if (line == null || line.color() != color || !Objects.equals(line.fallback(), renderStyle)) {
                    line = new Run(new StringBuilder(), renderStyle, color);
                    lines.add(line);
                }

                line.text().appendCodePoint(i3);
                builder.appendCodePoint(i3);
                return true;
            });
            float f3 = f - this.textHandler.getWidth(text) / 2.0F;
            float f4 = f2 - this.clientFont.getInkCenterY(builder.toString(), this.fontSize);

            for (Run line2 : lines) {
                String toString = line2.text().toString();
                if (line2.fallback() == null) {
                    this.clientFont.draw(toString, f3, f4, this.fontSize, line2.color());
                    f3 += this.clientFont.getWidth(toString, this.fontSize);
                } else {
                    float f5 = this.vanillaWidth(toString, line2.fallback());
                    this.drawFallback(
                        context,
                        area,
                        OrderedText.styledForwardsVisitedString(toString, line2.fallback()),
                        f3,
                        f2 - this.textRenderer.fontHeight * this.vanillaScale / 2.0F,
                        f5,
                        line2.color()
                    );
                    f3 += f5;
                }
            }
        }
    }

    private Style resolveRenderStyle(int i, Style style) {
        if (style.getFont().equals(StyleSpriteSource.DEFAULT)) {
            if (this.clientFont.hasGlyph(i)) {
                return null;
            }

            style = style.withFont(MINECRAFT_FONT);
        }

        return style.withObfuscated(false);
    }

    private float vanillaWidth(String string, Style style) {
        return this.textRenderer.getTextHandler().getWidth(StringVisitable.styled(string, style)) * this.vanillaScale;
    }

    private void drawFallback(DrawContext context, MainMenuScreen.Area area, OrderedText text, float f, float f2, float f3, int color) {
        Runnable action = () -> {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(f, f2);
            matrices.scale(this.vanillaScale, this.vanillaScale);
            context.drawText(this.textRenderer, text, 0, 0, color, false);
            matrices.popMatrix();
        };
        if (area != null && !(f2 >= area.y() + area.h()) && !(f + f3 <= area.x()) && !(f >= area.x() + area.w())) {
            int scaledWindowWidth = context.getScaledWindowWidth();
            int scaledWindowHeight = context.getScaledWindowHeight();
            int i = Math.round(area.x());
            int i2 = Math.round(area.x() + area.w());
            int i3 = Math.round(area.y() + area.h());
            if (f < area.x()) {
                runClipped(context, 0, 0, i, scaledWindowHeight, action);
            }

            if (f + f3 > area.x() + area.w()) {
                runClipped(context, i2, 0, scaledWindowWidth, scaledWindowHeight, action);
            }

            if (f2 + this.textRenderer.fontHeight * this.vanillaScale > i3) {
                runClipped(context, i, i3, i2, scaledWindowHeight, action);
            }
        } else {
            action.run();
        }
    }

    private static void runClipped(DrawContext context, int x1, int y1, int x2, int y2, Runnable action) {
        context.enableScissor(x1, y1, x2, y2);
        action.run();
        context.disableScissor();
    }

    @Environment(EnvType.CLIENT)
    private record Run(StringBuilder text, Style fallback, int color) {
    }
}
