package zelesta.topka.features.cosmetic.melee;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoParser;

@Environment(EnvType.CLIENT)
public final class MeleeModels {
    private static final Map<String, MeleeModel> MODELS = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<GeoModel>> PREVIEWS = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private MeleeModels() {
    }

    public static MeleeModel get(MeleeSkin meleeSkin) {
        if (meleeSkin == null) {
            return null;
        } else {
            MeleeModel meleeModel = MODELS.get(meleeSkin.geometryKey);
            if (meleeModel == null) {
                preload(meleeSkin);
            }

            return meleeModel;
        }
    }

    public static GeoModel preview(MeleeSkin meleeSkin) {
        CompletableFuture<GeoModel> ifAbsent = PREVIEWS.computeIfAbsent(
            meleeSkin.geometryKey,
            text -> CompletableFuture.<GeoModel>supplyAsync(
                    () -> GeoParser.parse(CosmeticResources.read("cosmetic/melee/" + text + ".geo.json"))
                )
                .exceptionally(throwable -> {
                    CosmeticResources.LOGGER.warn("Failed to load melee preview model {}", text, throwable);
                    return null;
                })
        );
        return ifAbsent.isDone() ? ifAbsent.join() : null;
    }

    public static void preload(MeleeSkin meleeSkin) {
        if (!MODELS.containsKey(meleeSkin.geometryKey) && !FAILED.contains(meleeSkin.geometryKey) && LOADING.add(meleeSkin.geometryKey)) {
            Thread thread = new Thread(() -> load(meleeSkin), "zelesta-melee-loader");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static void load(MeleeSkin meleeSkin) {
        String text = "cosmetic/melee/" + meleeSkin.geometryKey;

        try {
            MODELS.put(
                meleeSkin.geometryKey,
                MeleeModel.bake(GeoParser.parse(CosmeticResources.read(text + ".geo.json")), CosmeticResources.read(text + ".anim.json"))
            );
        } catch (RuntimeException exception) {
            FAILED.add(meleeSkin.geometryKey);
            CosmeticResources.LOGGER.warn("Failed to load melee skin model {}", meleeSkin.geometryKey, exception);
        } finally {
            LOADING.remove(meleeSkin.geometryKey);
        }
    }

    public static void retainOnly(MeleeSkin meleeSkin) {
        MODELS.keySet().removeIf(text -> meleeSkin == null || !text.equals(meleeSkin.geometryKey));
    }
}
