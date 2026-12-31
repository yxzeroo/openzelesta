package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseSites {
    private BaseSites() {
    }

    public static long key(int i, int i2, int i3) {
        return (i & 67108863L) << 38 | (i3 & 67108863L) << 12 | i2 & 4095L;
    }

    private static int keyX(long l) {
        return (int)(l >> 38);
    }

    private static int keyZ(long l) {
        return (int)(l << 26 >> 38);
    }

    private static int keyY(long l) {
        return (int)(l << 52 >> 52);
    }

    public static List<Spot> sites(Map<Long, Tally> map, Callback callback) {
        HashMap<Long, double[]> map2 = new HashMap<>();

        for (Entry<Long, Tally> entry : map.entrySet()) {
            long l = entry.getKey();
            if ((callback == null || keyY(l) < 0 && callback.includes(keyX(l), keyZ(l)))
                && !entry.getValue().empty()) {
                double[] doubles = assessSection(l, entry.getValue(), map);
                if (doubles != null && (callback == null || doubles[4] + doubles[5] + doubles[6] + doubles[7] + doubles[10] + doubles[13] > 0.0)) {
                    map2.put(l, doubles);
                }
            }
        }

        ArrayList<Spot> spots = new ArrayList<>();
        HashSet<Long> set = new HashSet<>();

        for (long l2 : map2.keySet()) {
            if (set.add(l2)) {
                double[] doubles2 = new double[14];
                ArrayList<Long> list = new ArrayList<>(List.of(l2));
                ArrayList<Long> list2 = new ArrayList<>();

                while (!list.isEmpty()) {
                    long l3 = list.remove(list.size() - 1);
                    list2.add(l3);
                    double[] doubles3 = map2.get(l3);

                    for (int i = 0; i < doubles2.length; i++) {
                        doubles2[i] += doubles3[i];
                    }

                    for (int j = -2; j <= 2; j++) {
                        for (int k = -2; k <= 2; k++) {
                            for (int m = -2; m <= 2; m++) {
                                long l4 = key(keyX(l3) + j, keyY(l3) + k, keyZ(l3) + m);
                                if (map2.containsKey(l4) && set.add(l4)) {
                                    list.add(l4);
                                }
                            }
                        }
                    }
                }

                if (!(doubles2[3] <= 0.0)) {
                    int storage = (int)doubles2[4];
                    int spawners = (int)doubles2[5];
                    int machines = (int)doubles2[6];
                    int farm = (int)doubles2[7];
                    int dug = (int)doubles2[8];
                    int built = (int)doubles2[9];
                    int doubt = (int)doubles2[10];
                    double score = Math.min(90.0, storage * 2.5)
                        + spawners * 9.0
                        + Math.min(40.0, machines * 3.0)
                        + Math.min(15.0, farm * 0.4)
                        + Math.min(24.0, built * 0.3);
                    score += Math.min(score < 2.5 ? 8.0 : 18.0, dug / 25.0);
                    ClusterCore clusterCore = findClusterCore(list2, map2);
                    spots.add(
                        new Spot(
                            clusterCore.x,
                            clusterCore.y,
                            clusterCore.z,
                            score,
                            storage,
                            spawners,
                            doubt,
                            machines,
                            farm,
                            built,
                            dug,
                            boundingBox(list2),
                            clusterCore.storage,
                            clusterCore.farmSize
                        )
                    );
                }
            }
        }

        spots.sort(
            (spot, spot3) -> spot.certain() != spot3.certain() ? (spot.certain() ? -1 : 1) : Double.compare(spot3.score, spot.score)
        );
        return spots;
    }

    private static ClusterCore findClusterCore(List<Long> list, Map<Long, double[]> map) {
        double[] doubles = null;
        int storage = 0;
        int farmSize = 0;

        for (long l : list) {
            double[] doubles2 = new double[14];

            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    for (int k = -1; k <= 1; k++) {
                        double[] doubles3 = map.get(key(keyX(l) + i, keyY(l) + j, keyZ(l) + k));

                        for (int m = 0; doubles3 != null && m < doubles2.length; m++) {
                            doubles2[m] += doubles3[m];
                        }
                    }
                }
            }

            storage = Math.max(storage, (int)doubles2[4]);

            for (int b = 1; b <= 3; b += 2) {
                double d = doubles2[7];
                double d2 = doubles2[11];
                double d3 = doubles2[12];
                double d4 = doubles2[13];
                if (d4 >= 48 * b && d >= 32 * b
                    || d >= 16 * b && d3 >= 6 * b && d2 >= 4 * b
                    || d3 >= 16 * b && d2 >= 16 * b && doubles2[9] >= 32 * b) {
                    farmSize = Math.max(farmSize, b == 1 ? 1 : 2);
                }
            }

            if (doubles == null || doubles2[3] > doubles[3]) {
                doubles = doubles2;
            }
        }

        return new ClusterCore(doubles[0] / doubles[3], doubles[1] / doubles[3], doubles[2] / doubles[3], storage, farmSize);
    }

    private static int[] boundingBox(List<Long> list) {
        int[] ints = new int[]{
            Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE
        };

        for (long l : list) {
            int[] ints2 = new int[]{keyX(l) << 4, keyY(l) << 4, keyZ(l) << 4};

            for (int i = 0; i < 3; i++) {
                ints[i] = Math.min(ints[i], ints2[i]);
                ints[i + 3] = Math.max(ints[i + 3], ints2[i] + 16);
            }
        }

        return ints;
    }

    private static double[] assessSection(long l, Tally helper, Map<Long, Tally> map) {
        int i = 0;
        int i2 = 0;
        int i3 = 0;
        int i4 = 0;
        int i5 = 0;
        int i6 = 0;
        int i7 = 0;
        int i8 = 0;
        int i9 = 0;
        int i10 = 0;
        int i11 = 0;
        int i12 = 0;

        for (int j = -3; j <= 3; j++) {
            for (int k = -2; k <= 2; k++) {
                for (int m = -3; m <= 3; m++) {
                    Tally helper2 = map.get(key(keyX(l) + j, keyY(l) + k, keyZ(l) + m));
                    if (helper2 != null) {
                        i += helper2.of(BaseKind.WEB);
                        i2 += helper2.of(BaseKind.RAIL);
                        i11 += helper2.of(BaseKind.TIMBER);
                        i5 += helper2.of(BaseKind.COPPER);
                        i6 += helper2.of(BaseKind.TUFF);
                        i7 += helper2.of(BaseKind.SCULK);
                        i8 += helper2.of(BaseKind.CITY);
                        i9 += helper2.of(BaseKind.STRONGHOLD);
                        i10 += helper2.of(BaseKind.WORN);
                        if (Math.abs(j) <= 1 && Math.abs(k) <= 1 && Math.abs(m) <= 1) {
                            i3 += helper2.of(BaseKind.MOSSY);
                            i4 += helper2.of(BaseKind.COBBLE);
                            i12 += helper2.of(BaseKind.PORTAL);
                        }
                    }
                }
            }
        }

        boolean flag = i >= 2 || i2 >= 4 && i11 >= 8;
        boolean flag2 = i3 >= 3 && i3 + i4 >= 8;
        boolean flag3 = i6 >= 40 && i5 >= 5;
        boolean flag4 = i7 >= 12 && i8 >= 10 || i7 >= 60;
        boolean flag5 = i9 >= 40 && i10 * 6 > i9;
        int i13 = helper.of(BaseKind.TRANSFER);
        int i14 = helper.of(BaseKind.AUTOMATION);
        int i15 = helper.of(BaseKind.SOIL);
        int i16 = helper.of(BaseKind.STORAGE);
        int i17 = helper.of(BaseKind.SPAWNER);
        int i18 = helper.of(BaseKind.MACHINE) + i13 + i14;
        int i19 = helper.of(BaseKind.BUILT);
        boolean flag6 = helper.of(BaseKind.OWN_STORAGE) + i18 > 0 || i16 > 2 || i19 > 5;
        int i20 = (flag6 ? helper.of(BaseKind.TIMBER) + helper.of(BaseKind.TORCH) : 0)
            + helper.of(BaseKind.CITY)
            + helper.of(BaseKind.STRONGHOLD)
            + helper.of(BaseKind.WORN)
            + helper.of(BaseKind.TUFF)
            + helper.of(BaseKind.COBBLE) / 4;
        if (flag2) {
            i16 = Math.max(0, i16 - 2);
            i20 -= helper.of(BaseKind.COBBLE) / 4;
        }

        if (flag) {
            i16 = Math.max(0, i16 - 1);
            i20 = 0;
        }

        if (flag3) {
            i16 = i16 > 14 ? i16 : 0;
            i18 = 0;
            i19 = 0;
            i20 = 0;
        }

        if (flag4) {
            i16 = i16 > 6 ? i16 : 0;
            i18 = 0;
            i19 = 0;
            i20 = 0;
        }

        if (flag5) {
            i16 = i16 > 6 ? i16 : 0;
            i18 = 0;
            i19 = 0;
            i20 = 0;
        }

        if (i12 > 0 && i16 <= 1) {
            i16 = 0;
            i20 = 0;
        }

        i19 += Math.max(0, i20) >= 4 ? i20 : 0;
        int i21 = i16 + helper.of(BaseKind.OWN_STORAGE);
        int i22 = flag3 ? 0 : helper.of(BaseKind.FARM);
        int i23 = helper.of(BaseKind.DOUBT);
        if (i21 + i17 + i23 + i18 + i22 + i15 == 0 && i19 < 3) {
            return null;
        } else {
            double d = Math.max(helper.weight, 1.0E-6);
            return new double[]{
                helper.sumX,
                helper.sumY,
                helper.sumZ,
                d,
                i21,
                i17,
                i18,
                i22,
                0.0,
                i19,
                i23,
                i18 > 0 ? i13 : 0.0,
                i18 > 0 ? i14 : 0.0,
                i15
            };
        }
    }

    @Environment(EnvType.CLIENT)
    public interface Callback {
        boolean includes(int i, int i2);

        default boolean accepts(double d, double d2, double d3) {
            return d2 < 0.0 && this.includes((int)Math.floor(d) >> 4, (int)Math.floor(d3) >> 4);
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class Tally {
        final int[] counts = new int[BaseKind.values().length];
        double sumX;
        double sumY;
        double sumZ;
        double weight;

        public Tally() {
        }

        public Tally(Tally helper) {
            if (helper != null) {
                System.arraycopy(helper.counts, 0, this.counts, 0, this.counts.length);
                this.sumX = helper.sumX;
                this.sumY = helper.sumY;
                this.sumZ = helper.sumZ;
                this.weight = helper.weight;
            }
        }

        public double weight() {
            return this.weight;
        }

        public void add(BaseKind baseKind, int i, int i2, int i3) {
            this.counts[baseKind.ordinal()]++;

            double d = switch (baseKind) {
                case STORAGE, TRANSFER, AUTOMATION, MACHINE -> 4.0;
                case OWN_STORAGE, SPAWNER, DOUBT -> 6.0;
                case SOIL, FARM, BUILT -> 1.0;
                case TIMBER, TORCH, COBBLE, TUFF, CITY, STRONGHOLD, WORN -> 0.2;
                default -> 0.0;
            };
            this.sumX += i * d;
            this.sumY += i2 * d;
            this.sumZ += i3 * d;
            this.weight += d;
        }

        int of(BaseKind baseKind) {
            return this.counts[baseKind.ordinal()];
        }

        public boolean empty() {
            for (int i = 1; i < this.counts.length; i++) {
                if (this.counts[i] > 0) {
                    return false;
                }
            }

            return true;
        }
    }

    @Environment(EnvType.CLIENT)
    public record Spot(
        double x,
        double y,
        double z,
        double score,
        int storage,
        int spawners,
        int doubt,
        int machines,
        int farm,
        int built,
        int dug,
        int[] box,
        int nearbyStorage,
        int farmSize
    ) {
        public boolean certain() {
            return this.spawners > 0;
        }

        public boolean qualifies(int i, boolean flag, boolean flag2, boolean flag3) {
            return this.nearbyStorage >= (flag ? Math.max(64, i) : i)
                || flag2 && this.farmSize >= (flag ? 2 : 1)
                || flag3 && this.certain();
        }

        public boolean trace() {
            return this.certain() || this.farmSize > 0 || this.nearbyStorage >= 3 && this.score >= 5.0;
        }

        public int goods() {
            return this.storage + this.spawners * 3;
        }

        public boolean around(double d, double d2, double d3) {
            return d > this.box[0] - 8
                && d < this.box[3] + 8
                && d2 > this.box[1] - 8
                && d2 < this.box[4] + 8
                && d3 > this.box[2] - 8
                && d3 < this.box[5] + 8;
        }

        public boolean grew(double d, int i) {
            return this.score >= d * 1.5 + 4.0 || this.goods() > i + 2;
        }

        public String words() {
            StringBuilder builder = new StringBuilder();
            appendCount(builder, this.spawners, "spawner", "spawners");
            appendCount(builder, this.storage, "container", "containers");
            appendCount(builder, this.machines, "machine", "machines");
            if (this.farm >= 4) {
                appendCount(builder, this.farm, "crop", "crops");
            }

            if (builder.isEmpty() && this.built > 0) {
                appendCount(builder, this.built, "built block", "built blocks");
            }

            if (builder.isEmpty() && this.doubt > 0) {
                return this.doubt == 1 ? "maybe a spawner" : "maybe spawners";
            } else {
                if (builder.isEmpty() || builder.length() < 14 && this.dug > 0) {
                    appendCount(builder, this.dug > 0 ? 1 : 0, "dug room", "dug rooms");
                }

                return builder.toString().replaceAll("^1 dug room$", "dug room").replace(", 1 dug room", ", dug room");
            }
        }

        private static void appendCount(StringBuilder builder, int i, String text, String text2) {
            if (i > 0 && builder.length() < 34) {
                builder.append(builder.isEmpty() ? "" : ", ").append(i).append(' ').append(i == 1 ? text : text2);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record ClusterCore(double x, double y, double z, int storage, int farmSize) {
    }
}
