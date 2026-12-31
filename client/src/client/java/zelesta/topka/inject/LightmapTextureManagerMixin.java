package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.FullBright;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({LightmapTextureManager.class})
public class LightmapTextureManagerMixin {
    @Redirect(method = "update(F)V", at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 1))
    private float night$getGammaValue(Double d) {
        float floatValue = d.floatValue();
        if (Client.get() == null) {
            return floatValue;
        }

        FullBright fullBright = Client.get().moduleManager().get(FullBright.class);
        if (fullBright != null && fullBright.isEnabled()) {
            if (fullBright.visionMode.is("Gamma")) {
                return fullBright.gammaLevel.getValue();
            }

            if (fullBright.visionMode.is("Boost")) {
                return Math.max(floatValue, fullBright.boostLevel.getValue() * 10.0F);
            }
        }

        return floatValue;
    }

    @Inject(method = "getDarkness(Lnet/minecraft/entity/LivingEntity;FF)F", at = @At("HEAD"), cancellable = true)
    private void removeDarknessEffect(CallbackInfoReturnable<Float> cir) {
        if (Removals.hides("Blindness and darkness")) {
            cir.setReturnValue(0.0F);
        }
    }
}
