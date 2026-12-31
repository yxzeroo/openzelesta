package zelesta.topka.features.cosmetic.melee;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class MeleeKeyframes {
    public static final int BONE_STRIDE = 9;
    public final String name;
    public final float length;
    private final Pose[] poses;
    private final float[] soundTimes;
    private final String[] soundNames;

    private MeleeKeyframes(String name, float length2, Pose[] poses, float[] amountArray, String[] textArray) {
        this.name = name;
        this.length = length2;
        this.poses = poses;
        this.soundTimes = amountArray;
        this.soundNames = textArray;
    }

    public static Map<String, MeleeKeyframes> parseAll(String text, Map<String, Integer> map) {
        JsonObject animations = JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("animations");
        if (animations == null) {
            return Map.of();
        } else {
            Map<String, MeleeKeyframes> map2 = new HashMap<>();

            for (Entry<String, JsonElement> entry : animations.entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    MeleeKeyframes meleeKeyframes = parse(
                        entry.getKey(), entry.getValue().getAsJsonObject(), map
                    );
                    if (meleeKeyframes != null) {
                        map2.put(entry.getKey(), meleeKeyframes);
                    }
                }
            }

            return Map.copyOf(map2);
        }
    }

    private static MeleeKeyframes parse(String name, JsonObject json, Map<String, Integer> map) {
        List<Pose> poses = new ArrayList<>();
        float f = 0.0F;
        JsonObject bones = json.getAsJsonObject("bones");
        if (bones != null) {
            for (Entry<String, JsonElement> entry : bones.entrySet()) {
                Integer target = map.get(entry.getKey());
                if (target != null && entry.getValue().isJsonObject()) {
                    JsonObject json3 = entry.getValue().getAsJsonObject();
                    Track rotation = Track.parse(json3.get("rotation"), 0.0F);
                    Track position = Track.parse(json3.get("position"), 0.0F);
                    Track scale = Track.parse(json3.get("scale"), 1.0F);
                    if (rotation != null || position != null || scale != null) {
                        for (Track data : new Track[]{rotation, position, scale}) {
                            if (data != null) {
                                f = Math.max(f, data.lastTime());
                            }
                        }

                        poses.add(new Pose(target, rotation, position, scale));
                    }
                }
            }
        }

        if (poses.isEmpty()) {
            return null;
        } else {
            float f2 = json.has("animation_length") ? json.get("animation_length").getAsFloat() : f;
            TreeMap<Float, String> treeMap = parseSoundEvents(json);
            float[] amountArray = new float[treeMap.size()];
            int i = 0;

            for (Float f3 : treeMap.keySet()) {
                amountArray[i++] = f3;
            }

            return new MeleeKeyframes(
                name, Math.max(f2, 0.0F), poses.toArray(new Pose[0]), amountArray, treeMap.values().toArray(new String[0])
            );
        }
    }

    private static TreeMap<Float, String> parseSoundEvents(JsonObject json) {
        TreeMap<Float, String> map = new TreeMap<>();
        JsonObject soundEffects = json.getAsJsonObject("sound_effects");
        if (soundEffects == null) {
            return map;
        } else {
            for (Entry<String, JsonElement> entry : soundEffects.entrySet()) {
                JsonElement jsonElement = entry.getValue();
                String text = jsonElement.isJsonObject() ? jsonElement.getAsJsonObject().get("effect").getAsString() : jsonElement.getAsString();
                if (text != null && !text.isEmpty()) {
                    map.put(Float.parseFloat(entry.getKey()), text);
                }
            }

            return map;
        }
    }

    public int soundCount() {
        return this.soundTimes.length;
    }

    public float soundTime(int i) {
        return this.soundTimes[i];
    }

    public String soundName(int i) {
        return this.soundNames[i];
    }

    public void evaluate(float f, float[] floats) {
        for (Pose pose : this.poses) {
            pose.sample(f, floats);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Track(float[] times, float[] pre, float[] post, boolean[] smooth) {
        static Track parse(JsonElement jsonElement, float f) {
            if (jsonElement != null && !jsonElement.isJsonNull()) {
                if (!jsonElement.isJsonObject()) {
                    float[] pre = parseVector(jsonElement, f);
                    return new Track(new float[]{0.0F}, pre, pre.clone(), new boolean[1]);
                } else {
                    TreeMap<Float, JsonElement> map = new TreeMap<>();

                    for (Entry<String, JsonElement> entry : jsonElement.getAsJsonObject().entrySet()) {
                        try {
                            map.put(Float.parseFloat(entry.getKey()), entry.getValue());
                        } catch (NumberFormatException exception) {
                            return null;
                        }
                    }

                    if (map.isEmpty()) {
                        return null;
                    } else {
                        int i = map.size();
                        float[] times = new float[i];
                        float[] pre3 = new float[i * 3];
                        float[] post = new float[i * 3];
                        boolean[] smooth = new boolean[i];
                        int i2 = 0;

                        for (Entry<Float, JsonElement> entry2 : map.entrySet()) {
                            times[i2] = entry2.getKey();
                            JsonElement jsonElement2 = entry2.getValue();
                            float[] floats;
                            float[] floats2;
                            if (jsonElement2.isJsonObject()) {
                                JsonObject json = jsonElement2.getAsJsonObject();
                                smooth[i2] = json.has("lerp_mode") && "catmullrom".equals(json.get("lerp_mode").getAsString());
                                floats2 = parseVector(json.has("post") ? json.get("post") : json.get("pre"), f);
                                floats = json.has("pre") ? parseVector(json.get("pre"), f) : floats2;
                            } else {
                                floats = parseVector(jsonElement2, f);
                                floats2 = floats;
                            }

                            System.arraycopy(floats, 0, pre3, i2 * 3, 3);
                            System.arraycopy(floats2, 0, post, i2 * 3, 3);
                            i2++;
                        }

                        return new Track(times, pre3, post, smooth);
                    }
                }
            } else {
                return null;
            }
        }

        private static float[] parseVector(JsonElement jsonElement, float f) {
            float[] floats = new float[]{f, f, f};
            if (jsonElement == null || jsonElement.isJsonNull()) {
                return floats;
            } else if (jsonElement.isJsonPrimitive()) {
                float f2 = jsonElement.getAsFloat();
                return new float[]{f2, f2, f2};
            } else if (!jsonElement.isJsonArray()) {
                return floats;
            } else {
                JsonArray jsonArray = jsonElement.getAsJsonArray();

                for (int i = 0; i < 3 && i < jsonArray.size(); i++) {
                    JsonElement jsonElement2 = jsonArray.get(i);
                    floats[i] = jsonElement2.isJsonPrimitive() && jsonElement2.getAsJsonPrimitive().isNumber() ? jsonElement2.getAsFloat() : f;
                }

                return floats;
            }
        }

        float lastTime() {
            return this.times[this.times.length - 1];
        }

        void sample(float f, float[] floats, int i) {
            int i2 = this.times.length - 1;
            if (f <= this.times[0]) {
                System.arraycopy(this.pre, 0, floats, i, 3);
            } else if (f >= this.times[i2]) {
                System.arraycopy(this.post, i2 * 3, floats, i, 3);
            } else {
                int i3 = 0;

                while (i3 < i2 && this.times[i3 + 1] <= f) {
                    i3++;
                }

                float f2 = this.times[i3 + 1] - this.times[i3];
                float f3 = f2 <= 0.0F ? 0.0F : (f - this.times[i3]) / f2;
                if (this.smooth[i3]) {
                    int i4 = Math.max(i3 - 1, 0);
                    int i5 = Math.min(i3 + 2, i2);

                    for (int j = 0; j < 3; j++) {
                        floats[i + j] = catmullRom(
                            this.post[i4 * 3 + j],
                            this.post[i3 * 3 + j],
                            this.pre[(i3 + 1) * 3 + j],
                            this.pre[i5 * 3 + j],
                            f3
                        );
                    }
                } else {
                    for (int k = 0; k < 3; k++) {
                        float f4 = this.post[i3 * 3 + k];
                        floats[i + k] = f4 + (this.pre[(i3 + 1) * 3 + k] - f4) * f3;
                    }
                }
            }
        }

        private static float catmullRom(float f, float f2, float f3, float f4, float f5) {
            float f6 = f5 * f5;
            return 0.5F
                * (
                    2.0F * f2
                        + (-f + f3) * f5
                        + (2.0F * f - 5.0F * f2 + 4.0F * f3 - f4) * f6
                        + (-f + 3.0F * f2 - 3.0F * f3 + f4) * f6 * f5
                );
        }
    }

    @Environment(EnvType.CLIENT)
    private record Pose(int target, Track rotation, Track position, Track scale) {
        void sample(float f, float[] floats) {
            int i = this.target * BONE_STRIDE;
            if (this.rotation != null) {
                this.rotation.sample(f, floats, i);
            }

            if (this.position != null) {
                this.position.sample(f, floats, i + 3);
            }

            if (this.scale != null) {
                this.scale.sample(f, floats, i + 6);
            }
        }
    }
}
