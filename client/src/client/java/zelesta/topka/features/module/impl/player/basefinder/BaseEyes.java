package zelesta.topka.features.module.impl.player.basefinder;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseEyes {
    private static final double INITIAL_RADIUS = 26.0;
    private static final double MAX_RADIUS = 60.0;
    private static final int MAX_SPAWNER_SECTIONS = 130;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(action -> {
        Thread thread = new Thread(action, "Zelesta base finder eyes");
        thread.setDaemon(true);
        thread.setPriority(3);
        return thread;
    });
    public final BaseSpawners spawners = new BaseSpawners();
    private final Map<Long, BaseSites.Tally> sectionTallies = new HashMap<>();
    private final Map<Long, Boolean> seenSections = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<List<BaseSeen.Spot>> concurrentLinkedQueue = new ConcurrentLinkedQueue<>();
    private volatile boolean busy;
    private volatile int completed;
    private volatile List<BaseSites.Spot> sites = List.of();
    private volatile double radius = INITIAL_RADIUS;
    private final double[] sectorHits = new double[32];
    private final double[] sectorSamples = new double[32];
    private volatile int hidingState;
    private volatile boolean stopped;
    private int bottomY = -64;
    private int lookCount;
    private int hidingLogCount;

    public boolean drain(BaseSeen baseSeen) {
        boolean flag3 = false;

        List<BaseSeen.Spot> spots;
        while ((spots = this.concurrentLinkedQueue.poll()) != null) {
            flag3 = true;

            for (BaseSeen.Spot spot : spots) {
                baseSeen.add(spot);
            }
        }

        return flag3;
    }

    public double radius() {
        return this.radius;
    }

    public boolean hidden() {
        return this.radius < 45.0;
    }

    public double sure() {
        return this.hidden() ? 21.0 : 1000000.0;
    }

    public List<BaseSites.Spot> sites() {
        return this.sites;
    }

    public double ground() {
        return this.seenSections.size() / 16.0;
    }

    public void stop() {
        this.stopped = true;
    }

    public int completed() {
        return this.completed;
    }

    public void look(ClientWorld clientWorld, Vec3d vec, @Nullable BaseExtent baseExtent, BaseSites.@Nullable Callback callback) {
        if (!this.busy && !this.stopped) {
            int i = (int)Math.floor(vec.x) >> 4;
            int i2 = (int)Math.floor(vec.z) >> 4;
            this.bottomY = clientWorld.getBottomY();
            this.spawners.look(clientWorld, vec, this.sure(), baseExtent);
            List<SectionSnapshot> datas = callback == null && this.lookCount++ % 3 == 0 ? this.snapshotSpawnerSections(clientWorld) : List.of();
            boolean flag3 = vec.y <= 40.0;
            if (flag3 || !datas.isEmpty() || !this.sites.isEmpty()) {
                int i3 = Math.min(4, -this.bottomY / 16);
                ArrayList<ColumnSnapshot> data2s = new ArrayList<>();

                for (int j = -3; flag3 && j <= 3; j++) {
                    for (int k = -3; k <= 3; k++) {
                        WorldChunk worldChunk = clientWorld.getChunkManager().getWorldChunk(i + j, i2 + k, false);
                        if (worldChunk != null && !worldChunk.isEmpty()) {
                            PalettedContainer[] sections = new PalettedContainer[4];
                            boolean flag4 = false;

                            for (int l = 0; l < i3; l++) {
                                ChunkSection section = worldChunk.getSection(worldChunk.getSectionIndex(this.bottomY + l * 16));
                                if (!section.isEmpty()) {
                                    sections[l + 4 - i3] = section.getBlockStateContainer().copy();
                                    flag4 = true;
                                }
                            }

                            if (flag4 || Math.max(Math.abs(j), Math.abs(k)) <= 1) {
                                data2s.add(new ColumnSnapshot(i + j, i2 + k, sections));
                            }
                        }
                    }
                }

                this.busy = true;
                EXECUTOR.execute(() -> {
                    try {
                        this.analyze(data2s, datas, vec, baseExtent, callback);
                    } catch (RuntimeException exception) {
                        System.err.println("[zelesta] Auto Base Finder could not read the ground: " + exception);
                    } finally {
                        this.busy = false;
                    }
                });
            }
        }
    }

    private List<SectionSnapshot> snapshotSpawnerSections(ClientWorld clientWorld) {
        HashMap<Long, SectionSnapshot> map3 = new HashMap<>();
        List<BaseSpawners.Passed> spots = this.spawners.all(BaseSpawners.Reason.OWN);
        spots.addAll(this.spawners.all(BaseSpawners.Reason.DOUBT));

        for (BaseSpawners.Passed spot : spots) {
            for (int i = 0; i < 27 && map3.size() < MAX_SPAWNER_SECTIONS && spot.y() >= -16; i++) {
                int chunkX = (spot.x() >> 4) + i % 3 - 1;
                int sy = (spot.y() >> 4) + i / 9 - 1;
                int chunkZ = (spot.z() >> 4) + i / 3 % 3 - 1;
                long l = BaseSites.key(chunkX, sy, chunkZ);
                WorldChunk worldChunk = sy >= 0 && sy <= clientWorld.getTopSectionCoord() && !map3.containsKey(l)
                    ? clientWorld.getChunkManager().getWorldChunk(chunkX, chunkZ, false)
                    : null;
                if (worldChunk != null && !worldChunk.isEmpty()) {
                    map3.put(
                        l,
                        new SectionSnapshot(
                            chunkX, sy, chunkZ, worldChunk.getSection(worldChunk.sectionCoordToIndex(sy)).getBlockStateContainer().copy()
                        )
                    );
                }
            }
        }

        return List.copyOf(map3.values());
    }

    private void analyze(
        List<ColumnSnapshot> data2s, List<SectionSnapshot> datas, Vec3d vec, @Nullable BaseExtent baseExtent, BaseSites.@Nullable Callback callback
    ) {
        BaseBlocks baseBlocks = BaseBlocks.get();
        BaseKind[] baseKinds = BaseKind.values();
        int ordinal = BaseKind.SPAWNER.ordinal();

        for (SectionSnapshot data : datas) {
            BaseSites.Tally helper = new BaseSites.Tally();

            for (int i = 0; i < 4096; i++) {
                int i2 = i & 15;
                int i3 = i >> 4 & 15;
                int i4 = i >> 8;
                byte b = baseBlocks.evidence[Block.getRawIdFromState(data.states.get(i2, i4, i3))];
                if (b == ordinal) {
                    this.spawners.bare((data.sx << 4) + i2, (data.sy << 4) + i4, (data.sz << 4) + i3, baseExtent);
                } else if (b != 0) {
                    helper.add(baseKinds[b], (data.sx << 4) + i2, (data.sy << 4) + i4, (data.sz << 4) + i3);
                }
            }

            this.sectionTallies.put(BaseSites.key(data.sx, data.sy, data.sz), helper);
        }

        byte[] bytes = new byte[64];
        double sure = this.sure();
        ArrayList<BaseSeen.Spot> spots = new ArrayList<>();

        for (int j = 0; j < this.sectorSamples.length; j++) {
            this.sectorSamples[j] *= 0.8;
            this.sectorHits[j] *= 0.8;
        }

        for (ColumnSnapshot data2 : data2s) {
            for (int k = 0; k < 4; k++) {
                PalettedContainer<BlockState> palettedContainer = data2.sections[k];
                long cubes = 0L;
                BaseSites.Tally helper2 = new BaseSites.Tally();
                int i5 = data2.cx << 4;
                int i6 = -64 + k * 16;
                int i7 = data2.cz << 4;

                for (int l = 0; l < 4; l++) {
                    for (int m = 0; m < 4; m++) {
                        for (int n = 0; n < 4; n++) {
                            double d = i5 + n * 4 + 2 - vec.x;
                            double d2 = i6 + l * 4 + 2 - vec.y;
                            double d3 = i7 + m * 4 + 2 - vec.z;
                            double d4 = Math.sqrt(d * d + d2 * d2 + d3 * d3);
                            boolean flag3 = false;
                            boolean flag4 = palettedContainer == null;
                            boolean flag5 = palettedContainer != null;
                            if (palettedContainer != null) {
                                for (int m2 = 0; m2 < 64; m2++) {
                                    int i8 = n * 4 + (m2 & 3);
                                    int i9 = m * 4 + (m2 >> 2 & 3);
                                    int i10 = l * 4 + (m2 >> 4);
                                    int rawIdFromState = Block.getRawIdFromState(palettedContainer.get(i8, i10, i9));
                                    byte b2 = baseBlocks.space[rawIdFromState];
                                    bytes[m2] = b2;
                                    flag4 |= b2 == 0;
                                    flag5 &= b2 == 1 && baseBlocks.evidence[rawIdFromState] == 0;
                                    if (rawIdFromState != 0) {
                                        flag3 |= b2 != 0 || baseBlocks.evidence[rawIdFromState] != 0;
                                        if (baseBlocks.evidence[rawIdFromState] == ordinal) {
                                            this.spawners.bare(i5 + i8, i6 + i10, i7 + i9, baseExtent);
                                        } else if (baseBlocks.evidence[rawIdFromState] != 0) {
                                            helper2.add(baseKinds[baseBlocks.evidence[rawIdFromState]], i5 + i8, i6 + i10, i7 + i9);
                                        }
                                    }
                                }
                            }

                            int i11 = (int)(d4 / 2.0);
                            if (i11 < this.sectorSamples.length) {
                                this.sectorSamples[i11]++;
                                this.sectorHits[i11] += (flag3 ? 1.0 : 0.0);
                            }

                            if (i6 >= this.bottomY
                                && (
                                    d4 <= Math.min(21.0, this.radius)
                                        || flag3 && !flag5
                                        || this.hidingState == -1 && flag3 && d4 <= this.radius - 3.0
                                )) {
                                cubes |= BaseSeen.bit(n, l, m);
                            }
                        }
                    }
                }

                long l2 = BaseSites.key(data2.cx, i6 >> 4, data2.cz);
                if (cubes != 0L) {
                    spots.add(new BaseSeen.Spot(data2.cx, i6 >> 4, data2.cz, cubes));
                }

                BaseSites.Tally sectionTally = this.sectionTallies.get(l2);
                if (helper2.empty() || sectionTally != null && !(helper2.weight() >= sectionTally.weight() * 0.98)) {
                    if (sectionTally != null
                        && sectionTally.weight() > 0.0
                        && helper2.weight() < sectionTally.weight() * 0.5
                        && Math.hypot(i5 + 8 - vec.x, i7 + 8 - vec.z) < 10.0
                        && Math.abs(i6 + 8 - vec.y) < 10.0) {
                        this.sectionTallies.put(l2, helper2);
                    }
                } else {
                    this.sectionTallies.put(l2, helper2);
                }
            }
        }

        if (vec.y < 12.0) {
            this.updateRadius();
        }

        this.sites = BaseSites.sites(this.spawners.with(this.sectionTallies), callback);
        if (!this.stopped && !spots.isEmpty()) {
            this.concurrentLinkedQueue.add(spots);
        }

        this.completed++;
    }

    private void updateRadius() {
        double[] doubles = furthest(this.sectorSamples, this.sectorHits, 6.0, 0.6);
        double d = doubles[0];
        if (!(d < 0.0)) {
            int hidingState = this.hidingState;
            if (doubles[1] > 0.0) {
                this.hidingState = -1;
            }

            if (hidingState != this.hidingState && this.hidingLogCount++ < 8) {
                System.out.println("[zelesta] Auto Base Finder: the server sends air for what it hides, from " + Math.round(doubles[1]) + " blocks on");
            }

            double d2 = Math.max(14.0, Math.min(MAX_RADIUS, d));
            this.radius = this.radius + (d2 - this.radius) * 0.35;
        }
    }

    static double[] furthest(double[] doubles, double[] doubles2, double d, double d2) {
        double d3 = -1.0;
        double d4 = -1.0;
        double d5 = 0.0;

        for (int i = 5; i < doubles.length - 1; i++) {
            double d6 = doubles[i - 1] + doubles[i] + doubles[i + 1];
            double d7 = doubles2[i - 1] + doubles2[i] + doubles2[i + 1];
            d5 += doubles[i];
            if (!(d6 < d)) {
                if (d7 / d6 < d2) {
                    d4 = i * 2.0 + 1.0;
                    break;
                }

                d3 = i * 2.0 + 1.0;
            }
        }

        return new double[]{d3, d4, d5};
    }

    public String describe() {
        StringBuilder builder = new StringBuilder();

        for (BaseSites.Spot spot : this.sites.subList(0, Math.min(4, this.sites.size()))) {
            builder.append(
                String.format(Locale.ROOT, " [%.0f %.0f %.0f score %.1f %s]", spot.x(), spot.y(), spot.z(), spot.score(), spot.words())
            );
        }

        return String.format(
            Locale.ROOT, "radius %.1f, %.1f chunks looked at, sites%s", this.radius, this.ground(), builder.isEmpty() ? " none" : builder
        );
    }

    @Environment(EnvType.CLIENT)
    private record SectionSnapshot(int sx, int sy, int sz, PalettedContainer<BlockState> states) {
    }

    @Environment(EnvType.CLIENT)
    private record ColumnSnapshot(int cx, int cz, PalettedContainer<BlockState>[] sections) {
    }
}
