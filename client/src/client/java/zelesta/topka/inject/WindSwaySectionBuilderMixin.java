package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.chunk.SectionBuilder;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.utils.render.WindSwayTagger;

@Environment(EnvType.CLIENT)
@Mixin({SectionBuilder.class})
public class WindSwaySectionBuilderMixin {
    @WrapOperation(
        method = {"build(Lnet/minecraft/util/math/ChunkSectionPos;Lnet/minecraft/client/render/chunk/ChunkRendererRegion;Lcom/mojang/blaze3d/systems/VertexSorter;Lnet/minecraft/client/render/chunk/BlockBufferAllocatorStorage;)Lnet/minecraft/client/render/chunk/SectionBuilder$RenderData;"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/BlockRenderManager;renderBlock(Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;ZLjava/util/List;)V"
        )},
        require = 0
    )
    private void zelesta$tagWindVertices(
        BlockRenderManager blockRenderManager,
        BlockState state,
        BlockPos pos,
        BlockRenderView blockRenderView,
        MatrixStack matrices,
        VertexConsumer vertexConsumer,
        boolean flag,
        List<BlockModelPart> blockModelParts,
        Operation<Void> original
    ) {
        original.call(blockRenderManager, state, pos, blockRenderView, matrices, WindSwayTagger.wrap(vertexConsumer, state, pos, blockRenderView), flag, blockModelParts);
    }
}
