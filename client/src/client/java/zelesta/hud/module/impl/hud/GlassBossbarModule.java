package zelesta.hud.module.impl.hud;

import java.util.Collection;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar.Color;
import net.minecraft.text.Text;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.render.Backdrop;
import zelesta.hud.render.LiquidGlass;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.render.style.Shadow;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class GlassBossbarModule extends HudModule {
    private static final float BAR_WIDTH = 182.0F;
    private static final float NAME_FONT_SIZE = 10.5F;

    public GlassBossbarModule() {
        super("glass_bossbar", HudCategory.HUD, false);
    }

    @Override
    public int icon() {
        return 58421;
    }

    public void render(DrawContext context, Collection<ClientBossBar> clientBossBars) {
        if (!clientBossBars.isEmpty()) {
            boolean liquidGlass = ZelestaHud.isLiquidGlass();
            GlassStyle glassStyle = null;
            if (!liquidGlass) {
                Backdrop.handleEvents();
                glassStyle = Theme.glass().copy();
                glassStyle.tint = Paint.solid(-1810886636);
            }

            float f = context.getScaledWindowWidth() / 2.0F;
            float f2 = 6.0F;
            if (HudModules.island() != null) {
                f2 = Math.max(f2, HudModules.island().reservedTop(context.getScaledWindowWidth()) + 5.0F);
            }

            for (ClientBossBar clientBossBar : clientBossBars) {
                float f3 = f - 91.0F;
                float f4 = f3 - 6.0F;
                float f5 = 194.0F;
                float f6 = 22.0F;
                if (liquidGlass) {
                    HudGlass.request(context, f4, f2, f5, f6, Corners.round(8.0F));
                } else {
                    Corners corners = Corners.themed(10.0F);
                    ShapeBatch.shadow(context, f4, f2 + 2.0F, f5, f6, corners, new Shadow(1073741824, 8.0F, 0.0F, 0.0F, 2.0F), 1.0F);
                    LiquidGlass.renderPreparedDraws(context, f4, f2, f5, f6, corners, glassStyle, 1.0F);
                }

                Text name = clientBossBar.getName();
                ZelestaHud.styledText(
                    context, name, f - ZelestaHud.styledText(null, name, 0.0F, 0.0F, NAME_FONT_SIZE, -1) / 2.0F, f2 + 7.5F, NAME_FONT_SIZE, -1
                );
                float f7 = f2 + 14.0F;
                float f8 = 3.5F;
                int barColor2 = barColor(clientBossBar.getColor());
                ShapeBatch.fill(
                    context, f3, f7, BAR_WIDTH, f8, Corners.round(f8 / 2.0F), 822083583, 822083583, 822083583, 822083583, 1.0F
                );
                float f9 = BAR_WIDTH * Math.clamp(clientBossBar.getPercent(), 0.0F, 1.0F);
                if (f9 > 0.5F) {
                    ShapeBatch.fill(
                        context,
                        f3,
                        f7,
                        Math.max(f9, f8),
                        f8,
                        Corners.round(f8 / 2.0F),
                        Paint.linear(0.0F, ArgbUtil.lerp(barColor2, -16777216, 0.15F), ArgbUtil.lerp(barColor2, -1, 0.25F)),
                        1.0F
                    );
                }
                byte b = switch (clientBossBar.getStyle()) {
                    case NOTCHED_6 -> 6;
                    case NOTCHED_10 -> 10;
                    case NOTCHED_12 -> 12;
                    case NOTCHED_20 -> 20;
                    default -> 0;
                };

                for (int j = 1; j < b; j++) {
                    float f10 = f3 + BAR_WIDTH * j / b;
                    ShapeBatch.fill(
                        context,
                        f10 - 0.4F,
                        f7 - 0.5F,
                        0.8F,
                        f8 + 1.0F,
                        Corners.NONE,
                        -1879048192,
                        -1879048192,
                        -1879048192,
                        -1879048192,
                        1.0F
                    );
                }

                f2 += f6 + 4.0F;
                if (f2 >= context.getScaledWindowHeight() / 3.0F) {
                    break;
                }
            }
        }
    }

    private static int barColor(Color color) {
        return switch (color) {
            case PINK -> -36939;
            case BLUE -> -16087809;
            case RED -> Theme.danger;
            case GREEN -> Theme.positive;
            case YELLOW -> -10742;
            case PURPLE -> -4236558;
            case WHITE -> -1710614;
        };
    }
}
