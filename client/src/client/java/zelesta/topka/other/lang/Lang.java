package zelesta.topka.other.lang;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class Lang {
    private static final Path PATH = ZelestaPaths.ROOT.resolve("language.txt");
    private static final Map<String, String> TRANSLATIONS = Translations.build();
    private static Language language = loadLanguage();

    private Lang() {
    }

    public static void init() {
        System.out.println("[Lang] translations in dictionary: " + TRANSLATIONS.size() + ", language: " + tag());
    }

    public static Language getLanguage() {
        return language;
    }

    public static boolean isEnglish() {
        return language == Language.ENGLISH;
    }

    public static String tag() {
        return language == Language.ENGLISH ? "EN" : "RU";
    }

    public static void setLanguage(Language language2) {
        if (language2 != null && language2 != language) {
            language = language2;
            saveLanguage();
        }
    }

    public static void toggle() {
        setLanguage(language == Language.ENGLISH ? Language.RUSSIAN : Language.ENGLISH);
    }

    public static String tr(String text) {
        if (text != null && language == Language.ENGLISH) {
            String text2 = TRANSLATIONS.get(text);
            return text2 != null ? text2 : text;
        } else {
            return text;
        }
    }

    public static String pick(String text, String text2) {
        return language == Language.ENGLISH ? text2 : text;
    }

    private static Language loadLanguage() {
        try {
            if (Files.exists(PATH)) {
                String text = Files.readString(PATH, StandardCharsets.UTF_8).trim();
                if (text.equalsIgnoreCase("EN") || text.equalsIgnoreCase("ENGLISH")) {
                    return Language.ENGLISH;
                }
            }
        } catch (Exception ignored) {
        }

        return Language.RUSSIAN;
    }

    private static void saveLanguage() {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, language == Language.ENGLISH ? "EN" : "RU", StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Language {
        RUSSIAN,
        ENGLISH;
    }
}
