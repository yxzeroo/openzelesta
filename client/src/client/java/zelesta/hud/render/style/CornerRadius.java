package zelesta.hud.render.style;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record CornerRadius(float radius, float shapeArabic) {
    public static final float BEVEL = 1.0F;
    public static final float ROUND = 2.0F;
    public static final float SQUIRCLE = 4.0F;
    public static final float SHARP = 64.0F;
    public static final float SCOOP = -1.0F;
    public static final CornerRadius NONE = new CornerRadius(0.0F, 2.0F);

    public static CornerRadius round(float radius) {
        return new CornerRadius(radius, 2.0F);
    }

    public static CornerRadius squircle(float radius) {
        return new CornerRadius(radius, SQUIRCLE);
    }

    public static CornerRadius bevel(float radius) {
        return new CornerRadius(radius, 1.0F);
    }

    public static CornerRadius scoop(float radius) {
        return new CornerRadius(radius, -1.0F);
    }

    public CornerRadius scaled(float f) {
        return new CornerRadius(this.radius * f, this.shapeArabic);
    }
}
