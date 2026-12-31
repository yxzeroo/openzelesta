package zelesta.topka.other.utils.render;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.BlockRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import zelesta.topka.features.module.impl.render.WindSway;

@Environment(EnvType.CLIENT)
public final class WindSwayTagger {
    private static final int PLANT_MARKER_ALPHA = 254;
    private static final int LEAVES_MARKER_ALPHA = 253;
    private static final int VINE_MARKER_ALPHA = 252;
    private static final int KIND_NONE = 0;
    private static final int KIND_PLANT = 1;
    private static final int KIND_LEAVES = 2;
    private static final int KIND_HANGING = 3;
    private static final int KIND_VINE = 4;
    private static final int SWAY_ALL = 0;
    private static final int SWAY_TOP = 1;
    private static final int SWAY_BOTTOM = 2;
    private static final Set<Block> PLANTS = Set.of(
        Blocks.SHORT_GRASS,
        Blocks.TALL_GRASS,
        Blocks.FERN,
        Blocks.LARGE_FERN,
        Blocks.DEAD_BUSH,
        Blocks.BUSH,
        Blocks.SHORT_DRY_GRASS,
        Blocks.TALL_DRY_GRASS,
        Blocks.FIREFLY_BUSH,
        Blocks.SUGAR_CANE,
        Blocks.SEAGRASS,
        Blocks.TALL_SEAGRASS,
        Blocks.KELP,
        Blocks.KELP_PLANT,
        Blocks.SWEET_BERRY_BUSH,
        Blocks.NETHER_WART,
        Blocks.CRIMSON_ROOTS,
        Blocks.WARPED_ROOTS,
        Blocks.NETHER_SPROUTS,
        Blocks.TWISTING_VINES,
        Blocks.TWISTING_VINES_PLANT,
        Blocks.SMALL_DRIPLEAF,
        Blocks.MELON_STEM,
        Blocks.PUMPKIN_STEM,
        Blocks.ATTACHED_MELON_STEM,
        Blocks.ATTACHED_PUMPKIN_STEM,
        Blocks.TORCHFLOWER_CROP,
        Blocks.PITCHER_CROP,
        Blocks.PITCHER_PLANT,
        Blocks.SUNFLOWER,
        Blocks.LILAC,
        Blocks.ROSE_BUSH,
        Blocks.PEONY
    );
    private static final Set<Block> HANGING_PLANTS = Set.of(
        Blocks.WEEPING_VINES,
        Blocks.WEEPING_VINES_PLANT,
        Blocks.CAVE_VINES,
        Blocks.CAVE_VINES_PLANT,
        Blocks.HANGING_ROOTS,
        Blocks.SPORE_BLOSSOM,
        Blocks.PALE_HANGING_MOSS
    );
    private static final Set<Block> RIGID_PLANTS = Set.of(Blocks.MANGROVE_PROPAGULE, Blocks.CHORUS_FLOWER, Blocks.AZALEA, Blocks.FLOWERING_AZALEA);

    private WindSwayTagger() {
    }

    public static VertexConsumer wrap(VertexConsumer vertexConsumer, BlockState state, BlockPos pos, BlockRenderView blockRenderView) {
        return wrap(vertexConsumer, state, pos, blockRenderView, BlockRenderLayers.getBlockLayer(state));
    }

    public static VertexConsumer wrap(VertexConsumer vertexConsumer, BlockState state, BlockPos pos, BlockRenderView blockRenderView, BlockRenderLayer blockRenderLayer) {
        if (!WindSway.tagging() || vertexConsumer == null || state == null) {
            return vertexConsumer;
        } else if (blockRenderLayer != BlockRenderLayer.SOLID && blockRenderLayer != BlockRenderLayer.CUTOUT) {
            return vertexConsumer;
        } else {
            int swayKind2 = swayKind(state);
            if (swayKind2 == 0) {
                return vertexConsumer;
            } else {
                float blockY = pos.getY() & 15;

                return switch (swayKind2) {
                    case 1 -> new TaggingConsumer(vertexConsumer, PLANT_MARKER_ALPHA, swayKind(blockRenderView.getBlockState(pos.down())) != 1 ? 1 : 0, blockY);
                    case 2 -> new TaggingConsumer(vertexConsumer, LEAVES_MARKER_ALPHA, 0, blockY);
                    default -> new TaggingConsumer(vertexConsumer, PLANT_MARKER_ALPHA, swayKind(blockRenderView.getBlockState(pos.up())) != 3 ? 2 : 0, blockY);
                    case 4 -> new TaggingConsumer(vertexConsumer, VINE_MARKER_ALPHA, 0, blockY);
                };
            }
        }
    }

    private static int swayKind(BlockState state) {
        Block block = state.getBlock();
        if (RIGID_PLANTS.contains(block)) {
            return 0;
        } else if (state.isIn(BlockTags.LEAVES)) {
            return 2;
        } else if (block == Blocks.VINE) {
            return 4;
        } else if (HANGING_PLANTS.contains(block)) {
            return 3;
        } else if (PLANTS.contains(block)) {
            return 1;
        } else {
            return !state.isIn(BlockTags.SMALL_FLOWERS)
                    && !state.isIn(BlockTags.FLOWERS)
                    && !state.isIn(BlockTags.CROPS)
                    && !state.isIn(BlockTags.SAPLINGS)
                ? 0
                : 1;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class TaggingConsumer implements VertexConsumer {
        private final VertexConsumer vertexConsumer;
        private final int markerAlpha;
        private final int swayMode;
        private final float blockY;
        private boolean tagVertex;

        TaggingConsumer(VertexConsumer vertexConsumer, int markerAlpha, int swayMode, float blockY) {
            this.vertexConsumer = vertexConsumer;
            this.markerAlpha = markerAlpha;
            this.swayMode = swayMode;
            this.blockY = blockY;
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            float f = y - this.blockY;

            this.tagVertex = switch (this.swayMode) {
                case 1 -> f >= 0.5F;
                case 2 -> f <= 0.5F;
                default -> true;
            };
            this.vertexConsumer.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            this.vertexConsumer.color(red, green, blue, this.tagVertex ? this.markerAlpha : alpha);
            return this;
        }

        @Override
        public VertexConsumer color(int argb) {
            this.vertexConsumer.color(this.tagVertex ? argb & 16777215 | this.markerAlpha << 24 : argb);
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            this.vertexConsumer.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            this.vertexConsumer.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            this.vertexConsumer.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            this.vertexConsumer.normal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer lineWidth(float width) {
            this.vertexConsumer.lineWidth(width);
            return this;
        }
    }
}
