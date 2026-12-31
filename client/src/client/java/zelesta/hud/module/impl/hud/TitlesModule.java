package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class TitlesModule extends HudModule {
    private final NumberSetting pop = this.add(new NumberSetting("pop", 25.0, 0.0, 60.0, 5.0, "zelesta.unit.percent"));

    public TitlesModule() {
        super("titles", HudCategory.HUD, false);
    }

    @Override
    public int icon() {
        return 57752;
    }

    public float scaleFactor(float f, int i, int i2, int i3) {
        float f2 = this.pop.floatValue() / 100.0F;
        float f3 = i + i2 + i3 - f;
        if (i > 0 && f3 < i) {
            float f4 = Math.clamp(f3 / i, 0.0F, 1.0F);
            float f5 = 1.0F - (float)Math.pow(1.0F - f4, 3.0);
            return 1.0F + f2 * (1.0F - f5);
        } else if (i3 > 0 && f < i3) {
            float f6 = Math.clamp(f / i3, 0.0F, 1.0F);
            return 1.0F - f2 * 0.35F * (1.0F - f6);
        } else {
            return 1.0F;
        }
    }
}
