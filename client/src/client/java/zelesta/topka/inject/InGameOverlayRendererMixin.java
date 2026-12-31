package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({InGameOverlayRenderer.class})
public class InGameOverlayRendererMixin {
    @Inject(
        method = {"renderFireOverlay(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/texture/Sprite;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private static void renderFireOverlayHook(MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, Sprite sprite, CallbackInfo ci) {
        if (Removals.hides("Fire overlay")) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"renderUnderwaterOverlay(Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private static void zelesta$waterOverlay(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, CallbackInfo ci) {
        if (Removals.hides("Water overlay")) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"renderInWallOverlay(Lnet/minecraft/client/texture/Sprite;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private static void renderInWallOverlayHook(Sprite sprite, MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, CallbackInfo ci) {
        if (Removals.hides("In-wall overlay")) {
            ci.cancel();
        }
    }
}
