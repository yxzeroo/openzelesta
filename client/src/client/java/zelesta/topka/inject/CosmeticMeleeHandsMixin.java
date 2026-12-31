package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.cosmetic.watch.SkinWheel;
import zelesta.topka.features.cosmetic.watch.WatchRenderer;
import zelesta.topka.other.utils.render.HandEchoRenderer;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public abstract class CosmeticMeleeHandsMixin {
    @Inject(
        method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$beginMeleeHands(
        float f, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, CallbackInfo ci
    ) {
        if (!SkinWheel.rendersHands()
            || !HandEchoRenderer.isRenderingMask() && !WatchRenderer.INSTANCE.render(player, matrices, orderedRenderCommandQueue, light)) {
            MeleeRenderer.beginHands();
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            client.gameRenderer.getEntityRenderDispatcher().render();
            client.getBufferBuilders().getEntityVertexConsumers().draw();
            ci.cancel();
        }
    }

    @Inject(
        method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/RenderDispatcher;render()V"
        )},
        require = 1
    )
    private void zelesta$endMeleeHands(
        float f, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, CallbackInfo ci
    ) {
        MeleeRenderer.flushHandItem((HeldItemRenderer)(Object)this, player, matrices, orderedRenderCommandQueue, light);
    }

    @Inject(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$renderMeleeSkin(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float f3,
        ItemStack stack,
        float f4,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int light,
        CallbackInfo ci
    ) {
        if (!player.isUsingSpyglass()) {
            if (MeleeRenderer.hidesEmptyMainHand(player, hand, stack)) {
                ci.cancel();
            } else if (MeleeRenderer.rendersFirstPerson(stack)) {
                float f5 = MeleeRenderer.holdsSkinnedItem(hand) ? 0.0F : f4;
                if (MeleeRenderer.renderFirstPerson(player, hand, matrices, orderedRenderCommandQueue, light, f5)) {
                    ci.cancel();
                }
            } else {
                if (MeleeRenderer.attachesHandItem(player, hand, stack) && MeleeRenderer.deferHandItem(stack, hand, f4)) {
                    ci.cancel();
                }
            }
        }
    }
}
