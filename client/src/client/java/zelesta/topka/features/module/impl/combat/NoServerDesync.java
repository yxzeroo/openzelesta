package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Server Desync",
    desc = "Blocks server rotations",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class NoServerDesync extends Module {
    public static NoServerDesync get() {
        return Instance.get(NoServerDesync.class);
    }
}
