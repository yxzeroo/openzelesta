package zelesta.topka.other.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ThemeRepository {
    private static final Path THEMES_DIR = ZelestaPaths.ROOT.resolve("theme");
    private static final Path ACTIVE_FILE = THEMES_DIR.resolve(".active");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ThemeRepository themeRepository;
    public static final int MAX_THEMES = 9;
    private final List<ThemePalette> themes = new ArrayList<>();
    private ThemePalette themePalette;

    public static ThemeRepository get() {
        if (themeRepository == null) {
            themeRepository = new ThemeRepository();
            themeRepository.load();
        }

        return themeRepository;
    }

    public List<ThemePalette> getThemes() {
        return this.themes;
    }

    public ThemePalette getActive() {
        if (this.themePalette == null) {
            this.themePalette = this.themes.isEmpty() ? new ThemePalette("Default") : this.themes.get(0);
            if (this.themes.isEmpty()) {
                this.themes.add(this.themePalette);
            }
        }

        return this.themePalette;
    }

    public void setActive(ThemePalette active) {
        if (active != null) {
            this.themePalette = active;
            this.saveActiveName();
        }
    }

    public boolean canCreate() {
        return this.themes.size() < MAX_THEMES;
    }

    public ThemePalette createTheme(String text) {
        if (!this.canCreate()) {
            return this.getActive();
        } else {
            text = this.uniqueName(text, null);
            ThemePalette active = this.getActive();
            ThemePalette themeColors = active.copy(text);
            this.themes.add(themeColors);
            this.setActive(themeColors);
            this.saveTheme(themeColors);
            return themeColors;
        }
    }

    public void renameTheme(ThemePalette themeColors, String text) {
        if (themeColors != null && !themeColors.builtin) {
            text = text == null ? "" : text.trim();
            if (!text.isEmpty() && !text.equalsIgnoreCase(themeColors.name)) {
                try {
                    Files.deleteIfExists(THEMES_DIR.resolve(themeColors.name + ".json"));
                } catch (IOException ignored) {
                }

                themeColors.name = this.uniqueName(text, themeColors);
                this.saveTheme(themeColors);
                if (this.themePalette == themeColors) {
                    this.saveActiveName();
                }
            }
        }
    }

    public void deleteTheme(ThemePalette themeColors) {
        if (themeColors != null && !themeColors.builtin && this.themes.size() > 1) {
            this.themes.remove(themeColors);

            try {
                Files.deleteIfExists(THEMES_DIR.resolve(themeColors.name + ".json"));
            } catch (IOException ignored) {
            }

            if (this.themePalette == themeColors) {
                this.themePalette = this.themes.get(0);
                this.saveActiveName();
            }
        }
    }

    private static ThemePalette createBuiltin(String name, int i, int i2) {
        ThemePalette themeColors = new ThemePalette(name);
        themeColors.builtin = true;
        themeColors.colors[0] = i;
        themeColors.colors[5] = i2;
        themeColors.colors[3] = ThemePalette.rgb(255, 255, 255);
        themeColors.colors[4] = ThemePalette.rgb(177, 177, 177);
        themeColors.colors[1] = ThemePalette.rgb(15, 15, 15);
        themeColors.colors[2] = ColorUtil.getColor(255, 255, 255, 15);
        themeColors.colors[6] = ColorUtil.getColor(255, 255, 255, 15);
        themeColors.colors[7] = ColorUtil.getColor(255, 255, 255, 10);
        themeColors.setSlider(0, 0.9F);
        themeColors.setSlider(1, 4.0F);
        themeColors.setBool(0, true);
        themeColors.setBool(1, false);
        return themeColors;
    }

    public void load() {
        this.themes.clear();
        this.themes.add(createBuiltin("Blue", ThemePalette.rgb(124, 143, 246), ThemePalette.rgb(143, 161, 250)));
        this.themes.add(createBuiltin("Red", ThemePalette.rgb(246, 124, 126), ThemePalette.rgb(246, 124, 126)));

        try {
            Files.createDirectories(THEMES_DIR);

            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(THEMES_DIR, "*.json")) {
                for (Path path : directoryStream) {
                    ThemePalette palette = this.loadPalette(path);
                    if (palette != null && !this.nameExists(palette.name, null)) {
                        this.themes.add(palette);
                    }
                }
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }

        String string = this.readActiveName();
        this.themePalette = this.themes.stream().filter(themeColors -> themeColors.name.equals(string)).findFirst().orElse(this.themes.get(0));
    }

    public void saveTheme(ThemePalette themeColors) {
        if (themeColors != null && !themeColors.builtin) {
            try {
                Files.createDirectories(THEMES_DIR);
                JsonObject json = new JsonObject();
                json.addProperty("name", themeColors.name);

                for (int i = 0; i < 8; i++) {
                    json.addProperty(colorKey(i), themeColors.colors[i]);
                }

                for (int j = 0; j < themeColors.sliders.length; j++) {
                    json.addProperty(sliderKey(j), themeColors.sliders[j]);
                }

                for (int k = 0; k < themeColors.booleans.length; k++) {
                    json.addProperty(toggleKey(k), themeColors.booleans[k]);
                }

                Path path = THEMES_DIR.resolve(themeColors.name + ".json");

                try (OutputStreamWriter outputStreamWriter = new OutputStreamWriter(new FileOutputStream(path.toFile()), StandardCharsets.UTF_8)) {
                    GSON.toJson((JsonElement)json, outputStreamWriter);
                }
            } catch (IOException exception) {
                exception.printStackTrace();
            }
        }
    }

    public void saveActive() {
        this.saveTheme(this.getActive());
    }

    private ThemePalette loadPalette(Path path) {
        try (InputStreamReader inputStreamReader = new InputStreamReader(new FileInputStream(path.toFile()), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(inputStreamReader).getAsJsonObject();
            String name = json.has("name") ? json.get("name").getAsString() : stripExtension(path.getFileName().toString());
            ThemePalette themeColors = new ThemePalette(name);

            for (int i = 0; i < 8; i++) {
                String colorKey2 = colorKey(i);
                if (json.has(colorKey2)) {
                    themeColors.colors[i] = json.get(colorKey2).getAsInt();
                }
            }

            for (int j = 0; j < themeColors.sliders.length; j++) {
                String sliderKey2 = sliderKey(j);
                if (json.has(sliderKey2)) {
                    themeColors.setSlider(j, json.get(sliderKey2).getAsFloat());
                }
            }

            for (int k = 0; k < themeColors.booleans.length; k++) {
                String text4 = toggleKey(k);
                if (json.has(text4)) {
                    themeColors.setBool(k, json.get(text4).getAsBoolean());
                }
            }

            return themeColors;
        } catch (Exception exception) {
            exception.printStackTrace();
            return null;
        }
    }

    private void saveActiveName() {
        try {
            Files.createDirectories(THEMES_DIR);
            Files.write(ACTIVE_FILE, this.getActive().name.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    private String readActiveName() {
        try {
            if (Files.exists(ACTIVE_FILE)) {
                return new String(Files.readAllBytes(ACTIVE_FILE), StandardCharsets.UTF_8).trim();
            }
        } catch (IOException ignored) {
        }

        return null;
    }

    private String uniqueName(String text, ThemePalette themeColors) {
        if (text == null || text.isBlank()) {
            text = "Theme";
        }

        text = text.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (text.isEmpty()) {
            text = "Theme";
        }

        String text2 = text;
        int i = 1;

        while (this.nameExists(text2, themeColors)) {
            text2 = text + " " + ++i;
        }

        return text2;
    }

    private boolean nameExists(String text, ThemePalette themeColors) {
        return this.themes.stream().anyMatch(themeColors3 -> themeColors3 != themeColors && themeColors3.name.equalsIgnoreCase(text));
    }

    private static String colorKey(int i) {
        return switch (i) {
            case 0 -> "accent";
            case 1 -> "background";
            case 2 -> "outline";
            case 3 -> "text";
            case 4 -> "text2";
            case 5 -> "element";
            case 6 -> "separator";
            case 7 -> "lightbg";
            default -> "c" + i;
        };
    }

    private static String sliderKey(int i) {
        return switch (i) {
            case 0 -> "opacity";
            case 1 -> "blur";
            default -> "s" + i;
        };
    }

    private static String toggleKey(int i) {
        return switch (i) {
            case 0 -> "shadow";
            case 1 -> "distortion";
            default -> "b" + i;
        };
    }

    private static String stripExtension(String text) {
        int i = text.lastIndexOf(46);
        return i > 0 ? text.substring(0, i) : text;
    }
}
