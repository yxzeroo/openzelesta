package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Full Bright",
    desc = "Full world brightness",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class FullBright extends Module {
    public ModeSetting visionMode = new ModeSetting(this, "Vision mode", "Gamma", "Boost", "Night Vision");
    public SliderSetting gammaLevel = new SliderSetting(this, "Gamma level", 4.0F, 1.0F, 8.0F, 0.5F)
        .setVisible(() -> this.visionMode.is("Gamma"));
    public SliderSetting boostLevel = new SliderSetting(this, "Boost level", 1.0F, 0.0F, 1.0F, 0.05F)
        .setVisible(() -> this.visionMode.is("Boost"));
    public BooleanSetting adaptiveBrightness = new BooleanSetting(this, "Adaptive brightness", false)
        .setVisible(() -> this.visionMode.is("Gamma"));
    private static final int NIGHT_VISION_TICKS = 240;
    private static final float MIN_ADAPTIVE_GAMMA = 1.2F;
    private static final float MAX_ADAPTIVE_GAMMA = 12.0F;
    private static final float ADAPT_RATE = 0.3F;
    private float savedGamma = -1.0F;
    private float adaptiveGamma = -1.0F;

    public static FullBright get() {
        return Instance.get(FullBright.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }

        this.restoreGamma();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            if (this.visionMode.is("Night Vision")) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 1, false, false, false));
            } else {
                mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }

            boolean flag = this.visionMode.is("Gamma") && this.adaptiveBrightness.getValue();
            if (flag) {
                if (this.savedGamma < 0.0F) {
                    this.savedGamma = this.gammaLevel.getValue();
                }

                BlockPos blockPos = mc.player.getBlockPos();
                int lightLevel = mc.world.getLightLevel(LightType.BLOCK, blockPos);
                int lightLevel2 = mc.world.getLightLevel(LightType.SKY, blockPos);
                int i = Math.max(lightLevel, lightLevel2);
                float value = 1.2F + (float)Math.pow(1.0F - i / 15.0F, 2.0) * 10.8F;
                if (this.adaptiveGamma < 0.0F) {
                    this.adaptiveGamma = this.savedGamma;
                }

                this.adaptiveGamma = this.adaptiveGamma + (MathHelper.clamp(value, 1.2F, MAX_ADAPTIVE_GAMMA) - this.adaptiveGamma) * ADAPT_RATE;
                this.gammaLevel.set(this.adaptiveGamma);
            } else {
                this.restoreGamma();
            }
        }
    }

    private void restoreGamma() {
        if (!(this.savedGamma < 0.0F)) {
            this.gammaLevel.set(this.savedGamma);
            this.savedGamma = -1.0F;
            this.adaptiveGamma = -1.0F;
        }
    }
}
