package zelesta.hud.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface Attachable {
    int dockIcon();

    String dockText(HudContext hudContext);
}
