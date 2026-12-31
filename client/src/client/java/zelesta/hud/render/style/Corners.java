package zelesta.hud.render.style;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.render.Theme;

@Environment(EnvType.CLIENT)
public record Corners(CornerRadius topLeft, CornerRadius topRight, CornerRadius bottomRight, CornerRadius bottomLeft) {
    public static final Corners NONE = getAll(CornerRadius.NONE);

    public static Corners getAll(CornerRadius topLeft) {
        return new Corners(topLeft, topLeft, topLeft, topLeft);
    }

    public static Corners round(float radius) {
        return getAll(CornerRadius.round(radius));
    }

    public static Corners themed(float f) {
        return getAll(new CornerRadius(f * Theme.cornerScale, Theme.cornerShape));
    }

    public Corners scaled(float f) {
        return new Corners(
            this.topLeft.scaled(f), this.topRight.scaled(f), this.bottomRight.scaled(f), this.bottomLeft.scaled(f)
        );
    }

    public void writeRadii(float[] floats, int i) {
        floats[i] = this.topLeft.radius();
        floats[i + 1] = this.topRight.radius();
        floats[i + 2] = this.bottomRight.radius();
        floats[i + 3] = this.bottomLeft.radius();
    }

    public void writeShapes(float[] floats, int i) {
        floats[i] = this.topLeft.shapeArabic();
        floats[i + 1] = this.topRight.shapeArabic();
        floats[i + 2] = this.bottomRight.shapeArabic();
        floats[i + 3] = this.bottomLeft.shapeArabic();
    }
}
