package zelesta.topka.features.module.impl.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CaveVinesHeadBlock;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.KelpBlock;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.ClientBlockChangeEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Chunk Finder",
    desc = "Marks player chunks",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public final class ChunkFinder extends Module {
    private static final int CHUNKS_PER_TICK = 2;
    private static final int ACTIVITY_WINDOW_MILLIS = 10000;
    private static final int MAX_FINDINGS = 192;
    private static final int MAX_SEEN_CHUNKS = 8192;
    private static final long RESCAN_INTERVAL_MILLIS = 30000L;
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Combined", "Base Chunks", "Live Activity", "Newly Loaded")
        .alias("Sus Chunks", "Base Chunks")
        .alias("New Chunks", "Newly Loaded");
    private final SliderSetting scanRadiusChunks = new SliderSetting(this, "Scan Radius (chunks)", 6.0F, 2.0F, 16.0F, 1.0F);
    private final BooleanSetting playerBlocks = new BooleanSetting(this, "Player Blocks", true);
    private final BooleanSetting lightAnomalies = new BooleanSetting(this, "Light Anomalies", true);
    private final BooleanSetting growthClusters = new BooleanSetting(this, "Growth Clusters", true);
    private final SliderSetting grownPlants = new SliderSetting(this, "Grown Plants", 6.0F, 2.0F, 30.0F, 1.0F)
        .setVisible(this.growthClusters::getValue);
    private final SliderSetting activityThreshold = new SliderSetting(this, "Activity Threshold", 6.0F, 3.0F, 30.0F, 1.0F);
    private final SliderSetting maxAnomalyY = new SliderSetting(this, "Max Anomaly Y", 30.0F, -60.0F, 100.0F, 5.0F);
    private final StringSetting keywords = new StringSetting(this, "Keywords", "владелец,owner,base,baza,clan,region");
    private final BooleanSetting anyNamedStand = new BooleanSetting(this, "Any named stand", false);
    private final BooleanSetting notifications = new BooleanSetting(this, "Notifications", true);
    private final BooleanSetting soundAlert = new BooleanSetting(this, "Sound Alert", true);
    private final BooleanSetting logToFile = new BooleanSetting(this, "Log to File", true);
    private final ColorSetting baseColor = new ColorSetting(this, "Base Color", -42645);
    private final ColorSetting susColor = new ColorSetting(this, "Sus Color", -20892);
    private final ColorSetting newChunkColor = new ColorSetting(this, "New Chunk Color", -13509130);
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final Set<ChunkPos> scanQueue = new LinkedHashSet<>();
    private final Set<ChunkPos> seenChunks = new LinkedHashSet<>();
    private final Map<ChunkPos, Finding> baseFindings = new LinkedHashMap<>();
    private final Map<ChunkPos, Finding> activityFindings = new LinkedHashMap<>();
    private final Map<ChunkPos, Finding> newChunkFindings = new LinkedHashMap<>();
    private final Map<ChunkPos, Map<Long, Long>> blockUpdateTimes = new HashMap<>();
    private final Map<ChunkPos, Long> lastScanTimes = new HashMap<>();
    private final Mutable mutable = new Mutable();
    private BlockPos lastSpotPos;
    private Finding finding;
    private long nextRefreshMillis;
    private long nextAnnounceMillis;
    private boolean initialScanDone;

    public ChunkFinder() {
        new ButtonSetting(this, "Test Chunk", this::addTestFinding);
        new ButtonSetting(
            this, "Save last waypoint", () -> FindReporter.saveWaypoint("Chunk finding", this.lastSpotPos, this.baseColor.getValue())
        );
        new ButtonSetting(this, "Open suschunks.txt", () -> FindReporter.openLog("suschunks.txt"));
        new ButtonSetting(this, "Clear Findings", this::clearFindings);
        ClientChunkEvents.CHUNK_LOAD
            .register(
                (clientWorld, worldChunk) -> {
                    if (this.isEnabled() && clientWorld == mc.world && mc.player != null) {
                        ChunkPos pos = worldChunk.getPos();
                        boolean flag2 = this.seenChunks.add(pos);
                        if (this.seenChunks.size() > MAX_SEEN_CHUNKS) {
                            this.seenChunks.remove(this.seenChunks.iterator().next());
                        }

                        if (this.isInScanRadius(pos)) {
                            if (this.scansBaseChunks()) {
                                this.scanQueue.add(pos);
                            }

                            if (this.initialScanDone && flag2 && this.mode.is("Newly Loaded")) {
                                BlockPos pos2 = new BlockPos(pos.getStartX() + 8, mc.player.getBlockY(), pos.getStartZ() + 8);
                                putBounded(
                                    this.newChunkFindings,
                                    pos,
                                    new Finding(pos2, "Loaded during this session", System.currentTimeMillis() + 45000L)
                                );
                            }
                        }
                    }
                }
            );
        ClientChunkEvents.CHUNK_UNLOAD.register((clientWorld2, worldChunk2) -> {
            if (clientWorld2 == mc.world) {
                ChunkPos pos3 = worldChunk2.getPos();
                this.scanQueue.remove(pos3);
                this.lastScanTimes.remove(pos3);
                this.baseFindings.remove(pos3);
                this.activityFindings.remove(pos3);
                this.newChunkFindings.remove(pos3);
                this.blockUpdateTimes.remove(pos3);
            }
        });
    }

    public List<BlockPos> clueSpots() {
        List<BlockPos> pos = new ArrayList<>();

        for (Finding spot : this.baseFindings.values()) {
            pos.add(spot.pos());
        }

        for (Finding spot3 : this.activityFindings.values()) {
            pos.add(spot3.pos());
        }

        return pos;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clearFindings();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clearFindings();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (!this.initialScanDone) {
                this.queueLoadedChunks(true);
                this.initialScanDone = true;
            }

            this.activityFindings.values().removeIf(spot -> spot.until <= currentTimeMillis);
            this.newChunkFindings.values().removeIf(spot3 -> spot3.until <= currentTimeMillis);
            if (!this.scansBaseChunks()) {
                this.scanQueue.clear();
            }

            if (currentTimeMillis >= this.nextRefreshMillis) {
                this.nextRefreshMillis = currentTimeMillis + 2500L;
                this.blockUpdateTimes.values().forEach(map6 -> map6.values().removeIf(l -> currentTimeMillis - l > 10000L));
                this.blockUpdateTimes.values().removeIf(Map::isEmpty);
                if (this.scansBaseChunks()) {
                    this.queueLoadedChunks(false);
                }
            }

            for (int i = 0; i < 2 && !this.scanQueue.isEmpty(); i++) {
                Iterator<ChunkPos> iterator = this.scanQueue.iterator();
                ChunkPos chunkPos = iterator.next();
                iterator.remove();
                if (this.isInScanRadius(chunkPos)) {
                    WorldChunk worldChunk = mc.world.getChunkManager().getWorldChunk(chunkPos.x, chunkPos.z);
                    if (worldChunk != null) {
                        this.lastScanTimes.put(chunkPos, currentTimeMillis);
                        Finding analyzeChunk = this.analyzeChunk(worldChunk);
                        if (analyzeChunk == null) {
                            this.baseFindings.remove(chunkPos);
                        } else {
                            boolean flag2 = !this.baseFindings.containsKey(chunkPos);
                            putBounded(this.baseFindings, chunkPos, analyzeChunk);
                            if (flag2) {
                                this.announceFinding(analyzeChunk, currentTimeMillis);
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onBlockChange(ClientBlockChangeEvent event) {
        if (mc.world != null && mc.player != null && this.scansLiveActivity()) {
            if (isBaseBlock(event.before) || isBaseBlock(event.after) || this.growthClusters.getValue() && (isFarmBlock(event.before) || isFarmBlock(event.after))) {
                ChunkPos chunkPos = new ChunkPos(event.pos);
                if (this.isInScanRadius(chunkPos)) {
                    long currentTimeMillis = System.currentTimeMillis();
                    Map<Long, Long> ifAbsent = this.blockUpdateTimes.computeIfAbsent(chunkPos, chunkPos2 -> new HashMap<>());
                    ifAbsent.values().removeIf(l -> currentTimeMillis - l > 10000L);
                    ifAbsent.put(event.pos.asLong(), currentTimeMillis);
                    if (ifAbsent.size() >= this.activityThreshold.getValue().intValue()) {
                        Finding spot = new Finding(event.pos.toImmutable(), ifAbsent.size() + " nearby block changes", currentTimeMillis + 30000L);
                        boolean flag2 = !this.activityFindings.containsKey(chunkPos);
                        putBounded(this.activityFindings, chunkPos, spot);
                        if (flag2) {
                            this.announceFinding(spot, currentTimeMillis);
                        }

                        ifAbsent.clear();
                    }
                }
            }
        }
    }

    private boolean isInScanRadius(ChunkPos chunkPos) {
        if (mc.player == null) {
            return false;
        } else {
            ChunkPos chunkPos2 = mc.player.getChunkPos();
            return Math.max(Math.abs(chunkPos2.x - chunkPos.x), Math.abs(chunkPos2.z - chunkPos.z)) <= this.scanRadiusChunks.getValue().intValue();
        }
    }

    private void queueLoadedChunks(boolean flag2) {
        ChunkPos chunkPos = mc.player.getChunkPos();
        int i = Math.min(this.scanRadiusChunks.getValue().intValue(), mc.options.getViewDistance().getValue());

        for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
                int chunkX = chunkPos.x + j;
                int chunkZ = chunkPos.z + k;
                if (mc.world.getChunkManager().getWorldChunk(chunkX, chunkZ) != null) {
                    ChunkPos chunkPos2 = new ChunkPos(chunkX, chunkZ);
                    if (flag2) {
                        this.seenChunks.add(chunkPos2);
                    }

                    Long lastScanTime = this.lastScanTimes.get(chunkPos2);
                    if (this.scansBaseChunks() && (lastScanTime == null || System.currentTimeMillis() - lastScanTime > 30000L)) {
                        this.scanQueue.add(chunkPos2);
                    }
                }
            }
        }
    }

    private Finding analyzeChunk(WorldChunk worldChunk) {
        ChunkPos pos = worldChunk.getPos();
        BlockPos namedArmorStand = this.locateNamedArmorStand(pos);
        if (namedArmorStand != null) {
            return new Finding(namedArmorStand, "Named armor stand", Long.MAX_VALUE);
        } else {
            boolean playerBlocks = this.playerBlocks.getValue();
            boolean lightAnomalies = this.lightAnomalies.getValue();
            boolean growthClusters = this.growthClusters.getValue();
            if (!playerBlocks && !lightAnomalies && !growthClusters) {
                return null;
            } else {
                ChunkSection[] sectionArray = worldChunk.getSectionArray();
                Mutable mutable = new Mutable();
                int i = 0;
                int i2 = 0;
                int i3 = 0;
                int i4 = 0;
                int i5 = 0;
                int i6 = 0;
                int i7 = 0;
                int i8 = 0;
                int i9 = 0;
                BlockPos immutable = null;
                BlockPos pos3 = null;
                int intValue = this.maxAnomalyY.getValue().intValue();
                boolean flag5 = sectionsContain(sectionArray, ChunkFinder::isTrialChamberBlock);
                boolean flag6 = sectionsContain(sectionArray, ChunkFinder::isDeepDarkBlock)
                    || mc.world.getBiome(new BlockPos(pos.getStartX() + 8, -51, pos.getStartZ() + 8)).matchesKey(BiomeKeys.DEEP_DARK);
                boolean flag7 = sectionsContain(sectionArray, ChunkFinder::isMineshaftBlock);

                for (int j = 0; j < sectionArray.length; j++) {
                    ChunkSection chunkSection = sectionArray[j];
                    if (chunkSection != null && !chunkSection.isEmpty() && chunkSection.hasAny(ChunkFinder::isBuiltBlock)) {
                        int i10 = worldChunk.getBottomY() + (j << 4);

                        for (int k = 0; k < 16; k++) {
                            for (int l = 0; l < 16; l++) {
                                for (int m = 0; m < 16; m++) {
                                    BlockState blockState = chunkSection.getBlockState(m, k, l);
                                    int y = i10 + k;
                                    mutable.set(pos.getStartX() + m, y, pos.getStartZ() + l);
                                    if (playerBlocks && y <= intValue && isBaseBlock(blockState) && !isPlayerPlacedBlock(blockState, flag5, flag6, flag7)) {
                                        if (blockState.isIn(BlockTags.BEDS)
                                            || blockState.isOf(Blocks.BEACON)
                                            || blockState.isOf(Blocks.ENCHANTING_TABLE)
                                            || blockState.isOf(Blocks.RESPAWN_ANCHOR)) {
                                            return new Finding(mutable.toImmutable(), "Placed " + blockState.getBlock().getName().getString(), Long.MAX_VALUE);
                                        }

                                        if (immutable == null) {
                                            immutable = mutable.toImmutable();
                                        }

                                        i++;
                                    }

                                    if (lightAnomalies && y <= intValue && isLightSource(blockState) && !isPlayerPlacedBlock(blockState, flag5, flag6, flag7)) {
                                        if (immutable == null) {
                                            immutable = mutable.toImmutable();
                                        }

                                        i2++;
                                    }

                                    if (growthClusters) {
                                        if (blockState.isOf(Blocks.AMETHYST_CLUSTER)) {
                                            if (pos3 == null) {
                                                pos3 = mutable.toImmutable();
                                            }

                                            i8++;
                                        } else if (isAmethystBud(blockState)) {
                                            i9++;
                                        } else if (isGrowthPlant(blockState)) {
                                            boolean isFullyGrown = this.isFullyGrown(worldChunk, blockState, mutable);
                                            if (isFullyGrown && pos3 == null) {
                                                pos3 = mutable.toImmutable();
                                            }

                                            if (blockState.isOf(Blocks.CAVE_VINES)) {
                                                i4++;
                                                if (isFullyGrown) {
                                                    i5++;
                                                }
                                            } else if (blockState.isOf(Blocks.COCOA)) {
                                                i6++;
                                                if (isFullyGrown) {
                                                    i7++;
                                                }
                                            } else if (isFullyGrown) {
                                                i3++;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (i < 4 && (i < 2 || i2 < 3)) {
                    if (isAtLeastFourFifths(i5, i4)) {
                        i3 += i5;
                    }

                    if (isAtLeastFourFifths(i7, i6)) {
                        i3 += i7;
                    }

                    boolean flag9 = i8 >= 12 && i8 >= i9 * 2;
                    return i3 < this.grownPlants.getValue().intValue() && !flag9
                        ? null
                        : new Finding(
                            pos3,
                            "Growth concentration (" + i3 + " fully grown plants, " + i8 + " amethyst clusters)",
                            Long.MAX_VALUE
                        );
                } else {
                    return new Finding(immutable, i + " built blocks, " + i2 + " lights below Y " + intValue, Long.MAX_VALUE);
                }
            }
        }
    }

    private BlockPos locateNamedArmorStand(ChunkPos chunkPos) {
        if (!this.playerBlocks.getValue()) {
            return null;
        } else {
            Box box = new Box(
                chunkPos.getStartX(),
                mc.world.getBottomY(),
                chunkPos.getStartZ(),
                chunkPos.getStartX() + 16,
                mc.world.getBottomY() + mc.world.getHeight(),
                chunkPos.getStartZ() + 16
            );
            String[] strings = this.keywords.getValue().toLowerCase(Locale.ROOT).split(",");

            for (ArmorStandEntity armorStandEntity : mc.world.getEntitiesByClass(ArmorStandEntity.class, box, Entity::hasCustomName)) {
                if (this.anyNamedStand.getValue()) {
                    return armorStandEntity.getBlockPos();
                }

                String text = armorStandEntity.getName().getString().toLowerCase(Locale.ROOT);

                for (String text2 : strings) {
                    if (!text2.isBlank() && text.contains(text2.trim())) {
                        return armorStandEntity.getBlockPos();
                    }
                }
            }

            return null;
        }
    }

    private static boolean isBuiltBlock(BlockState state) {
        return isBaseBlock(state) || isLightSource(state) || state.isOf(Blocks.AMETHYST_CLUSTER) || isAmethystBud(state) || isGrowthPlant(state);
    }

    private static boolean sectionsContain(ChunkSection[] chunkSections, Predicate<BlockState> predicate) {
        for (ChunkSection chunkSection : chunkSections) {
            if (chunkSection != null && !chunkSection.isEmpty() && chunkSection.hasAny(predicate)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isTrialChamberBlock(BlockState state) {
        return state.isOf(Blocks.TRIAL_SPAWNER)
            || state.isOf(Blocks.VAULT)
            || state.isOf(Blocks.TUFF_BRICKS)
            || state.isOf(Blocks.CHISELED_TUFF_BRICKS)
            || state.isOf(Blocks.POLISHED_TUFF);
    }

    private static boolean isDeepDarkBlock(BlockState state) {
        return state.isOf(Blocks.SCULK)
            || state.isOf(Blocks.SCULK_SENSOR)
            || state.isOf(Blocks.SCULK_SHRIEKER)
            || state.isOf(Blocks.SCULK_CATALYST)
            || state.isOf(Blocks.REINFORCED_DEEPSLATE)
            || state.isOf(Blocks.CRACKED_DEEPSLATE_BRICKS)
            || state.isOf(Blocks.CRACKED_DEEPSLATE_TILES);
    }

    private static boolean isMineshaftBlock(BlockState state) {
        return state.isOf(Blocks.COBWEB) || state.isOf(Blocks.RAIL);
    }

    private static boolean isPlayerPlacedBlock(BlockState state, boolean flag2, boolean flag3, boolean flag4) {
        boolean flag5 = state.isOf(Blocks.TORCH) || state.isOf(Blocks.WALL_TORCH);
        if (flag2 && state.isIn(BlockTags.BEDS)) {
            return true;
        } else {
            return flag4 && flag5
                ? true
                : flag3
                    && (
                        flag5
                            || state.isOf(Blocks.POLISHED_DEEPSLATE)
                            || state.isOf(Blocks.DEEPSLATE_TILES)
                            || state.isOf(Blocks.DEEPSLATE_BRICKS)
                            || state.isOf(Blocks.GLASS)
                            || state.isOf(Blocks.STICKY_PISTON)
                            || state.isOf(Blocks.REDSTONE_LAMP)
                            || state.isOf(Blocks.SOUL_LANTERN)
                    );
        }
    }

    private static boolean isAmethystBud(BlockState state) {
        return state.isOf(Blocks.SMALL_AMETHYST_BUD) || state.isOf(Blocks.MEDIUM_AMETHYST_BUD) || state.isOf(Blocks.LARGE_AMETHYST_BUD);
    }

    private static boolean isAtLeastFourFifths(int i, int i2) {
        return i * 5 >= i2 * 4;
    }

    private static boolean isBaseBlock(BlockState state) {
        return state.isIn(BlockTags.BEDS)
            || state.isOf(Blocks.BEACON)
            || state.isOf(Blocks.ENCHANTING_TABLE)
            || state.isOf(Blocks.RESPAWN_ANCHOR)
            || state.isOf(Blocks.ANVIL)
            || state.isOf(Blocks.STICKY_PISTON)
            || state.isOf(Blocks.PISTON)
            || state.isOf(Blocks.OBSERVER)
            || state.isOf(Blocks.POLISHED_DEEPSLATE)
            || state.isOf(Blocks.DEEPSLATE_TILES)
            || state.isOf(Blocks.DEEPSLATE_BRICKS)
            || state.isOf(Blocks.SMOOTH_STONE)
            || state.isOf(Blocks.GLASS);
    }

    private static boolean isLightSource(BlockState state) {
        return state.isOf(Blocks.REDSTONE_LAMP)
            || state.isOf(Blocks.LANTERN)
            || state.isOf(Blocks.SOUL_LANTERN)
            || state.isOf(Blocks.SEA_LANTERN)
            || state.isOf(Blocks.SHROOMLIGHT)
            || state.isOf(Blocks.TORCH)
            || state.isOf(Blocks.WALL_TORCH);
    }

    private static boolean isGrowthPlant(BlockState state) {
        return state.isOf(Blocks.KELP) || state.isOf(Blocks.CAVE_VINES) || state.isOf(Blocks.VINE) || state.isOf(Blocks.COCOA);
    }

    private boolean isFullyGrown(WorldChunk worldChunk, BlockState state, BlockPos pos) {
        if (state.isOf(Blocks.KELP)) {
            return state.get(KelpBlock.AGE) == 25;
        } else if (state.isOf(Blocks.CAVE_VINES)) {
            return state.get(CaveVinesHeadBlock.AGE) == 25;
        } else if (state.isOf(Blocks.COCOA)) {
            return state.get(CocoaBlock.AGE) == 2;
        } else {
            BlockState blockState = worldChunk.getBlockState(this.mutable.set(pos).move(0, -1, 0));
            if (!blockState.isOf(Blocks.VINE) && !blockState.isAir()) {
                int dy = 1;

                while (dy < 7 && worldChunk.getBlockState(this.mutable.set(pos).move(0, dy, 0)).isOf(Blocks.VINE)) {
                    dy++;
                }

                return dy == 7;
            } else {
                return false;
            }
        }
    }

    private static boolean isFarmBlock(BlockState state) {
        return state.isIn(BlockTags.CROPS)
            || state.isOf(Blocks.AMETHYST_CLUSTER)
            || state.isOf(Blocks.NETHER_WART)
            || state.isOf(Blocks.PUMPKIN_STEM)
            || state.isOf(Blocks.MELON_STEM);
    }

    private void announceFinding(Finding spot, long l) {
        this.lastSpotPos = spot.pos;
        String text3 = spot.reason + " at " + FindReporter.coordinates(spot.pos);
        if (l >= this.nextAnnounceMillis) {
            this.nextAnnounceMillis = l + 1200L;
            FindReporter.announce("Chunk Finder", text3, this.notifications.getValue());
            if (this.soundAlert.getValue()) {
                mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.6F, 1.4F);
            }
        }

        if (this.logToFile.getValue()) {
            FindReporter.log("suschunks.txt", text3);
        }
    }

    private static void putBounded(Map<ChunkPos, Finding> map6, ChunkPos chunkPos, Finding spot) {
        map6.put(chunkPos, spot);
        if (map6.size() > MAX_FINDINGS) {
            map6.remove(map6.keySet().iterator().next());
        }
    }

    private boolean scansBaseChunks() {
        return this.mode.is("Combined") || this.mode.is("Base Chunks");
    }

    private boolean scansLiveActivity() {
        return this.mode.is("Combined") || this.mode.is("Live Activity");
    }

    private void addTestFinding() {
        if (mc.player != null && this.isEnabled()) {
            BlockPos ofFloored = BlockPos.ofFloored(mc.player.getEntityPos().add(mc.player.getRotationVec(1.0F).multiply(12.0)));
            this.finding = new Finding(ofFloored.withY(mc.player.getBlockY()), "Test", System.currentTimeMillis() + 15000L);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world != null && mc.player != null) {
            if (this.scansBaseChunks()) {
                this.draw(event, this.baseFindings, this.baseColor.getValue());
            }

            if (this.scansLiveActivity()) {
                this.draw(event, this.activityFindings, this.susColor.getValue());
            }

            if (this.mode.is("Newly Loaded")) {
                this.draw(event, this.newChunkFindings, this.newChunkColor.getValue());
            }

            if (this.finding != null && this.finding.until > System.currentTimeMillis()) {
                BoxRenderer.draw(
                    event,
                    this.bufferAllocator,
                    getHighlightBox(new ChunkPos(this.finding.pos), this.finding),
                    this.newChunkColor.getValue(),
                    true,
                    true,
                    false,
                    0.0F,
                    0.0F,
                    60,
                    245
                );
            }
        }
    }

    private void draw(EventRender3D event, Map<ChunkPos, Finding> map6, int i) {
        List<Box> boxs = new ArrayList<>();
        map6.forEach((chunkPos, spot) -> {
            if (this.isInScanRadius(chunkPos)) {
                boxs.add(getHighlightBox(chunkPos, spot));
            }
        });
        BoxRenderer.draw(event, this.bufferAllocator, boxs, i, true, true, false, 0.0F, 0.0F, 40, 200);
    }

    private static Box getHighlightBox(ChunkPos chunkPos, Finding spot) {
        double y1 = spot.pos.getY() + 0.08;
        return new Box(chunkPos.getStartX(), y1, chunkPos.getStartZ(), chunkPos.getStartX() + 16, y1 + 0.12, chunkPos.getStartZ() + 16);
    }

    private void clearFindings() {
        this.scanQueue.clear();
        this.seenChunks.clear();
        this.baseFindings.clear();
        this.activityFindings.clear();
        this.newChunkFindings.clear();
        this.blockUpdateTimes.clear();
        this.lastScanTimes.clear();
        this.lastSpotPos = null;
        this.finding = null;
        this.nextRefreshMillis = 0L;
        this.nextAnnounceMillis = 0L;
        this.initialScanDone = false;
    }

    @Environment(EnvType.CLIENT)
    private record Finding(BlockPos pos, String reason, long until) {
    }
}
