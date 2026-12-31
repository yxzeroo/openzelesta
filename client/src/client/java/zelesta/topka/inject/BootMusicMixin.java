package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MusicTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.boot.BootState;

@Environment(EnvType.CLIENT)
@Mixin({MusicTracker.class})
public class BootMusicMixin {
    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$silenceBoot(CallbackInfo ci) {
        if (BootState.holdsMusic(MinecraftClient.getInstance())) {
            ((MusicTracker)(Object)this).stop();
            ci.cancel();
        }
    }
}
