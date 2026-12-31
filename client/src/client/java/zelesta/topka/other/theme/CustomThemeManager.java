package zelesta.topka.other.theme;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class CustomThemeManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(CustomThemeManager.class);
    private static final Path THEMES_FILE = ZelestaPaths.ROOT.resolve("custom_themes.json");
    private static final int PALETTE_VERSION = 1;
    private static final List<CustomTheme> BUILT_IN_THEMES = List.of(
        new CustomTheme("Lavender", ThemeShading.Mode.ONE_COLOR, -4806145, -4806145, 1.0F),
        new CustomTheme("Aurora", ThemeShading.Mode.TWO_COLORS, -5644289, -18215, 1.0F),
        new CustomTheme("Eclipse", ThemeShading.Mode.TWO_COLORS, -15260083, -38609, 1.0F),
        new CustomTheme("Cyberpunk", ThemeShading.Mode.TWO_COLORS, -3654657, -13967361, 1.0F),
        new CustomTheme("Jade", ThemeShading.Mode.TWO_COLORS, -14624355, -1445000, 1.0F),
        new CustomTheme("Rose Gold", ThemeShading.Mode.TWO_COLORS, -5030559, -12423, 1.0F)
    );
    private static volatile List<CustomTheme> themes = List.of();
    private static volatile String activeThemeName = "";
    private static volatile boolean loaded;
    private static boolean writable;

    private CustomThemeManager() {
    }

    public static synchronized void init() {
        if (!loaded) {
            load();
            loaded = true;
        }
    }

    public static List<CustomTheme> getThemes() {
        if (!loaded) {
            init();
        }

        return themes;
    }

    public static String getActiveThemeName() {
        return activeThemeName;
    }

    public static boolean nameInUse(String text, CustomTheme helper) {
        return getThemes().stream().anyMatch(helper2 -> helper2 != helper && helper2.name.equalsIgnoreCase(text));
    }

    public static synchronized boolean saveCurrentAs(String text) {
        if (text == null) {
            return false;
        } else {
            String name = text.strip();
            if (!name.isEmpty() && !nameInUse(name, null)) {
                CustomTheme helper = new CustomTheme(
                    name, ThemeShading.getMode(), ThemeShading.getColor1(), ThemeShading.getColor2(), ThemeShading.getSpeed()
                );
                List<CustomTheme> helpers = new ArrayList<>(themes);
                helpers.add(helper);
                return commit(helpers, name);
            } else {
                return false;
            }
        }
    }

    public static synchronized boolean update(CustomTheme helper, String text, ThemeShading.Mode mode, int color, int i2) {
        if (text == null) {
            return false;
        } else {
            String name = text.strip();
            int i3 = getThemes().indexOf(helper);
            if (i3 >= 0 && !name.isEmpty() && !nameInUse(name, helper)) {
                CustomTheme helper2 = new CustomTheme(name, mode, color, i2, helper.speed);
                List<CustomTheme> helpers = new ArrayList<>(themes);
                helpers.set(i3, helper2);
                boolean flag3 = helper.name.equalsIgnoreCase(activeThemeName);
                if (!commit(helpers, flag3 ? name : activeThemeName)) {
                    return false;
                } else {
                    if (flag3) {
                        helper2.apply();
                    }

                    return true;
                }
            } else {
                return false;
            }
        }
    }

    public static synchronized void apply(String text) {
        for (CustomTheme helper : themes) {
            if (helper.name.equalsIgnoreCase(text)) {
                helper.apply();
                activeThemeName = helper.name;
                save();
                return;
            }
        }
    }

    public static synchronized void clearActive() {
        if (!activeThemeName.isEmpty()) {
            activeThemeName = "";
            save();
        }
    }

    public static synchronized boolean delete(String text) {
        List<CustomTheme> helpers = getThemes().stream().filter(helper -> !helper.name.equalsIgnoreCase(text)).toList();
        return helpers.size() != themes.size() && commit(helpers, activeThemeName.equalsIgnoreCase(text) ? "" : activeThemeName);
    }

    public static synchronized void save() {
        if (loaded) {
            writeFile(themes, activeThemeName);
        }
    }

    private static boolean commit(List<CustomTheme> helpers, String activeThemeName2) {
        if (!writeFile(helpers, activeThemeName2)) {
            return false;
        } else {
            themes = List.copyOf(helpers);
            activeThemeName = activeThemeName2;
            return true;
        }
    }

    private static boolean writeFile(List<CustomTheme> helpers, String text) {
        if (!writable) {
            return false;
        } else {
            Path path = null;

            try {
                Files.createDirectories(THEMES_FILE.getParent());
                JsonObject json = new JsonObject();
                json.addProperty("paletteVersion", 1);
                json.addProperty("active", text);
                JsonArray jsonArray = new JsonArray();

                for (CustomTheme helper : helpers) {
                    JsonObject json2 = new JsonObject();
                    json2.addProperty("name", helper.name);
                    json2.addProperty("mode", helper.mode.name());
                    json2.addProperty("color1", helper.color1);
                    json2.addProperty("color2", helper.color2);
                    json2.addProperty("speed", helper.speed);
                    jsonArray.add(json2);
                }

                json.add("themes", jsonArray);
                path = Files.createTempFile(THEMES_FILE.getParent(), "custom-themes-", ".tmp");
                Files.writeString(path, json.toString(), StandardCharsets.UTF_8);

                try {
                    Files.move(path, THEMES_FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(path, THEMES_FILE, StandardCopyOption.REPLACE_EXISTING);
                }

                return true;
            } catch (IOException exception2) {
                LOGGER.warn("Could not save themes", exception2);
                if (path != null) {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException exception3) {
                        LOGGER.warn("Could not remove temporary themes file", exception3);
                    }
                }

                return false;
            }
        }
    }

    public static synchronized void load() {
        writable = false;
        if (Files.notExists(THEMES_FILE)) {
            themes = BUILT_IN_THEMES;
            activeThemeName = ThemeShading.getMode() == ThemeShading.Mode.ONE_COLOR && ThemeShading.getColor1() == -4806145
                ? BUILT_IN_THEMES.getFirst().name
                : "";
            writable = true;
            writeFile(themes, activeThemeName);
        } else {
            try (BufferedReader bufferedReader = Files.newBufferedReader(THEMES_FILE, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(bufferedReader).getAsJsonObject();
                List<CustomTheme> helpers = new ArrayList<>();
                String activeThemeName2 = json.has("active") ? json.get("active").getAsString() : "";
                JsonArray jsonArray = json.getAsJsonArray("themes");
                if (jsonArray == null) {
                    throw new IllegalStateException("Missing theme list");
                }

                for (JsonElement jsonElement : jsonArray) {
                    if (!jsonElement.isJsonObject()) {
                        throw new IllegalStateException("Invalid theme entry");
                    }

                    JsonObject json2 = jsonElement.getAsJsonObject();
                    String name = json2.get("name").getAsString();
                    ThemeShading.Mode mode = ThemeShading.Mode.parse(json2.get("mode").getAsString());
                    int color = json2.get("color1").getAsInt();
                    int i2 = json2.get("color2").getAsInt();
                    float speed = json2.get("speed").getAsFloat();
                    helpers.add(new CustomTheme(name, mode == null ? ThemeShading.Mode.ONE_COLOR : mode, color, i2, speed));
                }

                int i3 = json.has("paletteVersion") ? json.get("paletteVersion").getAsInt() : 0;
                if (i3 < 1) {
                    List<CustomTheme> helpers2 = BUILT_IN_THEMES.stream()
                        .filter(helper -> helpers.stream().noneMatch(helper2 -> helper2.name.equalsIgnoreCase(helper.name)))
                        .toList();
                    helpers.addAll(0, helpers2);
                }

                themes = List.copyOf(helpers);
                activeThemeName = activeThemeName2;
                writable = true;
                if (i3 < 1) {
                    writeFile(themes, activeThemeName);
                }
            } catch (RuntimeException | IOException exception) {
                LOGGER.warn("Could not read themes", exception);
                if (!loaded) {
                    themes = BUILT_IN_THEMES;
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static class CustomTheme {
        public final String name;
        public final ThemeShading.Mode mode;
        public final int color1;
        public final int color2;
        public final float speed;

        public CustomTheme(String name, ThemeShading.Mode mode, int color, int color22, float speed) {
            this.name = name;
            this.mode = mode;
            this.color1 = color;
            this.color2 = color22;
            this.speed = speed;
        }

        public void apply() {
            ThemeShading.setMode(this.mode);
            ThemeShading.setColor1(this.color1);
            ThemeShading.setColor2(this.color2);
            ThemeShading.setSpeed(this.speed);
        }
    }
}
