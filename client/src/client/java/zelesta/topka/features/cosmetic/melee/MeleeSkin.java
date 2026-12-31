package zelesta.topka.features.cosmetic.melee;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class MeleeSkin implements Cosmetic {
    public static final List<MeleeSkin> ALL = loadAll();
    public final String geometryKey;
    public final List<Variant> variants;
    public final List<String> holyBones;
    public final Identifier texture;
    public final Identifier icon;
    private final String key;
    private final String displayName;

    private MeleeSkin(String key2, String geometryKey, String displayName, List<Variant> variants, List<String> holyBones) {
        this.key = key2;
        this.geometryKey = geometryKey;
        this.displayName = displayName;
        this.variants = variants;
        this.holyBones = holyBones;
        this.texture = CosmeticResources.id("textures/cosmetic/melee/" + key2 + ".png");
        this.icon = CosmeticResources.id("textures/cosmetic/melee/slot/" + key2 + ".png");
    }

    @Override
    public String key() {
        return this.key;
    }

    @Override
    public String displayName() {
        return this.displayName;
    }

    @Override
    public CosmeticSlot slot() {
        return CosmeticSlot.MELEE;
    }

    private static List<MeleeSkin> loadAll() {
        JsonArray jsonArray = JsonParser.parseString(CosmeticResources.read("cosmetic/melee/index.json"))
            .getAsJsonObject()
            .getAsJsonArray("melee");
        List<MeleeSkin> meleeSkins = new ArrayList<>(jsonArray.size());

        for (JsonElement jsonElement : jsonArray) {
            JsonObject json = jsonElement.getAsJsonObject();
            String text = json.get("key").getAsString();
            meleeSkins.add(
                new MeleeSkin(
                    text,
                    json.has("model") ? json.get("model").getAsString() : text,
                    json.has("name") ? json.get("name").getAsString() : text,
                    parseVariants(json),
                    toStringList(json.getAsJsonArray("holyBones"))
                )
            );
        }

        return List.copyOf(meleeSkins);
    }

    private static List<Variant> parseVariants(JsonObject json) {
        JsonArray jsonArray = json.getAsJsonArray("variants");
        if (jsonArray != null && !jsonArray.isEmpty()) {
            List<Variant> datas = new ArrayList<>(jsonArray.size());

            for (JsonElement jsonElement : jsonArray) {
                JsonObject json2 = jsonElement.getAsJsonObject();
                datas.add(
                    new Variant(
                        json2.has("suffix") ? json2.get("suffix").getAsString() : "", toStringList(json2.getAsJsonArray("hidden"))
                    )
                );
            }

            return List.copyOf(datas);
        } else {
            return List.of(Variant.DEFAULT);
        }
    }

    private static List<String> toStringList(JsonArray jsonArray) {
        if (jsonArray == null) {
            return List.of();
        } else {
            List<String> texts = new ArrayList<>(jsonArray.size());

            for (JsonElement jsonElement : jsonArray) {
                texts.add(jsonElement.getAsString());
            }

            return List.copyOf(texts);
        }
    }

    @Environment(EnvType.CLIENT)
    public record Variant(String suffix, List<String> hiddenBones) {
        public static final Variant DEFAULT = new Variant("", List.of());
    }
}
