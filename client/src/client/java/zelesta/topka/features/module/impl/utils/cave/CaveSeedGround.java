package zelesta.topka.features.module.impl.utils.cave;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class CaveSeedGround {
    public static final byte AIR = 0;
    public static final byte ROCK = 1;
    public static final byte WATER = 2;
    public static final byte LAVA = 3;
    public static final byte UNKNOWN = 4;
    public static final int BASE = -64;
    public static final int TOP = 64;
    private static final int MAX_CACHED_CHUNKS = 2500;
    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, action -> {
        Thread thread = new Thread(action, "Zelesta cave seed ground " + THREAD_COUNTER.incrementAndGet());
        thread.setDaemon(true);
        thread.setPriority(2);
        return thread;
    });
    @Nullable
    private static CaveSeedGround caveSeedGround;
    public final long seed;
    private final Map<Long, CaveGround> grounds = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> requested = new ConcurrentHashMap<>();
    private final AtomicInteger busyCount = new AtomicInteger();

    private CaveSeedGround(long seed) {
        this.seed = seed;
    }

    public static synchronized void release() {
        caveSeedGround = null;
    }

    public static synchronized CaveSeedGround of(long seed) {
        if (caveSeedGround == null || caveSeedGround.seed != seed) {
            caveSeedGround = new CaveSeedGround(seed);
        }

        return caveSeedGround;
    }

    private static long chunkKey(int i, int i2) {
        return (long)i << 32 | i2 & 4294967295L;
    }

    public boolean want(int i, int i2) {
        long l = chunkKey(i, i2);
        if (this.grounds.containsKey(l)) {
            return true;
        } else {
            if (this.requested.putIfAbsent(l, Boolean.TRUE) == null) {
                this.busyCount.incrementAndGet();
                EXECUTOR.execute(() -> {
                    try {
                        this.grounds.put(l, CaveWorld.of(this.seed).ground(i, i2));
                    } catch (RuntimeException exception) {
                        CaveLog.LOGGER.warn("CaveSeed ground of chunk {} {} failed", new Object[]{i, i2, exception});
                    } finally {
                        this.busyCount.decrementAndGet();
                    }
                });
            }

            return false;
        }
    }

    public int want(int i, int i2, int i3) {
        int i4 = 0;

        for (int j = 0; j <= i3; j++) {
            for (int k = -j; k <= j; k++) {
                for (int l = -j; l <= j; l++) {
                    if (Math.max(Math.abs(k), Math.abs(l)) == j && !this.want(i + k, i2 + l)) {
                        i4++;
                    }
                }
            }
        }

        if (this.grounds.size() > MAX_CACHED_CHUNKS) {
            this.grounds
                .keySet()
                .removeIf(l2 -> Math.abs((int)(l2 >> 32) - i) > i3 + 10 || Math.abs((int)l2.longValue() - i2) > i3 + 10);
            this.requested.keySet().retainAll(this.grounds.keySet());
        }

        return i4;
    }

    public int waiting() {
        return this.busyCount.get();
    }

    public boolean has(int i, int i2) {
        return this.grounds.containsKey(chunkKey(i, i2));
    }

    public byte at(int i, int i2, int i3) {
        if (i2 >= -64 && i2 < 64) {
            CaveGround caveGround = this.grounds.get(chunkKey(i >> 4, i3 >> 4));
            if (caveGround == null) {
                return 4;
            } else {
                int i4 = i & 15;
                int i5 = i2 - -64;
                int i6 = i3 & 15;
                return (byte)(
                    CaveGround.get(caveGround.air, i4, i5, i6)
                        ? 0
                        : (CaveGround.get(caveGround.water, i4, i5, i6) ? 2 : (CaveGround.get(caveGround.lava, i4, i5, i6) ? 3 : 1))
                );
            }
        } else {
            return 4;
        }
    }

    public ChunkView chunk(int i, int i2) {
        CaveGround caveGround = this.grounds.get(chunkKey(i, i2));
        return caveGround == null ? null : new ChunkView(caveGround);
    }

    public int surface(int i, int i2) {
        return CaveWorld.of(this.seed).surface(i, i2);
    }

    public static List<Spot> dug() {
        return CaveRuntime.dug();
    }

    @Nullable
    public static Long seedHere() {
        return CaveRuntime.seedHere();
    }

    @Environment(EnvType.CLIENT)
    public static final class ChunkView {
        private final CaveGround caveGround;

        private ChunkView(CaveGround caveGround) {
            this.caveGround = caveGround;
        }

        public byte at(int i, int i2, int i3) {
            if (i2 >= -64 && i2 < 64) {
                int i4 = i2 - -64;
                return (byte)(
                    CaveGround.get(this.caveGround.air, i, i4, i3)
                        ? 0
                        : (
                            CaveGround.get(this.caveGround.water, i, i4, i3)
                                ? 2
                                : (CaveGround.get(this.caveGround.lava, i, i4, i3) ? 3 : 1)
                        )
                );
            } else {
                return 4;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public record Spot(boolean tunnel, boolean drill, boolean shaft, double[] x, double[] y, double[] z, double blocks) {
    }
}
