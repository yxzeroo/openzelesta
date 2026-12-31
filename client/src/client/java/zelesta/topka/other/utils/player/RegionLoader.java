package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;

@Environment(EnvType.CLIENT)
public final class RegionLoader {
    private static Entity target;

    private RegionLoader() {
    }

    public static boolean isActive() {
        return target != null;
    }

    public static Entity getTarget() {
        return target;
    }

    public static boolean start(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == null || client.player == null || client.world == null) {
            return false;
        } else if (entity != client.player && !entity.isRemoved()) {
            target = entity;
            client.setCameraEntity(entity);
            if (client.worldRenderer != null) {
                client.worldRenderer.scheduleTerrainUpdate();
            }

            return true;
        } else {
            return false;
        }
    }

    public static boolean isTerrainLoaded(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity != null && client.world != null) {
            ChunkPos chunkPos = entity.getChunkPos();
            return client.world.getChunkManager().getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false) != null;
        } else {
            return false;
        }
    }

    public static int loadedChunksAround(Entity entity, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity != null && client.world != null) {
            ChunkPos chunkPos = entity.getChunkPos();
            int i2 = 0;

            for (int j = -i; j <= i; j++) {
                for (int k = -i; k <= i; k++) {
                    if (client.world.getChunkManager().getChunk(chunkPos.x + j, chunkPos.z + k, ChunkStatus.FULL, false) != null) {
                        i2++;
                    }
                }
            }

            return i2;
        } else {
            return 0;
        }
    }

    public static int chunksInSquare(int i) {
        int i2 = i * 2 + 1;
        return i2 * i2;
    }

    public static void stop() {
        MinecraftClient client = MinecraftClient.getInstance();
        target = null;
        if (client.player != null) {
            client.setCameraEntity(client.player);
        }
    }

    public static void reset() {
        target = null;
    }

    public static boolean validate() {
        if (target == null) {
            return false;
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null
                && client.world != null
                && !target.isRemoved()
                && target.getEntityWorld() == client.world
                && !(target instanceof LivingEntity entity && !entity.isAlive())) {
                if (client.getCameraEntity() != target) {
                    client.setCameraEntity(target);
                }

                return false;
            } else {
                stop();
                return true;
            }
        }
    }
}
