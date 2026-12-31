package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld.Properties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.Ambience;
import zelesta.topka.features.module.impl.render.Time;

@Environment(EnvType.CLIENT)
@Mixin({Properties.class})
public class ClientWorldPropertiesMixin {
    @Shadow
    private long timeOfDay;

    @Inject(method = "setTimeOfDay(J)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$overrideTimeOfDay(long l, CallbackInfo ci) {
        Ambience ambience = Ambience.get();
        if (ambience != null && ambience.isEnabled() && ambience.changeTime.getValue()) {
            this.timeOfDay = ambience.getTicks();
            ci.cancel();
        } else {
            Time time = Time.get();
            if (time != null && time.isEnabled()) {
                this.timeOfDay = time.getTicks();
                ci.cancel();
            }
        }
    }
}
