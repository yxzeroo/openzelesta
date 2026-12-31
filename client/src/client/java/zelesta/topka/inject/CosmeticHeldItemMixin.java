package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.PlayerHeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.CosmeticFeatureRenderer;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;

@Environment(EnvType.CLIENT)
@Mixin({PlayerHeldItemFeatureRenderer.class})
public abstract class CosmeticHeldItemMixin {
    @Inject(
        method = {"renderItem(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$renderMeleeSkin(
        PlayerEntityRenderState playerEntityRenderState,
        ItemRenderState itemRenderState,
        ItemStack stack,
        Arm arm,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        CallbackInfo ci
    ) {
        AbstractClientPlayerEntity player = CosmeticFeatureRenderer.cosmeticOwner(playerEntityRenderState);
        if (MeleeRenderer.rendersThirdPerson(stack)
            && player != null
            && ((FeatureRenderer)(Object)this).getContextModel() instanceof PlayerEntityModel playerEntityModel) {
            if (MeleeRenderer.renderThirdPerson(player, playerEntityModel, playerEntityRenderState, arm, matrices, orderedRenderCommandQueue, i)) {
                ci.cancel();
            }
        }
    }
}
