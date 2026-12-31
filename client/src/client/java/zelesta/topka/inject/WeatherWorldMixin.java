package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.Ambience;

@Environment(EnvType.CLIENT)
@Mixin({World.class})
public class WeatherWorldMixin {
    @ModifyReturnValue(
        method = {"getRainGradient(F)F"},
        at = {@At("RETURN")}
    )
    private float cvRain(float f) {
        if (!((World)(Object)this).isClient()) {
            return f;
        } else {
            Ambience ambience = Ambience.get();
            if (ambience != null && ambience.isEnabled() && !ambience.weather.is("Default")) {
                return ambience.weather.is("Clear") ? 0.0F : 1.0F;
            } else {
                return f;
            }
        }
    }

    @ModifyReturnValue(
        method = {"getThunderGradient(F)F"},
        at = {@At("RETURN")}
    )
    private float cvThunder(float f) {
        if (!((World)(Object)this).isClient()) {
            return f;
        } else {
            Ambience ambience = Ambience.get();
            return ambience != null && ambience.isEnabled() && ambience.weather.is("Thunder") ? 1.0F : f;
        }
    }
}
