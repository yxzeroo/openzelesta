package zelesta.topka.features.module.impl.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Spawner Radar",
    desc = "Marks loaded spawners",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public final class SpawnerRadar extends Module {
    private final SliderSetting radarRangeChunks = new SliderSetting(this, "Radar Range (chunks)", 8.0F, 2.0F, 16.0F, 1.0F);
    private final BooleanSetting hideNatural = new BooleanSetting(this, "Hide Natural", true);
    private final BooleanSetting spawnerSoundAlert = new BooleanSetting(this, "Spawner Sound Alert", true);
    private final BooleanSetting notifications = new BooleanSetting(this, "Notifications", true);
    private final BooleanSetting logToFile = new BooleanSetting(this, "Log to File", true);
    private final ColorSetting spawnerColor = new ColorSetting(this, "Spawner Color", -29873);
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private final ArrayDeque<ChunkPos> chunkQueue = new ArrayDeque<>();
    private final Set<BlockPos> foundSpawners = new LinkedHashSet<>();
    private final Set<BlockPos> naturalSpawners = new LinkedHashSet<>();
    private BlockPos lastSpawnerPos;
    private long nextRefreshMillis;
    private long nextAnnounceMillis;

    public SpawnerRadar() {
        new ButtonSetting(
            this, "Save last waypoint", () -> FindReporter.saveWaypoint("Spawner", this.lastSpawnerPos, this.spawnerColor.getValue())
        );
        new ButtonSetting(this, "Open spawners.txt", () -> FindReporter.openLog("spawners.txt"));
        new ButtonSetting(this, "Clear Findings", this::clearSpawners);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clearSpawners();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clearSpawners();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (this.chunkQueue.isEmpty() && currentTimeMillis >= this.nextRefreshMillis) {
                this.nextRefreshMillis = currentTimeMillis + 2500L;
                this.foundSpawners.removeIf(pos -> !(mc.world.getBlockEntity(pos) instanceof MobSpawnerBlockEntity));
                ChunkPos chunkPos = mc.player.getChunkPos();
                int i = Math.min(this.radarRangeChunks.getValue().intValue(), mc.options.getViewDistance().getValue());

                for (int j = -i; j <= i; j++) {
                    for (int k = -i; k <= i; k++) {
                        this.chunkQueue.addLast(new ChunkPos(chunkPos.x + j, chunkPos.z + k));
                    }
                }
            }

            for (int l = 0; l < 12 && !this.chunkQueue.isEmpty(); l++) {
                ChunkPos removeFirst = this.chunkQueue.removeFirst();
                WorldChunk worldChunk = mc.world.getChunkManager().getWorldChunk(removeFirst.x, removeFirst.z);
                if (worldChunk != null) {
                    for (Entry<BlockPos, BlockEntity> entry : worldChunk.getBlockEntities().entrySet()) {
                        if (entry.getValue() instanceof MobSpawnerBlockEntity mobSpawnerBlockEntity) {
                            BlockPos immutable = entry.getKey().toImmutable();
                            if (!this.foundSpawners.contains(immutable) && !this.naturalSpawners.contains(immutable)) {
                                if (this.hideNatural.getValue()) {
                                    if (!NaturalSpawners.loadedAround(mc.world, immutable)) {
                                        continue;
                                    }

                                    if (NaturalSpawners.natural(mc.world, this.spawnedEntityId(mobSpawnerBlockEntity), immutable)) {
                                        this.naturalSpawners.add(immutable);
                                        continue;
                                    }
                                }

                                this.foundSpawners.add(immutable);
                                String string = this.spawnerName(mobSpawnerBlockEntity, immutable);
                                this.lastSpawnerPos = immutable;
                                String text = string + " at " + FindReporter.coordinates(immutable);
                                if (currentTimeMillis >= this.nextAnnounceMillis) {
                                    this.nextAnnounceMillis = currentTimeMillis + 850L;
                                    FindReporter.announce("Spawner Radar", text, this.notifications.getValue());
                                    if (this.spawnerSoundAlert.getValue()) {
                                        mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7F, 0.85F);
                                    }
                                }

                                if (this.logToFile.getValue()) {
                                    FindReporter.log("spawners.txt", text);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private String spawnerName(MobSpawnerBlockEntity mobSpawnerBlockEntity, BlockPos pos) {
        try {
            Entity renderedEntity = mobSpawnerBlockEntity.getLogic().getRenderedEntity(mc.world, pos);
            if (renderedEntity != null) {
                return renderedEntity.getName().getString() + " spawner";
            }
        } catch (RuntimeException ignored) {
        }

        String spawnedEntityId = this.spawnedEntityId(mobSpawnerBlockEntity);
        if (spawnedEntityId.isEmpty()) {
            return "Spawner";
        } else {
            String text2 = spawnedEntityId.replace('_', ' ');
            char c = Character.toUpperCase(text2.charAt(0));
            String text3 = text2.substring(1);
            return c + text3 + " spawner";
        }
    }

    private String spawnedEntityId(MobSpawnerBlockEntity mobSpawnerBlockEntity) {
        return mobSpawnerBlockEntity.toInitialChunkDataNbt(mc.world.getRegistryManager())
            .getCompoundOrEmpty("SpawnData")
            .getCompoundOrEmpty("entity")
            .getString("id", "")
            .replace("minecraft:", "");
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world != null && mc.player != null) {
            List<Box> boxs = new ArrayList<>();

            for (BlockPos foundSpawner : this.foundSpawners) {
                if (foundSpawner.isWithinDistance(mc.player.getBlockPos(), this.radarRangeChunks.getValue() * 16.0F + 16.0F)) {
                    boxs.add(new Box(foundSpawner).expand(0.035));
                }
            }

            BoxRenderer.draw(event, this.bufferAllocator, boxs, this.spawnerColor.getValue(), true, true, false, 0.0F, 0.0F, 45, 220);
        }
    }

    private void clearSpawners() {
        this.chunkQueue.clear();
        this.foundSpawners.clear();
        this.naturalSpawners.clear();
        this.lastSpawnerPos = null;
        this.nextRefreshMillis = 0L;
        this.nextAnnounceMillis = 0L;
    }
}
