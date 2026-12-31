package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.fog.StatusEffectFogModifier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({StatusEffectFogModifier.class})
public abstract class StatusEffectFogModifierMixin {
    @Shadow
    public abstract RegistryEntry<StatusEffect> getStatusEffect();

    @Inject(
        method = {"shouldApply(Lnet/minecraft/block/enums/CameraSubmersionType;Lnet/minecraft/entity/Entity;)Z"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onShouldApply(@Nullable CameraSubmersionType cameraSubmersionType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        RegistryEntry<StatusEffect> statusEffect = this.getStatusEffect();
        if ((statusEffect.equals(StatusEffects.BLINDNESS) || statusEffect.equals(StatusEffects.DARKNESS)) && Removals.hides("Blindness and darkness")) {
            cir.setReturnValue(false);
        }
    }
}
