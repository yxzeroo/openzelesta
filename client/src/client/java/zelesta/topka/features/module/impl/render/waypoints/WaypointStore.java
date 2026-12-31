package zelesta.topka.features.module.impl.render.waypoints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class WaypointStore {
    private static final Path PATH = ZelestaPaths.ROOT.resolve("waypoints.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, StoredWaypoint> WAYPOINTS = new ConcurrentHashMap<>();

    private WaypointStore() {
    }

    public static List<StoredWaypoint> all() {
        return List.copyOf(WAYPOINTS.values());
    }

    public static boolean put(String name, Vec3d pos, int color, String text, String text2) {
        String toLowerCase = name.toLowerCase();
        boolean flag = WAYPOINTS.containsKey(toLowerCase);
        WAYPOINTS.put(toLowerCase, new StoredWaypoint(name, pos, color, text == null ? "" : text, text2 == null ? "" : text2));
        save();
        return flag;
    }

    public static boolean remove(String text) {
        boolean flag = WAYPOINTS.remove(text.toLowerCase()) != null;
        if (flag) {
            save();
        }

        return flag;
    }

    public static void clear() {
        WAYPOINTS.clear();
        save();
    }

    public static boolean isEmpty() {
        return WAYPOINTS.isEmpty();
    }

    public static int size() {
        return WAYPOINTS.size();
    }

    public static boolean setColor(String text, int color) {
        String toLowerCase = text.toLowerCase();
        StoredWaypoint entry = WAYPOINTS.get(toLowerCase);
        if (entry == null) {
            return false;
        } else {
            WAYPOINTS.put(toLowerCase, new StoredWaypoint(entry.name(), entry.pos(), color, entry.server(), entry.dim()));
            save();
            return true;
        }
    }

    public static void load() {
        if (Files.exists(PATH)) {
            try (InputStreamReader inputStreamReader = new InputStreamReader(Files.newInputStream(PATH), StandardCharsets.UTF_8)) {
                for (JsonElement jsonElement : JsonParser.parseReader(inputStreamReader).getAsJsonArray()) {
                    JsonObject json = jsonElement.getAsJsonObject();
                    if (json.has("name") && json.has("x")) {
                        Vec3d pos = new Vec3d(json.get("x").getAsDouble(), json.get("y").getAsDouble(), json.get("z").getAsDouble());
                        int color = json.has("color") ? json.get("color").getAsInt() : -8630785;
                        String server = json.has("server") ? json.get("server").getAsString() : "";
                        String dim = json.has("dim") ? json.get("dim").getAsString() : "";
                        WAYPOINTS.put(
                            json.get("name").getAsString().toLowerCase(),
                            new StoredWaypoint(json.get("name").getAsString(), pos, color, server, dim)
                        );
                    }
                }
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        }
    }

    public static synchronized void save() {
        JsonArray jsonArray = new JsonArray();

        for (StoredWaypoint entry : WAYPOINTS.values()) {
            JsonObject json = new JsonObject();
            json.addProperty("name", entry.name());
            json.addProperty("x", entry.pos().x);
            json.addProperty("y", entry.pos().y);
            json.addProperty("z", entry.pos().z);
            json.addProperty("color", entry.color());
            json.addProperty("server", entry.server());
            json.addProperty("dim", entry.dim());
            jsonArray.add(json);
        }

        try {
            Files.createDirectories(PATH.getParent());

            try (OutputStreamWriter outputStreamWriter = new OutputStreamWriter(Files.newOutputStream(PATH), StandardCharsets.UTF_8)) {
                GSON.toJson((JsonElement)jsonArray, outputStreamWriter);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    public static List<String> names() {
        List<String> texts = new ArrayList<>();

        for (StoredWaypoint entry : WAYPOINTS.values()) {
            texts.add(entry.name());
        }

        return texts;
    }

    @Environment(EnvType.CLIENT)
    public record StoredWaypoint(String name, Vec3d pos, int color, String server, String dim) {
        public StoredWaypoint(String name, Vec3d pos, int color) {
            this(name, pos, color, "", "");
        }
    }
}
