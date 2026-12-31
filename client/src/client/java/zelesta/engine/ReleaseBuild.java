package zelesta.engine;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ReleaseBuild {
    public static final boolean ENABLED = true;

    private ReleaseBuild() {
    }
}
