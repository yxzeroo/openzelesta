package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.patpat.PatPatHandState;
import zelesta.topka.features.cosmetic.patpat.PatPatManager;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntityRenderer.class})
public abstract class CosmeticPatMixin {
    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$capturePatTarget(LivingEntity entity, LivingEntityRenderState livingEntityRenderState, float f, CallbackInfo ci) {
        ((PatPatHandState)livingEntityRenderState).zelesta$setPatEntityId(entity.getId());
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;scale(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V",
            shift = Shift.AFTER
        )}
    )
    private void zelesta$squashPattedEntity(
        LivingEntityRenderState livingEntityRenderState, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci
    ) {
        float y = PatPatManager.INSTANCE.squash(((PatPatHandState)livingEntityRenderState).zelesta$getPatEntityId());
        if (y != 1.0F) {
            matrices.scale(1.0F, y, 1.0F);
        }
    }
}
