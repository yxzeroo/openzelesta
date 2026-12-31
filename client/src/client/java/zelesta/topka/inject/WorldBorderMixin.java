package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.world.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.player.NoPush;

@Environment(EnvType.CLIENT)
@Mixin({WorldBorder.class})
public abstract class WorldBorderMixin {
    @Inject(method = "canCollide(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Box;)Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$noBorderPush(Entity entity, Box box, CallbackInfoReturnable<Boolean> cir) {
        if (entity == MinecraftClient.getInstance().player) {
            NoPush noPush = NoPush.get();
            if (noPush != null && noPush.isEnabled() && noPush.worldBorder.getValue()) {
                cir.setReturnValue(false);
            }
        }
    }
}
