package zelesta.topka.other.utils.roles;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class ClassifyHelper {
    public static final String STAR_AND_RANK = "Star + rank";
    public static final String STAR = "Star";
    public static final String RANK = "Rank";
    public static final String NAMES = "Names only";
    public static final String SYMBOLS = "★☆✦✧✪✩✫✬✭✮✯⭐✰❂⚝✴✵✶✷✸✹⍟";
    public static final List<String> WORDS = List.of(
        "coowner",
        "owner",
        "manager",
        "administrator",
        "admin",
        "developer",
        "dev",
        "srmod",
        "seniormod",
        "moderator",
        "mod",
        "srhelper",
        "seniorhelper",
        "helper",
        "trialmod",
        "trial",
        "builder",
        "support",
        "staff"
    );
    public static final String WORDS_TEXT = String.join(", ", WORDS);
    private static final Map<String, String> RANK_TITLES = Map.ofEntries(
        Map.entry("coowner", "Co-Owner"),
        Map.entry("owner", "Owner"),
        Map.entry("manager", "Manager"),
        Map.entry("administrator", "Admin"),
        Map.entry("admin", "Admin"),
        Map.entry("developer", "Dev"),
        Map.entry("dev", "Dev"),
        Map.entry("srmod", "Sr. Mod"),
        Map.entry("seniormod", "Sr. Mod"),
        Map.entry("moderator", "Mod"),
        Map.entry("mod", "Mod"),
        Map.entry("srhelper", "Sr. Helper"),
        Map.entry("seniorhelper", "Sr. Helper"),
        Map.entry("helper", "Helper"),
        Map.entry("trialmod", "Trial Mod"),
        Map.entry("trial", "Trial"),
        Map.entry("builder", "Builder"),
        Map.entry("support", "Support"),
        Map.entry("staff", "Staff")
    );
    private static final Map<String, String> QUALIFIER_TITLES = Map.ofEntries(
        Map.entry("head", "Head"),
        Map.entry("sr", "Sr."),
        Map.entry("senior", "Sr."),
        Map.entry("jr", "Jr."),
        Map.entry("junior", "Jr."),
        Map.entry("chat", "Chat"),
        Map.entry("co", "Co-"),
        Map.entry("lead", "Lead"),
        Map.entry("trial", "Trial"),
        Map.entry("assistant", "Assistant"),
        Map.entry("global", "Global"),
        Map.entry("network", "Network"),
        Map.entry("community", "Community"),
        Map.entry("super", "Super")
    );
    private static final List<String> MEDIA_WORDS = List.of("media", "youtuber", "youtube", "streamer", "creator");

    private ClassifyHelper() {
    }

    public static Better classify(
        String text, @Nullable Text text2, @Nullable Text text3, @Nullable Text text4, @Nullable String text5, Line line
    ) {
        if (text != null && !text.isEmpty()) {
            String name = line.names().get(text.toLowerCase(Locale.ROOT));
            Mark data = null;
            if (line.stars()) {
                for (Text text7 : new Text[]{text2, text3, text4}) {
                    Mark data2 = mark(text7, line);
                    if (data2 != null && (data == null || data.icon() && !data2.icon())) {
                        data = data2;
                    }
                }
            }

            RankMatch data22 = null;
            if (line.ranks()) {
                String text15 = plainText(text2) + " " + plainText(text3) + " " + plainText(text4) + " " + (text5 == null ? "" : text5);
                data22 = rank(withoutName(text15, text), line.words());
            }

            String mode = line.mode();
            boolean flag2 = switch (mode) {
                case RANK -> data22 != null;
                case STAR -> data != null;
                case NAMES -> false;
                default -> data != null || data22 != null;
            };
            if (name == null && !flag2) {
                return null;
            }

            List<String> words = line.words();
            int priority;
            String rank2;
            if (data22 != null) {
                rank2 = label(words.get(data22.index()), data22.qualifier());
                priority = words.size() - data22.index();
            } else if (name != null && !name.isEmpty()) {
                RankMatch data23 = rank(name, words);
                rank2 = pretty(name, words);
                priority = data23 != null ? words.size() - data23.index() : 1;
            } else {
                rank2 = "";
                priority = data != null ? 1 : 0;
            }

            boolean iconOnly = data != null && data.icon() && data22 == null && name == null;
            return new Better(rank2, data != null ? data.color() : 0, priority, iconOnly);
        } else {
            return null;
        }
    }

    public static boolean media(String text, @Nullable Text text2, @Nullable Text text3, @Nullable String text4) {
        if (text != null && !text.isEmpty()) {
            String plainText2 = plainText(text2);
            int i = plainText2.toLowerCase(Locale.ROOT).indexOf(text.toLowerCase(Locale.ROOT));
            String text9 = (i >= 0 ? plainText2.substring(0, i) : plainText2) + " " + plainText(text3);
            if (text9.indexOf(128249) < 0) {
                if (rank(withoutName(text9 + " " + (text4 == null ? "" : text4), text), MEDIA_WORDS) == null) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static Mark mark(@Nullable Text text, Line line) {
        if (text == null) {
            return null;
        }

        Mark[] datas = new Mark[]{null};
        Mark data = text.<Mark>visit((style, text2) -> {
            TextColor color = style.getColor();
            int color2 = color != null ? 0xFF000000 | color.getRgb() : 0;
            int i = 0;

            while (i < text2.length()) {
                int i2 = text2.codePointAt(i);
                i += Character.charCount(i2);
                if (i2 == 167 && i < text2.length()) {
                    Formatting formatting = Formatting.byCode(text2.charAt(i));
                    if (formatting != null && formatting.getColorValue() != null) {
                        color2 = 0xFF000000 | formatting.getColorValue();
                    } else if (formatting == Formatting.RESET) {
                        color2 = color != null ? 0xFF000000 | color.getRgb() : 0;
                    }

                    i++;
                } else {
                    if (line.symbols().indexOf(i2) >= 0) {
                        return Optional.of(new Mark(color2, false));
                    }

                    if (line.serverIcons() && icon(i2) && datas[0] == null) {
                        datas[0] = new Mark(color2, true);
                    }
                }
            }

            return Optional.empty();
        }, Style.EMPTY).orElse(null);
        return data != null ? data : datas[0];
    }

    static boolean icon(int i) {
        return i >= 57344 && i <= 63743 || i >= 983040 && i <= 1048573 || i >= 1048576 && i <= 1114109;
    }

    static RankMatch rank(String text, List<String> texts) {
        List<String> words2 = words(text);
        RankMatch data = null;

        for (int i = 0; i < words2.size(); i++) {
            data = better(data, words2.get(i), texts);
            if (i + 1 < words2.size()) {
                data = better(data, words2.get(i) + words2.get(i + 1), texts);
            }
        }

        return data;
    }

    private static RankMatch better(RankMatch data, String text, List<String> texts) {
        if (text.length() > 3 && text.endsWith("s")) {
            data = better(data, text.substring(0, text.length() - 1), texts);
        }

        int i = data == null ? texts.size() : data.index();

        for (int j = 0; j < i; j++) {
            String text2 = texts.get(j);
            if (!text2.isEmpty() && text.endsWith(text2)) {
                String text3 = text.substring(0, text.length() - text2.length());
                if (text3.isEmpty()) {
                    return new RankMatch(j, null);
                }

                String qualifier = QUALIFIER_TITLES.get(text3);
                if (qualifier != null) {
                    return new RankMatch(j, qualifier);
                }

                if (text3.chars().allMatch(i2 -> i2 == text3.charAt(0)) && text3.length() <= 4) {
                    return new RankMatch(j, null);
                }
            }
        }

        return data;
    }

    static List<String> words(String text) {
        String text2 = Normalizer.normalize(text, Form.NFKC).toLowerCase(Locale.ROOT);
        ArrayList<String> texts = new ArrayList<>();
        StringBuilder builder = new StringBuilder();
        int i = 0;

        while (i < text2.length()) {
            int i2 = text2.codePointAt(i);
            i += Character.charCount(i2);
            if (i2 == 167) {
                i += i < text2.length() ? Character.charCount(text2.codePointAt(i)) : 0;
                i2 = 32;
            }

            int i3 = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡʏᴢ".indexOf(i2);
            char c = i3 >= 0 ? "abcdefghijklmnopqrstuvwyz".charAt(i3) : (i2 < 128 ? (char)i2 : 0);
            if (c >= 'a' && c <= 'z') {
                builder.append(c);
            } else if (!builder.isEmpty()) {
                texts.add(builder.toString());
                builder.setLength(0);
            }
        }

        if (!builder.isEmpty()) {
            texts.add(builder.toString());
        }

        return texts;
    }

    public static String label(String text, @Nullable String text2) {
        String text3 = RANK_TITLES.get(text);
        String text4 = text3 != null ? text3 : (text.isEmpty() ? "Staff" : Character.toUpperCase(text.charAt(0)) + text.substring(1));
        if (text2 != null && !text4.startsWith(text2)) {
            return text2.endsWith("-") ? text2 + text4 : text2 + " " + text4;
        } else {
            return text4;
        }
    }

    public static String pretty(String text, List<String> texts) {
        RankMatch data = rank(text, texts);
        if (data != null && String.join("", words(text)).length() <= texts.get(data.index()).length() + 9) {
            return label(texts.get(data.index()), data.qualifier());
        } else {
            StringBuilder builder = new StringBuilder();

            for (String text2 : text.trim().split("\\s+")) {
                if (!text2.isEmpty()) {
                    builder.append(builder.isEmpty() ? "" : " ").append(Character.toUpperCase(text2.charAt(0))).append(text2.substring(1));
                }
            }

            return builder.toString();
        }
    }

    public static List<String> parseWords(String text) {
        ArrayList<String> texts = new ArrayList<>();

        for (String text2 : text.split("[,;\\s]+")) {
            String text3 = String.join("", words(text2));
            if (!text3.isEmpty() && !texts.contains(text3)) {
                texts.add(text3);
            }
        }

        return texts;
    }

    public static void parseNames(String text, Map<String, String> map) {
        for (String text2 : text.split("[,;]+")) {
            String text3 = text2.trim();
            int i = text3.indexOf(58);
            String text4 = i >= 0 ? text3.substring(0, i) : text3;
            String text5 = i >= 0 ? text3.substring(i + 1).trim() : "";

            for (String text6 : text4.trim().split("\\s+")) {
                if (!text6.isEmpty()) {
                    map.put(text6.toLowerCase(Locale.ROOT), text5);
                }
            }
        }
    }

    private static String plainText(@Nullable Text text) {
        return text == null ? "" : text.getString();
    }

    static String withoutName(String text, String text2) {
        StringBuilder builder = new StringBuilder(text.length());
        String text3 = text.toLowerCase(Locale.ROOT);
        String text4 = text2.toLowerCase(Locale.ROOT);
        int i = 0;

        for (int j = text3.indexOf(text4); j >= 0; j = text3.indexOf(text4, i)) {
            builder.append(text, i, j).append(' ');
            i = j + text4.length();
        }

        return builder.append(text, i, text.length()).toString();
    }

    public static int rankColor(String text) {
        String text2 = String.join("", words(text));
        if (text2.contains("owner") || text2.contains("manager")) {
            return -34148;
        } else if (text2.contains("admin") || text2.contains("dev")) {
            return -28712;
        } else if (text2.contains("mod")) {
            return -4158465;
        } else if (!text2.contains("helper") && !text2.contains("trial") && !text2.contains("support")) {
            return !text2.contains("builder") && !text2.contains("team") ? -3954945 : -8523576;
        } else {
            return -7358209;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Mark(int color, boolean icon) {
    }

    @Environment(EnvType.CLIENT)
    record RankMatch(int index, @Nullable String qualifier) {
    }

    @Environment(EnvType.CLIENT)
    public record Line(String mode, Map<String, String> names, List<String> words, String symbols, boolean serverIcons) {
        boolean stars() {
            return this.mode.equals(STAR_AND_RANK) || this.mode.equals(STAR);
        }

        boolean ranks() {
            return this.mode.equals(STAR_AND_RANK) || this.mode.equals(RANK);
        }
    }

    @Environment(EnvType.CLIENT)
    public record Better(String rank, int color, int priority, boolean iconOnly) {
    }
}
