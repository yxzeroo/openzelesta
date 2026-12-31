package zelesta.topka.features.module.impl.utils.cave;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.biome.source.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PaletteProvider;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.ProtoChunk;
import net.minecraft.world.chunk.UpgradeData;
import net.minecraft.world.gen.StructureWeightSampler;
import net.minecraft.world.gen.carver.CarverContext;
import net.minecraft.world.gen.carver.CarvingMask;
import net.minecraft.world.gen.carver.CaveCarver;
import net.minecraft.world.gen.carver.CaveCarverConfig;
import net.minecraft.world.gen.carver.ConfiguredCarver;
import net.minecraft.world.gen.carver.RavineCarver;
import net.minecraft.world.gen.carver.RavineCarverConfig;
import net.minecraft.world.gen.chunk.AquiferSampler;
import net.minecraft.world.gen.chunk.AquiferSampler.FluidLevel;
import net.minecraft.world.gen.chunk.AquiferSampler.FluidLevelSampler;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.gen.chunk.ChunkNoiseSampler;
import net.minecraft.world.gen.chunk.GenerationShapeConfig;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;

@Environment(EnvType.CLIENT)
final class CaveWorld {
    static final int MIN_Y = -64;
    private static final int SURFACE_MARGIN = 5;
    private static final int CELLS_PER_CHUNK = 4;
    private static final int SECTION_COUNT = 8;
    private static WrapperLookup wrapperLookup;
    private static CaveWorld caveWorld;
    final long seed;
    private final ChunkGeneratorSettings chunkGeneratorSettings;
    private final NoiseChunkGenerator noiseChunkGenerator;
    private final MultiNoiseBiomeSource multiNoiseBiomeSource;
    private final NoiseConfig noiseConfig;
    private final FluidLevelSampler fluidLevelSampler;
    private final BiomeAccess biomeAccess;
    private final HeightLimitView heightLimitView = HeightLimitView.create(-64, 128);
    private final HeightLimitView heightLimit = HeightLimitView.create(-64, 384);
    private final ChunkSection[] chunkSectionArray = new ChunkSection[8];
    private final Long2ObjectOpenHashMap<List<ConfiguredCarver<?>>> long2ObjectOpenHashMap = new Long2ObjectOpenHashMap<>();
    private final Map<Biome, List<ConfiguredCarver<?>>> carversByBiome = new IdentityHashMap<>();

    static synchronized void release() {
        caveWorld = null;
    }

    static synchronized CaveWorld of(long seed) {
        if (caveWorld == null || caveWorld.seed != seed) {
            caveWorld = new CaveWorld(seed);
        }

        return caveWorld;
    }

    CaveWorld(long seed) {
        WrapperLookup registries = getRegistries();
        this.seed = seed;
        ChunkGeneratorSettings orThrow = registries.getOrThrow(RegistryKeys.CHUNK_GENERATOR_SETTINGS)
            .getOrThrow(ChunkGeneratorSettings.OVERWORLD)
            .value();
        this.chunkGeneratorSettings = new ChunkGeneratorSettings(
            orThrow.generationShapeConfig(),
            orThrow.defaultBlock(),
            orThrow.defaultFluid(),
            orThrow.noiseRouter(),
            orThrow.surfaceRule(),
            orThrow.spawnTarget(),
            orThrow.seaLevel(),
            orThrow.mobGenerationDisabled(),
            orThrow.aquifers(),
            false,
            orThrow.usesLegacyRandom()
        );
        this.multiNoiseBiomeSource = MultiNoiseBiomeSource.create(
            registries.getOrThrow(RegistryKeys.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)
        );
        this.noiseChunkGenerator = new NoiseChunkGenerator(this.multiNoiseBiomeSource, RegistryEntry.of(this.chunkGeneratorSettings));
        this.noiseConfig = NoiseConfig.create(this.chunkGeneratorSettings, registries.getOrThrow(RegistryKeys.NOISE_PARAMETERS), seed);
        this.biomeAccess = new BiomeAccess(
            (i, i2, i3) -> this.multiNoiseBiomeSource.getBiome(i, i2, i3, this.noiseConfig.getMultiNoiseSampler()),
            BiomeAccess.hashSeed(seed)
        );
        FluidLevel fluidLevel = new FluidLevel(-54, Blocks.LAVA.getDefaultState());
        FluidLevel fluidLevel2 = new FluidLevel(this.chunkGeneratorSettings.seaLevel(), this.chunkGeneratorSettings.defaultFluid());
        this.fluidLevelSampler = (i4, i5, i6) -> i5 < Math.min(-54, this.chunkGeneratorSettings.seaLevel()) ? fluidLevel : fluidLevel2;
        PalettedContainer<BlockState> blockStateContainer = new PalettedContainer<>(Blocks.AIR.getDefaultState(), PaletteProvider.forBlockStates(Block.STATE_IDS));
        ChunkSection chunkSection = new ChunkSection(blockStateContainer, null);
        Arrays.fill(this.chunkSectionArray, chunkSection);
    }

    private static synchronized WrapperLookup getRegistries() {
        if (wrapperLookup == null) {
            wrapperLookup = BuiltinRegistries.createWrapperLookup();
        }

        return wrapperLookup;
    }

    int surface(int i, int i2) {
        return this.noiseChunkGenerator.getHeight(i, i2, Type.OCEAN_FLOOR_WG, this.heightLimit, this.noiseConfig);
    }

    CaveGround ground(int x, int z) {
        CaveGround caveGround = new CaveGround(x, z, -64, false);
        CustomChunkNoiseSampler customChunkNoiseSampler = new CustomChunkNoiseSampler(new ChunkPos(x, z));
        this.fillTerrain(caveGround, customChunkNoiseSampler);
        this.carve(caveGround, customChunkNoiseSampler);

        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                int i2 = customChunkNoiseSampler.estimateSurfaceHeight((x << 4) + (j << 2), (z << 4) + (i << 2)) - SURFACE_MARGIN - -64;
                byte b = (byte)Math.clamp((long)i2, 0, 127);

                for (int k = 0; k < 16; k++) {
                    caveGround.cover[(i << 2) + (k >> 2) << 4 | (j << 2) + (k & 3)] = b;
                }
            }
        }

        return caveGround;
    }

    private static GenerationShapeConfig trimmedShape(ChunkGeneratorSettings chunkGeneratorSettings, HeightLimitView world) {
        return chunkGeneratorSettings.generationShapeConfig().trimHeight(world);
    }

    private void fillTerrain(CaveGround caveGround, CustomChunkNoiseSampler customChunkNoiseSampler) {
        int startX = customChunkNoiseSampler.pos.getStartX();
        int startZ = customChunkNoiseSampler.pos.getStartZ();
        customChunkNoiseSampler.sampleStartDensity();

        for (int i = 0; i < 4; i++) {
            customChunkNoiseSampler.sampleEndDensity(i);

            for (int j = 0; j < 4; j++) {
                for (int k = 15; k >= 0; k--) {
                    customChunkNoiseSampler.onSampledCellCorners(k, j);

                    for (int l = 7; l >= 0; l--) {
                        int i2 = k * 8 + l;
                        customChunkNoiseSampler.interpolateY(-64 + i2, l / 8.0);

                        for (int m = 0; m < 4; m++) {
                            int i3 = i * 4 + m;
                            customChunkNoiseSampler.interpolateX(startX + i3, m / 4.0);

                            for (int n = 0; n < 4; n++) {
                                int i4 = j * 4 + n;
                                customChunkNoiseSampler.interpolateZ(startZ + i4, n / 4.0);
                                BlockState block = customChunkNoiseSampler.block();
                                if (block != null) {
                                    recordBlock(caveGround, i3, i2, i4, block);
                                }
                            }
                        }
                    }
                }
            }

            customChunkNoiseSampler.swapBuffers();
        }

        customChunkNoiseSampler.stopInterpolation();
    }

    private static void recordBlock(CaveGround caveGround, int i, int i2, int i3, BlockState state) {
        if (state.isAir()) {
            CaveGround.set(caveGround.air, i, i2, i3);
        } else if (state.isOf(Blocks.WATER)) {
            CaveGround.set(caveGround.water, i, i2, i3);
        } else if (state.isOf(Blocks.LAVA)) {
            CaveGround.set(caveGround.lava, i, i2, i3);
        }
    }

    private void carve(CaveGround caveGround, CustomChunkNoiseSampler chunkNoiseSampler) {
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0L));
        CustomProtoChunk chunk = new CustomProtoChunk(chunkNoiseSampler.pos, caveGround);
        CarverContext context = new CarverContext(
            this.noiseChunkGenerator, null, this.heightLimit, chunkNoiseSampler, this.noiseConfig, this.chunkGeneratorSettings.surfaceRule()
        );
        CarvingMask mask = new CarvingMask(128, -64);
        AquiferSampler aquiferSampler = chunkNoiseSampler.getAquiferSampler();

        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                ChunkPos pos = new ChunkPos(chunkNoiseSampler.pos.x + i, chunkNoiseSampler.pos.z + j);
                List<ConfiguredCarver<?>> configuredCarvers = this.carvers(pos);

                for (int k = 0; k < configuredCarvers.size(); k++) {
                    random.setCarverSeed(this.seed + k, pos.x, pos.z);
                    ConfiguredCarver<?> configuredCarver = configuredCarvers.get(k);
                    if (configuredCarver.shouldCarve(random)) {
                        configuredCarver.carve(context, chunk, this.biomeAccess::getBiome, random, aquiferSampler, pos, mask);
                    }
                }
            }
        }
    }

    private List<ConfiguredCarver<?>> carvers(ChunkPos chunkPos) {
        long longValue = chunkPos.toLong();
        List<ConfiguredCarver<?>> configuredCarvers;
        synchronized (this.long2ObjectOpenHashMap) {
            configuredCarvers = this.long2ObjectOpenHashMap.get(longValue);
        }

        if (configuredCarvers != null) {
            return configuredCarvers;
        } else {
            Biome biome2 = this.multiNoiseBiomeSource
                .getBiome(
                    BiomeCoords.fromBlock(chunkPos.getStartX()),
                    0,
                    BiomeCoords.fromBlock(chunkPos.getStartZ()),
                    this.noiseConfig.getMultiNoiseSampler()
                )
                .value();
            synchronized (this.long2ObjectOpenHashMap) {
                if (this.long2ObjectOpenHashMap.size() > 60000) {
                    this.long2ObjectOpenHashMap.clear();
                }

                configuredCarvers = this.carversByBiome.computeIfAbsent(biome2, biome -> {
                    ArrayList<ConfiguredCarver<?>> configuredCarvers2 = new ArrayList<>();

                    for (RegistryEntry<ConfiguredCarver<?>> registryEntry : biome.getGenerationSettings().getCarversForStep()) {
                        configuredCarvers2.add(withCustomCarver((ConfiguredCarver<?>)registryEntry.value()));
                    }

                    return configuredCarvers2;
                });
                this.long2ObjectOpenHashMap.put(longValue, configuredCarvers);
                return configuredCarvers;
            }
        }
    }

    private static ConfiguredCarver<?> withCustomCarver(ConfiguredCarver<?> configuredCarver) {
        if (configuredCarver.config() instanceof CaveCarverConfig config) {
            return new ConfiguredCarver<>(new CustomCaveCarver(CaveCarverConfig.CAVE_CODEC), config);
        } else {
            return configuredCarver.config() instanceof RavineCarverConfig config2
                ? new ConfiguredCarver<>(new CustomRavineCarver(RavineCarverConfig.RAVINE_CODEC), config2)
                : configuredCarver;
        }
    }

    private static boolean isStoneOrWater(BlockState state) {
        return state.isOf(Blocks.STONE) || state.isOf(Blocks.WATER);
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomCaveCarver extends CaveCarver {
        CustomCaveCarver(Codec<CaveCarverConfig> codec) {
            super(codec);
        }

        protected boolean canAlwaysCarveBlock(CaveCarverConfig config, BlockState state) {
            return CaveWorld.isStoneOrWater(state);
        }
    }

    @Environment(EnvType.CLIENT)
    private final class CustomChunkNoiseSampler extends ChunkNoiseSampler {
        final ChunkPos pos;

        CustomChunkNoiseSampler(ChunkPos pos) {
            super(
                4,
                CaveWorld.this.noiseConfig,
                pos.getStartX(),
                pos.getStartZ(),
                CaveWorld.trimmedShape(CaveWorld.this.chunkGeneratorSettings, CaveWorld.this.heightLimitView),
                StructureWeightSampler.field_61464,
                CaveWorld.this.chunkGeneratorSettings,
                CaveWorld.this.fluidLevelSampler,
                Blender.getNoBlending()
            );
            this.pos = pos;
        }

        BlockState block() {
            return this.sampleBlockState();
        }
    }

    @Environment(EnvType.CLIENT)
    private final class CustomProtoChunk extends ProtoChunk {
        private final CaveGround caveGround;

        CustomProtoChunk(ChunkPos pos, CaveGround caveGround) {
            super(
                pos,
                UpgradeData.NO_UPGRADE_DATA,
                CaveWorld.this.chunkSectionArray,
                null,
                null,
                CaveWorld.this.heightLimitView,
                null,
                null
            );
            this.caveGround = caveGround;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            int i = pos.getX() & 15;
            int i2 = pos.getY() - -64;
            int i3 = pos.getZ() & 15;
            if (i2 >= 0 && i2 < 128) {
                int i4 = CaveGround.index(i, i2, i3);
                long l = 1L << i2;
                if ((this.caveGround.air[i4] & l) != 0L) {
                    return Blocks.AIR.getDefaultState();
                } else {
                    return (this.caveGround.water[i4] & l) != 0L
                        ? Blocks.WATER.getDefaultState()
                        : ((this.caveGround.lava[i4] & l) != 0L ? Blocks.LAVA : Blocks.STONE).getDefaultState();
                }
            } else {
                return Blocks.VOID_AIR.getDefaultState();
            }
        }

        @Override
        public BlockState setBlockState(BlockPos pos, BlockState state, int flags) {
            int i = pos.getX() & 15;
            int i2 = pos.getY() - -64;
            int i3 = pos.getZ() & 15;
            if (i2 >= 0 && i2 < 128) {
                CaveGround.clear(this.caveGround.air, i, i2, i3);
                CaveGround.clear(this.caveGround.water, i, i2, i3);
                CaveGround.clear(this.caveGround.lava, i, i2, i3);
                CaveWorld.recordBlock(this.caveGround, i, i2, i3, state);
            }

            return null;
        }

        @Override
        public void markBlockForPostProcessing(BlockPos pos) {
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomRavineCarver extends RavineCarver {
        CustomRavineCarver(Codec<RavineCarverConfig> codec) {
            super(codec);
        }

        protected boolean canAlwaysCarveBlock(RavineCarverConfig config, BlockState state) {
            return CaveWorld.isStoneOrWater(state);
        }
    }
}
