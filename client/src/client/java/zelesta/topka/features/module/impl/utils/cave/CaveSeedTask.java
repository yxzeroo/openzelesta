package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
final class CaveSeedTask implements Runnable {
    static final int DIG_RADIUS = 8;
    private static final long SEEDED_DIG_INTERVAL_NANOS = 600000000L;
    private static final long LOADED_DIG_INTERVAL_NANOS = 2000000000L;
    private static final long PUBLISH_INTERVAL_NANOS = 300000000L;
    private static final long MAX_DIG_WAIT_NANOS = 4000000000L;
    static final int KEEP = 14;
    private final Object wakeLock = new Object();
    private boolean wakeRequested;
    private final ConcurrentLinkedQueue<ChunkShots.Shot> concurrentLinkedQueue = new ConcurrentLinkedQueue<>();
    private volatile Request ask;
    private volatile int[] samples;
    private volatile Snapshot snapshot;
    private volatile boolean stopped;
    private volatile int maxLights = 3000;
    private volatile int eyeX;
    private volatile int eyeY;
    private volatile int eyeZ;
    private volatile boolean eyeMoved;
    private volatile int clientTick;
    private Request request;
    @Nullable
    private CaveWorld caveWorld;
    @Nullable
    private Long longValue;
    private Seed seed = Seed.NONE;
    private final Long2ObjectOpenHashMap<CaveGround> long2ObjectOpenHashMap = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<CaveGround> loadedGrounds = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<CaveCells> cells = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet longOpenHashSet = new LongOpenHashSet();
    private final ChunkShots.ReaderInfo readerInfo = new ChunkShots.ReaderInfo();
    private final CaveCells.Builder cellsBuilder = new CaveCells.Builder();
    private final CaveLights.Builder lightsBuilder = new CaveLights.Builder();
    private final TunnelFinder tunnelFinder = new TunnelFinder();
    private final RoomTracker roomTracker = new RoomTracker();
    @Nullable
    private CaveField caveField;
    @Nullable
    private Caverns caverns;
    private int[] minerOffsets = new int[0];
    private int minerRadius = -1;
    private int nextMinerOffset;
    private final CaveMiners caveMiners = new CaveMiners(this::wake);
    private final LongOpenHashSet pendingGrounds = new LongOpenHashSet();
    private boolean usingSeed;
    private boolean digNeeded;
    private boolean publishNeeded;
    private boolean cavernsStale;
    private long lastDigNanos;
    private long lastPublishNanos;
    private long publishDurationNanos;
    private List<Caverns.Spot> caves = List.of();
    private List<TunnelFinder.Spot> tunnels = List.of();
    private List<RoomTracker.Spot> rooms = List.of();
    private int dugChunkX;
    private int dugChunkZ;
    private final CaveGround[] neighborGrounds = new CaveGround[9];
    private boolean areaComplete;
    @Nullable
    private String lastError;
    volatile long groundNanos;
    volatile long cellNanos;
    volatile long digNanos;
    volatile long showNanos;
    volatile int grounds;
    volatile int digCount;
    volatile int shows;
    private final CaveField.ServerCallback serverCallback = new CaveField.ServerCallback() {
        @Nullable
        @Override
        public CaveGround server(int chunkX, int chunkZ) {
            return CaveSeedTask.this.loadedGrounds.get(ChunkPos.toLong(chunkX, chunkZ));
        }

        @Nullable
        @Override
        public CaveGround seed(int chunkX, int chunkZ) {
            return CaveSeedTask.this.long2ObjectOpenHashMap.get(ChunkPos.toLong(chunkX, chunkZ));
        }
    };

    void start() {
        Thread thread = new Thread(this, "Zelesta Cave Analyzer");
        thread.setDaemon(true);
        thread.setPriority(1);
        thread.start();
        this.caveMiners.start();
    }

    void ask(Request ask) {
        this.ask = ask;
        this.wake();
    }

    void give(ChunkShots.Shot data) {
        this.concurrentLinkedQueue.add(data);
        this.wake();
    }

    void eye(int eyeX, int eyeY, int eyeZ) {
        if (eyeX >> 2 != this.eyeX >> 2 || eyeY >> 2 != this.eyeY >> 2 || eyeZ >> 2 != this.eyeZ >> 2) {
            this.eyeMoved = true;
        }

        this.eyeX = eyeX;
        this.eyeY = eyeY;
        this.eyeZ = eyeZ;
        if (this.eyeMoved) {
            this.wake();
        }
    }

    void samples(int[] samples) {
        this.samples = samples;
        this.wake();
    }

    Snapshot result() {
        Snapshot snapshot = this.snapshot;
        if (snapshot != null) {
            this.snapshot = null;
        }

        return snapshot;
    }

    void tick(int clientTick, int maxLights) {
        this.clientTick = clientTick;
        this.maxLights = maxLights;
    }

    void stop() {
        this.stopped = true;
        this.caveMiners.stop();
        this.wake();
    }

    private void wake() {
        synchronized (this.wakeLock) {
            this.wakeRequested = true;
            this.wakeLock.notifyAll();
        }
    }

    @Override
    public void run() {
        while (!this.stopped) {
            boolean flag9;
            try {
                flag9 = this.step();
            } catch (Throwable throwable) {
                flag9 = false;
                String toString = throwable.toString();
                if (!toString.equals(this.lastError)) {
                    this.lastError = toString;
                    CaveLog.LOGGER.error("Cave Analyzer failed", throwable);
                }
            }

            if (!flag9) {
                synchronized (this.wakeLock) {
                    try {
                        if (!this.wakeRequested) {
                            this.wakeLock.wait(!this.publishNeeded && !this.digNeeded ? 250L : 60L);
                        }
                    } catch (InterruptedException exception) {
                        return;
                    }

                    this.wakeRequested = false;
                }
            }
        }
    }

    private boolean step() {
        Request ask = this.ask;
        if (ask == null) {
            return false;
        } else {
            if (ask != this.request) {
                this.applyRequest(ask);
            }

            if (this.eyeMoved) {
                this.eyeMoved = false;
                this.publishNeeded = true;
            }

            boolean minedGrounds = this.collectMinedGrounds(ask);
            ChunkShots.Shot data = this.concurrentLinkedQueue.poll();
            if (data != null) {
                this.readShot(data);
                return true;
            } else {
                if (this.samples != null && this.seed != Seed.NONE) {
                    this.checkSeed(ask.trust);
                }

                boolean flag10 = this.seed == Seed.FITS && this.caveWorld != null;
                boolean usingSeed = this.caveWorld != null && (ask.always() || ask.fromSeed && flag10);
                if (usingSeed != this.usingSeed) {
                    this.usingSeed = usingSeed;
                    this.resetCells();
                }

                boolean flag12 = ask.light && (usingSeed || !ask.fromSeed || this.seed != Seed.ASKING);
                if (usingSeed && flag12 || flag10 && (ask.tunnels || ask.rooms)) {
                    this.requestSeedGrounds(ask, usingSeed && flag12, flag10);
                }

                if (flag12 && !this.longOpenHashSet.isEmpty()) {
                    minedGrounds |= this.buildCells(ask, usingSeed);
                }

                long nanoTime = System.nanoTime();
                if (this.digNeeded
                    && (ask.tunnels || ask.rooms && flag10)
                    && this.seed != Seed.ASKING
                    && nanoTime - this.lastDigNanos > (flag10 ? SEEDED_DIG_INTERVAL_NANOS : LOADED_DIG_INTERVAL_NANOS)) {
                    boolean areaComplete = !flag10 || this.hasAllSeedGrounds(ask);
                    if (areaComplete || nanoTime - this.lastDigNanos > MAX_DIG_WAIT_NANOS) {
                        this.areaComplete = areaComplete;
                        this.dig(ask, flag10);
                        this.lastDigNanos = System.nanoTime();
                    }
                }

                if (this.publishNeeded && (this.lastPublishNanos == 0L || nanoTime - this.lastPublishNanos > this.publishDelayNanos(minedGrounds))) {
                    this.publishSnapshot(ask, flag12);
                    this.lastPublishNanos = System.nanoTime();
                    this.publishDurationNanos = this.lastPublishNanos - nanoTime;
                }

                return minedGrounds || !this.concurrentLinkedQueue.isEmpty();
            }
        }
    }

    private long publishDelayNanos(boolean flag9) {
        return !flag9 && this.pendingGrounds.isEmpty() ? Math.max(80000000L, 3L * this.publishDurationNanos) : Math.max(PUBLISH_INTERVAL_NANOS, 6L * this.publishDurationNanos);
    }

    private void applyRequest(Request request) {
        Request data = this.request;
        this.request = request;
        this.nextMinerOffset = 0;
        boolean flag9 = data == null
            || !Objects.equals(data.seed, request.seed)
            || data.trust != request.trust && this.seed != Seed.FITS;
        if (flag9) {
            if (request.seed == null) {
                this.caveWorld = null;
                this.longValue = null;
            } else if (!request.seed.equals(this.longValue)) {
                this.longValue = request.seed;
                this.caveWorld = CaveWorld.of(request.seed);
                this.long2ObjectOpenHashMap.clear();
                this.caveMiners.forget();
                this.pendingGrounds.clear();
                this.resetCells();
            }

            this.seed = request.seed == null ? Seed.NONE : Seed.ASKING;
            this.digNeeded = true;
            this.lastDigNanos = System.nanoTime();
        }

        if (data == null || data.cx != request.cx || data.cz != request.cz || data.range != request.range) {
            this.dropFarChunks(request);
            this.queueMissingCells(request);
            this.cavernsStale = true;
            if (data == null || Math.max(Math.abs(this.dugChunkX - request.cx), Math.abs(this.dugChunkZ - request.cz)) >= 2) {
                this.digNeeded = true;
            }
        }

        this.digNeeded = this.digNeeded
            | (
                data != null
                    && (
                        data.tunnels != request.tunnels
                            || data.narrow != request.narrow
                            || data.rooms != request.rooms
                            || data.shortest != request.shortest
                    )
            );
        this.publishNeeded = true;
    }

    private void resetCells() {
        this.cells.clear();
        this.longOpenHashSet.clear();
        this.caves = List.of();
        this.cavernsStale = true;
        this.publishNeeded = true;
        if (this.request != null) {
            this.queueMissingCells(this.request);
        }
    }

    private void queueMissingCells(Request data) {
        for (int i = -data.range; i <= data.range; i++) {
            for (int j = -data.range; j <= data.range; j++) {
                long longValue = ChunkPos.toLong(data.cx + j, data.cz + i);
                if (!this.cells.containsKey(longValue)) {
                    this.longOpenHashSet.add(longValue);
                }
            }
        }
    }

    private void dropFarChunks(Request data) {
        far(this.long2ObjectOpenHashMap, data, Math.max(data.range, 8) + 4);
        far(this.cells, data, data.range + 3);
        far(this.loadedGrounds, data, this.usingSeed ? 14 : Math.max(14, data.range + 3));
        LongIterator longIterator = this.longOpenHashSet.iterator();

        while (longIterator.hasNext()) {
            if (chunkDistance(longIterator.nextLong(), data) > data.range) {
                longIterator.remove();
            }
        }
    }

    private static void far(Long2ObjectOpenHashMap<?> long2ObjectOpenHashMap, Request data, int i) {
        long2ObjectOpenHashMap.keySet().removeIf(pos -> chunkDistance(pos, data) > i);
    }

    private static int chunkDistance(long pos, Request data) {
        return Math.max(Math.abs(ChunkPos.getPackedX(pos) - data.cx), Math.abs(ChunkPos.getPackedZ(pos) - data.cz));
    }

    private void readShot(ChunkShots.Shot data) {
        long longValue = ChunkPos.toLong(data.cx(), data.cz());
        CaveGround caveGround = this.loadedGrounds.get(longValue);
        CaveGround caveGround2 = this.readerInfo.read(data, caveGround);
        this.loadedGrounds.put(longValue, caveGround2);
        this.digNeeded = true;
        Request request = this.request;
        if (request != null && !this.usingSeed) {
            this.queueCellsAround(request, data.cx(), data.cz());
        }
    }

    private void queueCellsAround(Request data, int i, int i2) {
        for (int j = 0; j < 9; j++) {
            long pos = ChunkPos.toLong(i + j % 3 - 1, i2 + j / 3 - 1);
            if (chunkDistance(pos, data) <= data.range) {
                this.longOpenHashSet.add(pos);
            }
        }
    }

    private boolean hasAllSeedGrounds(Request data) {
        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                long longValue = ChunkPos.toLong(data.cx + j, data.cz + i);
                if (this.loadedGrounds.containsKey(longValue) && !this.long2ObjectOpenHashMap.containsKey(longValue)) {
                    return false;
                }
            }
        }

        return true;
    }

    private boolean collectMinedGrounds(Request data) {
        boolean flag9 = false;

        for (CaveMiners.Result data22 = this.caveMiners.next(); data22 != null; data22 = this.caveMiners.next()) {
            if (data22.world() == this.caveWorld) {
                long longValue = ChunkPos.toLong(data22.cx(), data22.cz());
                this.pendingGrounds.remove(longValue);
                this.groundNanos = this.groundNanos + data22.nanos();
                this.grounds++;
                this.long2ObjectOpenHashMap
                    .put(longValue, data22.ground() != null ? data22.ground() : new CaveGround(data22.cx(), data22.cz(), -64, false));
                flag9 = true;
                if (Math.max(Math.abs(data22.cx() - data.cx), Math.abs(data22.cz() - data.cz)) <= 8
                    && this.loadedGrounds.containsKey(longValue)) {
                    this.digNeeded = true;
                }
            }
        }

        return flag9;
    }

    private void requestSeedGrounds(Request data, boolean flag9, boolean flag10) {
        int minerRadius = Math.max(flag9 ? data.range + 1 : 0, !flag10 || !data.tunnels && !data.rooms ? 0 : 8);
        if (this.minerRadius != minerRadius) {
            this.minerRadius = minerRadius;
            this.minerOffsets = nearestFirst(minerRadius);
            this.nextMinerOffset = 0;
        }

        while (this.nextMinerOffset < this.minerOffsets.length && this.pendingGrounds.size() < CaveMiners.AHEAD) {
            int i2 = this.minerOffsets[this.nextMinerOffset];
            int chunkX = data.cx + (i2 >> 16);
            int chunkZ = data.cz + (short)i2;
            long longValue = ChunkPos.toLong(chunkX, chunkZ);
            this.nextMinerOffset++;
            if (!this.long2ObjectOpenHashMap.containsKey(longValue) && this.pendingGrounds.add(longValue)) {
                this.caveMiners.make(this.caveWorld, chunkX, chunkZ);
            }
        }
    }

    private static int[] nearestFirst(int i) {
        ArrayList<int[]> ints = new ArrayList<>();

        for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
                ints.add(new int[]{k * k + j * j, k << 16 | j & 65535});
            }
        }

        ints.sort((ints2, ints3) -> Integer.compare(ints2[0], ints3[0]));
        return ints.stream().mapToInt(ints4 -> ints4[1]).toArray();
    }

    private boolean buildCells(Request data, boolean flag9) {
        Long2ObjectOpenHashMap<CaveGround> long2ObjectOpenHashMap = flag9 ? this.long2ObjectOpenHashMap : this.loadedGrounds;
        long nanoTime = System.nanoTime();
        boolean flag10 = false;
        LongIterator longIterator = this.longOpenHashSet.iterator();

        while (longIterator.hasNext()) {
            long pos = longIterator.nextLong();
            int packedX = ChunkPos.getPackedX(pos);
            int packedZ = ChunkPos.getPackedZ(pos);
            boolean flag11 = true;

            for (int i = 0; i < 9; i++) {
                this.neighborGrounds[i] = long2ObjectOpenHashMap.get(ChunkPos.toLong(packedX + i % 3 - 1, packedZ + i / 3 - 1));
                flag11 &= this.neighborGrounds[i] != null;
            }

            if (this.neighborGrounds[4] != null && (!flag9 || flag11)) {
                CaveCells caveCells = this.cellsBuilder.make(this.neighborGrounds);
                CaveCells caveCells2 = this.cells.put(pos, caveCells);
                caveCells.born = caveCells2 != null ? caveCells2.born : Integer.MIN_VALUE;
                longIterator.remove();
                this.cavernsStale = true;
                this.publishNeeded = true;
                if (System.nanoTime() - nanoTime > 12000000L) {
                    flag10 = true;
                    break;
                }
            }
        }

        this.cellNanos = this.cellNanos + (System.nanoTime() - nanoTime);
        return flag10;
    }

    private void checkSeed(Trust trust) {
        int[] samples = this.samples;
        this.samples = null;
        if (samples != null && this.caveWorld != null) {
            int i = samples.length / 3;
            int i2 = 0;

            for (int j = 0; j < i; j++) {
                i2 += Math.abs(this.caveWorld.surface(samples[j * 3], samples[j * 3 + 1]) - samples[j * 3 + 2]) <= 1 ? 1 : 0;
            }

            Seed seed = i2 >= i * (trust == Trust.KNOWN ? 0.25 : 0.5)
                ? Seed.FITS
                : Seed.WRONG;
            if (seed != this.seed) {
                this.seed = seed;
                CaveLog.LOGGER
                    .info(
                        "Cave Analyzer: the seed's ground matches {} of {} places, so here the world is {} it made",
                        new Object[]{i2, i, this.seed == Seed.FITS ? "as" : "not as"}
                    );
                this.nextMinerOffset = 0;
                this.digNeeded = true;
                this.publishNeeded = true;
            }
        }
    }

    private void dig(Request data, boolean compared) {
        long nanoTime = System.nanoTime();
        this.digNeeded = false;
        if (this.caveField == null) {
            this.caveField = new CaveField(8);
        }

        this.caveField.load(this.serverCallback, data.cx, data.cz, compared);
        this.dugChunkX = data.cx;
        this.dugChunkZ = data.cz;
        boolean flag10 = data.rooms && compared && this.areaComplete;
        List<TunnelFinder.Spot> spots = !data.tunnels && !flag10 ? List.of() : this.tunnelFinder.find(this.caveField, data.narrow, data.shortest);
        this.tunnels = data.tunnels ? spots : List.of();
        this.rooms = flag10 ? this.roomTracker.find(this.caveField, spots) : List.of();
        this.publishNeeded = true;
        this.digNanos = this.digNanos + (System.nanoTime() - nanoTime);
        this.digCount++;
    }

    private void publishSnapshot(Request data, boolean flag9) {
        long nanoTime = System.nanoTime();
        this.publishNeeded = false;
        Caverns caverns = null;
        if (flag9) {
            if (this.caverns == null || this.caverns.radius() != data.range + 1) {
                this.caverns = new Caverns(data.range + 1);
                this.cavernsStale = true;
            }

            if (this.cavernsStale) {
                this.cavernsStale = false;
                this.caves = this.caverns.look(this.cells, data.cx, data.cz);
            }

            if (data.behind) {
                this.caverns.markHome(this.eyeX, this.eyeY, this.eyeZ);
            } else {
                this.caverns.clearHome();
            }

            caverns = this.caverns;
        } else {
            this.caves = List.of();
        }

        ArrayList<int[]> ints = new ArrayList<>();

        for (TunnelFinder.Spot spot : this.tunnels) {
            ints.add(spot.light());
        }

        for (RoomTracker.Spot room : this.rooms) {
            ints.add(room.light());
        }

        int i = this.caveField == null ? -64 : this.caveField.base;
        CaveLights lights = this.lightsBuilder.write(caverns, data.cx, data.cz, ints, this.dugChunkX - 8 << 4, this.dugChunkZ - 8 << 4, i, this.maxLights);
        int wanted = (2 * data.range + 1) * (2 * data.range + 1);
        this.snapshot = new Snapshot(
            lights, this.caves, this.tunnels, this.rooms, this.seed, wanted - this.longOpenHashSet.size(), wanted, this.areaComplete
        );
        this.showNanos = this.showNanos + (System.nanoTime() - nanoTime);
        this.shows++;
    }

    void look(int i, int i2, int i3) {
        for (int j = i3 - 8; j <= i3 + 8; j++) {
            StringBuilder builder = new StringBuilder();

            for (int k = i - 40; k <= i + 40; k++) {
                CaveGround caveGround = this.loadedGrounds.get(ChunkPos.toLong(k >> 4, j >> 4));
                CaveGround caveGround2 = this.long2ObjectOpenHashMap.get(ChunkPos.toLong(k >> 4, j >> 4));
                int i4 = (j & 15) << 4 | k & 15;
                int i5 = i2 - (caveGround == null ? -64 : caveGround.base);
                if (caveGround != null && caveGround2 != null) {
                    boolean flag9 = (caveGround.any(i4, i5 >> 6) >>> i5 & 1L) != 0L;
                    boolean flag10 = (caveGround2.any(i4, i5 >> 6) >>> i5 & 1L) != 0L;
                    boolean flag11 = i5 < Math.min(caveGround.cover[i4], caveGround2.cover[i4]);
                    builder.append((flag9 && flag10 ? '.' : (flag9 ? (flag11 ? 'O' : 'o') : (flag10 ? 'x' : (flag11 ? '#' : '-')))));
                } else {
                    builder.append((caveGround == null ? '?' : '!'));
                }
            }

            CaveLog.LOGGER.info("Cave Analyzer: {}", builder);
        }
    }

    String describe() {
        Request request = this.request;
        return String.format(
            Locale.ROOT,
            "seed %s, caves from the %s, %d seed grounds (%.1f ms each), %d server grounds, %d cells (%d to do), dig %.1f ms x %d, show %.1f ms x %d, range %s, %d caves, %d tunnels, %d rooms",
            this.seed,
            this.usingSeed ? "seed" : "loaded chunks",
            this.long2ObjectOpenHashMap.size(),
            this.grounds == 0 ? 0.0 : this.groundNanos / 1000000.0 / this.grounds,
            this.loadedGrounds.size(),
            this.cells.size(),
            this.longOpenHashSet.size(),
            this.digCount == 0 ? 0.0 : this.digNanos / 1000000.0 / this.digCount,
            this.digCount,
            this.shows == 0 ? 0.0 : this.showNanos / 1000000.0 / this.shows,
            this.shows,
            request == null ? "-" : request.range,
            this.caves.size(),
            this.tunnels.size(),
            this.rooms.size()
        );
    }

    @Environment(EnvType.CLIENT)
    record Request(
        int cx,
        int cz,
        int range,
        @Nullable Long seed,
        Trust trust,
        boolean fromSeed,
        boolean light,
        boolean tunnels,
        boolean narrow,
        boolean rooms,
        double shortest,
        boolean behind
    ) {
        boolean always() {
            return this.fromSeed && this.seed != null && this.trust != Trust.CHECK;
        }
    }

    @Environment(EnvType.CLIENT)
    record Snapshot(
        CaveLights lights,
        List<Caverns.Spot> caves,
        List<TunnelFinder.Spot> tunnels,
        List<RoomTracker.Spot> rooms,
        Seed seed,
        int known,
        int wanted,
        boolean whole
    ) {
    }

    @Environment(EnvType.CLIENT)
    static enum Seed {
        NONE,
        ASKING,
        FITS,
        WRONG;
    }

    @Environment(EnvType.CLIENT)
    static enum Trust {
        CHECK,
        TYPED,
        KNOWN;
    }
}
