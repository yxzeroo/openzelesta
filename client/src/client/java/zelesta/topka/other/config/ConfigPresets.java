package zelesta.topka.other.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class ConfigPresets {
    static final String[] SUS = new String[]{
        "Mode",
        "Scan Radius (chunks)",
        "Player Blocks",
        "Light Anomalies",
        "Sound Alert",
        "Log to File",
        "Base Color",
        "Sus Color",
        "New Chunk Color"
    };
    static final String[] BASE = new String[]{
        "Keywords",
        "Any named stand",
        "Base Blocks",
        "Search range",
        "Light Anomalies",
        "Max Anomaly Y",
        "Log to bases.txt",
        "Storage Clusters",
        "Min containers"
    };
    static final String[] DONUT = new String[]{
        "Spawner Radar",
        "Radar Range (chunks)",
        "Spawner Sound Alert",
        "Spawner Color",
        "Deep Vault Hunter",
        "Vault Max Y",
        "Combat Tag Monitor",
        "Claim Alerts",
        "Log to File"
    };

    private ConfigPresets() {
    }

    static JsonObject apply(JsonObject json) {
        if (json == null) {
            return new JsonObject();
        }

        JsonObject json2 = objectOf(json, "SusChunks");
        JsonObject json3 = objectOf(json, "BaseFinder");
        JsonObject json4 = objectOf(json, "DonutSMP");
        JsonObject json5 = objectOf(objectOf(json, "StashFinder"), "settings");
        boolean flag = json5 != null && json5.has("Min per chunk");
        JsonObject json6 = objectOf(objectOf(json, "ClickGui"), "settings");
        boolean flag2 = objectOf(json, "Blur") == null && booleanOf(json6, "Background blur", false);
        if (json2 == null && json3 == null && json4 == null && !flag2 && !flag) {
            return json;
        }

        JsonObject deepCopy = json.deepCopy();
        if (flag2) {
            JsonObject jsonObject = getOrCreateObject(deepCopy, "Blur");
            jsonObject.addProperty("enabled", true);
            JsonObject orCreateObject = getOrCreateObject(jsonObject, "settings");
            copyIfAbsent(orCreateObject, "Strength", json6, "Blur strength");
            copyIfAbsent(orCreateObject, "Darken", json6, "Darken blur");
        }

        if (flag) {
            copyIfAbsent(getOrCreateObject(getOrCreateObject(deepCopy, "StashFinder"), "settings"), "Min Containers", json5, "Min per chunk");
        }

        if (json2 != null || json3 != null) {
            JsonObject jsonObject3 = getOrCreateObject(deepCopy, "ChunkFinder");
            if (!jsonObject3.has("enabled") && (isEnabled(json2) || isEnabled(json3))) {
                jsonObject3.addProperty("enabled", true);
            }

            copyIfAbsent(jsonObject3, "key", json2, "key");
            copyIfAbsent(jsonObject3, "key", json3, "key");
            JsonObject jsonObject4 = getOrCreateObject(jsonObject3, "settings");
            copyAllIfAbsent(jsonObject4, objectOf(json2, "settings"), SUS);
            JsonObject json7 = objectOf(json3, "settings");
            copyAllIfAbsent(jsonObject4, json7, "Keywords", "Any named stand", "Light Anomalies", "Max Anomaly Y");
            copyIfAbsent(jsonObject4, "Player Blocks", json7, "Base Blocks");
            copyIfAbsent(jsonObject4, "Log to File", json7, "Log to bases.txt");
            if (isEnabled(json3) && booleanOf(json7, "Storage Clusters", true)) {
                JsonObject jsonObject5 = getOrCreateObject(deepCopy, "StashFinder");
                JsonObject jsonObject6 = getOrCreateObject(jsonObject5, "settings");
                if (!jsonObject6.has("Storage Clusters")) {
                    jsonObject6.addProperty("Storage Clusters", true);
                    jsonObject5.addProperty("enabled", true);
                    copyIfAbsent(jsonObject6, "Min Containers", json7, "Min containers");
                }
            }

            if (!jsonObject4.has("Scan Radius (chunks)") && json7 != null && json7.has("Search range")) {
                try {
                    int i = (int)Math.ceil(json7.get("Search range").getAsDouble() / 16.0);
                    jsonObject4.addProperty("Scan Radius (chunks)", Math.clamp(i, 2, 16));
                } catch (IllegalStateException | NumberFormatException ignored) {
                }
            }
        }

        if (json4 != null) {
            JsonObject json8 = objectOf(json4, "settings");
            JsonObject jsonObject7 = getOrCreateObject(deepCopy, "SpawnerRadar");
            if (!jsonObject7.has("enabled")) {
                jsonObject7.addProperty("enabled", isEnabled(json4) && booleanOf(json8, "Spawner Radar", true));
            }

            copyIfAbsent(jsonObject7, "key", json4, "key");
            copyAllIfAbsent(getOrCreateObject(jsonObject7, "settings"), json8, "Radar Range (chunks)", "Spawner Sound Alert", "Spawner Color", "Log to File");
            JsonObject jsonObject8 = getOrCreateObject(deepCopy, "ServerAlerts");
            if (!jsonObject8.has("enabled")) {
                jsonObject8.addProperty(
                    "enabled",
                    isEnabled(json4)
                        && (
                            booleanOf(json8, "Claim Alerts", true)
                                || booleanOf(json8, "Combat Tag Monitor", true)
                        )
                );
            }

            copyAllIfAbsent(getOrCreateObject(jsonObject8, "settings"), json8, "Claim Alerts", "Combat Tag Monitor");
            if (isEnabled(json4) && booleanOf(json8, "Deep Vault Hunter", true)) {
                JsonObject jsonObject9 = getOrCreateObject(deepCopy, "StashFinder");
                JsonObject jsonObject10 = getOrCreateObject(jsonObject9, "settings");
                if (!jsonObject10.has("Deep Vault Hunter")) {
                    if (!jsonObject10.has("Storage Clusters") && !isEnabled(jsonObject9)) {
                        jsonObject10.addProperty("Storage Clusters", false);
                    }

                    jsonObject10.addProperty("Deep Vault Hunter", true);
                    jsonObject9.addProperty("enabled", true);
                }

                copyIfAbsent(jsonObject10, "Vault Max Y", json8, "Vault Max Y");
            }
        }

        return deepCopy;
    }

    private static boolean isEnabled(JsonObject json) {
        return booleanOf(json, "enabled", false);
    }

    private static boolean booleanOf(JsonObject json, String text, boolean flag) {
        JsonElement jsonElement = json == null ? null : json.get(text);
        return jsonElement != null && jsonElement.isJsonPrimitive() ? jsonElement.getAsBoolean() : flag;
    }

    private static void copyAllIfAbsent(JsonObject json, JsonObject json2, String... strings) {
        for (String text : strings) {
            copyIfAbsent(json, text, json2, text);
        }
    }

    private static void copyIfAbsent(JsonObject json, String text, JsonObject json2, String text2) {
        if (!json.has(text) && json2 != null && json2.has(text2)) {
            json.add(text, json2.get(text2).deepCopy());
        }
    }

    private static JsonObject objectOf(JsonObject json, String text) {
        JsonElement jsonElement = json == null ? null : json.get(text);
        return jsonElement != null && jsonElement.isJsonObject() ? jsonElement.getAsJsonObject() : null;
    }

    private static JsonObject getOrCreateObject(JsonObject json, String text) {
        JsonObject json2 = objectOf(json, text);
        if (json2 == null) {
            json2 = new JsonObject();
            json.add(text, json2);
        }

        return json2;
    }
}
