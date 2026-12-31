package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.cosmetic.melee.MeleeHand;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.cosmetic.watch.SkinWheel;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public abstract class CosmeticAttackMixin {
    @Inject(method = "doAttack()Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$meleePrimaryAttack(CallbackInfoReturnable<Boolean> cir) {
        if (SkinWheel.blocksInteraction()) {
            cir.setReturnValue(false);
        } else {
            if (MeleeRenderer.handlesAnyHand()) {
                MeleeHand.MAIN.onAttack(true);
            }
        }
    }

    @Inject(method = "doItemUse()V", at = @At("HEAD"), cancellable = true)
    private void zelesta$cosmeticItemUse(CallbackInfo ci) {
        if (SkinWheel.blocksInteraction()) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"doItemUse()V"},
        at = {@At("RETURN")}
    )
    private void zelesta$meleeSecondaryAttack(CallbackInfo ci) {
        if (!MeleeRenderer.usesHand(MinecraftClient.getInstance().player, Hand.OFF_HAND) && MeleeRenderer.handlesAnyHand()) {
            MeleeHand.MAIN.onAttack(false);
        }
    }

    @Inject(method = "handleBlockBreaking(Z)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$cosmeticBlockBreaking(boolean flag, CallbackInfo ci) {
        if (SkinWheel.blocksInteraction()) {
            ci.cancel();
        }
    }
}
