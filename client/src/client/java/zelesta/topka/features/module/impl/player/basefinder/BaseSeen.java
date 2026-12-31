package zelesta.topka.features.module.impl.player.basefinder;

import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BaseSeen {
    private static final int MAX_ENTRIES = 120000;
    private final Long2LongLinkedOpenHashMap long2LongLinkedOpenHashMap = new Long2LongLinkedOpenHashMap();
    private String worldId = "";

    public void world(String worldId) {
        if (!worldId.equals(this.worldId)) {
            this.worldId = worldId;
            this.long2LongLinkedOpenHashMap.clear();
        }
    }

    public static long bit(int i, int i2, int i3) {
        return 1L << i2 * 16 + i3 * 4 + i;
    }

    public void add(Spot spot) {
        if (spot.cubes != 0L) {
            long l = BaseSites.key(spot.x, spot.layer, spot.z);
            this.long2LongLinkedOpenHashMap.putAndMoveToLast(l, this.long2LongLinkedOpenHashMap.get(l) | spot.cubes);
            if (this.long2LongLinkedOpenHashMap.size() > MAX_ENTRIES) {
                this.long2LongLinkedOpenHashMap.removeFirstLong();
            }
        }
    }

    public boolean has(int i, int i2, int i3) {
        long l = this.long2LongLinkedOpenHashMap.get(BaseSites.key(i >> 2, i2, i3 >> 2));
        long l2 = 281479271743489L * bit(i & 3, 0, i3 & 3);
        return (l & l2) == l2;
    }

    public boolean complete(int i, int i2, int i3) {
        return this.long2LongLinkedOpenHashMap.get(BaseSites.key(i, i2, i3)) == -1L;
    }

    @Environment(EnvType.CLIENT)
    public record Spot(int x, int layer, int z, long cubes) {
    }
}
