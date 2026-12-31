package zelesta.hud.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum Anchor {
    TOP_LEFT(0.0F, 0.0F),
    TOP(0.5F, 0.0F),
    TOP_RIGHT(1.0F, 0.0F),
    DIAGONAL(0.0F, 0.5F),
    CENTER(0.5F, 0.5F),
    RIGHT(1.0F, 0.5F),
    BOTTOM_LEFT(0.0F, 1.0F),
    BOTTOM(0.5F, 1.0F),
    BOTTOM_RIGHT(1.0F, 1.0F);

    private final float fx;
    private final float fy;

    private Anchor(float fx, float fy) {
        this.fx = fx;
        this.fy = fy;
    }

    public float fx() {
        return this.fx;
    }

    public float fy() {
        return this.fy;
    }

    public static Anchor nearest(float f, float f2, float f3, float f4) {
        int i = f < f3 / 3.0F ? 0 : (f > f3 * 2.0F / 3.0F ? 2 : 1);
        int i2 = f2 < f4 / 3.0F ? 0 : (f2 > f4 * 2.0F / 3.0F ? 2 : 1);
        return values()[i2 * 3 + i];
    }
}
