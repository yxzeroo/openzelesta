package zelesta.topka.features.cosmetic.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class GeoParser {
    private static final Logger LOGGER = LoggerFactory.getLogger("zelesta/GeoParser");
    private static final String[] FACE_NAMES = new String[]{"north", "south", "west", "east", "up", "down"};
    private static final float[][] FACE_NORMALS = new float[][]{
        {0.0F, 0.0F, -1.0F}, {0.0F, 0.0F, 1.0F}, {-1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 0.0F}
    };

    private GeoParser() {
    }

    public static GeoModel parse(String text) {
        if (text != null && !text.trim().isEmpty() && !text.trim().equals("{}")) {
            try {
                JsonElement string = JsonParser.parseString(text);
                return !string.isJsonObject() ? new GeoModel() : parse(string.getAsJsonObject());
            } catch (Exception exception) {
                LOGGER.warn("Failed to parse geo model json: {}", exception.getMessage());
                return new GeoModel();
            }
        } else {
            return new GeoModel();
        }
    }

    public static GeoModel parse(JsonObject json) {
        try {
            if (json != null && json.has("minecraft:geometry")) {
                JsonElement jsonElement = json.get("minecraft:geometry");
                if (jsonElement.isJsonArray() && !jsonElement.getAsJsonArray().isEmpty()) {
                    JsonElement jsonElement2 = jsonElement.getAsJsonArray().get(0);
                    if (!jsonElement2.isJsonObject()) {
                        return new GeoModel();
                    } else {
                        JsonObject json2 = jsonElement2.getAsJsonObject();
                        JsonObject json3 = json2.has("description") && json2.get("description").isJsonObject()
                            ? json2.getAsJsonObject("description")
                            : null;
                        int textureWidth = 64;
                        int textureHeight = 64;
                        if (json3 != null) {
                            if (json3.has("texture_width") && json3.get("texture_width").isJsonPrimitive()) {
                                try {
                                    textureWidth = json3.get("texture_width").getAsInt();
                                } catch (Exception ignored) {
                                }
                            }

                            if (json3.has("texture_height") && json3.get("texture_height").isJsonPrimitive()) {
                                try {
                                    textureHeight = json3.get("texture_height").getAsInt();
                                } catch (Exception ignored2) {
                                }
                            }
                        }

                        if (textureWidth <= 0 || textureWidth > 8192) {
                            textureWidth = 64;
                        }

                        if (textureHeight <= 0 || textureHeight > 8192) {
                            textureHeight = 64;
                        }

                        GeoModel geoModel = new GeoModel();
                        if (json2.has("bones") && json2.get("bones").isJsonArray()) {
                            JsonArray jsonArray = json2.getAsJsonArray("bones");
                            List<float[]> uvRects = collectUvRects(jsonArray);
                            Map<String, GeoBone> map = new HashMap<>();
                            List<GeoBone> geoBones = new ArrayList<>(jsonArray.size());

                            for (JsonElement jsonElement3 : jsonArray) {
                                if (jsonElement3.isJsonObject()) {
                                    GeoBone geoBone = parseBone(jsonElement3.getAsJsonObject(), textureWidth, textureHeight, uvRects);
                                    if (geoBone != null && geoBone.name != null) {
                                        map.put(geoBone.name, geoBone);
                                        geoBones.add(geoBone);
                                    }
                                }
                            }

                            for (int j = 0; j < jsonArray.size(); j++) {
                                JsonElement jsonElement4 = jsonArray.get(j);
                                if (jsonElement4.isJsonObject()) {
                                    JsonObject json4 = jsonElement4.getAsJsonObject();
                                    if (json4.has("name") && json4.get("name").isJsonPrimitive()) {
                                        GeoBone geoBone2 = map.get(json4.get("name").getAsString());
                                        if (geoBone2 != null) {
                                            GeoBone parent = json4.has("parent")
                                                    && !json4.get("parent").isJsonNull()
                                                    && json4.get("parent").isJsonPrimitive()
                                                ? map.get(json4.get("parent").getAsString())
                                                : null;
                                            if (parent != null && parent != geoBone2) {
                                                parent.children.add(geoBone2);
                                                geoBone2.parent = parent;
                                            } else {
                                                geoModel.roots.add(geoBone2);
                                            }
                                        }
                                    }
                                }
                            }

                            Set<GeoBone> set = Collections.newSetFromMap(new IdentityHashMap());

                            for (GeoBone root : geoModel.roots) {
                                addWithDescendants(geoModel, root, set);
                            }

                            GeoSeparator.separate(geoModel);
                            geoModel.captureBasePose();
                            return geoModel;
                        } else {
                            return geoModel;
                        }
                    }
                } else {
                    return new GeoModel();
                }
            } else {
                return new GeoModel();
            }
        } catch (Exception exception) {
            LOGGER.warn("Error building GeoModel from json: {}", exception.getMessage());
            return new GeoModel();
        }
    }

    private static void addWithDescendants(GeoModel geoModel, GeoBone geoBone, Set<GeoBone> set) {
        if (geoBone != null && set.add(geoBone)) {
            geoModel.add(geoBone);

            for (GeoBone geoBone2 : geoBone.children) {
                addWithDescendants(geoModel, geoBone2, set);
            }
        }
    }

    private static List<float[]> collectUvRects(JsonArray jsonArray) {
        List<float[]> floats = new ArrayList<>();

        for (JsonElement jsonElement : jsonArray) {
            JsonObject json = jsonElement.getAsJsonObject();
            if (json.has("cubes")) {
                for (JsonElement cube : json.getAsJsonArray("cubes")) {
                    JsonObject json2 = cube.getAsJsonObject();
                    if (json2.has("uv") && json2.get("uv").isJsonArray()) {
                        JsonArray uv = json2.getAsJsonArray("uv");
                        float[] floats2 = readFloats(json2, "size", new float[]{1.0F, 1.0F, 1.0F});
                        float f = json2.has("inflate") ? json2.get("inflate").getAsFloat() : 0.0F;
                        floats.add(
                            boxUvRect(
                                "north",
                                uv.get(0).getAsFloat(),
                                uv.get(1).getAsFloat(),
                                floats2[0] + f * 2.0F,
                                floats2[1] + f * 2.0F,
                                floats2[2] + f * 2.0F
                            )
                        );
                    }
                }
            }
        }

        return floats;
    }

    private static boolean overlapsAny(List<float[]> floats, float[] floats2) {
        for (float[] floats3 : floats) {
            if (floats2[0] < floats3[2] && floats3[0] < floats2[2] && floats2[1] < floats3[3] && floats3[1] < floats2[3]) {
                return true;
            }
        }

        return false;
    }

    private static GeoBone parseBone(JsonObject json, int i, int i2, List<float[]> floats) {
        float[] floats2 = readFloats(json, "pivot", new float[]{0.0F, 0.0F, 0.0F});
        GeoBone geoBone = new GeoBone(json.get("name").getAsString(), -floats2[0], floats2[1], floats2[2]);
        if (json.has("rotation")) {
            JsonArray jsonArray = json.getAsJsonArray("rotation");
            geoBone.rotX = (float)Math.toRadians(-jsonArray.get(0).getAsFloat());
            geoBone.rotY = (float)Math.toRadians(-jsonArray.get(1).getAsFloat());
            geoBone.rotZ = (float)Math.toRadians(jsonArray.get(2).getAsFloat());
        }

        if (json.has("cubes")) {
            for (JsonElement jsonElement : json.getAsJsonArray("cubes")) {
                geoBone.cubes.add(parseCube(jsonElement.getAsJsonObject(), i, i2, floats));
            }
        }

        return geoBone;
    }

    private static GeoCube parseCube(JsonObject json, int i, int i2, List<float[]> floats) {
        float[] floats2 = readFloats(json, "origin", new float[]{0.0F, 0.0F, 0.0F});
        float[] floats3 = readFloats(json, "size", new float[]{1.0F, 1.0F, 1.0F});
        float[] floats4 = readFloats(json, "pivot", floats2.clone());
        float[] floats5 = readFloats(json, "rotation", new float[]{0.0F, 0.0F, 0.0F});
        float f = json.has("inflate") ? json.get("inflate").getAsFloat() : 0.0F;
        boolean flag = json.has("mirror") && json.get("mirror").getAsBoolean();
        float f2 = floats3[0] + f * 2.0F;
        float f3 = floats3[1] + f * 2.0F;
        float f4 = floats3[2] + f * 2.0F;
        float[] floats6 = new float[]{
            -(floats2[0] - f + f2) / 16.0F,
            (floats2[1] - f) / 16.0F,
            (floats2[2] - f) / 16.0F,
            -(floats2[0] - f) / 16.0F,
            (floats2[1] - f + f3) / 16.0F,
            (floats2[2] - f + f4) / 16.0F
        };
        JsonObject json2 = null;
        float f5 = 0.0F;
        float f6 = 0.0F;
        if (json.has("uv")) {
            JsonElement jsonElement = json.get("uv");
            if (jsonElement.isJsonArray()) {
                f5 = jsonElement.getAsJsonArray().get(0).getAsFloat();
                f6 = jsonElement.getAsJsonArray().get(1).getAsFloat();
            } else if (jsonElement.isJsonObject()) {
                json2 = jsonElement.getAsJsonObject();
            }
        }

        boolean flag2 = f4 == 0.0F && json2 == null && overlapsAny(floats, boxUvRect("south", f5, f6, f2, f3, f4));
        List<GeoQuad> geoQuads = new ArrayList<>(6);

        for (int j = 0; j < FACE_NAMES.length; j++) {
            GeoQuad geoQuad = parseFace(
                FACE_NAMES[j], floats6, FACE_NORMALS[j], json2, f5, f6, f2, f3, f4, i, i2, flag, j == 1 && flag2
            );
            if (geoQuad != null) {
                geoQuads.add(geoQuad);
            }
        }

        return new GeoCube(
            floats3,
            new float[]{-floats4[0], floats4[1], floats4[2]},
            new float[]{(float)Math.toRadians(-floats5[0]), (float)Math.toRadians(-floats5[1]), (float)Math.toRadians(floats5[2])},
            geoQuads.toArray(new GeoQuad[0])
        );
    }

    private static GeoQuad parseFace(
        String text,
        float[] floats,
        float[] floats2,
        JsonObject json,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        int i,
        int i2,
        boolean flag,
        boolean flag2
    ) {
        int i3 = 0;
        float f6;
        float f7;
        float f8;
        float f9;
        if (json != null) {
            if (!json.has(text)) {
                return null;
            }

            JsonObject json2 = json.getAsJsonObject(text);
            if (json2.has("uv_rotation")) {
                int uvRotation = 0;

                try {
                    uvRotation = json2.get("uv_rotation").getAsInt();
                } catch (Exception ignored) {
                }

                if (uvRotation >= 0 && uvRotation < 360 && uvRotation % 90 == 0) {
                    i3 = uvRotation / 90;
                }
            }

            if (!json2.has("uv") || !json2.get("uv").isJsonArray() || json2.getAsJsonArray("uv").size() < 2) {
                return null;
            }

            if (!json2.has("uv_size") || !json2.get("uv_size").isJsonArray() || json2.getAsJsonArray("uv_size").size() < 2) {
                return null;
            }

            JsonArray jsonArray = json2.getAsJsonArray("uv");
            JsonArray uvSize = json2.getAsJsonArray("uv_size");
            float f10 = jsonArray.get(0).getAsFloat();
            float f11 = jsonArray.get(1).getAsFloat();
            f6 = f10 / i;
            f7 = f11 / i2;
            f8 = (f10 + uvSize.get(0).getAsFloat()) / i;
            f9 = (f11 + uvSize.get(1).getAsFloat()) / i2;
        } else {
            String text2 = text;
            boolean flag3 = flag;
            if (flag2) {
                text2 = "north";
                flag3 = !flag;
            } else if (flag && text.equals("east")) {
                text2 = "west";
            } else if (flag && text.equals("west")) {
                text2 = "east";
            }

            float[] floats3 = boxUvRect(text2, f, f2, f3, f4, f5);
            f6 = floats3[flag3 ? 2 : 0] / i;
            f7 = floats3[1] / i2;
            f8 = floats3[flag3 ? 0 : 2] / i;
            f9 = floats3[3] / i2;
        }

        float[] positions = faceCorners(text, floats);
        float[] floats5 = new float[]{f6, f8, f8, f6};
        float[] floats6 = new float[]{f7, f7, f9, f9};
        if (i3 != 0) {
            float[] floats7 = new float[4];
            float[] floats8 = new float[4];

            for (int j = 0; j < 4; j++) {
                floats7[j] = floats5[(j + i3) % 4];
                floats8[j] = floats6[(j + i3) % 4];
            }

            floats5 = floats7;
            floats6 = floats8;
        }

        return new GeoQuad(positions, floats5, floats6, floats2[0], floats2[1], floats2[2]);
    }

    private static float[] faceCorners(String text, float[] floats) {
        float f = floats[0];
        float f2 = floats[1];
        float f3 = floats[2];
        float f4 = floats[3];
        float f5 = floats[4];
        float f6 = floats[5];
        return switch (text) {
            case "up" -> new float[]{f, f5, f3, f4, f5, f3, f4, f5, f6, f, f5, f6};
            case "east" -> new float[]{f4, f5, f3, f4, f5, f6, f4, f2, f6, f4, f2, f3};
            case "west" -> new float[]{f, f5, f6, f, f5, f3, f, f2, f3, f, f2, f6};
            case "north" -> new float[]{f, f5, f3, f4, f5, f3, f4, f2, f3, f, f2, f3};
            case "south" -> new float[]{f4, f5, f6, f, f5, f6, f, f2, f6, f4, f2, f6};
            default -> new float[]{f, f2, f6, f4, f2, f6, f4, f2, f3, f, f2, f3};
        };
    }

    private static float[] boxUvRect(String text, float f, float f2, float f3, float f4, float f5) {
        return switch (text) {
            case "up" -> new float[]{f + f5, f2, f + f5 + f3, f2 + f5};
            case "east" -> new float[]{f + f5 + f3, f2 + f5, f + 2.0F * f5 + f3, f2 + f5 + f4};
            case "west" -> new float[]{f, f2 + f5, f + f5, f2 + f5 + f4};
            case "north" -> new float[]{f + f5, f2 + f5, f + f5 + f3, f2 + f5 + f4};
            case "south" -> new float[]{f + 2.0F * f5 + f3, f2 + f5, f + 2.0F * f5 + 2.0F * f3, f2 + f5 + f4};
            default -> new float[]{f + f5 + f3, f2, f + f5 + 2.0F * f3, f2 + f5};
        };
    }

    private static float[] readFloats(JsonObject json, String text, float[] floats) {
        if (json != null && json.has(text) && json.get(text).isJsonArray()) {
            JsonArray jsonArray = json.getAsJsonArray(text);
            if (jsonArray.size() < floats.length) {
                return floats;
            } else {
                float[] floats2 = new float[floats.length];

                for (int i = 0; i < floats.length; i++) {
                    try {
                        float f = jsonArray.get(i).getAsFloat();
                        if (Float.isNaN(f) || Float.isInfinite(f)) {
                            f = floats[i];
                        }

                        floats2[i] = f;
                    } catch (Exception exception) {
                        floats2[i] = floats[i];
                    }
                }

                return floats2;
            }
        } else {
            return floats;
        }
    }
}
