package zelesta.topka.other.utils.render;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;

@Environment(EnvType.CLIENT)
public class GlassLook {
    private static final float BLUR_PIXELS_PER_UNIT = 26.0F;
    private static final String[] STYLES = new String[]{"Liquid Glass", "Blur", "Tint Glass", "Mirage Glass"};
    public final ModeSetting style;
    public final ModeSetting animation;
    public final SliderSetting refraction;
    public final SliderSetting blur;
    public final SliderSetting tintAmount;

    public GlassLook(Module module, Supplier<Boolean> visible, String text, String... strings) {
        this.style = new ModeSetting(module, "Glass style", STYLES).setVisible(visible);
        this.animation = new ModeSetting(module, text, strings).setVisible(visible);
        this.refraction = new SliderSetting(module, "Refraction", 1.0F, 0.0F, 3.0F, 0.1F).setVisible(visible);
        this.blur = new SliderSetting(module, "Glass blur", 1.0F, 0.1F, 3.0F, 0.1F).setVisible(visible);
        this.tintAmount = new SliderSetting(module, "Tint amount", 0.35F, 0.05F, 1.0F, 0.05F).setVisible(() -> this.style.is("Tint Glass"));
    }

    public GlassRipplePipeline.Look look(int tint) {
        return new GlassRipplePipeline.Look(
            this.style.getIndex(), this.refraction.getValue(), this.blur.getValue() * BLUR_PIXELS_PER_UNIT, tint, this.tintAmount.getValue()
        );
    }
}
