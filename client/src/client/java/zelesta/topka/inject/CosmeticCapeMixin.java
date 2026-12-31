package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.CosmeticFeatureRenderer;

@Environment(EnvType.CLIENT)
@Mixin({CapeFeatureRenderer.class})
public abstract class CosmeticCapeMixin {
    @Inject(
        method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$renderCosmeticCape(
        MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, PlayerEntityRenderState playerEntityRenderState, float f, float f2, CallbackInfo ci
    ) {
        PlayerEntityModel contextModel = (PlayerEntityModel)((FeatureRenderer)(Object)this).getContextModel();
        if (CosmeticFeatureRenderer.renderCape(matrices, orderedRenderCommandQueue, i, playerEntityRenderState, contextModel)) {
            ci.cancel();
        }
    }
}
