package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.Channel.SourceManager;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.sound.SoundSystem.PlayResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.features.module.impl.utils.SoundBlocker;
import zelesta.topka.other.utils.sound.RtxSoundMixer;

@Environment(EnvType.CLIENT)
@Mixin({SoundSystem.class})
public abstract class SoundSystemMixin {
    @Shadow
    private Map<SoundInstance, SourceManager> sources;

    @Inject(
        method = {"play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$muteSelectedSounds(SoundInstance soundInstance, CallbackInfoReturnable<PlayResult> cir) {
        if (Removals.mutes(soundInstance.getId()) || SoundBlocker.shouldMute(soundInstance) || Panic.isPanicActive() && isClientSound(soundInstance)) {
            cir.setReturnValue(PlayResult.NOT_STARTED);
        }
    }

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$muteDelayedSounds(SoundInstance soundInstance, int i, CallbackInfo ci) {
        if (Removals.mutes(soundInstance.getId()) || SoundBlocker.shouldMute(soundInstance) || Panic.isPanicActive() && isClientSound(soundInstance)) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(
        method = {"play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/sound/SoundSystem;getAdjustedVolume(FLnet/minecraft/sound/SoundCategory;)F"
        )},
        require = 1
    )
    private float zelesta$dampenSelectedSounds(float f, @Local(argsOnly = true) SoundInstance soundInstance) {
        return SoundBlocker.scaleVolume(soundInstance, f);
    }

    @Unique
    private static boolean isClientSound(SoundInstance soundInstance) {
        String namespace = soundInstance.getId().getNamespace();
        return namespace.equals("zelesta") || namespace.equals("client");
    }

    @Inject(
        method = {"play(Lnet/minecraft/client/sound/SoundInstance;I)V"},
        at = {@At("RETURN")}
    )
    private void zelesta$onSoundPlayed(SoundInstance soundInstance, int i, CallbackInfo ci) {
        RtxSoundMixer soundEffects = RtxSoundMixer.getInstance();
        if (soundEffects.isActive()) {
            SourceManager sourceManager = this.sources.get(soundInstance);
            if (sourceManager != null) {
                try {
                    sourceManager.run(source -> soundEffects.injectToSource(soundInstance, ((SoundSourceAccessor)source).getPointer()));
                } catch (Exception ignored) {
                }
            }
        }
    }
}
