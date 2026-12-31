package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface MenuOptionHolder {
    MenuOptionLayout zelesta$menuLayout();
}
