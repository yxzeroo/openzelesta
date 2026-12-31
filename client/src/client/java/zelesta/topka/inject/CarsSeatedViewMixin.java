package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public abstract class CarsSeatedViewMixin {
    @Inject(method = "bobView(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$cars_seatedView(MatrixStack matrices, float f, CallbackInfo ci) {
        if (CompositeHelper.cockpitActive()) {
            ci.cancel();
        }
    }

    @WrapOperation(
        method = {"renderHand(FZLorg/joml/Matrix4f;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"
        )}
    )
    private void zelesta$cars_seatedHands(
        HeldItemRenderer heldItemRenderer,
        float f,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        ClientPlayerEntity player,
        int i,
        Operation<Void> original
    ) {
        if (!CompositeHelper.cockpitActive()) {
            original.call(heldItemRenderer, f, matrices, orderedRenderCommandQueue, player, i);
        }
    }
}
