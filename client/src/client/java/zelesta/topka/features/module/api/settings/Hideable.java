package zelesta.topka.features.module.api.settings;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface Hideable {
    Setting<?> setVisible(Supplier<Boolean> visible);
}
