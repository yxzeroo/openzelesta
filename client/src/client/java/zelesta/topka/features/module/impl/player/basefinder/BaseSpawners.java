package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseSpawners {
    private static final int FULL_SCAN_CHUNK_RADIUS = 12;
    private static final int LOADED_MARGIN = 7;
    public static final int PATIENT = 60;
    private final Map<Long, Passed> found = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> touchResults = new ConcurrentHashMap<>();
    private int lookCount;
    private volatile int patience = PATIENT;
    private volatile int currentLook;

    public void patience(int patience) {
        this.patience = patience;
    }

    public void look(ClientWorld clientWorld, Vec3d vec, double d, @Nullable BaseExtent baseExtent) {
        boolean flag = this.lookCount++ % 4 == 0;
        this.currentLook = this.lookCount;
        int i = (int)Math.floor(vec.x) >> 4;
        int i2 = (int)Math.floor(vec.z) >> 4;
        int i3 = flag ? FULL_SCAN_CHUNK_RADIUS : 3;
        AtFunction atFunction = (i4, i5, i6) -> Registries.BLOCK
            .getId(clientWorld.getBlockState(new BlockPos(i4, i5, i6)).getBlock())
            .getPath();

        for (int j = -i3; j <= i3; j++) {
            for (int k = -i3; k <= i3; k++) {
                WorldChunk worldChunk = clientWorld.getChunkManager().getWorldChunk(i + j, i2 + k, false);
                if (worldChunk != null && !worldChunk.isEmpty()) {
                    for (BlockEntity blockEntity : worldChunk.getBlockEntities().values()) {
                        BlockPos pos = blockEntity.getPos();
                        if (blockEntity instanceof MobSpawnerBlockEntity mobSpawnerBlockEntity
                            && clientWorld.getBlockState(pos).isOf(Blocks.SPAWNER)
                            && (pos.getY() <= 0 || isAreaLoaded(clientWorld, pos.getX(), pos.getZ()))) {
                            String string = spawnerMobId(mobSpawnerBlockEntity, clientWorld);
                            Passed spot = this.found.get(pos.asLong());
                            if (spot == null || !spot.mob.equals(string)) {
                                this.found
                                    .put(
                                        pos.asLong(),
                                        new Passed(
                                            pos.getX(),
                                            pos.getY(),
                                            pos.getZ(),
                                            string,
                                            wild(string, atFunction, pos.getX(), pos.getY(), pos.getZ()),
                                            baseExtent != null && baseExtent.near(pos.getX() + 0.5, pos.getZ() + 0.5),
                                            pos.getY() > 0 || !worldly(string),
                                            spot == null ? this.currentLook : spot.since
                                        )
                                    );
                            }
                        }
                    }
                }
            }
        }

        for (Passed spot2 : List.copyOf(this.found.values())) {
            double away = spot2.away(vec);
            boolean flag2 = (spot2.y > 0 || away <= d) && isAreaLoaded(clientWorld, spot2.x, spot2.z);
            if (flag2 && !clientWorld.getBlockState(new BlockPos(spot2.x, spot2.y, spot2.z)).isOf(Blocks.SPAWNER)) {
                this.found.remove(spot2.key());
            } else {
                boolean wild2 = spot2.wild || (flag || away < 48.0) && wild(spot2.mob, atFunction, spot2.x, spot2.y, spot2.z);
                boolean edge = baseExtent != null && baseExtent.near(spot2.x + 0.5, spot2.z + 0.5);
                boolean judged = spot2.judged || flag2;
                if (wild2 != spot2.wild || edge != spot2.edge || judged != spot2.judged) {
                    this.found
                        .put(spot2.key(), new Passed(spot2.x, spot2.y, spot2.z, spot2.mob, wild2, edge, judged, spot2.since));
                }
            }
        }
    }

    public void bare(int x, int y, int z, @Nullable BaseExtent baseExtent) {
        this.found
            .computeIfAbsent(
                BlockPos.asLong(x, y, z),
                l -> new Passed(
                    x, y, z, "", false, baseExtent != null && baseExtent.near(x + 0.5, z + 0.5), false, this.currentLook
                )
            );
    }

    private static boolean isAreaLoaded(ClientWorld clientWorld, int i, int i2) {
        return clientWorld.isChunkLoaded(i - 7 >> 4, i2 - 7 >> 4)
            && clientWorld.isChunkLoaded(i + 7 >> 4, i2 - 7 >> 4)
            && clientWorld.isChunkLoaded(i - 7 >> 4, i2 + 7 >> 4)
            && clientWorld.isChunkLoaded(i + 7 >> 4, i2 + 7 >> 4);
    }

    private static String spawnerMobId(MobSpawnerBlockEntity mobSpawnerBlockEntity, ClientWorld clientWorld) {
        return mobSpawnerBlockEntity.toInitialChunkDataNbt(clientWorld.getRegistryManager())
            .getCompoundOrEmpty("SpawnData")
            .getCompoundOrEmpty("entity")
            .getString("id", "")
            .replace("minecraft:", "");
    }

    public static boolean wild(String text, AtFunction atFunction, int i, int i2, int i3) {
        return switch (text) {
            case "spider" -> looksLikeDungeon(atFunction, i, i2, i3) || i2 > 50 && countNestBlocks(atFunction, i, i2, i3, false) >= 5;
            case "zombie", "skeleton" -> looksLikeDungeon(atFunction, i, i2, i3);
            case "cave_spider" -> countNestBlocks(atFunction, i, i2, i3, true) >= 5;
            case "" -> looksLikeDungeon(atFunction, i, i2, i3) || countNestBlocks(atFunction, i, i2, i3, false) >= 5 || looksLikeStronghold(atFunction, i, i2, i3);
            case "silverfish" -> looksLikeStronghold(atFunction, i, i2, i3);
            default -> false;
        };
    }

    public static boolean worldly(String text) {
        switch (text) {
            case "spider":
            case "zombie":
            case "cave_spider":
            case "":
            case "silverfish":
            case "skeleton":
                return true;
        }

        return false;
    }

    private static boolean looksLikeDungeon(AtFunction atFunction, int i, int i2, int i3) {
        int i4 = 0;
        int i5 = 0;

        for (int j = -2; j <= 2; j++) {
            for (int k = -2; k <= 2; k++) {
                String text = atFunction.at(i + k, i2 - 1, i3 + j);
                i4 += text.equals("mossy_cobblestone") ? 1 : 0;
                i5 += text.equals("cobblestone") ? 1 : 0;
            }
        }

        if (i4 >= 5 && i4 + i5 >= 11) {
            return true;
        } else {
            int i6 = 0;

            for (int l = 0; l < 4; l++) {
                boolean flag = false;

                for (int m = 3; m <= 4; m++) {
                    int i7 = 0;

                    for (int n = 0; n < 15; n++) {
                        int i8 = n % 5 - 2;
                        int i9 = l % 2 == 0 ? m : -m;
                        String text2 = atFunction.at(
                            l < 2 ? i + i9 : i + i8, i2 + n / 5, l < 2 ? i3 + i8 : i3 + i9
                        );
                        i7 += !text2.equals("cobblestone") && !text2.equals("mossy_cobblestone") ? 0 : 1;
                    }

                    flag |= i7 >= 9;
                }

                i6 += flag ? 1 : 0;
            }

            if (i6 < 3 && i6 != 0) {
                int i10 = 0;

                for (int i11 = 0; i11 < 75; i11++) {
                    i10 += atFunction.at(i + i11 % 5 - 2, i2 + i11 / 25, i3 + i11 / 5 % 5 - 2).equals("cave_air") ? 1 : 0;
                }

                return i4 >= 3 && i4 >= i5 || i6 == 2 && i10 >= 45;
            } else {
                return i6 > 0;
            }
        }
    }

    private static int countNestBlocks(AtFunction atFunction, int i, int i2, int i3, boolean flag) {
        int i4 = 0;

        for (int j = -1; j <= 2; j++) {
            for (int k = -5; k <= 5; k++) {
                for (int l = -5; l <= 5; l++) {
                    String text = atFunction.at(i + l, i2 + j, i3 + k);
                    i4 += text.equals("cobweb") || flag && (text.equals("rail") || text.endsWith("_planks") || text.endsWith("_fence"))
                        ? 1
                        : 0;
                }
            }
        }

        return i4;
    }

    private static boolean looksLikeStronghold(AtFunction atFunction, int i, int i2, int i3) {
        int i4 = 0;
        int i5 = 0;
        int i6 = 0;

        for (int j = -3; j <= 3; j++) {
            for (int k = -7; k <= 7; k++) {
                for (int l = -7; l <= 7; l++) {
                    String text = atFunction.at(i + l, i2 + j, i3 + k);
                    i4 += text.equals("end_portal_frame") ? 1 : 0;
                    if (text.contains("stone_brick") && !text.contains("blackstone")) {
                        i5++;
                        i6 += !text.startsWith("mossy") && !text.startsWith("cracked") && !text.startsWith("infested") ? 0 : 1;
                    }
                }
            }
        }

        return i4 >= 3 || i5 >= 24 && i6 * 6 > i5;
    }

    public Reason kind(Passed spot) {
        Boolean touchResult = this.touchResults.get(spot.key());
        Reason type = kind(spot, touchResult);
        return type == Reason.FAR && this.currentLook - spot.since >= this.patience
            ? kind(new Passed(spot.x, spot.y, spot.z, spot.mob, false, spot.edge, true, spot.since), touchResult)
            : type;
    }

    public static Reason kind(Passed spot, @Nullable Boolean flag) {
        if (flag != null && !flag) {
            return Reason.GHOST;
        } else if (spot.wild) {
            return Reason.WILD;
        } else {
            return !spot.judged
                ? Reason.FAR
                : (flag != null || !spot.mob.isEmpty() && !spot.edge ? Reason.OWN : Reason.DOUBT);
        }
    }

    public void touched(Passed spot, boolean flag) {
        this.touchResults.put(spot.key(), flag);
    }

    public List<Passed> all(Reason type) {
        ArrayList<Passed> spots = new ArrayList<>();

        for (Passed spot : this.found.values()) {
            if (this.kind(spot) == type) {
                spots.add(spot);
            }
        }

        return spots;
    }

    public List<Passed> of(BaseSites.Spot spot, Reason type) {
        List<Passed> spots = this.all(type);
        spots.removeIf(spot2 -> !spot.around(spot2.x + 0.5, spot2.y + 0.5, spot2.z + 0.5));
        return spots;
    }

    public Map<Long, BaseSites.Tally> with(Map<Long, BaseSites.Tally> map3) {
        HashMap<Long, BaseSites.Tally> map4 = new HashMap<>(map3);
        HashMap<Long, BaseSites.Tally> map5 = new HashMap<>();

        for (Passed spot : this.found.values()) {
            Reason type = this.kind(spot);
            if (type == Reason.OWN || type == Reason.DOUBT) {
                long l = BaseSites.key(spot.x >> 4, spot.y >> 4, spot.z >> 4);
                map5.computeIfAbsent(l, l2 -> {
                    BaseSites.Tally helper = new BaseSites.Tally(map3.get(l2));
                    map4.put(l2, helper);
                    return helper;
                }).add(type == Reason.OWN ? BaseKind.SPAWNER : BaseKind.DOUBT, spot.x, spot.y, spot.z);
            }
        }

        return map4;
    }

    public boolean isEmpty() {
        return this.found.isEmpty();
    }

    @Environment(EnvType.CLIENT)
    public interface AtFunction {
        String at(int i, int i2, int i3);
    }

    @Environment(EnvType.CLIENT)
    public record Passed(int x, int y, int z, String mob, boolean wild, boolean edge, boolean judged, int since) {
        public long key() {
            return BlockPos.asLong(this.x, this.y, this.z);
        }

        public double away(Vec3d vec) {
            return Math.sqrt(vec.squaredDistanceTo(this.x + 0.5, this.y + 0.5, this.z + 0.5));
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Reason {
        OWN,
        WILD,
        DOUBT,
        FAR,
        GHOST;
    }
}
