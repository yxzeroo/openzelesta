package zelesta.hud.render.style;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public record Shadow(int getColor, float blur, float getSpread, float x, float y) {
    public static final Shadow NONE = new Shadow(0, 0.0F, 0.0F, 0.0F, 0.0F);

    public static Shadow soft(int getColor, float blur, float y2) {
        return new Shadow(getColor, blur, 0.0F, 0.0F, y2);
    }

    public static Shadow glow(int getColor, float blur, float getSpread) {
        return new Shadow(getColor, blur, getSpread, 0.0F, 0.0F);
    }

    public boolean visible() {
        return ArgbUtil.getAlpha(this.getColor) > 0 && (this.blur > 0.0F || this.getSpread != 0.0F);
    }
}
