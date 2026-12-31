package zelesta.topka.features.cosmetic.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;

@Environment(EnvType.CLIENT)
public final class SkinClips {
    private static final String[] AMBIENT_KEYWORDS = new String[]{"idle", "drone"};
    private static final String[][] STATE_KEYWORDS = new String[][]{
        {"crouch", "sneak"},
        {"glid", "elytra"},
        {"swim"},
        {"falling", "jumpdown", "jumpingdown", "fallling"},
        {"jumpup", "jumpingup"},
        {"sprint", "running"},
        {"walkback", "walkingback"},
        {"walk", "walking"}
    };
    private final Set<String> autoplayNames = new HashSet<>();
    private final List<Blink> ambient = new ArrayList<>();
    private final Map<SkinState, Blink> stateClips = new EnumMap<>(SkinState.class);
    private final Map<SkinState, Integer> stateScores = new EnumMap<>(SkinState.class);
    private Blink blink;
    private int blinkScore;

    private SkinClips() {
    }

    public static SkinClips parse(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        if (!json.has("clips")) {
            return null;
        } else {
            SkinClips skinClips = new SkinClips();
            if (json.has("autoplay") && json.get("autoplay").isJsonArray()) {
                for (JsonElement jsonElement : json.getAsJsonArray("autoplay")) {
                    skinClips.autoplayNames.add(jsonElement.getAsString());
                }
            }

            for (Entry<String, JsonElement> entry : json.getAsJsonObject("clips").entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    Blink blink = Blink.parse(entry.getKey(), entry.getValue().getAsJsonObject());
                    if (blink != null) {
                        skinClips.classify(blink);
                    }
                }
            }

            return skinClips.ambient.isEmpty() && skinClips.blink == null && skinClips.stateClips.isEmpty() ? null : skinClips;
        }
    }

    public List<Blink> ambient() {
        return this.ambient;
    }

    public Blink blink() {
        return this.blink;
    }

    public Blink forState(SkinState skinState) {
        return this.stateClips.get(skinState);
    }

    private void classify(Blink blink) {
        if (this.autoplayNames.contains(blink.name)) {
            this.ambient.add(blink);
        } else {
            String name = blink.name.toLowerCase(Locale.ROOT);
            int blinkScore = matchScore(name, "blink");
            if (blinkScore > 0) {
                if (blinkScore > this.blinkScore) {
                    this.blink = blink;
                    this.blinkScore = blinkScore;
                }
            } else {
                SkinState[] skinStates = SkinState.values();

                for (int j = 0; j < STATE_KEYWORDS.length; j++) {
                    int i2 = 0;

                    for (int k = 0; k < STATE_KEYWORDS[j].length; k++) {
                        int i3 = matchScore(name, STATE_KEYWORDS[j][k]);
                        i2 = Math.max(i2, i3 == 0 ? 0 : i3 * 10 - k);
                    }

                    if (i2 > 0) {
                        if (i2 > this.stateScores.getOrDefault(skinStates[j], 0)) {
                            this.stateClips.put(skinStates[j], blink);
                            this.stateScores.put(skinStates[j], i2);
                        }

                        return;
                    }
                }

                if (this.autoplayNames.isEmpty() && blink.looping) {
                    for (String text2 : AMBIENT_KEYWORDS) {
                        if (name.contains(text2)) {
                            this.ambient.add(blink);
                            return;
                        }
                    }

                    if (isIdleName(name)) {
                        this.ambient.add(blink);
                    }
                }
            }
        }
    }

    private static int matchScore(String text, String text2) {
        if (text.equals(text2)) {
            return 3;
        } else if (text.startsWith(text2)) {
            return 2;
        } else {
            return text.contains(text2) ? 1 : 0;
        }
    }

    private static boolean isIdleName(String text) {
        if (text.length() >= 2 && text.charAt(0) == 'i') {
            char c = text.charAt(1);
            return c == '_' || c >= '0' && c <= '9';
        } else {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class Blink {
        public final String name;
        public final boolean looping;
        public final float length;
        private final Map<String, float[][][]> boneTracks;

        private Blink(String name, boolean looping, float length2, Map<String, float[][][]> boneTracks) {
            this.name = name;
            this.looping = looping;
            this.length = length2;
            this.boneTracks = boneTracks;
        }

        static Blink parse(String name, JsonObject json) {
            boolean looping = json.has("loop") && "loop".equals(json.get("loop").getAsString());
            float f = json.has("length") ? json.get("length").getAsFloat() : 0.0F;
            if (!(f < 0.05F) && json.has("bones") && json.get("bones").isJsonObject()) {
                Map<String, float[][][]> boneTracks = new HashMap<>();

                for (Entry<String, JsonElement> entry : json.getAsJsonObject("bones").entrySet()) {
                    if (entry.getValue().isJsonObject()) {
                        JsonObject json2 = entry.getValue().getAsJsonObject();
                        float[][] floats = parseTrack(json2, "rotation");
                        float[][] floats2 = parseTrack(json2, "position");
                        float[][] floats3 = parseTrack(json2, "scale");
                        if (floats != null || floats2 != null || floats3 != null) {
                            boneTracks.put(entry.getKey(), new float[][][]{floats, floats2, floats3});
                        }
                    }
                }

                return boneTracks.isEmpty() ? null : new Blink(name, looping, f, boneTracks);
            } else {
                return null;
            }
        }

        private static float[][] parseTrack(JsonObject json, String text) {
            if (json.has(text) && json.get(text).isJsonArray()) {
                JsonArray jsonArray = json.getAsJsonArray(text);
                if (jsonArray.isEmpty()) {
                    return null;
                } else {
                    float[][] floats = new float[jsonArray.size()][4];

                    for (int i = 0; i < jsonArray.size(); i++) {
                        JsonArray jsonArray2 = jsonArray.get(i).getAsJsonArray();

                        for (int j = 0; j < 4; j++) {
                            floats[i][j] = jsonArray2.size() > j ? jsonArray2.get(j).getAsFloat() : 0.0F;
                        }
                    }

                    return floats;
                }
            } else {
                return null;
            }
        }

        public float time(float f) {
            return this.looping ? f % this.length : Math.min(f, this.length);
        }

        public void apply(GeoModel geoModel, float f, float[] floats, float f2) {
            for (Entry<String, float[][][]> entry : this.boneTracks.entrySet()) {
                GeoBone geoBone = geoModel.bone(entry.getKey());
                if (geoBone != null) {
                    float[][][] floats2 = entry.getValue();
                    if (floats2[0] != null) {
                        sampleTrack(floats2[0], f, floats);
                        geoBone.rotX = geoBone.rotX - (float)Math.toRadians(floats[0]) * f2;
                        geoBone.rotY = geoBone.rotY - (float)Math.toRadians(floats[1]) * f2;
                        geoBone.rotZ = geoBone.rotZ + (float)Math.toRadians(floats[2]) * f2;
                    }

                    if (floats2[1] != null) {
                        sampleTrack(floats2[1], f, floats);
                        geoBone.offsetX = geoBone.offsetX + floats[0] * f2;
                        geoBone.offsetY = geoBone.offsetY + floats[1] * f2;
                        geoBone.offsetZ = geoBone.offsetZ + floats[2] * f2;
                    }

                    if (floats2[2] != null) {
                        sampleTrack(floats2[2], f, floats);
                        geoBone.scaleX = geoBone.scaleX * (1.0F + (floats[0] - 1.0F) * f2);
                        geoBone.scaleY = geoBone.scaleY * (1.0F + (floats[1] - 1.0F) * f2);
                        geoBone.scaleZ = geoBone.scaleZ * (1.0F + (floats[2] - 1.0F) * f2);
                    }
                }
            }
        }

        private static void sampleTrack(float[][] floats, float f, float[] floats2) {
            int i = floats.length - 1;
            if (f <= floats[0][0]) {
                copyKeyValue(floats[0], floats2);
            } else if (f >= floats[i][0]) {
                copyKeyValue(floats[i], floats2);
            } else {
                int i2 = 0;

                while (i2 < i && floats[i2 + 1][0] < f) {
                    i2++;
                }

                float[] floats3 = floats[i2];
                float[] floats4 = floats[i2 + 1];
                float f2 = floats4[0] - floats3[0];
                float f3 = f2 <= 0.0F ? 0.0F : (f - floats3[0]) / f2;
                floats2[0] = floats3[1] + (floats4[1] - floats3[1]) * f3;
                floats2[1] = floats3[2] + (floats4[2] - floats3[2]) * f3;
                floats2[2] = floats3[3] + (floats4[3] - floats3[3]) * f3;
            }
        }

        private static void copyKeyValue(float[] floats, float[] floats2) {
            floats2[0] = floats[1];
            floats2[1] = floats[2];
            floats2[2] = floats[3];
        }
    }
}
