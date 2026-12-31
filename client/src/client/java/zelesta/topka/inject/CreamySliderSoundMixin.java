package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.gui.UiSounds;

@Environment(EnvType.CLIENT)
@Mixin({SliderWidget.class})
public class CreamySliderSoundMixin {
    @Shadow
    protected double value;

    @Inject(method = "setValue(D)V", at = @At("HEAD"), require = 1)
    private void zelesta$creamyTick(double value2, CallbackInfo ci) {
        double d = MathHelper.clamp(value2, 0.0, 1.0);
        if (Math.abs(d - this.value) > 1.0E-4) {
            UiSounds.play(UiSounds.Sound.SLIDER, 0.85F + 0.3F * (float)d);
        }
    }
}
