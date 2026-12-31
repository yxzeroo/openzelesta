package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.Emotes;

@Environment(EnvType.CLIENT)
@Mixin({BipedEntityModel.class})
public class MixinBipedEntityModel {
    @Inject(
        method = {"setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$onArmorAnglesPosed(BipedEntityRenderState bipedEntityRenderState, CallbackInfo ci) {
        if (!((Object)this instanceof PlayerEntityModel)) {
            Emotes.onModelPosed(bipedEntityRenderState, (BipedEntityModel<?>)(Object)this);
        }
    }
}
