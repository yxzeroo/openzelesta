package zelesta.topka.features.module.impl.player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.StringJoiner;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.utils.FindReporter;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Stash Finder",
    desc = "Finds chest stashes",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public final class StashFinder extends Module {
    private static final int CHUNKS_PER_TICK = 12;
    private static final int CLUSTER_DISTANCE = 8;
    private static final int MAX_REPORTED_BLOCKS = 16384;
    private final BooleanSetting storageClusters = new BooleanSetting(this, "Storage Clusters", true);
    private final SliderSetting minContainers = new SliderSetting(this, "Min Containers", 5.0F, 1.0F, 30.0F, 1.0F);
    private final SliderSetting intervalSec = new SliderSetting(this, "Interval (sec)", 5.0F, 1.0F, 60.0F, 1.0F);
    private final SliderSetting scanRadiusChunks = new SliderSetting(this, "Scan Radius (chunks)", 6.0F, 2.0F, 16.0F, 1.0F);
    private final BooleanSetting deepVaultHunter = new BooleanSetting(this, "Deep Vault Hunter", false);
    private final SliderSetting vaultMaxY = new SliderSetting(this, "Vault Max Y", 10.0F, -60.0F, 60.0F, 5.0F)
        .setVisible(this.deepVaultHunter::getValue);
    private final BooleanSetting notifications = new BooleanSetting(this, "Notifications", true);
    private final BooleanSetting soundAlert = new BooleanSetting(this, "Sound Alert", true);
    private final BooleanSetting logToStashesTxt = new BooleanSetting(this, "Log to stashes.txt", true);
    private final ModeSetting espMode = new ModeSetting(this, "ESP Mode", "Chunk Box", "Storage Outline", "Both");
    private final ModeSetting colorMode = new ModeSetting(this, "Color mode", "Theme", "Gold", "Custom");
    private final ColorSetting customColor = new ColorSetting(this, "Custom color", -10496).setVisible(() -> this.colorMode.is("Custom"));
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final ArrayDeque<ChunkPos> chunkQueue = new ArrayDeque<>();
    private final Map<Long, Map<BlockPos, Storage>> containersByChunk = new LinkedHashMap<>();
    private final Set<BlockPos> reportedBlocks = new LinkedHashSet<>();
    private List<Stash> stashes = List.of();
    private BlockPos lastStashPos;
    private BlockPos testMarkerPos;
    private long testMarkerExpiry;
    private long nextScanTime;
    private boolean scanning;

    public StashFinder() {
        new ButtonSetting(this, "Scan now", this::scanNow);
        new ButtonSetting(this, "Test Marker", this::showTestMarker);
        new ButtonSetting(
            this, "Save last waypoint", () -> FindReporter.saveWaypoint("Stash", this.lastStashPos, this.getMarkerColor())
        );
        new ButtonSetting(this, "Open stashes.txt", () -> FindReporter.openLog("stashes.txt"));
        new ButtonSetting(this, "Clear found", this::reset);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (!this.scanning && System.currentTimeMillis() >= this.nextScanTime) {
                this.startScan();
            }

            if (this.scanning) {
                for (int i = 0; i < CHUNKS_PER_TICK && !this.chunkQueue.isEmpty(); i++) {
                    ChunkPos removeFirst = this.chunkQueue.removeFirst();
                    WorldChunk worldChunk = mc.world.getChunkManager().getWorldChunk(removeFirst.x, removeFirst.z);
                    if (worldChunk != null) {
                        for (BlockEntity blockEntity : worldChunk.getBlockEntities().values()) {
                            Storage type = Storage.of(blockEntity);
                            if (type != null) {
                                BlockPos immutable = blockEntity.getPos().toImmutable();
                                this.containersByChunk.computeIfAbsent(removeFirst.toLong(), l -> new LinkedHashMap<>()).put(immutable, type);
                            }
                        }
                    }
                }

                if (this.chunkQueue.isEmpty()) {
                    this.finishScan();
                }
            }
        }
    }

    private void scanNow() {
        if (this.isEnabled() && mc.player != null && mc.world != null) {
            this.startScan();
        } else {
            ChatUtil.addChatMessage("Enable Stash Finder in a world to scan.");
        }
    }

    private void startScan() {
        this.chunkQueue.clear();
        this.containersByChunk.clear();
        ChunkPos chunkPos = mc.player.getChunkPos();
        int i = Math.min(this.scanRadiusChunks.getValue().intValue(), mc.options.getViewDistance().getValue());

        for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
                this.chunkQueue.addLast(new ChunkPos(chunkPos.x + j, chunkPos.z + k));
            }
        }

        this.scanning = true;
    }

    private void finishScan() {
        this.scanning = false;
        this.nextScanTime = System.currentTimeMillis() + (long)(this.intervalSec.getValue() * 1000.0F);
        List<Stash> spots = new ArrayList<>();

        for (Entry<Long, Map<BlockPos, Storage>> entry : this.containersByChunk.entrySet()) {
            ChunkPos chunkPos = new ChunkPos(entry.getKey());
            if (mc.world.getChunkManager().getWorldChunk(chunkPos.x, chunkPos.z) == null) {
                ((Map)entry.getValue()).clear();
            }
        }

        for (Map<BlockPos, Storage> map2 : this.containersByChunk.values()) {
            while (!map2.isEmpty()) {
                Entry<BlockPos, Storage> entry2 = (Entry)map2.entrySet().iterator().next();
                BlockPos pos = entry2.getKey();
                Storage type = entry2.getValue();
                map2.remove(pos);
                Stash spot = this.group(pos, type);
                if (this.storageClusters.getValue() && spot.commonStorage >= this.minContainers.getValue().intValue() || spot.vault) {
                    spots.add(spot);
                }
            }
        }

        this.containersByChunk.clear();
        this.stashes = List.copyOf(spots);
        int i = 0;

        for (Stash stash : this.stashes) {
            boolean flag2 = stash.blocks.stream().anyMatch(this.reportedBlocks::contains);
            this.reportedBlocks.addAll(stash.blocks);
            if (!flag2) {
                this.lastStashPos = stash.pos;
                String text3 = stash.details + " at " + FindReporter.coordinates(stash.pos);
                if (i++ < 3) {
                    FindReporter.announce("Stash Finder", text3, this.notifications.getValue());
                }

                if (this.logToStashesTxt.getValue()) {
                    FindReporter.log("stashes.txt", text3);
                }
            }
        }

        while (this.reportedBlocks.size() > MAX_REPORTED_BLOCKS) {
            this.reportedBlocks.remove(this.reportedBlocks.iterator().next());
        }

        if (i > 3) {
            ChatUtil.addChatMessage("[Stash Finder] " + (i - 3) + " additional groups marked.");
        }

        if (i > 0 && this.soundAlert.getValue()) {
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.8F, 1.4F);
        }
    }

    private Stash group(BlockPos pos, Storage type) {
        ArrayDeque<BlockPos> arrayDeque = new ArrayDeque<>();
        EnumMap<Storage, Integer> enumMap = new EnumMap<>(Storage.class);
        List<BlockPos> pos2 = new ArrayList<>();
        Box union = new Box(pos);
        arrayDeque.add(pos);
        pos2.add(pos);
        enumMap.put(type, 1);

        while (!arrayDeque.isEmpty()) {
            BlockPos removeFirst = arrayDeque.removeFirst();

            for (int i = removeFirst.getX() - 8 >> 4; i <= removeFirst.getX() + 8 >> 4; i++) {
                for (int j = removeFirst.getZ() - 8 >> 4; j <= removeFirst.getZ() + 8 >> 4; j++) {
                    Map<BlockPos, Storage> map2 = this.containersByChunk.get(ChunkPos.toLong(i, j));
                    if (map2 != null) {
                        Iterator<Entry<BlockPos, Storage>> iterator = map2.entrySet().iterator();

                        while (iterator.hasNext()) {
                            Entry<BlockPos, Storage> entry = (Entry)iterator.next();
                            BlockPos pos3 = entry.getKey();
                            if (pos3.isWithinDistance(removeFirst, 8.01)) {
                                enumMap.merge(entry.getValue(), 1, Integer::sum);
                                union = union.union(new Box(pos3));
                                pos2.add(pos3);
                                arrayDeque.addLast(pos3);
                                iterator.remove();
                            }
                        }
                    }
                }
            }
        }

        int commonStorage = pos2.size() - enumMap.getOrDefault(Storage.ENDER_CHEST, 0);
        boolean vault = this.deepVaultHunter.getValue()
            && pos2.stream()
                .anyMatch(
                    pos4 -> pos4.getY() <= this.vaultMaxY.getValue()
                        && (
                            mc.world.getBlockEntity(pos4) instanceof ShulkerBoxBlockEntity
                                || mc.world.getBlockEntity(pos4) instanceof EnderChestBlockEntity
                        )
                );
        StringJoiner stringJoiner = new StringJoiner(", ", vault ? "Deep vault (" : "Storage cluster (", ")");
        enumMap.forEach((type2, i2) -> {
            stringJoiner.add(i2 + " " + (i2 == 1 ? type2.singular : type2.plural));
        });
        Vec3d center = union.getCenter();
        BlockPos pos5 = pos2.stream()
            .min(Comparator.comparingDouble(pos6 -> pos6.getSquaredDistance(center.x, center.y, center.z)))
            .orElse(pos);
        return new Stash(pos5, union.expand(0.06), List.copyOf(pos2), commonStorage, vault, stringJoiner.toString());
    }

    private void showTestMarker() {
        if (mc.player != null && this.isEnabled()) {
            this.testMarkerPos = BlockPos.ofFloored(mc.player.getEyePos().add(mc.player.getRotationVec(1.0F).multiply(5.0)));
            this.testMarkerExpiry = System.currentTimeMillis() + 12000L;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world != null && mc.player != null) {
            List<Box> boxs = new ArrayList<>();
            List<Box> boxs2 = new ArrayList<>();
            boolean flag2 = !this.espMode.is("Storage Outline");
            boolean flag3 = !this.espMode.is("Chunk Box");

            for (Stash spot : this.stashes) {
                if (flag2 && spot.pos.isWithinDistance(mc.player.getBlockPos(), 192.0)) {
                    boxs.add(spot.bounds);
                }

                if (flag3) {
                    for (BlockPos block : spot.blocks) {
                        if (block.isWithinDistance(mc.player.getBlockPos(), 96.0)) {
                            boxs2.add(new Box(block).expand(0.015));
                        }
                    }
                }
            }

            if (this.testMarkerPos != null && System.currentTimeMillis() < this.testMarkerExpiry) {
                boxs.add(new Box(this.testMarkerPos).expand(0.08));
            }

            int markerColor = this.getMarkerColor();
            BoxRenderer.draw(event, this.bufferAllocator, boxs, markerColor, true, true, false, 0.0F, 0.0F, 32, 215);
            BoxRenderer.draw(event, this.bufferAllocator, boxs2, markerColor, false, true, false, 0.0F, 0.0F, 0, 205);
        }
    }

    private int getMarkerColor() {
        return switch (this.colorMode.getValue()) {
            case "Gold" -> -10496;
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private void reset() {
        this.chunkQueue.clear();
        this.containersByChunk.clear();
        this.reportedBlocks.clear();
        this.stashes = List.of();
        this.lastStashPos = null;
        this.testMarkerPos = null;
        this.nextScanTime = 0L;
        this.scanning = false;
    }

    @Environment(EnvType.CLIENT)
    private record Stash(BlockPos pos, Box bounds, List<BlockPos> blocks, int commonStorage, boolean vault, String details) {
    }

    @Environment(EnvType.CLIENT)
    private static enum Storage {
        CHEST("chest", "chests"),
        BARREL("barrel", "barrels"),
        SHULKER("shulker", "shulkers"),
        HOPPER("hopper", "hoppers"),
        FURNACE("furnace", "furnaces"),
        ENDER_CHEST("ender chest", "ender chests");

        private final String singular;
        private final String plural;

        private Storage(String singular, String plural) {
            this.singular = singular;
            this.plural = plural;
        }

        static Storage of(BlockEntity blockEntity) {
            return switch (blockEntity) {
                case ChestBlockEntity chestBlockEntity -> CHEST;
                case BarrelBlockEntity barrelBlockEntity -> BARREL;
                case ShulkerBoxBlockEntity shulkerBoxBlockEntity -> SHULKER;
                case HopperBlockEntity hopperBlockEntity -> HOPPER;
                case AbstractFurnaceBlockEntity abstractFurnaceBlockEntity -> FURNACE;
                case EnderChestBlockEntity enderChestBlockEntity -> ENDER_CHEST;
                default -> null;
            };
        }
    }
}
