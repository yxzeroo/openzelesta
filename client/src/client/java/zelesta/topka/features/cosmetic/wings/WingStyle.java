package zelesta.topka.features.cosmetic.wings;

import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import zelesta.topka.features.cosmetic.model.GeoModel;

@Environment(EnvType.CLIENT)
public enum WingStyle {
    DRACONIC("dragon", 1.0F, 0.45F, 0.0F, FlapAnimations::dragon),
    ANGELIC("angel", 1.0F, 0.45F, 0.0F, FlapAnimations::angel),
    DEMONIC("demon", 1.0F, 0.45F, 0.0F, FlapAnimations::demon),
    PULSE("pulse", 1.0F, -1.2F, 0.0F, null),
    DARK("dark", 0.9F, -1.05F, 0.05F, null),
    GHOUL("ghoul", 0.6F, -0.65F, 0.0F, null),
    ROCKER("rocker", 0.9F, -1.05F, 0.0F, null),
    WOTA("wota", 0.9F, -1.05F, 0.0F, null),
    TRIDENT("trident", 0.9F, -1.05F, 0.2F, null),
    EASTER("easter", 0.9F, -1.05F, 0.0F, null),
    BLUE_DRAGON("blue_dragon", 0.9F, -1.05F, 0.0F, null),
    SPIDER("spider", 1.0F, 0.0F, 0.0F, null),
    VULCANO("vulcano", 1.0F, 0.0F, 0.0F, null);

    public final String geometry;
    public final float scale;
    public final float offsetY;
    public final float offsetZ;
    public final BiConsumer<GeoModel, AbstractClientPlayerEntity> procedural;

    private WingStyle(String geometry, float scale, float offsetY, float offsetZ, BiConsumer<GeoModel, AbstractClientPlayerEntity> procedural) {
        this.geometry = geometry;
        this.scale = scale;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.procedural = procedural;
    }
}
