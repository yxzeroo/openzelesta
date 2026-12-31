package zelesta.hud.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum FontWeight {
    REGULAR,
    MEDIUM,
    SEMIBOLD,
    BOLD,
    DISPLAY,
    DISPLAY_BOLD,
    DISPLAY_BLACK;

    boolean display() {
        return this == DISPLAY || this == DISPLAY_BOLD || this == DISPLAY_BLACK;
    }
}
