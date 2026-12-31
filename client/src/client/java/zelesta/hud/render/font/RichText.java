package zelesta.hud.render.font;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class RichText {
    private static final float VANILLA_CAP_HEIGHT = 7.0F;

    private RichText() {
    }

    public static float draw(
        DrawContext context,
        SdfFont textRenderer,
        Text text,
        float f,
        float f2,
        float f3,
        int i,
        float f4,
        IntUnaryOperator intUnaryOperator,
        boolean flag,
        PaintFunction paintFunction
    ) {
        List<Run> lines = runs(textRenderer, text);
        trimEdgeSpaces(lines, flag);
        net.minecraft.client.font.TextRenderer textRenderer2 = MinecraftClient.getInstance().textRenderer;
        float f5 = textRenderer.capHeight(f3) / 7.0F;
        float f6 = f;

        for (Run line : lines) {
            String toString = line.text().toString();
            if (!toString.isEmpty()) {
                TextColor color = line.style().getColor();
                int i2 = color == null ? i : intUnaryOperator.applyAsInt(0xFF000000 | color.getRgb());
                if (line.vanilla()) {
                    MutableText text2 = Text.literal(toString).setStyle(line.style().withColor(i2 & 16777215));
                    if (context != null) {
                        context.getMatrices().pushMatrix();
                        context.getMatrices().translate(f6, f2 - 7.0F * f5);
                        context.getMatrices().scale(f5, f5);
                        context.drawText(textRenderer2, text2, 0, 0, ArgbUtil.fade(i2, f4), false);
                        context.getMatrices().popMatrix();
                    }

                    f6 += textRenderer2.getWidth(text2) * f5;
                } else {
                    if (context != null) {
                        paintFunction.paint(toString, f6, i2);
                    }

                    f6 += textRenderer.getWidth(toString, f3);
                }
            }
        }

        return f6 - f;
    }

    private static List<Run> runs(SdfFont textRenderer, Text text) {
        List<Run> lines = new ArrayList<>();
        text.asOrderedText().accept((i, o, i2) -> {
            if (i2 != 8205 && i2 != 65038 && i2 != 65039) {
                boolean vanilla = isDecorated(o) || !o.getFont().equals(StyleSpriteSource.DEFAULT) || !textRenderer.has(i2);
                Run line = lines.isEmpty() ? null : lines.get(lines.size() - 1);
                if (line == null || line.vanilla() != vanilla || !line.style().equals(o)) {
                    line = new Run(new StringBuilder(), o, vanilla);
                    lines.add(line);
                }

                line.text().appendCodePoint(i2);
                return true;
            } else {
                return true;
            }
        });
        return lines;
    }

    private static boolean isDecorated(Style style) {
        return style.isStrikethrough() || style.isUnderlined() || style.isObfuscated();
    }

    private static void trimEdgeSpaces(List<Run> lines, boolean flag) {
        if (flag) {
            for (Run line : lines) {
                StringBuilder text = line.text();

                while (!isDecorated(line.style()) && !text.isEmpty() && Character.isWhitespace(text.charAt(0))) {
                    text.deleteCharAt(0);
                }

                if (!text.isEmpty()) {
                    break;
                }
            }
        }

        for (int i = lines.size() - 1; i >= 0; i--) {
            Run line2 = lines.get(i);
            StringBuilder text2 = line2.text();

            while (!isDecorated(line2.style()) && !text2.isEmpty() && Character.isWhitespace(text2.charAt(text2.length() - 1))) {
                text2.setLength(text2.length() - 1);
            }

            if (!text2.isEmpty()) {
                break;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Run(StringBuilder text, Style style, boolean vanilla) {
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    public interface PaintFunction {
        void paint(String text, float f, int i);
    }
}
