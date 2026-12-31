package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.player.NoDelay;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.SwingDurationEvent;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntity.class})
public abstract class LivingEntityMixin {
    @Shadow
    public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> registryEntry);

    @Shadow
    @Nullable
    public abstract StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> registryEntry);

    @ModifyConstant(method = "tickMovement()V", constant = @Constant(intValue = 10), require = 1)
    private int modifyJumpTicks(int i) {
        if ((Object)this != MinecraftClient.getInstance().player) {
            return i;
        }

        NoDelay noDelay = NoDelay.get();
        return noDelay != null && noDelay.isEnabled() && noDelay.jump.getValue() ? 0 : i;
    }

    @Inject(method = "getHandSwingDuration()I", at = @At("HEAD"), cancellable = true)
    private void swingProgressHook(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if ((Object)this == client.player) {
            SwingDurationEvent event = new SwingDurationEvent();
            event.hook();
            if (event.isCancelled()) {
                float animation = event.getAnimation();
                if (StatusEffectUtil.hasHaste(client.player)) {
                    animation *= 6 - (1 + StatusEffectUtil.getHasteAmplifier(client.player));
                } else {
                    animation *= this.hasStatusEffect(StatusEffects.MINING_FATIGUE)
                        ? 6 + (1 + this.getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6;
                }

                cir.setReturnValue(Math.max(1, Math.round(animation)));
            }
        }
    }

    @Inject(
        method = {"jump()V"},
        at = {@At("HEAD")}
    )
    public void jumpYo(CallbackInfo ci) {
        LivingEntity thisValue = (LivingEntity)(Object)this;
        if (thisValue instanceof ClientPlayerEntity) {
            new EventJump().hook();
        }
    }
}
