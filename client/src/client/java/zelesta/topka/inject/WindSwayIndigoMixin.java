package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractTerrainRenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.BlockRenderInfo;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.utils.render.WindSwayTagger;

@Environment(EnvType.CLIENT)
@Mixin(
    value = {AbstractTerrainRenderContext.class},
    remap = false
)
public abstract class WindSwayIndigoMixin {
    @Shadow
    @Final
    protected BlockRenderInfo blockInfo;

    @WrapOperation(
        method = {"bufferQuad(Lnet/fabricmc/fabric/impl/client/indigo/renderer/mesh/MutableQuadViewImpl;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/fabricmc/fabric/impl/client/indigo/renderer/render/AbstractTerrainRenderContext;getVertexConsumer(Lnet/minecraft/client/render/BlockRenderLayer;)Lnet/minecraft/client/render/VertexConsumer;",
            remap = true
        )},
        require = 0
    )
    private VertexConsumer zelesta$tagWindVertices(AbstractTerrainRenderContext abstractTerrainRenderContext, BlockRenderLayer blockRenderLayer, Operation<VertexConsumer> original) {
        VertexConsumer vertexConsumer = original.call(abstractTerrainRenderContext, blockRenderLayer);
        BlockRenderInfo blockInfo = this.blockInfo;
        return blockInfo != null && blockInfo.blockState != null && blockInfo.blockPos != null && blockInfo.blockView != null
            ? WindSwayTagger.wrap(vertexConsumer, blockInfo.blockState, blockInfo.blockPos, blockInfo.blockView, blockRenderLayer)
            : vertexConsumer;
    }
}
