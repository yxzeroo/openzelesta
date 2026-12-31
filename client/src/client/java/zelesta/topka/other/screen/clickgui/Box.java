package zelesta.topka.other.screen.clickgui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record Box(float x, float y, float w, float h) {
    public float right() {
        return this.x + this.w;
    }

    public float bottom() {
        return this.y + this.h;
    }

    public float cx() {
        return this.x + this.w / 2.0F;
    }

    public float cy() {
        return this.y + this.h / 2.0F;
    }

    public boolean contains(float f, float f2) {
        return f >= this.x && f < this.right() && f2 >= this.y && f2 < this.bottom();
    }

    public Box inset(float f, float f2) {
        return new Box(this.x + f, this.y + f2, this.w - 2.0F * f, this.h - 2.0F * f2);
    }
}
