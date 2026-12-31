package zelesta.topka.other.utils.colors;

import java.util.HashMap;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

@Environment(EnvType.CLIENT)
@UtilityClass
public class ColorFormatter {
    public static final Pattern PLACEHOLDER_PATTERN = Pattern.compile(
        "\\$\\{(rgba|rgb)\\((\\d{1,3}),(\\d{1,3}),(\\d{1,3})(?:,(\\d{1,3}))?\\)}|\\$\\{reset}", 2
    );
    private static final HashMap<String, String> NAMED_COLORS = new HashMap<>();

    public static String get(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        } else if (text.indexOf("${") < 0) {
            return text;
        } else {
            String text2 = text;

            for (Entry<String, String> entry : NAMED_COLORS.entrySet()) {
                text2 = text2.replace((CharSequence)entry.getKey(), (CharSequence)entry.getValue());
            }

            return text2;
        }
    }

    public static String getColor(int i, int i2, int i3) {
        return "${rgb(" + i + "," + i2 + "," + i3 + ")}";
    }

    public static String getColor(int i, int i2, int i3, int i4) {
        return "${rgba(" + i + "," + i2 + "," + i3 + "," + i4 + ")}";
    }

    public static String getColor(int i) {
        return getColor(ColorUtil.red(i), ColorUtil.green(i), ColorUtil.blue(i), ColorUtil.alpha(i));
    }

    public static Text gradient(String text) {
        MutableText empty = Text.empty();

        for (int i = 0; i < text.length(); i++) {
            int rgbColor = ColorUtil.fade(i);
            empty.append(Text.literal(String.valueOf(text.charAt(i))).styled(style -> style.withColor(rgbColor)));
        }

        return empty;
    }

    public static int overColor(int i, int i2, float f) {
        return ColorUtil.overCol(i, i2, f);
    }

    public static String reset() {
        return "${reset}";
    }

    public static String removeFormatting(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        } else {
            return text.indexOf("${") < 0 ? text : PLACEHOLDER_PATTERN.matcher(text).replaceAll("");
        }
    }

    public static String typeRGB() {
        return "rgb";
    }

    public static String typeRGBA() {
        return "rgba";
    }

    public static String replaceColor(String text, int i, int i2, int i3) {
        return PLACEHOLDER_PATTERN.matcher(text).replaceAll(Matcher.quoteReplacement(getColor(i, i2, i3)));
    }

    public static String replaceColor(String text, int i, int i2, int i3, int i4) {
        return PLACEHOLDER_PATTERN.matcher(text).replaceAll(Matcher.quoteReplacement(getColor(i, i2, i3, i4)));
    }

    public static ColorMatch parseTag(String text, int i, int color) {
        if (text == null || i < 0 || i >= text.length() - 1) {
            return null;
        } else if (text.charAt(i) == '$' && text.charAt(i + 1) == '{') {
            Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
            if (!matcher.find(i) || matcher.start() != i) {
                return null;
            } else if (matcher.group().equalsIgnoreCase(reset())) {
                return new ColorMatch(color, matcher.end() - i);
            } else {
                String toLowerCase = matcher.group(1).toLowerCase();
                int clampChannel2 = clampChannel(Integer.parseInt(matcher.group(2)));
                int clampChannel3 = clampChannel(Integer.parseInt(matcher.group(3)));
                int clampChannel4 = clampChannel(Integer.parseInt(matcher.group(4)));
                int i5 = toLowerCase.equals(typeRGBA()) && matcher.group(5) != null
                    ? clampChannel(Integer.parseInt(matcher.group(5)))
                    : ColorUtil.alpha(color);
                return new ColorMatch(ColorUtil.getColor(clampChannel2, clampChannel3, clampChannel4, i5), matcher.end() - i);
            }
        } else {
            return null;
        }
    }

    public static String stripForWidth(String text) {
        return text != null && !text.isEmpty() ? removeFormatting(get(text)) : text;
    }

    private static int clampChannel(int i) {
        return Math.max(0, Math.min(255, i));
    }

    static {
        NAMED_COLORS.put("${black}", Formatting.BLACK.toString());
        NAMED_COLORS.put("${dark_blue}", Formatting.DARK_BLUE.toString());
        NAMED_COLORS.put("${dark_green}", Formatting.DARK_GREEN.toString());
        NAMED_COLORS.put("${dark_aqua}", Formatting.DARK_AQUA.toString());
        NAMED_COLORS.put("${dark_red}", Formatting.DARK_RED.toString());
        NAMED_COLORS.put("${dark_purple}", Formatting.DARK_PURPLE.toString());
        NAMED_COLORS.put("${orange}", Formatting.GOLD.toString());
        NAMED_COLORS.put("${gray}", Formatting.GRAY.toString());
        NAMED_COLORS.put("${dark_gray}", Formatting.DARK_GRAY.toString());
        NAMED_COLORS.put("${blue}", Formatting.BLUE.toString());
        NAMED_COLORS.put("${green}", Formatting.GREEN.toString());
        NAMED_COLORS.put("${aqua}", Formatting.AQUA.toString());
        NAMED_COLORS.put("${red}", Formatting.RED.toString());
        NAMED_COLORS.put("${purple}", Formatting.LIGHT_PURPLE.toString());
        NAMED_COLORS.put("${yellow}", Formatting.YELLOW.toString());
        NAMED_COLORS.put("${white}", Formatting.WHITE.toString());
        NAMED_COLORS.put("${bold}", Formatting.BOLD.toString());
        NAMED_COLORS.put("${reset}", Formatting.RESET.toString());
    }

    @Environment(EnvType.CLIENT)
    public record ColorMatch(int color, int length) {
    }
}
