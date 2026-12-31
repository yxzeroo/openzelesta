package zelesta.topka.features.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum CosmeticSlot {
    CAPES("Capes"),
    WINGS("Wings"),
    BACKPACKS("Backpacks"),
    HATS("Hats"),
    SKINS("Skins"),
    MELEE("Melee");

    public final String displayName;

    private CosmeticSlot(String displayName) {
        this.displayName = displayName;
    }
}
