package zelesta.topka.other.utils.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Glyph {
    public final int id;
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    public final float xOffset;
    public final float yOffset;
    public final float xAdvance;
    public final float u0;
    public final float v0;
    public final float u1;
    public final float v1;

    public Glyph(int id, float x2, float y2, float width, float height, float xOffset, float yOffset, float xAdvance, float f, float f2) {
        this.id = id;
        this.x = x2;
        this.y = y2;
        this.width = width;
        this.height = height;
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        this.xAdvance = xAdvance;
        this.u0 = x2 / f;
        this.v0 = y2 / f2;
        this.u1 = (x2 + width) / f;
        this.v1 = (y2 + height) / f2;
    }
}
