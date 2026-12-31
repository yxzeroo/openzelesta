package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import zelesta.hud.animation.Spring;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.hud.ZelestaHud;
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
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
public final class GlassHotbarModule extends HudModule {
    private static final float SLOT_WIDTH = 20.0F;
    private static final float XP_BAR_HEIGHT = 2.5F;
    private static final float XP_BAR_GAP = 2.0F;
    private static final int XP_TRACK_COLOR = 1711276032;
    private static final int INT_NEG_12394377 = -12394377;
    private final BooleanSetting stretch = this.add(new BooleanSetting("stretch", true));
    private final BooleanSetting accent = this.add(new BooleanSetting("accent", true));
    private final Spring selectionSpring = new Spring(0.0, 0.26, 0.74);
    private boolean selectionInitialized;

    public GlassHotbarModule() {
        super("glass_hotbar", HudCategory.HUD, false);
    }

    @Override
    public int icon() {
        return 58412;
    }

    public void renderBackground(DrawContext context, PlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!client.options.hudHidden) {
            boolean liquidGlass = ZelestaHud.isLiquidGlass();
            float f = context.getScaledWindowWidth() / 2.0F;
            float f2 = context.getScaledWindowHeight() - 22;
            float f3 = f - 91.0F;
            float f4 = 182.0F;
            float f5 = 22.0F;
            ItemStack offHandStack = player.getOffHandStack();
            float f6 = player.getMainArm().getOpposite() == Arm.LEFT ? f3 - 29.0F : f3 + f4 + 7.0F;
            Corners corners = Corners.themed(10.0F);
            if (liquidGlass) {
                Corners corners2 = Corners.round(8.0F);
                HudGlass.request(context, f3, f2, f4, f5, corners2);
                if (!offHandStack.isEmpty()) {
                    HudGlass.request(context, f6, f2, 22.0F, f5, corners2);
                }
            } else {
                Backdrop.handleEvents();
                GlassStyle glassStyle = Theme.glass().copy();
                glassStyle.bevel = 7.0F;
                Shadow shadow = new Shadow(1342177280, 7.0F, 0.0F, 0.0F, 2.0F);
                ShapeBatch.shadow(context, f3, f2 + 1.5F, f4, f5, corners, shadow, 1.0F);
                LiquidGlass.renderPreparedDraws(context, f3, f2, f4, f5, corners, glassStyle, 1.0F);
                if (!offHandStack.isEmpty()) {
                    ShapeBatch.shadow(context, f6, f2 + 1.5F, 22.0F, f5, corners, shadow, 1.0F);
                    LiquidGlass.renderPreparedDraws(context, f6, f2, 22.0F, f5, corners, glassStyle, 1.0F);
                }
            }

            if (!Removals.hides("Experience bar") && client.interactionManager != null && client.interactionManager.hasExperienceBar()) {
                float f7 = f2 - 2.0F - 2.5F;
                float f8 = f4 - 4.0F;
                ShapeBatch.fill(context, f3 + 2.0F, f7, f8, 2.5F, Corners.round(1.25F), Paint.solid(XP_TRACK_COLOR), 1.0F);
                float f9 = f8 * Math.clamp(player.experienceProgress, 0.0F, 1.0F);
                if (f9 > 0.0F) {
                    ShapeBatch.fill(context, f3 + 2.0F, f7, f9, 2.5F, Corners.round(1.25F), Paint.solid(-12394377), 1.0F);
                }
            }

            int selectedSlot = player.getInventory().getSelectedSlot();
            if (!this.selectionInitialized) {
                this.selectionSpring.snap(selectedSlot);
                this.selectionInitialized = true;
            }

            float floatValue = this.selectionSpring.setOwner(selectedSlot).getFloat();
            float f10 = this.stretch.isOn() ? Math.min(8.0F, (float)Math.abs(this.selectionSpring.velocity()) * 0.9F) : 0.0F;
            float f11 = 20.0F + f10;
            float f12 = 20.0F - f10 * 0.25F;
            float f13 = f3 + 1.0F + floatValue * 20.0F + (20.0F - f11) / 2.0F;
            float f14 = f2 + 1.0F + (20.0F - f12) / 2.0F;
            int accent = Theme.accent();
            Paint tint = Paint.solid(this.accent.isOn() ? ArgbUtil.withAlpha(accent, 80) : 822083583);
            if (liquidGlass) {
                ShapeBatch.fill(context, f13, f14, f11, f12, Corners.themed(8.0F), tint, 1.0F);
            } else {
                GlassStyle lens = GlassStyle.lens();
                lens.refraction = 5.0F;
                lens.magnify = 1.12F;
                lens.tint = tint;
                LiquidGlass.shapes()
                    .add(f13, f14, f11, f12, Corners.themed(8.0F))
                    .refreshBackdrop()
                    .renderPreparedDraws(context, lens, 0.0F, 1.0F);
            }

            ShapeBatch.border(
                context,
                f13,
                f14,
                f11,
                f12,
                Corners.themed(8.0F),
                1.0F,
                this.accent.isOn() ? ArgbUtil.lerp(accent, -1, 0.3F) : -1325400065,
                1.0F
            );
        }
    }
}
