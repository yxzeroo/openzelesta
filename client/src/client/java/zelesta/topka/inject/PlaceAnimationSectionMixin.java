package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.client.render.chunk.SectionBuilder;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.PlaceAnimations;

@Environment(EnvType.CLIENT)
@Mixin({SectionBuilder.class})
public abstract class PlaceAnimationSectionMixin {
    @WrapOperation(
        method = {"build(Lnet/minecraft/util/math/ChunkSectionPos;Lnet/minecraft/client/render/chunk/ChunkRendererRegion;Lcom/mojang/blaze3d/systems/VertexSorter;Lnet/minecraft/client/render/chunk/BlockBufferAllocatorStorage;)Lnet/minecraft/client/render/chunk/SectionBuilder$RenderData;"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/chunk/ChunkRendererRegion;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"
        )},
        require = 1
    )
    private BlockState zelesta$temporarilyHidePlacedModel(ChunkRendererRegion chunkRendererRegion, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(chunkRendererRegion, pos);
        return PlaceAnimations.hides(pos, state) ? Blocks.AIR.getDefaultState() : state;
    }
}
