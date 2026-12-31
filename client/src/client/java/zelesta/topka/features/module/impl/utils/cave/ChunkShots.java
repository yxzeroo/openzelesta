package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
final class ChunkShots {
    private static final byte KIND_ROCK = 0;
    private static final byte KIND_AIR = 1;
    private static final byte KIND_WATER = 2;
    private static final byte KIND_LAVA = 3;
    private static final byte SHAFT_BIT = 4;
    private static final byte HALL_BIT = 8;

    private ChunkShots() {
    }

    static Shot take(WorldChunk worldChunk) {
        PalettedContainer[] sections = new PalettedContainer[8];
        ChunkSection[] sectionArray = worldChunk.getSectionArray();

        for (int i = 0; i < sections.length && i < sectionArray.length; i++) {
            sections[i] = sectionArray[i].getBlockStateContainer().copy();
        }

        short[] surface = new short[256];

        for (int j = 0; j < 256; j++) {
            surface[j] = (short)worldChunk.sampleHeightmap(Type.WORLD_SURFACE, j & 15, j >> 4);
        }

        return new Shot(worldChunk.getPos().x, worldChunk.getPos().z, worldChunk.getBottomY(), sections, surface);
    }

    private static boolean blank(@Nullable PalettedContainer<BlockState> palettedContainer) {
        return palettedContainer == null || !palettedContainer.hasAny(state -> !state.isAir());
    }

    static int blank(WorldChunk worldChunk) {
        ChunkSection[] sectionArray = worldChunk.getSectionArray();
        int i = 0;

        for (int j = 0; j < 8; j++) {
            if (j >= sectionArray.length || blank(sectionArray[j].getBlockStateContainer())) {
                i |= 1 << j;
            }
        }

        return i;
    }

    static byte kindOf(BlockState state) {
        if (state.isAir()) {
            return (byte)(state.isOf(Blocks.CAVE_AIR) ? 9 : 1);
        } else {
            int i;
            if (!state.getFluidState().isIn(FluidTags.LAVA) && !state.isOf(Blocks.LAVA)) {
                boolean isEmpty;
                try {
                    isEmpty = state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).isEmpty();
                } catch (RuntimeException exception) {
                    isEmpty = false;
                }

                i = !isEmpty ? 0 : (state.getFluidState().isEmpty() ? 1 : 2);
            } else {
                i = 3;
            }

            String path = Registries.BLOCK.getId(state.getBlock()).getPath();
            if (path.equals("cobweb")) {
                i = (byte)(i | 12);
            } else if (path.equals("rail")
                || path.equals("oak_fence")
                || path.equals("dark_oak_fence")
                || path.endsWith("chain")
                || path.equals("oak_planks")
                || path.equals("dark_oak_planks")
                || path.equals("oak_log")
                || path.equals("dark_oak_log")) {
                i = (byte)(i | 4);
            } else if (isNotableBlock(path)) {
                i = (byte)(i | 8);
            }

            return (byte)i;
        }
    }

    private static boolean isNotableBlock(String text) {
        return text.startsWith("sculk")
            || text.contains("stone_brick")
            || text.equals("iron_bars")
            || text.equals("spawner")
            || text.equals("mossy_cobblestone")
            || text.contains("tuff_brick")
            || text.startsWith("polished_tuff")
            || text.startsWith("chiseled_tuff")
            || text.startsWith("waxed_")
            || text.equals("trial_spawner")
            || text.equals("vault")
            || text.contains("deepslate_tile")
            || text.contains("deepslate_brick")
            || text.startsWith("polished_deepslate")
            || text.equals("reinforced_deepslate")
            || text.contains("amethyst")
            || text.equals("calcite")
            || text.equals("smooth_basalt");
    }

    static int surface(WorldChunk worldChunk, int x, int z) {
        int y = worldChunk.sampleHeightmap(Type.WORLD_SURFACE, x, z);
        Mutable mutable = new Mutable();

        for (int i = 0; i < 80 && y > worldChunk.getBottomY(); y--) {
            BlockState blockState = worldChunk.getBlockState(mutable.set((worldChunk.getPos().x << 4) + x, y, (worldChunk.getPos().z << 4) + z));
            if (!blockState.isAir()
                && blockState.getFluidState().isEmpty()
                && !blockState.isIn(BlockTags.LEAVES)
                && !blockState.isIn(BlockTags.LOGS)
                && !blockState.isOf(Blocks.SNOW)
                && !blockState.isOf(Blocks.ICE)
                && !blockState.isIn(BlockTags.REPLACEABLE)
                && !blockState.isIn(BlockTags.FLOWERS)
                && !blockState.isIn(BlockTags.SAPLINGS)) {
                return !blockState.isIn(BlockTags.BASE_STONE_OVERWORLD)
                        && !blockState.isIn(BlockTags.DIRT)
                        && !blockState.isIn(BlockTags.SAND)
                        && !blockState.isIn(BlockTags.TERRACOTTA)
                        && !blockState.isOf(Blocks.GRAVEL)
                        && !blockState.isOf(Blocks.SANDSTONE)
                        && !blockState.isOf(Blocks.RED_SANDSTONE)
                        && !blockState.isOf(Blocks.SNOW_BLOCK)
                        && !blockState.isOf(Blocks.CALCITE)
                        && !blockState.isOf(Blocks.CLAY)
                        && !blockState.isOf(Blocks.PACKED_ICE)
                    ? Integer.MIN_VALUE
                    : y + 1;
            }

            i++;
        }

        return Integer.MIN_VALUE;
    }

    @Environment(EnvType.CLIENT)
    record Shot(int cx, int cz, int base, PalettedContainer<BlockState>[] sections, short[] surface) {
    }

    @Environment(EnvType.CLIENT)
    static final class ReaderInfo {
        private final Reference2ByteOpenHashMap<BlockState> reference2ByteOpenHashMap = new Reference2ByteOpenHashMap<>();

        ReaderInfo() {
            this.reference2ByteOpenHashMap.defaultReturnValue((byte)-1);
        }

        CaveGround read(Shot data, @Nullable CaveGround caveGround) {
            CaveGround caveGround2 = new CaveGround(data.cx, data.cz, data.base, true);

            for (int i = 0; i < 256; i++) {
                caveGround2.cover[i] = (byte)Math.clamp((long)(data.surface[i] - data.base - 4), 0, 127);
            }

            for (int j = 0; j < 8; j++) {
                PalettedContainer<BlockState> palettedContainer = data.sections[j];
                if (ChunkShots.blank(palettedContainer)) {
                    this.fillBlankSection(caveGround2, caveGround, j);
                } else {
                    this.readSection(caveGround2, palettedContainer, j << 4);
                }
            }

            return caveGround2;
        }

        private void fillBlankSection(CaveGround caveGround, @Nullable CaveGround caveGround2, int i) {
            int i2 = i >> 2;
            long l = 65535L << ((i & 3) << 4);
            if (caveGround2 != null && (caveGround2.hidden >> i & 1) == 0) {
                for (int j = i2; j < 512; j += 2) {
                    caveGround.air[j] = caveGround.air[j] | caveGround2.air[j] & l;
                    caveGround.water[j] = caveGround.water[j] | caveGround2.water[j] & l;
                    caveGround.lava[j] = caveGround.lava[j] | caveGround2.lava[j] & l;
                    caveGround.shaft[j] = caveGround.shaft[j] | caveGround2.shaft[j] & l;
                    caveGround.hall[j] = caveGround.hall[j] | caveGround2.hall[j] & l;
                }
            } else {
                caveGround.hidden |= 1 << i;

                for (int k = i2; k < 512; k += 2) {
                    caveGround.air[k] = caveGround.air[k] | l;
                }
            }
        }

        private void readSection(CaveGround caveGround, PalettedContainer<BlockState> palettedContainer, int i) {
            int i2 = i >> 6;
            BlockState state = null;
            int cachedKindOf = 0;

            for (int j = 0; j < 16; j++) {
                long l = 1L << i + j;

                for (int k = 0; k < 16; k++) {
                    for (int m = 0; m < 16; m++) {
                        BlockState state2 = palettedContainer.get(m, j, k);
                        if (state2 != state) {
                            state = state2;
                            cachedKindOf = this.cachedKindOf(state2);
                        }

                        if (cachedKindOf != 0) {
                            int i4 = ((k << 4 | m) << 1) + i2;
                            switch (cachedKindOf & 3) {
                                case 1:
                                    caveGround.air[i4] = caveGround.air[i4] | l;
                                    break;
                                case 2:
                                    caveGround.water[i4] = caveGround.water[i4] | l;
                                    break;
                                case 3:
                                    caveGround.lava[i4] = caveGround.lava[i4] | l;
                            }

                            if ((cachedKindOf & 4) != 0) {
                                caveGround.shaft[i4] = caveGround.shaft[i4] | l;
                            }

                            if ((cachedKindOf & 8) != 0) {
                                caveGround.hall[i4] = caveGround.hall[i4] | l;
                            }
                        }
                    }
                }
            }
        }

        private byte cachedKindOf(BlockState state) {
            byte byteValue = this.reference2ByteOpenHashMap.getByte(state);
            if (byteValue < 0) {
                byteValue = ChunkShots.kindOf(state);
                this.reference2ByteOpenHashMap.put(state, byteValue);
            }

            return byteValue;
        }
    }
}
