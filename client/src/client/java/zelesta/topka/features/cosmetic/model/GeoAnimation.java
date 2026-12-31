package zelesta.topka.features.cosmetic.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.TreeMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GeoAnimation {
    private final boolean loop;
    private final float length;
    private final List<Pose> poses;

    private GeoAnimation(boolean loop, float f, List<Pose> poses) {
        this.loop = loop;
        this.length = f;
        this.poses = poses;
    }

    public static GeoAnimation parse(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        Entry<String, JsonElement> entry = json.entrySet().iterator().next();
        JsonObject json2 = entry.getValue().getAsJsonObject();
        boolean loop = json2.has("loop") && json2.get("loop").getAsBoolean();
        float f = json2.has("animation_length") ? json2.get("animation_length").getAsFloat() : 1.0F;
        List<Pose> poses = new ArrayList<>();
        if (json2.has("bones")) {
            for (Entry<String, JsonElement> entry2 : json2.getAsJsonObject("bones").entrySet()) {
                JsonObject json3 = entry2.getValue().getAsJsonObject();
                poses.add(
                    new Pose(
                        entry2.getKey(),
                        json3.has("rotation") ? Channel.parse(json3.get("rotation")) : null,
                        json3.has("position") ? Channel.parse(json3.get("position")) : null,
                        json3.has("scale") ? Channel.parse(json3.get("scale")) : null
                    )
                );
            }
        }

        return new GeoAnimation(loop, f, poses);
    }

    public void apply(GeoModel geoModel, float f) {
        float f2 = this.loop && this.length > 0.0F ? f % this.length : Math.min(f, this.length);
        geoModel.resetToBasePose();

        for (Pose pose : this.poses) {
            GeoBone geoBone = geoModel.bone(pose.bone);
            if (geoBone != null) {
                float[] basePose = geoModel.basePose(geoBone);
                if (pose.rotation != null) {
                    float[] floats2 = pose.rotation.sample(f2);
                    geoBone.rotX = basePose[0] + (float)Math.toRadians(-floats2[0]);
                    geoBone.rotY = basePose[1] + (float)Math.toRadians(-floats2[1]);
                    geoBone.rotZ = basePose[2] + (float)Math.toRadians(floats2[2]);
                }

                if (pose.position != null) {
                    float[] floats3 = pose.position.sample(f2);
                    geoBone.offsetX = basePose[3] + floats3[0];
                    geoBone.offsetY = basePose[4] + floats3[1];
                    geoBone.offsetZ = basePose[5] + floats3[2];
                }

                if (pose.scale != null) {
                    float[] floats4 = pose.scale.sample(f2);
                    geoBone.scaleX = basePose[6] * floats4[0];
                    geoBone.scaleY = basePose[7] * floats4[1];
                    geoBone.scaleZ = basePose[8] * floats4[2];
                }
            }
        }
    }

    private static float[] toVector(JsonArray jsonArray) {
        return new float[]{jsonArray.get(0).getAsFloat(), jsonArray.get(1).getAsFloat(), jsonArray.get(2).getAsFloat()};
    }

    @Environment(EnvType.CLIENT)
    private record Channel(float[] times, float[][] values) {
        static Channel parse(JsonElement jsonElement) {
            TreeMap<Float, float[]> map = new TreeMap<>();
            if (jsonElement.isJsonArray()) {
                map.put(0.0F, GeoAnimation.toVector(jsonElement.getAsJsonArray()));
            } else if (jsonElement.isJsonObject()) {
                for (Entry<String, JsonElement> entry : jsonElement.getAsJsonObject().entrySet()) {
                    float f;
                    try {
                        f = Float.parseFloat(entry.getKey());
                    } catch (NumberFormatException exception) {
                        continue;
                    }

                    JsonElement jsonElement2 = entry.getValue();
                    if (jsonElement2.isJsonObject()) {
                        if (jsonElement2.getAsJsonObject().has("post")) {
                            map.put(f, GeoAnimation.toVector(jsonElement2.getAsJsonObject().getAsJsonArray("post")));
                        }
                    } else if (jsonElement2.isJsonArray()) {
                        map.put(f, GeoAnimation.toVector(jsonElement2.getAsJsonArray()));
                    }
                }
            }

            float[] times = new float[map.size()];
            float[][] values = new float[map.size()][];
            int i = 0;

            for (Entry<Float, float[]> entry2 : map.entrySet()) {
                times[i] = entry2.getKey();
                values[i] = entry2.getValue();
                i++;
            }

            return new Channel(times, values);
        }

        float[] sample(float f) {
            if (this.times.length == 0) {
                return new float[3];
            } else {
                int i = 0;

                while (i < this.times.length && this.times[i] < f) {
                    i++;
                }

                if (i < this.times.length && this.times[i] == f) {
                    return this.values[i];
                } else if (i == 0) {
                    return this.values[0];
                } else if (i == this.times.length) {
                    return this.values[this.times.length - 1];
                } else {
                    float[] floats = this.values[i - 1];
                    float[] floats2 = this.values[i];
                    float f2 = (f - this.times[i - 1]) / (this.times[i] - this.times[i - 1]);
                    return new float[]{
                        floats[0] + f2 * (floats2[0] - floats[0]), floats[1] + f2 * (floats2[1] - floats[1]), floats[2] + f2 * (floats2[2] - floats[2])
                    };
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Pose(String bone, Channel rotation, Channel position, Channel scale) {
    }
}
