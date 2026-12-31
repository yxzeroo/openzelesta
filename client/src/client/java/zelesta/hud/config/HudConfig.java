package zelesta.hud.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.hud.Minee;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudElement;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.setting.Setting;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class HudConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT_GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Path CONFIG_DIR = ZelestaPaths.HUD;
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.json");
    private static final Path PROFILES_DIR = CONFIG_DIR.resolve("profiles");
    private static final long SAVE_DELAY_MILLIS = 1000L;
    private static final int CONFIG_VERSION = 1;
    private static final int MAX_FILE_SIZE = 1048576;
    private static boolean applying;
    private static long dirtySince = -1L;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(action -> {
        Thread thread = new Thread(action, "zelesta-hud-config-writer");
        thread.setDaemon(true);
        return thread;
    });

    private HudConfig() {
    }

    public static void load() {
        if (!Files.exists(CONFIG_FILE)) {
            apply(new JsonObject());
            save();
            Minee.LOGGER.info("[zelesta] config created with defaults");
        } else {
            try {
                apply(readJsonObject(CONFIG_FILE));
                Minee.LOGGER.info("[zelesta] config loaded");
            } catch (RuntimeException | IOException exception) {
                Minee.LOGGER.error("[zelesta] config is broken, using defaults", exception);

                try {
                    Files.copy(CONFIG_FILE, CONFIG_DIR.resolve("config.broken.json"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }

                apply(new JsonObject());
            }
        }
    }

    public static void markDirty() {
        if (!applying && dirtySince < 0L) {
            dirtySince = System.currentTimeMillis();
        }
    }

    public static void tick() {
        if (dirtySince >= 0L && System.currentTimeMillis() - dirtySince >= SAVE_DELAY_MILLIS) {
            save();
        }
    }

    public static void save() {
        dirtySince = -1L;
        if (Minee.uiTest() == null) {
            write(CONFIG_FILE, asString());
            if (Client.get() != null && Client.get().configManager() != null) {
                Client.get().configManager().autoSave();
            }
        }
    }

    public static JsonObject asString() {
        JsonObject json = new JsonObject();
        json.addProperty("version", 1);
        JsonObject json2 = new JsonObject();

        for (HudModule hudModule : HudModules.all()) {
            json2.add(hudModule.id(), moduleToJson(hudModule));
        }

        json.add("modules", json2);
        return json;
    }

    public static JsonObject moduleToJson(HudModule hudModule) {
        JsonObject json = new JsonObject();
        json.addProperty("enabled", hudModule.isEnabled());
        if (hudModule.isFavorite()) {
            json.addProperty("favorite", true);
        }

        json.add("key", hudModule.key().toJson());
        JsonObject json2 = new JsonObject();

        for (Setting setting : hudModule.settings()) {
            json2.add(setting.id(), setting.toJson());
        }

        json.add("settings", json2);
        if (hudModule instanceof HudElement hudElement) {
            json.addProperty("custom_position", hudElement.isCustomPosition());
            json.addProperty("anchor", hudElement.anchor().name());
            json.addProperty("x", hudElement.x());
            json.addProperty("y", hudElement.y());
            json.addProperty("scale", hudElement.scaleFactor());
        }

        return json;
    }

    public static void applyModule(HudModule hudModule, JsonObject json) {
        JsonElement jsonElement = json.get("enabled");
        boolean enabledByDefault;
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isBoolean()) {
            enabledByDefault = jsonElement.getAsBoolean();
        } else {
            enabledByDefault = hudModule.enabledByDefault();
            if ("fps".equals(hudModule.id())
                || "keystrokes".equals(hudModule.id())
                || "array_list".equals(hudModule.id())
                || "ping".equals(hudModule.id())
                || "cps".equals(hudModule.id())
                || "clock".equals(hudModule.id())
                || "island".equals(hudModule.id())
                || "warnings".equals(hudModule.id())
                || "item_counter".equals(hudModule.id())
                || "block_info".equals(hudModule.id())
                || "compass".equals(hudModule.id())
                || "session".equals(hudModule.id())
                || "stopwatch".equals(hudModule.id())) {
                enabledByDefault = false;
            }
        }

        hudModule.setState(enabledByDefault);
        JsonElement favorite = json.get("favorite");
        hudModule.setFavorite(favorite != null && favorite.isJsonPrimitive() && favorite.getAsJsonPrimitive().isBoolean() && favorite.getAsBoolean());
        if (json.has("key")) {
            hudModule.key().fromJson(json.get("key"));
        } else {
            hudModule.key().clearCurrent();
        }

        JsonObject json2 = objectOrEmpty(json, "settings");

        for (Setting setting : hudModule.settings()) {
            if (json2.has(setting.id())) {
                setting.fromJson(json2.get(setting.id()));
            } else {
                setting.clearCurrent();
            }
        }

        if (hudModule instanceof HudElement hudElement) {
            boolean flag3 = json.has("custom_position") && json.get("custom_position").getAsBoolean();
            if (flag3 && json.has("anchor")) {
                try {
                    Anchor anchor = Anchor.valueOf(json.get("anchor").getAsString());
                    float f = json.has("x") ? json.get("x").getAsFloat() : hudElement.x();
                    float f2 = json.has("y") ? json.get("y").getAsFloat() : hudElement.y();
                    hudElement.place(anchor, f, f2);
                } catch (Exception ignored) {
                }
            } else {
                hudElement.resetPlacement();
            }

            if (json.has("scale")) {
                hudElement.setScale(json.get("scale").getAsFloat());
            } else {
                hudElement.setScale(1.0F);
            }

            hudElement.onConfigLoaded();
        }
    }

    public static void apply(JsonObject json) {
        applying = true;

        try {
            JsonObject json2 = objectOrEmpty(json, "modules");

            for (HudModule hudModule : HudModules.all()) {
                applyModule(hudModule, objectOrEmpty(json2, hudModule.id()));
            }

            HudModules.onConfigLoaded();
        } finally {
            applying = false;
        }
    }

    public static List<String> profiles() {
        List<String> texts = new ArrayList<>();
        if (!Files.isDirectory(PROFILES_DIR)) {
            return texts;
        }

        try (Stream<Path> stream = Files.list(PROFILES_DIR)) {
            stream.map(path -> path.getFileName().toString())
                .filter(text -> text.endsWith(".json"))
                .map(text2 -> text2.substring(0, text2.length() - 5))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(texts::add);
        } catch (IOException exception) {
            Minee.LOGGER.error("[zelesta] cannot list profiles", exception);
        }

        return texts;
    }

    public static void saveProfile(String text) {
        write(PROFILES_DIR.resolve(profileFileName(text)), asString());
    }

    public static boolean loadProfile(String text) {
        Path path = PROFILES_DIR.resolve(profileFileName(text));
        if (!Files.exists(path)) {
            return false;
        } else {
            try {
                apply(readJsonObject(path));
                HudModules.onConfigLoaded();
                save();
                return true;
            } catch (RuntimeException | IOException exception) {
                Minee.LOGGER.error("[zelesta] cannot load profile {}", text, exception);
                return false;
            }
        }
    }

    public static boolean deleteProfile(String text) {
        try {
            return Files.deleteIfExists(PROFILES_DIR.resolve(profileFileName(text)));
        } catch (IOException exception) {
            return false;
        }
    }

    public static String exportCode() {
        byte[] bytes = COMPACT_GSON.toJson((JsonElement)asString()).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        try (DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(byteArrayOutputStream)) {
            deflaterOutputStream.write(bytes);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }

        return "zelesta1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(byteArrayOutputStream.toByteArray());
    }

    public static boolean importCode(String text) {
        String text2 = text.trim();
        if (!text2.startsWith("zelesta1:")) {
            return false;
        } else {
            try {
                byte[] bytes = Base64.getUrlDecoder().decode(text2.substring("zelesta1:".length()));
                InflaterInputStream inflaterInputStream = new InflaterInputStream(new ByteArrayInputStream(bytes));

                byte[] bytes2;
                try {
                    bytes2 = inflaterInputStream.readNBytes(1048577);
                } catch (Throwable throwable) {
                    try {
                        inflaterInputStream.close();
                    } catch (Throwable throwable2) {
                        throwable.addSuppressed(throwable2);
                    }

                    throw throwable;
                }

                inflaterInputStream.close();
                if (bytes2.length > MAX_FILE_SIZE) {
                    return false;
                } else {
                    JsonElement string = JsonParser.parseString(new String(bytes2, StandardCharsets.UTF_8));
                    if (!string.isJsonObject()) {
                        return false;
                    } else {
                        apply(string.getAsJsonObject());
                        HudModules.onConfigLoaded();
                        save();
                        return true;
                    }
                }
            } catch (RuntimeException | IOException exception) {
                Minee.LOGGER.warn("[zelesta] config code rejected", exception);
                return false;
            }
        }
    }

    private static JsonObject objectOrEmpty(JsonObject json, String text) {
        JsonElement jsonElement = json.get(text);
        return jsonElement != null && jsonElement.isJsonObject() ? jsonElement.getAsJsonObject() : new JsonObject();
    }

    private static JsonObject readJsonObject(Path path) throws IOException {
        JsonElement string = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
        if (!string.isJsonObject()) {
            throw new JsonParseException("Config root is not an object");
        } else {
            return string.getAsJsonObject();
        }
    }

    private static void write(Path path, JsonObject json) {
        String json2 = GSON.toJson((JsonElement)json);
        if (WRITER.isShutdown()) {
            writeAtomically(path, json2);
        } else {
            try {
                WRITER.submit(() -> writeAtomically(path, json2));
            } catch (RejectedExecutionException exception) {
                writeAtomically(path, json2);
            }
        }
    }

    public static void flush() {
        WRITER.shutdown();

        try {
            if (!WRITER.awaitTermination(3L, TimeUnit.SECONDS)) {
                Minee.LOGGER.warn("[zelesta] HUD config writer did not flush before shutdown");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private static void writeAtomically(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Path path2 = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(path2, text, StandardCharsets.UTF_8);

            try {
                Files.move(path2, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(path2, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception2) {
            Minee.LOGGER.error("[zelesta] cannot save {}", path, exception2);
        }
    }

    private static String profileFileName(String text) {
        String text2 = text.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        return (text2.isEmpty() ? "profile" : text2) + ".json";
    }
}
