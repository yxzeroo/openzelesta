package zelesta.hud.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class MotionPresets {
    public static final double RESPONSE = 0.34;
    public static final double DAMPING = 0.9;
    public static final double FADE_RESPONSE = 0.28;
    public static final double FADE_DAMPING = 1.0;

    private MotionPresets() {
    }
}
