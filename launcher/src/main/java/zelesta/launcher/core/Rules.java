package zelesta.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

final class Rules {
    private static final boolean IS_64_BIT = System.getProperty("os.arch").contains("64");

    private Rules() {
    }

    static boolean allowed(JsonElement jsonElement) {
        if (jsonElement != null && !jsonElement.isJsonNull()) {
            boolean flag = false;

            for (JsonElement jsonElement2 : jsonElement.getAsJsonArray()) {
                JsonObject json = jsonElement2.getAsJsonObject();
                if (!json.has("features") && (!json.has("os") || matchesOs(json.getAsJsonObject("os")))) {
                    flag = "allow".equals(json.get("action").getAsString());
                }
            }

            return flag;
        } else {
            return true;
        }
    }

    private static boolean matchesOs(JsonObject json) {
        if (json.has("name") && !"windows".equals(json.get("name").getAsString())) {
            return false;
        } else if (json.has("arch")) {
            String arch = json.get("arch").getAsString();
            return "x86".equals(arch) ? !IS_64_BIT : arch.equals(System.getProperty("os.arch"));
        } else {
            return true;
        }
    }

    static void addArguments(JsonArray jsonArray, List<String> texts) {
        if (jsonArray != null) {
            for (JsonElement jsonElement : jsonArray) {
                if (jsonElement.isJsonPrimitive()) {
                    texts.add(jsonElement.getAsString());
                } else {
                    JsonObject json = jsonElement.getAsJsonObject();
                    if (allowed(json.get("rules"))) {
                        JsonElement jsonElement2 = json.get("value");
                        if (jsonElement2.isJsonArray()) {
                            for (JsonElement jsonElement3 : jsonElement2.getAsJsonArray()) {
                                texts.add(jsonElement3.getAsString());
                            }
                        } else {
                            texts.add(jsonElement2.getAsString());
                        }
                    }
                }
            }
        }
    }
}
