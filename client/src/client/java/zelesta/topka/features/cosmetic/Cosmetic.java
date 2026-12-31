package zelesta.topka.features.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface Cosmetic {
    String key();

    String displayName();

    CosmeticSlot slot();
}
