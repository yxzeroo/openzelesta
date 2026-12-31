package zelesta.topka.features.cosmetic.backpack;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.AnimatedStrip;
import zelesta.topka.features.cosmetic.AttachedModel;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class BackpackCosmetic implements Cosmetic {
    private static final String MAGIC_CUBE_ANIMATION = "{\"animation\":{\"loop\":true,\"animation_length\":2.0,\"bones\":{\"MagicCube\":{\"rotation\":{\"0.0\":[0,0,0],\"1.0\":[0,180,0],\"2.0\":[0,360,0]},\"position\":{\"0.0\":[0,0,0],\"1.0\":[0,0.425,0],\"2.0\":[0,0,0]}}}}}";
    public static final List<BackpackCosmetic> ALL = List.of(
        new BackpackCosmetic("hermes", "Hermes", 0.0F, null),
        new BackpackCosmetic("lui_vuitton", "Lui Vuitton", 0.0F, null),
        new BackpackCosmetic("gucci", "Gucci", 0.0F, null),
        new BackpackCosmetic("nike", "Nike", 0.0F, null),
        new BackpackCosmetic("adidas", "Adidas", 0.0F, null),
        new BackpackCosmetic("labubu", "Labubu", 0.0F, null),
        new BackpackCosmetic("snoopy", "Snoopy", 0.0F, null),
        new BackpackCosmetic(
            "mage_staff",
            "Mage Staff",
            180.0F,
            () -> MAGIC_CUBE_ANIMATION
        )
    );
    private final String key;
    private final String displayName;
    public final AttachedModel model;

    private BackpackCosmetic(String key2, String displayName, float rotationY, Supplier<String> animationSource) {
        this.key = key2;
        this.displayName = displayName;
        this.model = new AttachedModel(
            "cosmetic/backpacks/" + key2 + ".geo.json",
            animationSource,
            null,
            CosmeticResources.id("textures/cosmetic/backpacks/" + key2 + ".png"),
            AnimatedStrip.STATIC,
            1.0F,
            0.0F,
            -0.15F,
            0.0F,
            rotationY
        );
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
        return CosmeticSlot.BACKPACKS;
    }
}
