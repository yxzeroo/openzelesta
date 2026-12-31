package zelesta.topka.other.screen.clickgui.component;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.VisualModeSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class VisualModeComponent extends SettingComponent {
    private final VisualModeSetting visualModeSetting;
    private final Map<BooleanSetting, Spring> checkSprings = new IdentityHashMap<>();
    private final Map<BooleanSetting, Spring> hoverSprings = new IdentityHashMap<>();
    private final List<float[]> optionBounds = new ArrayList<>();

    public VisualModeComponent(VisualModeSetting visualModeSetting) {
        super(visualModeSetting);
        this.visualModeSetting = visualModeSetting;
    }

    private static float step(Map<BooleanSetting, Spring> map3, BooleanSetting booleanSetting, boolean flag) {
        return Math.clamp(
            map3.computeIfAbsent(booleanSetting, booleanSetting2 -> new Spring(flag ? 1.0 : 0.0, 0.3, 1.0)).setOwner(flag ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F
        );
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        float f6 = 14.0F * f4;
        FramePalette.label(
            Fonts.sf_medium,
            this.visualModeSetting.getName(),
            lastX,
            lastY + 6.5F * f4,
            8.6F * f4,
            lastWidth,
            FramePalette.tint(-1107296257, f3)
        );
        List<BooleanSetting> booleanSettings = new ArrayList<>(this.visualModeSetting.getValues());
        int i = Math.max(1, this.visualModeSetting.columns());
        float f7 = 4.0F * f4;
        float f8 = (lastWidth - (i - 1) * f7) / i;
        boolean flag2 = this.visualModeSetting.image(0) != null;
        float f9 = flag2 ? f8 : 15.4F * f4;
        this.optionBounds.clear();

        for (int j = 0; j < booleanSettings.size(); j++) {
            BooleanSetting booleanSetting = booleanSettings.get(j);
            float f10 = lastX + j % i * (f8 + f7);
            float f11 = lastY + f6 + j / i * (f9 + f7);
            this.optionBounds.add(new float[]{f10, f11, f8, f9});
            boolean rawValue = booleanSetting.rawValue();
            float f12 = step(this.checkSprings, booleanSetting, rawValue);
            float f13 = step(this.hoverSprings, booleanSetting, MathUtil.isHovered(f, f2, f10, f11, f8, f9));
            int i2 = FramePalette.mix(FramePalette.mix(285212671, 536870911, f13), 402653183, f12);
            int i3 = FramePalette.mix(352321535, 1040187391, f12);
            FramePalette.card(f10, f11, f8, f9, i2, i3, f4, f3);
            Identifier identifier = this.visualModeSetting.image(j);
            if (identifier != null) {
                float f14 = 3.0F * f4;
                float f15 = f8 - 2.0F * f14;
                float f16 = f9 - 2.0F * f14;
                float aspect = this.visualModeSetting.aspect(j);
                float f18 = aspect >= 1.0F ? f15 : f16 * aspect;
                float f19 = aspect >= 1.0F ? f15 / aspect : f16;
                float f20 = 0.55F + 0.45F * Math.max(f12, f13);
                int i4 = Math.round(255.0F * f20);
                Draw2D.texture(
                    identifier,
                    f10 + (f8 - f18) / 2.0F,
                    f11 + (f9 - f19) / 2.0F,
                    f18,
                    f19,
                    FramePalette.tint(0xFF000000 | i4 << 16 | i4 << 8 | i4, f3)
                );
                if (f12 > 0.01F) {
                    float f21 = 7.0F * f4;
                    FramePalette.checkbox(f10 + f8 - f21 - 2.5F * f4, f11 + 2.5F * f4, f21, f12, 0.0F, f4, f3);
                }
            } else {
                FramePalette.center(
                    Fonts.sf_medium,
                    Fonts.sf_medium.fit(booleanSetting.getName(), 8.0F * f4, f8 - 8.0F * f4),
                    f10 + f8 / 2.0F,
                    f11 + f9 / 2.0F,
                    8.0F * f4,
                    FramePalette.tint(FramePalette.mix(-1107296257, -1, Math.max(f12, f13 * 0.6F)), f3)
                );
            }
        }

        int i5 = (booleanSettings.size() + i - 1) / i;
        this.lastHeight = f6 + i5 * f9 + Math.max(0, i5 - 1) * f7 + 3.0F * f4;
        return this.lastHeight;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else {
            List<BooleanSetting> booleanSettings = new ArrayList<>(this.visualModeSetting.getValues());

            for (int j = 0; j < this.optionBounds.size() && j < booleanSettings.size(); j++) {
                float[] optionBound = this.optionBounds.get(j);
                if (MathUtil.isHovered(f, f2, optionBound[0], optionBound[1], optionBound[2], optionBound[3])) {
                    BooleanSetting booleanSetting = booleanSettings.get(j);
                    boolean flag = !booleanSetting.rawValue();
                    booleanSetting.set(flag);
                    GuiSounds.toggle(flag);
                    return true;
                }
            }

            return false;
        }
    }
}
