package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap.Entry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectBidirectionalIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.features.module.impl.utils.CaveAnalyzer;
import zelesta.topka.features.module.impl.utils.FindReporter;
import zelesta.topka.inject.BiomeAccessAccessor;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class CaveRuntime implements IMinecraft {
    public static final String DONUT_SEED = "6608149111735331168";
    public static final String LOG_NAME = "caves.txt";
    private static final long COPY_BUDGET_NANOS = 700000L;
    private static final int RECOPY_DELAY_TICKS = 12;
    private static final int MAX_SAMPLES = 64;
    private static final int MIN_SAMPLES = 24;
    private static final int WATER_COLOR = 5080555;
    private static final int LAVA_COLOR = 16739118;
    private static final Long2IntLinkedOpenHashMap PENDING_CHUNKS = new Long2IntLinkedOpenHashMap();
    private static final LongOpenHashSet COPIED_CHUNKS = new LongOpenHashSet();
    private static final LongOpenHashSet SAMPLED_CHUNKS = new LongOpenHashSet();
    private static final List<double[]> ANNOUNCED_SPOTS = new ArrayList<>();
    private static final int[] SAMPLE_BUFFER = new int[192];
    @Nullable
    private static CaveSeedTask caveSeedTask;
    @Nullable
    private static ClientWorld clientWorld;
    private static CaveSeedTask.@Nullable Request request;
    private static int tickCount;
    private static String seedText = "";
    @Nullable
    private static Long longValue;
    private static long hashedSeed;
    private static CaveSeedTask.Trust trust = CaveSeedTask.Trust.CHECK;
    private static boolean samplesSent;
    private static boolean seedMismatchWarned;
    private static int sampleStartTick;
    private static int sampleChunkX;
    private static int sampleChunkZ;
    private static int sampleCount;
    private static List<Caverns.Spot> caves = List.of();
    private static List<TunnelFinder.Spot> tunnels = List.of();
    private static List<RoomTracker.Spot> rooms = List.of();
    private static CaveLights caveLights = CaveLights.empty();
    private static CaveSeedTask.Seed seed = CaveSeedTask.Seed.NONE;
    private static boolean areaComplete;
    private static int lastAnnounceTick;
    private static BlockPos lastFinding;

    private CaveRuntime() {
    }

    public static void chunkLoaded(WorldChunk worldChunk) {
        if (caveSeedTask != null) {
            PENDING_CHUNKS.put(worldChunk.getPos().toLong(), tickCount + 2);
        }
    }

    public static void chunkUnloaded(WorldChunk worldChunk) {
        long longValue = worldChunk.getPos().toLong();
        PENDING_CHUNKS.remove(longValue);
        COPIED_CHUNKS.remove(longValue);
    }

    public static void blockChanged(BlockPos pos) {
        if (caveSeedTask != null && clientWorld != null && pos.getY() < clientWorld.getBottomY() + 128) {
            long longValue = ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4);
            if (!PENDING_CHUNKS.containsKey(longValue)) {
                PENDING_CHUNKS.put(longValue, tickCount + 12);
            }
        }
    }

    public static void stop() {
        if (caveSeedTask != null) {
            caveSeedTask.stop();
            caveSeedTask = null;
        }

        request = null;
        clientWorld = null;
        PENDING_CHUNKS.clear();
        COPIED_CHUNKS.clear();
        resetSampling();
        seedText = "";
        longValue = null;
        trust = CaveSeedTask.Trust.CHECK;
        caves = List.of();
        tunnels = List.of();
        rooms = List.of();
        caveLights = CaveLights.empty();
        seed = CaveSeedTask.Seed.NONE;
        areaComplete = false;
        ANNOUNCED_SPOTS.clear();
        lastFinding = null;
        CaveHighlights.forget();
        CaveWorld.release();
        CaveSeedGround.release();
    }

    public static void tick(CaveAnalyzer caveAnalyzer) {
        tickCount++;
        ClientWorld world = mc.world;
        if (world != null && mc.player != null) {
            if (world != clientWorld) {
                stop();
                clientWorld = world;
                seedMismatchWarned = false;
                caveSeedTask = new CaveSeedTask();
                caveSeedTask.start();
            }

            caveSeedTask.tick(tickCount, caveAnalyzer.maxBoxes.getValue().intValue());
            boolean flag4 = world.getRegistryKey() == World.OVERWORLD;
            updateSeed(caveAnalyzer, world, flag4);
            int x = mc.player.getChunkPos().x;
            int z = mc.player.getChunkPos().z;
            int intValue = caveAnalyzer.range.getValue().intValue();
            boolean flag5 = caveAnalyzer.light.getValue() || !caveAnalyzer.labels.is("Off");
            boolean fromSeed = caveAnalyzer.source.is("Seed");
            CaveSeedTask.Request data = new CaveSeedTask.Request(
                x,
                z,
                intValue,
                longValue,
                trust,
                fromSeed,
                flag4 && flag5,
                caveAnalyzer.tunnels.getValue(),
                caveAnalyzer.narrow.getValue(),
                caveAnalyzer.rooms.getValue(),
                caveAnalyzer.shortest.getValue().floatValue(),
                caveAnalyzer.behind.getValue()
            );
            if (!data.equals(request)) {
                request = data;
                caveSeedTask.ask(data);
            }

            caveSeedTask.eye(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
            boolean flag6 = fromSeed && longValue != null && (trust != CaveSeedTask.Trust.CHECK || seed != CaveSeedTask.Seed.WRONG);
            copies(world, x, z, flag6 ? 8 : Math.max(8, intValue + 1));
            CaveSeedTask.Snapshot result = caveSeedTask.result();
            if (result != null) {
                applySnapshot(caveAnalyzer, result);
            }

            if (caveAnalyzer.alerts.getValue() && areaComplete && tickCount % 10 == 0) {
                announceFinds(caveAnalyzer);
            }
        } else {
            if (caveSeedTask != null) {
                stop();
            }
        }
    }

    private static int chunkDistance(long pos, int i, int i2) {
        return Math.max(Math.abs(ChunkPos.getPackedX(pos) - i), Math.abs(ChunkPos.getPackedZ(pos) - i2));
    }

    private static void copies(ClientWorld clientWorld, int i, int i2, int i3) {
        if (tickCount % 20 == 0) {
            int i4 = Math.max(i3, 12);
            COPIED_CHUNKS.removeIf(pos -> chunkDistance(pos, i, i2) > i4);

            for (int j = -i3; j <= i3; j++) {
                for (int k = -i3; k <= i3; k++) {
                    long longValue = ChunkPos.toLong(i + k, i2 + j);
                    if (!COPIED_CHUNKS.contains(longValue)
                        && !PENDING_CHUNKS.containsKey(longValue)
                        && clientWorld.getChunkManager().getChunk(i + k, i2 + j, ChunkStatus.FULL, false) != null) {
                        PENDING_CHUNKS.put(longValue, tickCount);
                    }
                }
            }
        }

        if (!PENDING_CHUNKS.isEmpty()) {
            long nanoTime = System.nanoTime();
            ObjectBidirectionalIterator<Entry> fastIterator = PENDING_CHUNKS.long2IntEntrySet().fastIterator();

            while (fastIterator.hasNext()) {
                Entry entry = fastIterator.next();
                if (entry.getIntValue() - tickCount <= 0) {
                    long longKey = entry.getLongKey();
                    fastIterator.remove();
                    if (chunkDistance(longKey, i, i2) <= i3) {
                        WorldChunk chunk = clientWorld.getChunkManager()
                            .getChunk(ChunkPos.getPackedX(longKey), ChunkPos.getPackedZ(longKey), ChunkStatus.FULL, false);
                        if (chunk instanceof WorldChunk && !chunk.isEmpty()) {
                            COPIED_CHUNKS.add(longKey);
                            caveSeedTask.give(ChunkShots.take(chunk));
                        }

                        if (System.nanoTime() - nanoTime > COPY_BUDGET_NANOS) {
                            return;
                        }
                    }
                }
            }
        }
    }

    private static void updateSeed(CaveAnalyzer caveAnalyzer, ClientWorld clientWorld, boolean flag4) {
        if (!flag4) {
            longValue = null;
            trust = CaveSeedTask.Trust.CHECK;
        } else {
            String seed2 = caveAnalyzer.seed.getValue().trim();
            if (!seed2.equals(seedText)) {
                seedText = seed2;
                longValue = parseSeed(seed2);
                hashedSeed = longValue == null ? 0L : BiomeAccess.hashSeed(longValue);
                seedMismatchWarned = false;
                resetSampling();
            }

            if (longValue != null) {
                boolean flag5 = hashedSeed == ((BiomeAccessAccessor)clientWorld.getBiomeAccess()).zelesta$getSeed();
                boolean flag6 = seed2.equals(DONUT_SEED);
                CaveSeedTask.Trust trust2 = !flag5 && (!flag6 || !FindReporter.onDonut())
                    ? (flag6 ? CaveSeedTask.Trust.CHECK : CaveSeedTask.Trust.TYPED)
                    : CaveSeedTask.Trust.KNOWN;
                if (trust2 != trust) {
                    trust = trust2;
                    resetSampling();
                }

                if (samplesSent) {
                    int x = mc.player.getChunkPos().x;
                    int z = mc.player.getChunkPos().z;
                    if (seed == CaveSeedTask.Seed.WRONG && Math.max(Math.abs(x - sampleChunkX), Math.abs(z - sampleChunkZ)) >= 10) {
                        resetSampling();
                    }
                } else {
                    sampleSurface(clientWorld);
                }
            }
        }
    }

    private static void resetSampling() {
        samplesSent = false;
        sampleCount = 0;
        sampleStartTick = tickCount;
        SAMPLED_CHUNKS.clear();
    }

    @Nullable
    private static Long parseSeed(String text2) {
        if (text2.isEmpty()) {
            return null;
        } else {
            try {
                return Long.parseLong(text2);
            } catch (NumberFormatException exception) {
                return (long)text2.hashCode();
            }
        }
    }

    private static void sampleSurface(ClientWorld clientWorld) {
        int x = mc.player.getChunkPos().x;
        int z = mc.player.getChunkPos().z;
        int i = 0;

        for (int j = 0; j <= 6 && i < 2 && sampleCount < 64; j++) {
            int i2 = 2 * j + 1;

            for (int k = 0; k < i2 * i2 && i < 2 && sampleCount < 64; k++) {
                int i3 = k % i2 - j;
                int i4 = k / i2 - j;
                if (Math.max(Math.abs(i3), Math.abs(i4)) == j
                    && !SAMPLED_CHUNKS.contains(ChunkPos.toLong(x + i3, z + i4))
                    && clientWorld.getChunkManager().getChunk(x + i3, z + i4, ChunkStatus.FULL, false) instanceof WorldChunk worldChunk
                    && !worldChunk.isEmpty()) {
                    SAMPLED_CHUNKS.add(worldChunk.getPos().toLong());
                    i++;

                    for (int l = 0; l < 2 && sampleCount < 64; l++) {
                        int i5 = l * 8 + 4;
                        int i6 = l * 7 + 3;
                        int i7 = ChunkShots.surface(worldChunk, i5, i6);
                        if (i7 != Integer.MIN_VALUE) {
                            SAMPLE_BUFFER[sampleCount * 3] = (worldChunk.getPos().x << 4) + i5;
                            SAMPLE_BUFFER[sampleCount * 3 + 1] = (worldChunk.getPos().z << 4) + i6;
                            SAMPLE_BUFFER[sampleCount * 3 + 2] = i7;
                            sampleCount++;
                        }
                    }
                }
            }
        }

        if (sampleCount >= 64 || tickCount - sampleStartTick > 160 && sampleCount >= MIN_SAMPLES) {
            samplesSent = true;
            sampleChunkX = x;
            sampleChunkZ = z;
            caveSeedTask.samples(Arrays.copyOf(SAMPLE_BUFFER, sampleCount * 3));
        }
    }

    private static void applySnapshot(CaveAnalyzer caveAnalyzer, CaveSeedTask.Snapshot data) {
        caveLights = data.lights();
        caves = data.caves();
        tunnels = data.tunnels();
        rooms = data.rooms();
        areaComplete = data.whole();
        if (data.seed() == CaveSeedTask.Seed.WRONG && seed != CaveSeedTask.Seed.WRONG && !seedMismatchWarned) {
            seedMismatchWarned = true;
            if (caveAnalyzer.source.is("Seed") && trust != CaveSeedTask.Trust.KNOWN) {
                FindReporter.announce(
                    "Cave Analyzer",
                    trust == CaveSeedTask.Trust.CHECK
                        ? "This seed is not this world's. Caves come from loaded chunks."
                        : "The ground here does not match your seed. Caves may be off.",
                    caveAnalyzer.toast.getValue()
                );
            }
        }

        seed = data.seed();
    }

    private static void announceFinds(CaveAnalyzer caveAnalyzer) {
        if (tickCount - lastAnnounceTick >= 80) {
            Vec3d entityPos = mc.player.getEntityPos();
            int i = 0;
            TunnelFinder.Spot spot = null;
            RoomTracker.Spot spot2 = null;
            double distanceTo = 0.0;

            for (TunnelFinder.Spot tunnel : tunnels) {
                double[] doubles = near(tunnel, entityPos);
                if (doubles != null && isNewTunnel(tunnel, doubles, entityPos)) {
                    i++;
                    if (spot == null || tunnel.length() > spot.length()) {
                        spot = tunnel;
                        distanceTo = entityPos.distanceTo(new Vec3d(doubles[0], doubles[1], doubles[2]));
                    }
                }
            }

            for (RoomTracker.Spot room : rooms) {
                double distanceTo2 = entityPos.distanceTo(new Vec3d(room.x(), room.y(), room.z()));
                if (room.blocks() >= 80 && !isAnnounced(room.x(), room.y(), room.z(), 10.0)) {
                    markAnnounced(room.x(), room.y(), room.z());
                    if (distanceTo2 >= 8.0 && spot == null && spot2 == null) {
                        spot2 = room;
                        distanceTo = distanceTo2;
                    }
                }
            }

            String text2;
            String text3;
            BlockPos pos;
            if (spot != null) {
                text2 = i > 1 ? "Tunnels found" : (spot.drill() ? "Drill tunnel found" : "Narrow tunnel found");
                text3 = String.format(
                    Locale.ROOT, "%s, %d blocks long, %d blocks away", kind(spot), Math.round(spot.length()), Math.round(distanceTo)
                );
                pos = BlockPos.ofFloored(spot.middle(spot.x()), spot.middle(spot.y()), spot.middle(spot.z()));
            } else {
                if (spot2 == null) {
                    return;
                }

                text2 = "Dug room found";
                text3 = String.format(Locale.ROOT, "%d x %d, %d blocks away", spot2.width(), spot2.depth(), Math.round(distanceTo));
                pos = BlockPos.ofFloored(spot2.x(), spot2.y(), spot2.z());
            }

            lastAnnounceTick = tickCount;
            lastFinding = pos;
            FindReporter.announce("Cave Analyzer", text2 + ": " + text3, caveAnalyzer.toast.getValue());
            if (caveAnalyzer.sound.getValue()) {
                mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 0.7F, 1.2F);
            }

            if (caveAnalyzer.log.getValue()) {
                FindReporter.log(LOG_NAME, text2 + ", " + text3 + " at " + FindReporter.coordinates(pos));
            }
        }
    }

    static String kind(TunnelFinder.Spot spot) {
        return spot.climb() > 6.0 ? "Sloping" : (spot.slant() > 5.0 ? "Slanting" : "Straight");
    }

    private static boolean isNewTunnel(TunnelFinder.Spot spot, double[] doubles, Vec3d vec) {
        int i = spot.x().length - 1;
        int i2 = 0;
        double[] doubles2 = new double[]{
            spot.x()[0],
            spot.y()[0],
            spot.z()[0],
            spot.x()[i],
            spot.y()[i],
            spot.z()[i],
            spot.middle(spot.x()),
            spot.middle(spot.y()),
            spot.middle(spot.z())
        };

        for (int b = 0; b < 9; b += 3) {
            i2 += isAnnounced(doubles2[b], doubles2[b + 1], doubles2[b + 2], 12.0) ? 1 : 0;
        }

        for (double d = 0.0; d <= 1.0; d += 8.0 / Math.max(8.0, spot.length())) {
            double d2 = d * i;
            int i3 = Math.min(i - 1, (int)d2);
            double d3 = d2 - i3;
            markAnnounced(
                spot.x()[i3] + (spot.x()[i3 + 1] - spot.x()[i3]) * d3,
                spot.y()[i3] + (spot.y()[i3 + 1] - spot.y()[i3]) * d3,
                spot.z()[i3] + (spot.z()[i3 + 1] - spot.z()[i3]) * d3
            );
        }

        return i2 == 0 && vec.distanceTo(new Vec3d(doubles[0], doubles[1], doubles[2])) > 4.5;
    }

    private static boolean isAnnounced(double d, double d2, double d3, double d4) {
        for (double[] doubles : ANNOUNCED_SPOTS) {
            double d5 = doubles[0] - d;
            double d6 = doubles[1] - d2;
            double d7 = doubles[2] - d3;
            if (d5 * d5 + d6 * d6 + d7 * d7 < d4 * d4) {
                return true;
            }
        }

        return false;
    }

    private static void markAnnounced(double d, double d2, double d3) {
        if (!isAnnounced(d, d2, d3, 4.0)) {
            ANNOUNCED_SPOTS.add(new double[]{d, d2, d3});
            if (ANNOUNCED_SPOTS.size() > 4000) {
                ANNOUNCED_SPOTS.subList(0, 1000).clear();
            }
        }
    }

    static double[] near(TunnelFinder.Spot spot, Vec3d vec) {
        double[] doubles = null;
        double maxValue = Double.MAX_VALUE;

        for (int i = 1; i < spot.x().length; i++) {
            double d = spot.x()[i - 1];
            double d2 = spot.y()[i - 1] + 1.5;
            double d3 = spot.z()[i - 1];
            double d4 = spot.x()[i] - d;
            double d5 = spot.y()[i] + 1.5 - d2;
            double d6 = spot.z()[i] - d3;
            double d7 = d4 * d4 + d5 * d5 + d6 * d6;
            double d8 = d7 < 1.0E-6
                ? 0.0
                : Math.clamp(((vec.x - d) * d4 + (vec.y - d2) * d5 + (vec.z - d3) * d6) / d7, 0.0, 1.0);
            double d9 = d + d4 * d8;
            double d10 = d2 + d5 * d8;
            double d11 = d3 + d6 * d8;
            double d12 = (d9 - vec.x) * (d9 - vec.x) + (d10 - vec.y) * (d10 - vec.y) + (d11 - vec.z) * (d11 - vec.z);
            if (d12 < maxValue) {
                maxValue = d12;
                doubles = new double[]{d9, d10, d11};
            }
        }

        return doubles;
    }

    @Nullable
    public static BlockPos lastFinding() {
        return lastFinding;
    }

    @Nullable
    static Long seedHere() {
        return caveSeedTask == null || trust == CaveSeedTask.Trust.CHECK && seed != CaveSeedTask.Seed.FITS ? null : longValue;
    }

    static List<CaveSeedGround.Spot> dug() {
        List<CaveSeedGround.Spot> spots = new ArrayList<>(tunnels.size() + rooms.size());

        for (TunnelFinder.Spot spot : tunnels) {
            spots.add(new CaveSeedGround.Spot(true, spot.drill(), false, spot.x(), spot.y(), spot.z(), spot.length()));
        }

        for (RoomTracker.Spot room : rooms) {
            boolean shaft = Math.max(room.width(), room.depth()) <= 3 && room.height() >= 8;
            spots.add(
                new CaveSeedGround.Spot(
                    false, false, shaft, new double[]{room.x()}, new double[]{room.y()}, new double[]{room.z()}, room.blocks()
                )
            );
        }

        return spots;
    }

    static List<Caverns.Spot> caves() {
        return caves;
    }

    static List<TunnelFinder.Spot> tunnels() {
        return tunnels;
    }

    static List<RoomTracker.Spot> rooms() {
        return rooms;
    }

    public static void draw(EventRender3D event, BufferAllocator buffer, CaveAnalyzer caveAnalyzer) {
        CaveLights caveLights2 = caveLights;
        if (caveSeedTask != null && caveLights2.count != 0 && mc.world != null) {
            boolean light = caveAnalyzer.light.getValue();
            if (light || caveLights2.dugCount != 0) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                boolean flag5 = caveAnalyzer.colours.is("Depth");
                int[] ints = CavePalette.of(caveAnalyzer.colours.getValue());
                float strength = caveAnalyzer.strength.getValue();
                float f2 = caveAnalyzer.size.getValue();
                int i = caveAnalyzer.dug.getValue() & 16777215;
                int intValue = caveAnalyzer.below.getValue().intValue();
                int i2 = Math.min(caveAnalyzer.above.getValue().intValue(), intValue - 4);
                int[] ints2 = new int[4];
                Immediate immediate = VertexConsumerProvider.immediate(buffer);
                VertexConsumer vertexConsumer = immediate.getBuffer(EntityEsp.BOX_FILL_LAYER);

                for (int j = 0; j < caveLights2.count; j++) {
                    boolean flag6 = caveLights2.kind[j] == 1;
                    if (flag6 || light && !(caveLights2.y[j] > intValue) && !(caveLights2.y[j] < i2)) {
                        int i3 = lightColor(caveLights2, j, ints, flag5, i, intValue, i2);
                        int i4 = flag6
                            ? Math.min(255, (int)(strength * 150.0F))
                            : Math.min(255, (int)(strength * (22.0F + 78 * caveLights2.weight[j] / 255.0F)));
                        Arrays.fill(ints2, i3);
                        double d = caveLights2.edge[j] * (flag6 ? 0.5 : f2 * 0.5);
                        EntityEsp.drawBoxFill(
                            vertexConsumer,
                            positionMatrix,
                            caveLights2.x[j] - d - cameraPos.x,
                            caveLights2.y[j] - d - cameraPos.y,
                            caveLights2.z[j] - d - cameraPos.z,
                            caveLights2.x[j] + d - cameraPos.x,
                            caveLights2.y[j] + d - cameraPos.y,
                            caveLights2.z[j] + d - cameraPos.z,
                            ints2,
                            i4
                        );
                    }
                }

                if (caveLights2.dugCount > 0) {
                    VertexConsumer buffer3 = immediate.getBuffer(EntityEsp.BOX_LINE_LAYER);
                    Arrays.fill(ints2, 0xFF000000 | i);

                    for (int k = 0; k < caveLights2.dugCount; k++) {
                        double d2 = caveLights2.edge[k] * 0.5;
                        EntityEsp.drawBoxOutline(
                            buffer3,
                            positionMatrix,
                            caveLights2.x[k] - d2 - cameraPos.x,
                            caveLights2.y[k] - d2 - cameraPos.y,
                            caveLights2.z[k] - d2 - cameraPos.z,
                            caveLights2.x[k] + d2 - cameraPos.x,
                            caveLights2.y[k] + d2 - cameraPos.y,
                            caveLights2.z[k] + d2 - cameraPos.z,
                            ints2,
                            Math.min(255, (int)(strength * 210.0F)),
                            10.0,
                            0.01
                        );
                    }
                }

                immediate.draw();
            }
        }
    }

    private static int lightColor(CaveLights caveLights, int i, int[] ints, boolean flag4, int i2, int i3, int i4) {
        return switch (caveLights.kind[i]) {
            case 1 -> 0xFF000000 | i2;
            case 2 -> -11696661;
            case 3 -> -38098;
            default -> {
                int i5 = flag4
                    ? Math.clamp((long)((int)((i3 - caveLights.y[i]) / Math.max(1.0, (double)(i3 - i4)) * 15.0)), 0, 15)
                    : caveLights.level[i];
                yield 0xFF000000 | ints[i5];
            }
        };
    }
}
