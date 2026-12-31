package zelesta.topka.features.cosmetic.hat;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.AnimatedStrip;
import zelesta.topka.features.cosmetic.AttachedModel;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class HatCosmetic implements Cosmetic {
    private static final float FLOAT_0_53125 = 0.53125F;
    private static final float FLOAT_0_0 = 0.0F;
    public static final List<HatCosmetic> ALL = List.of(
        new HatCosmetic("black_cat", "Black Cat", "black_cat", 0.53125F),
        new HatCosmetic("santa_hat", "Santa Hat", "santa_hat", 0.53125F),
        new HatCosmetic("arcteryx_black", "Arc'teryx Black", "arcteryx", 0.0F),
        new HatCosmetic("arcteryx_white", "Arc'teryx White", "arcteryx", 0.0F),
        new HatCosmetic("corteiz_black", "Corteiz Black", "corteiz", 0.0F),
        new HatCosmetic("corteiz_white", "Corteiz White", "corteiz", 0.0F),
        new HatCosmetic("cp_company_black", "CP Company Black", "cp_company", 0.0F),
        new HatCosmetic("cp_company_white", "CP Company White", "cp_company", 0.0F)
    );
    private final String key;
    private final String displayName;
    public final AttachedModel model;

    private HatCosmetic(String key2, String displayName, String text, float offsetY) {
        this.key = key2;
        this.displayName = displayName;
        this.model = new AttachedModel(
            "cosmetic/hats/" + text + ".geo.json",
            null,
            null,
            CosmeticResources.id("textures/cosmetic/hats/" + key2 + ".png"),
            AnimatedStrip.STATIC,
            1.0F,
            0.0F,
            offsetY,
            0.0F,
            0.0F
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
        return CosmeticSlot.HATS;
    }
}
