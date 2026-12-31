package zelesta.hud.module.impl.visual;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import zelesta.hud.animation.Spring;
import zelesta.hud.hud.TargetTracker;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.style.Corners;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.ColorSetting;
import zelesta.hud.setting.NumberSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class Crosshair extends HudModule {
    private static final long HIT_MARKER_MILLIS = 320L;
    private final ChoiceSetting<Type> style = this.add(new ChoiceSetting<>("style", Type.CROSS_DOT));
    private final ColorSetting color = this.add(new ColorSetting("color", -1, true));
    private final BooleanSetting outline = this.add(new BooleanSetting("outline", true));
    private final NumberSetting length = this.add(new NumberSetting("length", 4.0, 1.0, 12.0, 0.5, "zelesta.unit.pixels"));
    private final NumberSetting gap = this.add(new NumberSetting("gap", 2.5, 0.0, 10.0, 0.5, "zelesta.unit.pixels"));
    private final NumberSetting thickness = this.add(new NumberSetting("thickness", 1.0, 0.5, 3.0, 0.25, "zelesta.unit.pixels"));
    private final BooleanSetting dynamic = this.add(new BooleanSetting("dynamic", true));
    private final BooleanSetting hitMarker = this.add(new BooleanSetting("hit_marker", true));
    private final ColorSetting hitColor = this.add(new ColorSetting("hit_color", -47814, false));
    private final Spring gapSpring = new Spring(0.0, 0.18, 0.8);

    public Crosshair() {
        super("crosshair", HudCategory.VISUALS, false);
        this.hitColor.visibleWhen(this.hitMarker::isOn);
    }

    @Override
    public int icon() {
        return 57516;
    }

    public void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen == null) {
            ClientPlayerEntity player = client.player;
            float f = context.getScaledWindowWidth() / 2.0F;
            float f2 = context.getScaledWindowHeight() / 2.0F;
            float owner = 0.0F;
            if (this.dynamic.isOn() && player != null) {
                double horizontalLength = player.getVelocity().horizontalLength();
                owner = (float)Math.min(4.0, horizontalLength * 12.0)
                    + (player.isOnGround() ? 0.0F : 1.5F)
                    + (1.0F - player.getAttackCooldownProgress(0.0F)) * 2.5F;
            }

            float f4 = this.gap.floatValue() + Math.max(0.0F, this.gapSpring.setOwner(owner).getFloat());
            int color = this.color.getColor();
            float floatValue = this.thickness.floatValue();
            float floatValue2 = this.length.floatValue();
            switch (this.style.get()) {
                case CROSS:
                case CROSS_DOT:
                case T_SHAPE:
                    if (this.style.get() != Type.T_SHAPE) {
                        this.drawBar(context, f - floatValue / 2.0F, f2 - f4 - floatValue2, floatValue, floatValue2, color);
                    }

                    this.drawBar(context, f - floatValue / 2.0F, f2 + f4, floatValue, floatValue2, color);
                    this.drawBar(context, f - f4 - floatValue2, f2 - floatValue / 2.0F, floatValue2, floatValue, color);
                    this.drawBar(context, f + f4, f2 - floatValue / 2.0F, floatValue2, floatValue, color);
                    if (this.style.get() == Type.CROSS_DOT) {
                        this.drawDot(context, f, f2, floatValue * 0.9F + 0.4F, color);
                    }
                    break;
                case DOT:
                    this.drawDot(context, f, f2, Math.max(1.2F, floatValue * 1.4F), color);
                    break;
                case CIRCLE:
                    float f5 = f4 + floatValue2 * 0.6F;
                    if (this.outline.isOn()) {
                        ShapeBatch.border(
                            context,
                            f - f5 - 0.5F,
                            f2 - f5 - 0.5F,
                            f5 * 2.0F + 1.0F,
                            f5 * 2.0F + 1.0F,
                            Corners.round(f5 + 0.5F),
                            floatValue + 1.0F,
                            -1879048192,
                            1.0F
                        );
                    }

                    ShapeBatch.border(context, f - f5, f2 - f5, f5 * 2.0F, f5 * 2.0F, Corners.round(f5), floatValue, color, 1.0F);
                    this.drawDot(context, f, f2, floatValue * 0.8F, color);
            }

            long l = System.currentTimeMillis() - TargetTracker.lastAttackMillis();
            if (this.hitMarker.isOn() && l < HIT_MARKER_MILLIS) {
                float f6 = (float)l / 320.0F;
                float f7 = 1.0F - f6 * f6;
                float f8 = f4 + 2.0F + f6 * 3.0F;
                float f9 = 3.2F;
                int i = ArgbUtil.fade(this.hitColor.getColor(), f7);
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(f, f2);

                for (int j = 0; j < 4; j++) {
                    context.getMatrices().pushMatrix();
                    context.getMatrices().rotate((float)Math.toRadians(45 + 90 * j));
                    this.drawBar(context, f8, -0.6F, f9, 1.2F, i);
                    context.getMatrices().popMatrix();
                }

                context.getMatrices().popMatrix();
            }
        }
    }

    private void drawBar(DrawContext context, float f, float f2, float f3, float f4, int i) {
        if (this.outline.isOn()) {
            ShapeBatch.fill(
                context,
                f - 0.5F,
                f2 - 0.5F,
                f3 + 1.0F,
                f4 + 1.0F,
                Corners.round(0.5F),
                -1879048192,
                -1879048192,
                -1879048192,
                -1879048192,
                ArgbUtil.getAlpha(i) / 255.0F
            );
        }

        ShapeBatch.fill(context, f, f2, f3, f4, Corners.NONE, i, i, i, i, 1.0F);
    }

    private void drawDot(DrawContext context, float f, float f2, float f3, int i) {
        float f4 = f3 / 2.0F;
        if (this.outline.isOn()) {
            ShapeBatch.fill(
                context,
                f - f4 - 0.5F,
                f2 - f4 - 0.5F,
                f3 + 1.0F,
                f3 + 1.0F,
                Corners.round(f4 + 0.5F),
                -1879048192,
                -1879048192,
                -1879048192,
                -1879048192,
                ArgbUtil.getAlpha(i) / 255.0F
            );
        }

        ShapeBatch.fill(context, f - f4, f2 - f4, f3, f3, Corners.round(f4), i, i, i, i, 1.0F);
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        CROSS,
        CROSS_DOT,
        DOT,
        CIRCLE,
        T_SHAPE;
    }
}
