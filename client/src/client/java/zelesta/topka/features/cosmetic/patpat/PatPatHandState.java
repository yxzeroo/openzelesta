package zelesta.topka.features.cosmetic.patpat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface PatPatHandState {
    int zelesta$getPatEntityId();

    void zelesta$setPatEntityId(int i);
}
