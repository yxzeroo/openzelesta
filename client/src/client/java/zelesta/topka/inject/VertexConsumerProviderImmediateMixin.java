package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.other.utils.render.HandPatternRenderer;

@Environment(EnvType.CLIENT)
@Mixin({Immediate.class})
public class VertexConsumerProviderImmediateMixin {
    @ModifyExpressionValue(
        method = {"draw(Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/BufferBuilder;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/RenderLayer;isTranslucent()Z"
        )},
        require = 1
    )
    private boolean zelesta$sortOnlyWhenOrderMatters(boolean flag, RenderLayer renderLayer, BufferBuilder bufferBuilder) {
        if (!flag) {
            return false;
        } else {
            RenderPipeline renderPipeline = renderLayer.getRenderPipeline();
            BlendFunction blendFunction = renderPipeline.getBlendFunction().orElse(null);
            return blendFunction == null || renderPipeline.isWriteDepth() || blendFunction.destColor() != DestFactor.ONE || blendFunction.destAlpha() != DestFactor.ONE;
        }
    }

    @Inject(
        method = {"getBuffer(Lnet/minecraft/client/render/RenderLayer;)Lnet/minecraft/client/render/VertexConsumer;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$handPattern(RenderLayer renderLayer, CallbackInfoReturnable<VertexConsumer> cir) {
        VertexConsumer vertexConsumer = HandPatternRenderer.substitute((VertexConsumerProvider)this, renderLayer);
        if (vertexConsumer != null) {
            cir.setReturnValue(vertexConsumer);
        }
    }
}
