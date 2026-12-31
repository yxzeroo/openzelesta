package zelesta.topka.other.config;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeSet;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.engine.link.LauncherLink;
import zelesta.hud.config.HudConfig;
import zelesta.hud.hud.HudManager;
import zelesta.hud.module.HudModules;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanValueSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.DraggableSetting;
import zelesta.topka.features.module.api.settings.impl.GroupSetting;
import zelesta.topka.features.module.api.settings.impl.ListEditor;
import zelesta.topka.features.module.api.settings.impl.ModeEnumSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.ModeStringSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.NumberRangeSetting;
import zelesta.topka.features.module.api.settings.impl.PixelGridSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.impl.combat.aura.RotationMode;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.features.module.impl.utils.VoiceAssistant;
import zelesta.topka.other.manager.Theme;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.screen.clickgui.StandardLayout;
import zelesta.topka.other.screen.clickgui.ThemeTransition;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.KeyName;

@Environment(EnvType.CLIENT)
public class ConfigManager {
    public static final String DEFAULT_CONFIG = "Default";
    public static final String EXTENSION = ".txt";
    private static final Path configDir = ZelestaPaths.CONFIGS;
    private static final Path AUTOSAVE_PATH = ZelestaPaths.ROOT.resolve("autosave.txt");
    private static final Path OLD_JSON_DIR = ZelestaPaths.ROOT.resolve("old-json");
    private static final Gson GSON = new Gson();
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final int TAG_LENGTH = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final SecretKeySpec KEY = createKey();
    private Map<String, String> defaultValues = new LinkedHashMap<>();
    private JsonObject jsonObject = new JsonObject();
    private final Map<String, String> defaultKeyNames = new HashMap<>();
    private boolean configLoaded;
    private int autosaveTicks = 0;

    public void setup() {
        try {
            Files.createDirectories(configDir);
            Files.createDirectories(ZelestaPaths.NEURO);
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    public void init() {
        JsonObject snapshot = this.snapshot();
        this.jsonObject = snapshot.getAsJsonObject("modules");
        this.defaultValues = flattenJson(snapshot);
        this.defaultValues.remove("Hud Layout");
        this.defaultValues.remove("Cosmetics");
        this.defaultKeyNames.clear();

        for (String text : this.defaultValues.keySet()) {
            this.defaultKeyNames.put(normalizeKey(text), text);
        }

        this.writeDefaultConfig();
        this.migrateJsonConfigs();
        this.configLoaded = this.loadAutosaveOrDefault() || true;
    }

    public void tick() {
        if (!this.configLoaded) {
            this.loadAutosaveOrDefault();
            this.configLoaded = true;
        } else {
            if (++this.autosaveTicks >= 600) {
                this.autosaveTicks = 0;
                this.autoSave();
            }
        }
    }

    public void autoSave() {
        if (this.configLoaded && !Panic.isPanicActive()) {
            writeAtomically(AUTOSAVE_PATH, this.toText(this.snapshot(), "Zelesta autosave"));
        }
    }

    public void save(String text) {
        this.saveChecked(text);
    }

    public boolean saveChecked(String text) {
        boolean flag2 = writeAtomically(this.configPath(text), this.toText(this.snapshot(), "Zelesta config: " + text));
        if (flag2) {
            VoiceAssistant.configChanged(true);
        }

        return flag2;
    }

    public boolean load(String text) {
        return this.load(text, EnumSet.allOf(Part.class));
    }

    public boolean load(String text, Set<Part> set) {
        Path configPath = this.configPath(text);
        boolean flag2 = Files.exists(configPath) && this.loadFile(configPath, DEFAULT_CONFIG.equalsIgnoreCase(text), set);
        if (flag2) {
            VoiceAssistant.configChanged(false);
        }

        return flag2;
    }

    public boolean isProtected(String text) {
        return DEFAULT_CONFIG.equalsIgnoreCase(text);
    }

    public boolean hasModuleDefaults(Module module) {
        JsonObject json = this.jsonObject.getAsJsonObject(module.getName());
        return json != null && !json.getAsJsonObject("settings").isEmpty();
    }

    public void resetModuleSettings(Module module) {
        if (this.hasModuleDefaults(module)) {
            this.loadSettings(module, this.jsonObject.getAsJsonObject(module.getName()).getAsJsonObject("settings"));
        }
    }

    public Path getConfigDir() {
        return configDir;
    }

    public Path configFile(String text) {
        return this.configPath(text);
    }

    public LoadSummary summary(String text) {
        try {
            JsonObject modules = this.readConfig(this.configPath(text)).getAsJsonObject("modules");
            int enabled = 0;

            for (Entry<String, JsonElement> entry : modules.entrySet()) {
                JsonObject json2 = entry.getValue().getAsJsonObject();
                if (json2.has("enabled") && json2.get("enabled").getAsBoolean()) {
                    enabled++;
                }
            }

            return new LoadSummary(enabled, modules.size());
        } catch (RuntimeException | IOException exception) {
            System.err.println("[zelesta] Could not read config " + text + ": " + exception);
            return null;
        }
    }

    public List<String> listConfigs() {
        Set<String> treeSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(configDir, "*.txt")) {
            for (Path path : directoryStream) {
                String toString = path.getFileName().toString();
                treeSet.add(toString.substring(0, toString.length() - EXTENSION.length()));
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }

        return new ArrayList<>(treeSet);
    }

    private Path configPath(String text) {
        return configDir.resolve((text.endsWith(EXTENSION) ? text.substring(0, text.length() - EXTENSION.length()) : text) + EXTENSION);
    }

    private boolean loadAutosaveOrDefault() {
        return Files.exists(AUTOSAVE_PATH) && this.loadFile(AUTOSAVE_PATH, false, EnumSet.allOf(Part.class)) ? true : this.load(DEFAULT_CONFIG);
    }

    private boolean loadFile(Path path, boolean flag2, Set<Part> set) {
        try {
            this.applyConfig(this.readConfig(path), flag2, set);
            return true;
        } catch (RuntimeException | IOException exception) {
            System.err.println("[zelesta] Could not load config " + path + ": " + exception);
            return false;
        }
    }

    private JsonObject readConfig(Path path) throws IOException {
        Map<String, String> map3 = new LinkedHashMap<>();

        for (Entry<String, String> entry : this.defaultValues.entrySet()) {
            map3.put(normalizeKey(entry.getKey()), entry.getValue());
        }

        Map<String, String> map4 = new HashMap<>(this.defaultKeyNames);
        Map<String, String> map5 = new LinkedHashMap<>();
        parseLines(Files.readString(path, StandardCharsets.UTF_8), map5, map4);
        migrateMergedModules(map5);
        map3.putAll(map5);
        return buildConfigJson(map3, map4);
    }

    private static boolean awaitLauncherLink() {
        for (int i = 0; i < 30 && !LauncherLink.isTicketValid(); i++) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException exception) {
                break;
            }
        }

        return LauncherLink.isTicketValid();
    }

    private void writeDefaultConfig() {
        StringBuilder builder = new StringBuilder(
            "# Zelesta default config. Rewritten on every start, save your own config under another name.\n"
        );
        builder.append("DiscordRPC = on\n");
        builder.append("VoiceAssistant = on\n");
        builder.append("Sprint = on\n");
        builder.append("FullBright = on\n");
        builder.append("AttackAura = off\n");
        builder.append("AttackAura").append(" : ").append("Bind").append(" = none\n");
        builder.append("AttackAura").append(" : ").append("Click mode = 1.9\n");
        builder.append("AttackAura").append(" : ").append("Range = 3.0\n");
        builder.append("AttackAura").append(" : ").append("Pre-aim range = 3.0\n");
        builder.append("AttackAura").append(" : ").append("Rotation = ").append(RotationMode.GRIM.getName()).append('\n');
        builder.append("AttackAura").append(" : ").append("Movement correction = Focused\n");
        builder.append("AttackAura").append(" : ").append("Criticals = Smart\n");
        builder.append("AttackAura").append(" : ").append("Through walls = true\n");
        builder.append("Criticals = off\n");
        builder.append("Velocity = off\n");
        builder.append("NoSlow = off\n");
        builder.append("AutoGApple = off\n");
        builder.append("Speed = off\n");
        builder.append("BackTrack").append(" : ").append("Min range = 0.0\n");
        builder.append("BackTrack").append(" : ").append("Max range = 6.0\n");
        builder.append("BackTrack").append(" : ").append("Delay = 30000.0\n");
        builder.append("BackTrack").append(" : ").append("Box color = ").append(ColorUtil.hex(-4806145)).append('\n');
        builder.append("FakeLag").append(" : ").append("Min delay = 200.0\n");
        builder.append("FakeLag").append(" : ").append("Max delay = 400.0\n");
        builder.append("FakeLag").append(" : ").append("Color = ").append(ColorUtil.hex(-4806145)).append('\n');
        builder.append("Gui").append(" : ").append("Layout = Classic\n");
        builder.append("HUD").append(" : ").append("Style = Classic\n");
        builder.append("HUD").append(" : ").append("HUD Glint = true\n");
        builder.append("Theme").append(" : ").append("Mode = ").append(ThemeShading.Mode.ONE_COLOR.display).append('\n');
        builder.append("Theme").append(" : ").append("Color 1 = ").append(ColorUtil.hex(-4806145)).append('\n');
        builder.append("Theme").append(" : ").append("Color 2 = ").append(ColorUtil.hex(-5197648)).append('\n');
        writeAtomically(this.configPath(DEFAULT_CONFIG), builder.toString());
    }

    private void migrateJsonConfigs() {
        this.convertJsonFolder(ZelestaPaths.ROOT, OLD_JSON_DIR);
        this.convertJsonFolder(ZelestaPaths.MODULES, OLD_JSON_DIR.resolve("modules"));
    }

    private void convertJsonFolder(Path path, Path path2) {
        if (Files.isDirectory(path)) {
            List<Path> paths = new ArrayList<>();

            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path, "*.json")) {
                for (Path path3 : directoryStream) {
                    paths.add(path3);
                }
            } catch (IOException exception) {
                exception.printStackTrace();
                return;
            }

            for (Path path4 : paths) {
                JsonObject json;
                try {
                    JsonElement string = JsonParser.parseString(decodeConfig(Files.readAllBytes(path4)));
                    if (!string.isJsonObject() || !string.getAsJsonObject().has("modules")) {
                        continue;
                    }

                    json = string.getAsJsonObject();
                } catch (GeneralSecurityException | RuntimeException | IOException exception2) {
                    continue;
                }

                String toString = path4.getFileName().toString();
                String text = toString.substring(0, toString.length() - 5);
                Path path5 = text.equalsIgnoreCase("auto") ? AUTOSAVE_PATH : this.configPath(text);

                try {
                    if (!Files.exists(path5) && !this.isProtected(text)) {
                        writeAtomically(path5, this.toText(json, "Zelesta config: " + text + " (converted)"));
                    }

                    Files.createDirectories(path2);
                    Files.move(path4, path2.resolve(toString), StandardCopyOption.REPLACE_EXISTING);
                } catch (RuntimeException | IOException exception3) {
                    System.err.println("[zelesta] Could not migrate " + path4 + ": " + exception3);
                }
            }
        }
    }

    private String toText(JsonObject json, String text) {
        Map<String, String> flattenJson2 = flattenJson(json);
        StringBuilder builder = new StringBuilder("# ").append(text).append('\n');
        builder.append("# Only values that differ from stock are listed. Format: Module = on/off, Module : Setting = value\n");

        for (Entry<String, String> entry : flattenJson2.entrySet()) {
            String text2 = this.defaultKeyNames.getOrDefault(normalizeKey(entry.getKey()), entry.getKey());
            String text3 = entry.getValue();
            boolean flag2 = text2.equals("Hud Layout") || text2.equals("Cosmetics");
            String defaultValue = this.defaultValues.get(text2);
            if (flag2
                || defaultValue != null
                || text2.startsWith("Theme : ")
                || text2.startsWith("Gui : ")
                || isKeyOrChild(normalizeKey(text2), "norender")
                || isKeyOrChild(normalizeKey(text2), "nojumpdelay")) {
                if (defaultValue != null && defaultValue.startsWith("#") && text3.matches("-?\\d+")) {
                    text3 = ColorUtil.hex(Integer.parseInt(text3));
                }

                if (flag2 || defaultValue == null || !isSameValue(defaultValue, text3)) {
                    builder.append(text2).append(" = ").append(escape(text3)).append('\n');
                }
            }
        }

        return builder.toString();
    }

    private static boolean isSameValue(String text, String text2) {
        if (text.equals(text2)) {
            return true;
        } else {
            try {
                return Double.parseDouble(text) == Double.parseDouble(text2);
            } catch (NumberFormatException exception) {
                return false;
            }
        }
    }

    private static void migrateMergedModules(Map<String, String> map3) {
        if (map3.keySet().stream().anyMatch(text -> isKeyOrChild(text, "norender"))) {
            boolean isOn2 = isOn(map3.get("norender"));
            boolean isOn3 = isOn(map3.get("removals"));
            JsonElement jsonElement = parseValue(map3.getOrDefault("removals:elements", "{}"));
            JsonObject json = jsonElement.isJsonObject() ? jsonElement.getAsJsonObject() : new JsonObject();
            boolean flag4 = isOn3 || !isOn2;
            if (!flag4) {
                json.entrySet().forEach(entry -> entry.setValue(new JsonPrimitive(false)));
            }

            for (String text2 : List.of("hurt cam", "nausea", "portal overlay", "glow", "entity fire", "view bobbing", "dynamic fov")) {
                if (!json.has(text2)) {
                    json.addProperty(text2, flag4);
                }
            }

            if (isOn2 || !isOn3) {
                addNoRenderFlag(map3, json, "Remove negative effects", true, "blindness and darkness", "in-wall overlay", "nausea");
                addNoRenderFlag(map3, json, "Remove fire overlay", true, "fire overlay");
                addNoRenderFlag(map3, json, "Remove lava fog", true, "lava fog");
                addNoRenderFlag(map3, json, "Remove totem pop animation", true, "totem pop animation");
                addNoRenderFlag(map3, json, "Remove camera shake", true, "hand sway");
                addNoRenderFlag(map3, json, "Remove weather", false, "weather", "weather particles");
                addNoRenderFlag(map3, json, "Remove scoreboard", false, "scoreboard");
                addNoRenderFlag(map3, json, "Remove boss bar", false, "bossbar");
                addNoRenderFlag(map3, json, "Remove bobbing", false, "view bobbing");
                addNoRenderFlag(map3, json, "Remove vignette", false, "vignette");
                addNoRenderFlag(map3, json, "Remove entity shadows", false, "entity shadows");
                addNoRenderFlag(map3, json, "Remove attack indicator", false, "attack indicator");
                addNoRenderFlag(map3, json, "Camera through blocks", false, "camera through blocks");
                addNoRenderFlag(map3, json, "Hide holograms", false, "holograms");
                addNoRenderFlag(map3, json, "Hide item frames", false, "item frames");
                addNoRenderFlag(map3, json, "Hide xp bottles", false, "xp bottles");
                addNoRenderFlag(map3, json, "Hide xp orbs", false, "xp orbs");
                addNoRenderFlag(map3, json, "Hide particles", false, "all particles");
            }

            map3.put("removals:elements", json.toString());
            mergeModuleState(map3, "removals", "norender");
        }

        if (isOn(map3.get("nojumpdelay"))) {
            if (!isOn(map3.get("nodelay"))) {
                for (String text3 : List.of("xpbottle", "attack", "blockbreak", "crystal", "blockplace", "bottles", "rightclick")) {
                    map3.put("nodelay:" + text3, "false");
                }
            }

            map3.put("nodelay:jump", "true");
        }

        mergeModuleState(map3, "nodelay", "nojumpdelay");
        if (isOn(map3.get("extendedfirework"))) {
            map3.putIfAbsent("superfirework:preferlongrockets", "true");
            map3.putIfAbsent("superfirework:strongerboost", Boolean.toString(isOn(map3.get("superfirework"))));
        }

        mergeModuleState(map3, "superfirework", "extendedfirework");
    }

    private static boolean isKeyOrChild(String text, String text2) {
        return text.equals(text2) || text.startsWith(text2 + ":");
    }

    private static boolean isOn(String text) {
        return "on".equalsIgnoreCase(text) || "true".equalsIgnoreCase(text);
    }

    private static void addNoRenderFlag(Map<String, String> map3, JsonObject json, String text, boolean flag2, String... strings) {
        String text2 = map3.get(normalizeKey("No Render : " + text));
        boolean flag3 = text2 == null ? flag2 : isOn(text2);

        for (String text3 : strings) {
            if (flag3 || !json.has(text3)) {
                json.addProperty(text3, flag3);
            }
        }
    }

    private static void mergeModuleState(Map<String, String> map3, String text, String text2) {
        if (isOn(map3.get(text2))) {
            map3.put(text, "on");
        }

        String text3 = map3.get(text2 + ":bind");
        if (text3 != null && textToKey(map3.getOrDefault(text + ":bind", "none")) == -1) {
            map3.put(text + ":bind", text3);
        }

        map3.keySet().removeIf(text4 -> isKeyOrChild(text4, text2));
    }

    private static void parseLines(String text, Map<String, String> map3, Map<String, String> map4) {
        for (String text2 : text.split("\\R")) {
            String text3 = text2.strip();
            if (text3.startsWith("\ufeff")) {
                text3 = text3.substring(1);
            }

            if (!text3.isEmpty() && !text3.startsWith("#") && !text3.startsWith("//")) {
                int i = text3.indexOf(61);
                int i2 = i + 1;
                if (i <= 0) {
                    int i3 = text3.lastIndexOf(32);
                    if (text3.indexOf(58) <= 0 || i3 <= text3.indexOf(58) + 1) {
                        continue;
                    }

                    i = i3;
                    i2 = i3 + 1;
                }

                String text4 = text3.substring(0, i).strip();
                int i4 = text4.indexOf(58);
                if (i4 > 0) {
                    text4 = text4.substring(0, i4).strip() + " : " + text4.substring(i4 + 1).strip();
                }

                String string = normalizeKey(text4);
                map3.put(string, unescape(text3.substring(i2).strip()));
                map4.putIfAbsent(string, text4);
            }
        }
    }

    private static String normalizeKey(String text) {
        int i = text.indexOf(58);
        if (i < 0) {
            return text.replace(" ", "").toLowerCase(Locale.ROOT);
        } else {
            return normalizeKey(text.substring(0, i)) + ":" + normalizeKey(text.substring(i + 1));
        }
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static String unescape(String text) {
        if (text.indexOf(92) < 0) {
            return text;
        } else {
            StringBuilder builder = new StringBuilder(text.length());

            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\\' && i + 1 < text.length()) {
                    char c2 = text.charAt(++i);
                    builder.append(c2 == 'n' ? '\n' : (c2 == 'r' ? '\r' : c2));
                } else {
                    builder.append(c);
                }
            }

            return builder.toString();
        }
    }

    private static Map<String, String> flattenJson(JsonObject json) {
        Map<String, String> map3 = new LinkedHashMap<>();
        if (json.has("modules") && json.get("modules").isJsonObject()) {
            for (Entry<String, JsonElement> entry : json.getAsJsonObject("modules").entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    String text = entry.getKey();
                    JsonObject json2 = entry.getValue().getAsJsonObject();
                    if (json2.has("enabled")) {
                        map3.put(text, json2.get("enabled").getAsBoolean() ? "on" : "off");
                    }

                    if (json2.has("key")) {
                        map3.put(text + " : Bind", keyToText(KeyName.legacyMouse(json2.get("key").getAsInt())));
                    }

                    if (json2.has("settings") && json2.get("settings").isJsonObject()) {
                        for (Entry<String, JsonElement> entry2 : json2.getAsJsonObject("settings").entrySet()) {
                            map3.put(text + " : " + entry2.getKey(), elementToString(entry2.getValue()));
                        }
                    }
                }
            }
        }

        flattenSection(json, "theme_state", "Theme", map3);
        flattenSection(json, "gui", "Gui", map3);
        if (json.has("hud") && json.get("hud").isJsonObject()) {
            map3.put("Hud Layout", GSON.toJson(json.get("hud")));
        }

        if (json.has("cosmetics") && json.get("cosmetics").isJsonObject()) {
            map3.put("Cosmetics", GSON.toJson(json.get("cosmetics")));
        }

        return map3;
    }

    private static void flattenSection(JsonObject json, String text, String text2, Map<String, String> map3) {
        if (json.has(text) && json.get(text).isJsonObject()) {
            for (Entry<String, JsonElement> entry : json.getAsJsonObject(text).entrySet()) {
                if (!text2.equals("Gui") || !entry.getKey().equals("accent")) {
                    map3.put(text2 + " : " + entry.getKey(), elementToString(entry.getValue()));
                }
            }
        }
    }

    private static String elementToString(JsonElement jsonElement) {
        if (jsonElement == null || jsonElement.isJsonNull()) {
            return "";
        } else {
            return jsonElement.isJsonPrimitive() ? jsonElement.getAsString() : GSON.toJson(jsonElement);
        }
    }

    private static String keyToText(int i) {
        if (i == -1) {
            return "none";
        } else {
            String keyName = KeyName.keyName(i);
            return keyName != null && !keyName.isBlank() && KeyName.keyCode(keyName) == i ? keyName : Integer.toString(i);
        }
    }

    private static int textToKey(String text) {
        if (!text.equalsIgnoreCase("none") && !text.isEmpty()) {
            try {
                return KeyName.legacyMouse(Integer.parseInt(text));
            } catch (NumberFormatException exception) {
                return KeyName.keyCode(text);
            }
        } else {
            return -1;
        }
    }

    private static JsonElement parseValue(String text) {
        String text2 = text.strip();
        if (text2.startsWith("{") || text2.startsWith("[")) {
            try {
                return JsonParser.parseString(text2);
            } catch (JsonParseException ignored) {
            }
        }

        return new JsonPrimitive(text);
    }

    private static JsonObject buildConfigJson(Map<String, String> map3, Map<String, String> map4) {
        JsonObject json = new JsonObject();
        JsonObject json2 = new JsonObject();

        for (Module module : Client.get().moduleManager().values()) {
            String name = module.getName();
            JsonObject json3 = new JsonObject();
            String text = map3.get(normalizeKey(name));
            if (text != null) {
                json3.addProperty("enabled", text.equalsIgnoreCase("on") || text.equalsIgnoreCase("true"));
            }

            String text2 = map3.get(normalizeKey(name + " : Bind"));
            if (text2 != null) {
                json3.addProperty("key", textToKey(text2));
            }

            JsonObject json4 = new JsonObject();

            for (Setting setting : module.getSettings()) {
                String text3 = map3.get(normalizeKey(name + " : " + setting.getName()));
                if (text3 != null) {
                    json4.add(setting.getName(), parseValue(text3));
                }
            }

            if (name.equals("StashFinder")) {
                String text4 = map3.get(normalizeKey(name + " : Min per chunk"));
                if (text4 != null) {
                    json4.add("Min per chunk", parseValue(text4));
                }
            }

            if (name.equals("ClickGui")) {
                for (String text5 : new String[]{"Background blur", "Blur strength", "Darken blur"}) {
                    String text6 = map3.get(normalizeKey(name + " : " + text5));
                    if (text6 != null) {
                        json4.add(text5, parseValue(text6));
                    }
                }
            }

            json3.add("settings", json4);
            json2.add(name, json3);
        }

        addHudEntry(map3, json2, "SusChunks", ConfigPresets.SUS);
        addHudEntry(map3, json2, "BaseFinder", ConfigPresets.BASE);
        addHudEntry(map3, json2, "DonutSMP", ConfigPresets.DONUT);
        json.add("modules", json2);
        json.add("theme_state", collectSection(map3, map4, "Theme"));
        json.add("gui", collectSection(map3, map4, "Gui"));
        String text7 = map3.get(normalizeKey("Hud Layout"));
        if (text7 != null && parseValue(text7).isJsonObject()) {
            json.add("hud", parseValue(text7));
        }

        String text8 = map3.get(normalizeKey("Cosmetics"));
        if (text8 != null && parseValue(text8).isJsonObject()) {
            json.add("cosmetics", parseValue(text8));
        }

        return json;
    }

    private static void addHudEntry(Map<String, String> map3, JsonObject json, String text, String[] strings) {
        JsonObject json2 = new JsonObject();
        String text2 = map3.get(normalizeKey(text));
        if (text2 != null) {
            json2.addProperty("enabled", text2.equalsIgnoreCase("on") || text2.equalsIgnoreCase("true"));
        }

        String text3 = map3.get(normalizeKey(text + " : Bind"));
        if (text3 != null) {
            json2.addProperty("key", textToKey(text3));
        }

        JsonObject json3 = new JsonObject();

        for (String text4 : strings) {
            String text5 = map3.get(normalizeKey(text + " : " + text4));
            if (text5 != null) {
                json3.add(text4, parseValue(text5));
            }
        }

        if (!json2.isEmpty() || !json3.isEmpty()) {
            json2.add("settings", json3);
            json.add(text, json2);
        }
    }

    private static JsonObject collectSection(Map<String, String> map3, Map<String, String> map4, String text) {
        JsonObject json = new JsonObject();
        String text2 = normalizeKey(text) + ":";

        for (Entry<String, String> entry : map3.entrySet()) {
            if (entry.getKey().startsWith(text2)) {
                String text3 = map4.getOrDefault(entry.getKey(), entry.getKey());
                int i = text3.indexOf(58);
                json.add(text3.substring(i + 1).strip(), parseValue(entry.getValue()));
            }
        }

        return json;
    }

    private JsonObject snapshot() {
        JsonObject json = new JsonObject();
        JsonObject json2 = new JsonObject();

        for (Module module : Client.get().moduleManager().values()) {
            JsonObject json3 = new JsonObject();
            json3.addProperty("enabled", module.isToggled());
            json3.addProperty("key", module.getKey());
            JsonObject json4 = new JsonObject();

            for (Setting setting : module.getSettings()) {
                this.writeSetting(json4, setting);
            }

            json3.add("settings", json4);
            json2.add(module.getName(), json3);
        }

        json.add("modules", json2);
        json.add("theme_state", ThemeShading.toJson());
        json.add("cosmetics", CosmeticManager.toJson());
        JsonObject json5 = new JsonObject();
        Theme selectedTheme = ClickGuiScreen.selectedTheme;
        if (selectedTheme == null && Client.get() != null && Client.get().guiManager() != null) {
            selectedTheme = Client.get().guiManager().getCurrentTheme();
        }

        if (selectedTheme != null) {
            json5.addProperty("theme", selectedTheme.name());
        }

        ClickGui clickGui = Client.get().moduleManager().get(ClickGui.class);
        if (clickGui != null) {
            json5.addProperty("client_layout", 1);
        }

        json.add("gui", json5);

        try {
            json.add("hud", HudConfig.asString());
        } catch (RuntimeException exception) {
            exception.printStackTrace();
        }

        return json;
    }

    private void applyConfig(JsonObject json, boolean flag2, Set<Part> set) {
        JsonObject json2 = ConfigPresets.apply(json.getAsJsonObject("modules"));

        for (Module module : Client.get().moduleManager().values()) {
            if (json2.has(module.getName())) {
                JsonObject json3 = json2.getAsJsonObject(module.getName());
                if (set.contains(Part.MODULES) && json3.has("enabled")) {
                    module.setEnabled(json3.get("enabled").getAsBoolean(), false);
                }

                if (set.contains(Part.KEYBINDS) && json3.has("key")) {
                    module.setKey(KeyName.legacyMouse(json3.get("key").getAsInt()));
                }

                if (set.contains(Part.MODULES) && json3.has("settings")) {
                    this.loadSettings(module, json3.getAsJsonObject("settings"));
                }
            }
        }

        if (set.contains(Part.THEME) && json.has("theme_state") && json.get("theme_state").isJsonObject()) {
            ThemeShading.fromJson(json.getAsJsonObject("theme_state"));
        }

        if (set.contains(Part.COSMETICS) && json.has("cosmetics") && json.get("cosmetics").isJsonObject()) {
            CosmeticManager.fromJson(json.getAsJsonObject("cosmetics"));
        }

        if (set.contains(Part.THEME) && json.has("gui")) {
            this.applyGui(json.getAsJsonObject("gui"));
        }

        if (set.contains(Part.HUD) && json.has("hud") && json.get("hud").isJsonObject()) {
            try {
                HudConfig.apply(json.getAsJsonObject("hud"));
                HudModules.onConfigLoaded();
                if (json.has("gui") && !json.getAsJsonObject("gui").has("client_layout")) {
                    HudManager.requestClientLayout();
                }
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        }

        if (flag2 && HudModules.hud() != null) {
            HudModules.hud().setGlint(true);
        }
    }

    private void applyGui(JsonObject json) {
        String text = json.has("theme") ? json.get("theme").getAsString() : null;
        if (text != null) {
            Theme selectedTheme = null;

            for (Theme theme : Theme.values()) {
                if (theme.name().equalsIgnoreCase(text)) {
                    selectedTheme = theme;
                    break;
                }
            }

            if (selectedTheme != null) {
                ClickGuiScreen.selectedTheme = selectedTheme;
                ClickGuiScreen.preSelectedTheme = selectedTheme;
                if (ClickGuiScreen.openAnimation != null) {
                    ClickGuiScreen.openAnimation.reset();
                }

                if (Client.get() != null && Client.get().guiManager() != null) {
                    Client.get().guiManager().setGuiTheme(selectedTheme);
                }
            }
        }

        StandardLayout standardWindow = StandardLayout.get();
        if (standardWindow != null) {
            ThemeTransition.start(standardWindow.x() + standardWindow.windowWidth() / 2.0F, standardWindow.y() + standardWindow.windowHeight() / 2.0F, ColorUtil.client());
        }
    }

    private static boolean writeAtomically(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Path path2 = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(path2, text, StandardCharsets.UTF_8);
            Files.move(path2, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException exception) {
            exception.printStackTrace();
            return false;
        }
    }

    private void writeSetting(JsonObject json, Setting<?> setting) {
        if (setting instanceof DraggableSetting draggableSetting) {
            JsonObject json2 = new JsonObject();
            json2.addProperty("x", draggableSetting.position.x);
            json2.addProperty("y", draggableSetting.position.y);
            json.add(setting.getName(), json2);
        } else if (setting instanceof MultiBooleanSetting multiBooleanSetting) {
            JsonObject json3 = new JsonObject();

            for (BooleanSetting booleanSetting : multiBooleanSetting.getValues()) {
                json3.addProperty(booleanSetting.getName().toLowerCase(), booleanSetting.getValue());
            }

            json.add(setting.getName(), json3);
        } else if (setting instanceof ListEditor listEditor) {
            JsonArray jsonArray = new JsonArray();

            for (String text : listEditor.getIds()) {
                jsonArray.add(text);
            }

            json.add(setting.getName(), jsonArray);
        } else if (!(setting instanceof PixelGridSetting pixelGridSetting)) {
            if (setting instanceof NumberRangeSetting numberRangeSetting) {
                JsonObject json4 = new JsonObject();
                json4.addProperty("min", numberRangeSetting.getSelectedMin());
                json4.addProperty("max", numberRangeSetting.getSelectedMax());
                json.add(setting.getName(), json4);
            } else if (setting instanceof ModeEnumSetting<?> modeEnumSetting) {
                Object object = modeEnumSetting.getValue();
                json.addProperty(setting.getName(), object != null ? object.toString() : "");
            } else if (setting instanceof GroupSetting groupSetting) {
                json.addProperty(setting.getName(), groupSetting.opened);
            } else if (setting instanceof ModeSetting modeSetting && !modeSetting.extra.isEmpty()) {
                json.addProperty(setting.getName(), String.join("|", modeSetting.pickedValuesAll()));
            } else if (setting instanceof ColorSetting colorSetting) {
                json.addProperty(setting.getName(), ColorUtil.hex(colorSetting.getValue()));
            } else if (setting instanceof BindSetting bindSetting) {
                json.addProperty(setting.getName(), keyToText(bindSetting.getValue()));
            } else if (setting instanceof BooleanSetting booleanSetting2) {
                json.addProperty(setting.getName(), booleanSetting2.rawValue());
            } else {
                Object object2 = setting.getValue();
                if (object2 instanceof Boolean flag2) {
                    json.addProperty(setting.getName(), flag2);
                } else if (object2 instanceof Number number) {
                    json.addProperty(setting.getName(), number);
                } else if (object2 instanceof String text2) {
                    json.addProperty(setting.getName(), text2);
                } else if (object2 instanceof Enum enumValue) {
                    json.addProperty(setting.getName(), enumValue.name());
                } else if (object2 != null) {
                    json.addProperty(setting.getName(), object2.toString());
                }
            }
        } else {
            JsonArray jsonArray2 = new JsonArray();

            for (String toRow : pixelGridSetting.toRows()) {
                jsonArray2.add(toRow);
            }

            json.add(setting.getName(), jsonArray2);
        }
    }

    private void loadSettings(Module module, JsonObject json) {
        JsonObject saved = switch (module.getName()) {
            case "AutoWeb", "AutoTrap" -> upgradeSettings(module.getName(), json);
            default -> json;
        };

        for (Setting setting : module.getSettings()) {
            try {
                this.readSetting(saved, setting);
            } catch (RuntimeException exception) {
                System.err.println("[zelesta] Skipped saved value of " + module.getName() + "." + setting.getName() + ": " + exception.getMessage());
            }
        }
    }

    private static JsonObject upgradeSettings(String text, JsonObject json) {
        JsonObject deepCopy = json.deepCopy();
        if (!deepCopy.has("Timing") && deepCopy.get("Instant") instanceof JsonPrimitive jsonPrimitive) {
            deepCopy.addProperty("Timing", jsonPrimitive.getAsBoolean() ? "Instant" : "Vanilla");
        }

        if (text.equals("AutoWeb") && !deepCopy.has("Face") && (deepCopy.has("Placement options") || deepCopy.has("Place upper web"))) {
            deepCopy.addProperty("Face", "Custom");
        }

        if (!deepCopy.has("Render") && deepCopy.get("Placement animation") instanceof JsonPrimitive jsonPrimitive2) {
            deepCopy.addProperty("Render", jsonPrimitive2.getAsBoolean() ? "Both" : "None");
        }

        if (!deepCopy.has("Wall range") && deepCopy.get("Through walls") instanceof JsonPrimitive jsonPrimitive3 && !jsonPrimitive3.getAsBoolean()) {
            deepCopy.addProperty("Wall range", 0);
        }

        copyKeyIfAbsent(deepCopy, "Blocks per action", "Blocks per tick");
        copyKeyIfAbsent(deepCopy, "Delay per action", "Place delay");
        copyKeyIfAbsent(deepCopy, "Fill color", "Placement color");
        copyKeyIfAbsent(deepCopy, "Outline color", "Placement color");
        return deepCopy;
    }

    private static void copyKeyIfAbsent(JsonObject json, String text, String text2) {
        if (!json.has(text) && json.has(text2)) {
            json.add(text, json.get(text2));
        }
    }

    private void readSetting(JsonObject json, Setting<?> setting) {
        JsonElement jsonElement = json.get(setting.getName());
        if (jsonElement != null) {
            if (setting instanceof DraggableSetting draggableSetting && jsonElement.isJsonObject()) {
                JsonObject json2 = jsonElement.getAsJsonObject();
                draggableSetting.position.set(json2.get("x").getAsFloat(), json2.get("y").getAsFloat());
                draggableSetting.targetPosition.set(draggableSetting.position);
            } else if (setting instanceof MultiBooleanSetting multiBooleanSetting && jsonElement.isJsonObject()) {
                JsonObject json3 = jsonElement.getAsJsonObject();

                for (BooleanSetting booleanSetting : multiBooleanSetting.getValues()) {
                    String toLowerCase = booleanSetting.getName().toLowerCase();
                    if (json3.has(toLowerCase)) {
                        booleanSetting.set(json3.get(toLowerCase).getAsBoolean());
                    }
                }
            } else if (setting instanceof NumberRangeSetting numberRangeSetting && jsonElement.isJsonObject()) {
                JsonObject json4 = jsonElement.getAsJsonObject();
                if (json4.has("min") && json4.has("max")) {
                    numberRangeSetting.set(json4.get("min").getAsFloat(), json4.get("max").getAsFloat());
                }
            } else if (setting instanceof ListEditor listEditor && jsonElement.isJsonArray()) {
                listEditor.getIds().clear();

                for (JsonElement jsonElement2 : jsonElement.getAsJsonArray()) {
                    String text = jsonElement2.getAsString();
                    if (!listEditor.getIds().contains(text)) {
                        listEditor.getIds().add(text);
                    }
                }
            } else if (setting instanceof PixelGridSetting pixelGridSetting && jsonElement.isJsonArray()) {
                List<String> texts = new ArrayList<>();

                for (JsonElement jsonElement3 : jsonElement.getAsJsonArray()) {
                    texts.add(jsonElement3.getAsString());
                }

                pixelGridSetting.fromRows(texts);
            } else if (setting instanceof ModeEnumSetting modeEnumSetting) {
                String text2 = jsonElement.getAsString();

                for (Object asObject : modeEnumSetting.values) {
                    if (asObject.toString().equalsIgnoreCase(text2) || asObject instanceof Enum enumValue && enumValue.name().equalsIgnoreCase(text2)) {
                        modeEnumSetting.setAsObject(asObject);
                        break;
                    }
                }
            } else if (setting instanceof GroupSetting groupSetting) {
                if (jsonElement.isJsonPrimitive()) {
                    groupSetting.opened = jsonElement.getAsBoolean();
                }
            } else if (setting instanceof BooleanSetting booleanSetting2) {
                booleanSetting2.set(jsonElement.getAsBoolean());
            } else if (setting instanceof BooleanValueSetting booleanValueSetting) {
                booleanValueSetting.set(jsonElement.getAsBoolean());
            } else if (setting instanceof SliderSetting sliderSetting) {
                sliderSetting.setBounded(jsonElement.getAsFloat());
            } else if (setting instanceof ModeSetting modeSetting) {
                modeSetting.load(jsonElement.getAsString());
            } else if (setting instanceof ModeStringSetting modeStringSetting) {
                modeStringSetting.set(jsonElement.getAsString());
            } else if (setting instanceof BindSetting bindSetting) {
                bindSetting.set(textToKey(jsonElement.getAsString()));
            } else if (setting instanceof ColorSetting colorSetting) {
                colorSetting.set(ColorUtil.parseColor(jsonElement));
            } else if (setting instanceof StringSetting stringSetting) {
                stringSetting.set(jsonElement.getAsString());
            }
        }
    }

    private static String decodeConfig(byte[] bytes) throws GeneralSecurityException {
        String text = new String(bytes, StandardCharsets.UTF_8).stripLeading();
        if (text.startsWith("\ufeff")) {
            text = text.substring(1);
        }

        return text.startsWith("{") ? text : new String(decrypt(bytes), StandardCharsets.UTF_8);
    }

    private static SecretKeySpec createKey() {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest("JajkoBonzoWARE".getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(bytes, "AES");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    public static byte[] encrypt(byte[] bytes) throws GeneralSecurityException {
        byte[] bytes2 = new byte[12];
        SECURE_RANDOM.nextBytes(bytes2);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(1, KEY, new GCMParameterSpec(128, bytes2));
        byte[] bytes3 = cipher.doFinal(bytes);
        byte[] bytes4 = new byte[bytes2.length + bytes3.length];
        System.arraycopy(bytes2, 0, bytes4, 0, bytes2.length);
        System.arraycopy(bytes3, 0, bytes4, bytes2.length, bytes3.length);
        return bytes4;
    }

    public static byte[] decrypt(byte[] bytes) throws GeneralSecurityException {
        if (bytes.length < 28) {
            throw new GeneralSecurityException("data too short to be an encrypted config");
        } else {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(2, KEY, new GCMParameterSpec(128, Arrays.copyOf(bytes, 12)));
            return cipher.doFinal(bytes, 12, bytes.length - 12);
        }
    }

    @Environment(EnvType.CLIENT)
    public record LoadSummary(int enabled, int total) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Part {
        MODULES,
        KEYBINDS,
        HUD,
        THEME,
        COSMETICS;
    }
}
