package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.render.Backdrop;
import zelesta.hud.render.LiquidGlass;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.CornerRadius;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.render.style.Shadow;

@Environment(EnvType.CLIENT)
public final class GlassTabModule extends HudModule {
    public GlassTabModule() {
        super("glass_tab", HudCategory.HUD, false);
    }

    @Override
    public int icon() {
        return 57764;
    }

    public void drawPanel(DrawContext context, float f, float f2, float f3, float f4, boolean flag, boolean flag2) {
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        float f5 = 3.0F;
        float f6 = f - f5;
        float f7 = f2 - (flag ? f5 : 0.0F);
        float f8 = f3 - f + f5 * 2.0F;
        float f9 = f4 - f2 + (flag ? f5 : 0.0F) + (flag2 ? f5 : 0.0F);
        Corners corners = liquidGlass ? Corners.round(8.0F) : Corners.themed(10.0F);
        Corners corners2 = new Corners(
            flag ? corners.topLeft() : CornerRadius.NONE,
            flag ? corners.topRight() : CornerRadius.NONE,
            flag2 ? corners.bottomRight() : CornerRadius.NONE,
            flag2 ? corners.bottomLeft() : CornerRadius.NONE
        );
        if (liquidGlass) {
            float f10 = flag ? 0.0F : 1.0F;
            HudGlass.request(context, f6, f7 - f10, f8, f9 + f10, corners2);
        } else {
            Backdrop.handleEvents();
            GlassStyle glassStyle = Theme.glass().copy();
            glassStyle.tint = Paint.solid(-1609560044);
            if (flag) {
                ShapeBatch.shadow(context, f6, f7 + 2.0F, f8, f9, corners2, new Shadow(1073741824, 8.0F, 0.0F, 0.0F, 2.0F), 1.0F);
            }

            LiquidGlass.renderPreparedDraws(context, f6, f7, f8, f9, corners2, glassStyle, 1.0F);
        }
    }
}
