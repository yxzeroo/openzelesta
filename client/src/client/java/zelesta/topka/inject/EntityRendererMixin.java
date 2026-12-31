package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.cosmetic.patpat.PatPatFeature;
import zelesta.topka.features.cosmetic.patpat.PatPatHandState;
import zelesta.topka.features.module.impl.render.NameTag;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderer.class})
public class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(
        method = {"renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onRenderLabelIfPresent(S value2, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        if (value2 instanceof PatPatHandState patHandState && PatPatFeature.hidesNameTag(patHandState.zelesta$getPatEntityId())) {
            ci.cancel();
        } else {
            NameTag nameTag = NameTag.get();
            if (nameTag != null && nameTag.isEnabled()) {
                if (value2.entityType == EntityType.PLAYER && nameTag.player.getValue()) {
                    ci.cancel();
                } else {
                    if (value2.entityType != EntityType.PLAYER && nameTag.mobs.getValue()) {
                        ci.cancel();
                    }
                }
            }
        }
    }

    @Inject(method = "getDisplayName(Lnet/minecraft/entity/Entity;)Lnet/minecraft/text/Text;", at = @At("HEAD"), cancellable = true)
    private void hookNametag(T value2, CallbackInfoReturnable<Text> cir) {
        NameTag nameTag = NameTag.get();
        if (nameTag != null && nameTag.isEnabled()) {
            if (value2 instanceof PlayerEntity player && nameTag.player.getValue()) {
                if (nameTag.ignoreNaked.getValue() && !NameTag.hasArmor(player)) {
                    return;
                }

                cir.setReturnValue(null);
            }
        }
    }
}
