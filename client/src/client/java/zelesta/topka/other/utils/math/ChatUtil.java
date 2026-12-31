package zelesta.topka.other.utils.math;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ChatUtil implements IMinecraft {
    public static void addChatMessage(String string) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud != null && client.inGameHud.getChatHud() != null) {
            MutableText message = Text.literal("")
                .append(gradientText("zelesta", new Color(ColorUtil.fade(90)), new Color(ColorUtil.fade(180))))
                .append(Text.literal(" » ").formatted(Formatting.GRAY))
                .append(Text.literal(string).formatted(Formatting.WHITE));
            client.inGameHud.getChatHud().addMessage(message);
        } else {
            System.out.println("[Nightly Logs] " + string);
        }
    }

    public static void addChatMessageDev(String string) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud != null && client.inGameHud.getChatHud() != null) {
            MutableText message = Text.literal("")
                .append(gradientText("zelesta [Dev]", new Color(ColorUtil.fade(90)), new Color(ColorUtil.fade(180))))
                .append(Text.literal(" » ").formatted(Formatting.GRAY))
                .append(Text.literal(string).formatted(Formatting.WHITE));
            client.inGameHud.getChatHud().addMessage(message);
        } else {
            System.out.println("[Nightly Logs] " + string);
        }
    }

    public static Text gradientText(String text, Color color, Color color2) {
        MutableText empty = Text.empty();
        int i = text.length();

        for (int j = 0; j < i; j++) {
            float f = (float)j / (i - 1);
            int i2 = (int)(color.getRed() * (1.0F - f) + color2.getRed() * f);
            int i3 = (int)(color.getGreen() * (1.0F - f) + color2.getGreen() * f);
            int i4 = (int)(color.getBlue() * (1.0F - f) + color2.getBlue() * f);
            TextColor fromRgb = TextColor.fromRgb(i2 << 16 | i3 << 8 | i4);
            MutableText styled = Text.literal(String.valueOf(text.charAt(j))).copy().styled(style -> style.withColor(fromRgb));
            empty = empty.copy().append(styled);
        }

        return empty;
    }

    public static Text solidText(String string, int rgb) {
        TextColor color = TextColor.fromRgb(rgb);
        return Text.literal(string).styled(style -> style.withColor(color));
    }

    private ChatUtil() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}
