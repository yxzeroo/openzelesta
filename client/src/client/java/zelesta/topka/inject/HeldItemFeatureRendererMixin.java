package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.ItemChams;
import zelesta.topka.other.utils.render.HandPatternRenderer;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemFeatureRenderer.class})
public class HeldItemFeatureRendererMixin {
    @WrapOperation(
        method = {"renderItem(Lnet/minecraft/client/render/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"
        )}
    )
    private void zelesta$patternHeldItem(
        ItemRenderState itemRenderState,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        int i2,
        int i3,
        Operation<Void> original,
        @Local(argsOnly = true) ArmedEntityRenderState armedEntityRenderState
    ) {
        original.call(itemRenderState, matrices, orderedRenderCommandQueue, i, i2, i3);
        if (ItemChams.get().isThirdPersonTarget(armedEntityRenderState)) {
            original.call(itemRenderState, matrices, HandPatternRenderer.patternQueue(orderedRenderCommandQueue), i, i2, 0);
        }
    }
}
