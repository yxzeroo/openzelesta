package zelesta.topka.features.module.impl.render.cars;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class NamesHelper {
    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();
    private static boolean loaded;

    private NamesHelper() {
    }

    private static void loadCatalogue() {
        if (!loaded) {
            loaded = true;

            try (InputStream resourceAsStream = NamesHelper.class.getResourceAsStream("/assets/client/garage/vehicles.json")) {
                if (resourceAsStream == null) {
                    throw new IllegalStateException("vehicles.json is missing");
                }

                JsonObject json = new Gson().fromJson(new InputStreamReader(resourceAsStream, StandardCharsets.UTF_8), JsonObject.class);

                for (JsonElement jsonElement : json.getAsJsonArray("vehicles")) {
                    Spec spec = parseSpec(jsonElement.getAsJsonObject());
                    SPECS.put(spec.name(), spec);
                }
            } catch (Exception exception) {
                GarageIds.LOGGER.error("Realistic Cars could not read its catalogue", exception);
            }
        }
    }

    public static List<String> names() {
        loadCatalogue();
        return List.copyOf(SPECS.keySet());
    }

    public static Spec get(String text) {
        loadCatalogue();
        Spec spec = SPECS.get(text);
        return spec != null ? spec : SPECS.values().iterator().next();
    }

    private static Spec parseSpec(JsonObject json) {
        Vector3f lo = readVector(json, "lo");
        Vector3f hi = readVector(json, "hi");
        JsonObject wheels2 = json.getAsJsonObject("wheels");
        Wheel[] wheels = new Wheel[4];
        String[] strings = new String[]{"fl", "fr", "rl", "rr"};

        for (int i = 0; i < 4; i++) {
            JsonObject json3 = wheels2.getAsJsonObject(strings[i]);
            if (json3 != null) {
                wheels[i] = new Wheel(
                    readVector(json3, "c"),
                    json3.get("r").getAsFloat(),
                    json3.get("w").getAsFloat(),
                    json3.has("a") ? readVector(json3, "a").normalize() : new Vector3f(1.0F, 0.0F, 0.0F)
                );
            }
        }

        Wheel data = wheels[0];
        Wheel data22 = wheels[2];
        float wheelbase = Math.abs(data.center().z - data22.center().z);
        float track = wheels[1] == null ? 0.0F : Math.abs(wheels[0].center().x - wheels[1].center().x);
        Screen screen = null;
        if (json.has("screen")) {
            JsonObject screen2 = json.getAsJsonObject("screen");
            screen = new Screen(
                readVector(screen2, "tl"), readVector(screen2, "tr"), readVector(screen2, "bl")
            );
        }

        ArrayList<Mirror> mirrors = new ArrayList<>();
        if (json.has("mirrors")) {
            for (JsonElement jsonElement : json.getAsJsonArray("mirrors")) {
                JsonObject json5 = jsonElement.getAsJsonObject();
                mirrors.add(
                    new Mirror(
                        readVector(json5, "c"),
                        json5.get("w").getAsFloat(),
                        json5.get("h").getAsFloat(),
                        json5.get("yaw").getAsFloat(),
                        json5.get("fov").getAsFloat(),
                        json5.has("inner") && json5.get("inner").getAsBoolean(),
                        json5.has("tl") ? readVector(json5, "tl") : null,
                        json5.has("tl") ? readVector(json5, "tr") : null,
                        json5.has("tl") ? readVector(json5, "bl") : null
                    )
                );
            }
        }

        List<Vector3f> exhausts = parseVectorList(json, "exhaust");
        List<Vector3f> tails = parseVectorList(json, "tails");
        ArrayList<Headlight> headlights = new ArrayList<>();
        if (json.has("head")) {
            for (JsonElement jsonElement2 : json.getAsJsonArray("head")) {
                JsonObject json6 = jsonElement2.getAsJsonObject();
                headlights.add(
                    new Headlight(
                        readVector(json6, "p"),
                        readVector(json6, "d"),
                        json6.has("color") ? Integer.parseInt(json6.get("color").getAsString(), 16) : 16773856
                    )
                );
            }
        }

        ArrayList<Paint> paints = new ArrayList<>();

        for (JsonElement paint : json.getAsJsonArray("paints")) {
            JsonObject json7 = paint.getAsJsonObject();
            paints.add(
                new Paint(json7.get("name").getAsString(), 0xFF000000 | Integer.parseInt(json7.get("color").getAsString(), 16))
            );
        }

        CarKind kind = CarKind.valueOf(json.get("kind").getAsString().toUpperCase(Locale.ROOT));
        return new Spec(
            json.get("id").getAsString(),
            json.get("name").getAsString(),
            json.get("line").getAsString(),
            kind,
            lo,
            hi,
            wheels,
            wheelbase,
            track,
            readVector(json, "seat"),
            readVector(json, "eye"),
            parseSteering(json, "steer"),
            parseSteering(json, "fork"),
            parseSteering(json, "swing"),
            parseSteering(json, "crank"),
            screen,
            mirrors,
            exhausts,
            headlights,
            tails,
            json.get("engine").getAsString(),
            paints,
            json.has("turn") ? json.get("turn").getAsFloat() : 32.0F,
            json.has("camera") ? json.get("camera").getAsFloat() : 1.0F,
            json.has("reach") ? json.get("reach").getAsFloat() : -0.7F,
            json.has("grip") ? readVector(json, "grip") : null,
            json.has("steer_vis") ? json.get("steer_vis").getAsFloat() : 30.0F,
            json.has("rider") ? json.get("rider").getAsFloat() : 1.0F,
            json.has("rim") ? json.get("rim").getAsFloat() : 0.18F,
            json.has("grip_l") ? readVector(json, "grip_l") : null,
            json.has("grip_r") ? readVector(json, "grip_r") : null,
            json.has("credit") ? json.get("credit").getAsString() : ""
        );
    }

    private static Steering parseSteering(JsonObject json, String text) {
        if (!json.has(text)) {
            return null;
        } else {
            JsonObject json2 = json.getAsJsonObject(text);
            return new Steering(
                readVector(json2, "p"),
                readVector(json2, "a"),
                json2.has("ratio") ? json2.get("ratio").getAsFloat() : 1.0F
            );
        }
    }

    private static List<Vector3f> parseVectorList(JsonObject json, String text) {
        ArrayList<Vector3f> vector3fs = new ArrayList<>();
        if (json.has(text)) {
            for (JsonElement jsonElement : json.getAsJsonArray(text)) {
                vector3fs.add(toVector(jsonElement.getAsJsonArray()));
            }
        }

        return vector3fs;
    }

    private static Vector3f readVector(JsonObject json, String text) {
        return toVector(json.getAsJsonArray(text));
    }

    private static Vector3f toVector(JsonArray jsonArray) {
        return new Vector3f(jsonArray.get(0).getAsFloat(), jsonArray.get(1).getAsFloat(), jsonArray.get(2).getAsFloat());
    }

    @Environment(EnvType.CLIENT)
    public record Steering(Vector3f pivot, Vector3f axis, float ratio) {
    }

    @Environment(EnvType.CLIENT)
    public record Wheel(Vector3f center, float radius, float halfWidth, Vector3f axle) {
    }

    @Environment(EnvType.CLIENT)
    public record Headlight(Vector3f position, Vector3f direction, int color) {
    }

    @Environment(EnvType.CLIENT)
    public record Paint(String name, int color) {
    }

    @Environment(EnvType.CLIENT)
    public static enum CarKind {
        CAR,
        MOTORBIKE,
        BICYCLE,
        QUAD;
    }

    @Environment(EnvType.CLIENT)
    public record Mirror(
        Vector3f center, float width, float height, float yaw, float fov, boolean inner, Vector3f tl, Vector3f tr, Vector3f bl
    ) {
    }

    @Environment(EnvType.CLIENT)
    public record Screen(Vector3f topLeft, Vector3f topRight, Vector3f bottomLeft) {
        public float width() {
            return new Vector3f(this.topRight).sub(this.topLeft).length();
        }

        public float height() {
            return new Vector3f(this.bottomLeft).sub(this.topLeft).length();
        }

        public Vector3f right() {
            return new Vector3f(this.topRight).sub(this.topLeft).normalize();
        }

        public Vector3f down() {
            return new Vector3f(this.bottomLeft).sub(this.topLeft).normalize();
        }

        public Vector3f normal() {
            return this.down().cross(this.right(), new Vector3f()).normalize();
        }
    }

    @Environment(EnvType.CLIENT)
    public record Spec(
        String id,
        String name,
        String line,
        CarKind kind,
        Vector3f lo,
        Vector3f hi,
        Wheel[] wheels,
        float wheelbase,
        float track,
        Vector3f seat,
        Vector3f eye,
        Steering steer,
        Steering fork,
        Steering swing,
        Steering crank,
        Screen screen,
        List<Mirror> mirrors,
        List<Vector3f> exhausts,
        List<Headlight> headlights,
        List<Vector3f> tails,
        String engine,
        List<Paint> paints,
        float turnAngle,
        float cameraScale,
        float reach,
        Vector3f grip,
        float steerVisual,
        float riderScale,
        float rimRadius,
        Vector3f gripLeft,
        Vector3f gripRight,
        String credit
    ) {
        public float halfWidth() {
            return Math.max(Math.abs(this.lo.x), Math.abs(this.hi.x));
        }

        public float halfLength() {
            return Math.max(Math.abs(this.lo.z), Math.abs(this.hi.z));
        }

        public float height() {
            return this.hi.y;
        }

        public boolean car() {
            return this.kind == CarKind.CAR;
        }

        public boolean x5() {
            return "x5".equals(this.id);
        }

        public boolean bike() {
            return this.kind == CarKind.MOTORBIKE || this.kind == CarKind.BICYCLE;
        }

        public boolean hasEngine() {
            return this.kind != CarKind.BICYCLE;
        }
    }
}
