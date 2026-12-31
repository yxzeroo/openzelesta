package zelesta.hud.module.impl.visual;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.render.Backdrop;
import zelesta.hud.render.LiquidGlass;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.render.style.Shadow;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class GlassTooltips extends HudModule {
    private final BooleanSetting accentLine = this.add(new BooleanSetting("accent_line", true));

    public GlassTooltips() {
        super("glass_tooltips", HudCategory.VISUALS, false);
    }

    @Override
    public int icon() {
        return 58741;
    }

    public void renderBackground(DrawContext context, int i, int i2, int i3, int i4, int i5) {
        Backdrop.handleEvents();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0.0F, 0.0F);
        float f = i - 4;
        float f2 = i2 - 4;
        float f3 = i3 + 8;
        float f4 = i4 + 8;
        Corners corners = Corners.themed(7.0F);
        GlassStyle glassStyle = Theme.glass().copy();
        glassStyle.tint = Paint.solid(-938471402);
        glassStyle.refraction = 4.0F;
        glassStyle.bevel = 5.0F;
        ShapeBatch.shadow(context, f, f2 + 2.0F, f3, f4, corners, new Shadow(1610612736, 8.0F, 0.0F, 0.0F, 3.0F), 1.0F);
        LiquidGlass.renderPreparedDraws(context, f, f2, f3, f4, corners, glassStyle, 1.0F);
        if (this.accentLine.isOn()) {
            int accent = Theme.accent();
            ShapeBatch.border(
                context,
                f,
                f2,
                f3,
                f4,
                corners,
                0.8F,
                Paint.linear(90.0F, ArgbUtil.withAlpha(accent, 192), ArgbUtil.withAlpha(Theme.accent2(), 64)),
                1.0F
            );
        }

        context.getMatrices().popMatrix();
    }
}
