package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CaveLights {
    static final byte NATURAL = 0;
    static final byte DUG = 1;
    static final byte WATER = 2;
    static final byte LAVA = 3;
    static final int NEAR = 4;
    private static final int[] ROOM_LEVELS = new int[]{0, 3, 5, 8, 10, 12, 13, 14, 15};
    private static final CaveLights empty = new CaveLights(
        0, 0, new double[0], new double[0], new double[0], new float[0], new byte[0], new byte[0], new short[0]
    );
    final int count;
    final int dugCount;
    final double[] x;
    final double[] y;
    final double[] z;
    final float[] edge;
    final byte[] kind;
    final byte[] level;
    final short[] weight;

    private CaveLights(
        int count, int dugCount, double[] x2, double[] y2, double[] z2, float[] edge, byte[] kind, byte[] level, short[] weight
    ) {
        this.count = count;
        this.dugCount = dugCount;
        this.x = x2;
        this.y = y2;
        this.z = z2;
        this.edge = edge;
        this.kind = kind;
        this.level = level;
        this.weight = weight;
    }

    static CaveLights empty() {
        return empty;
    }

    @Environment(EnvType.CLIENT)
    static final class Builder {
        private double[] lightXs = new double[1024];
        private double[] lightYs = new double[1024];
        private double[] lightZs = new double[1024];
        private float[] edges = new float[1024];
        private byte[] kinds = new byte[1024];
        private byte[] levels = new byte[1024];
        private short[] weights = new short[1024];
        private int size;
        private int maxLights;
        private int[] nearOffsets = new int[0];
        private int nearOffsetRadius = -1;
        private int[] farOffsets = new int[0];
        private int farOffsetRadius = -1;

        CaveLights write(Caverns caveSpaces, int i, int i2, List<int[]> ints, int i3, int i4, int i5, int maxLights) {
            this.size = 0;
            this.maxLights = maxLights;
            int dugCount = this.addDugLights(ints, i3, i4, i5);
            if (caveSpaces != null) {
                this.addNearLights(caveSpaces);
                this.addFarLights(caveSpaces);
            }

            int count = this.size;
            return new CaveLights(
                count,
                dugCount,
                Arrays.copyOf(this.lightXs, count),
                Arrays.copyOf(this.lightYs, count),
                Arrays.copyOf(this.lightZs, count),
                Arrays.copyOf(this.edges, count),
                Arrays.copyOf(this.kinds, count),
                Arrays.copyOf(this.levels, count),
                Arrays.copyOf(this.weights, count)
            );
        }

        private boolean add(double d, double d2, double d3, float f, byte b, int i, int i2) {
            if (this.size >= this.maxLights) {
                return false;
            } else {
                if (this.size == this.lightXs.length) {
                    int i3 = this.size * 2;
                    this.lightXs = Arrays.copyOf(this.lightXs, i3);
                    this.lightYs = Arrays.copyOf(this.lightYs, i3);
                    this.lightZs = Arrays.copyOf(this.lightZs, i3);
                    this.edges = Arrays.copyOf(this.edges, i3);
                    this.kinds = Arrays.copyOf(this.kinds, i3);
                    this.levels = Arrays.copyOf(this.levels, i3);
                    this.weights = Arrays.copyOf(this.weights, i3);
                }

                this.lightXs[this.size] = d;
                this.lightYs[this.size] = d2;
                this.lightZs[this.size] = d3;
                this.edges[this.size] = f;
                this.kinds[this.size] = b;
                this.levels[this.size] = (byte)i;
                this.weights[this.size] = (short)i2;
                this.size++;
                return true;
            }
        }

        private int addDugLights(List<int[]> ints, int i, int i2, int i3) {
            IntOpenHashSet intOpenHashSet = new IntOpenHashSet();

            for (int[] ints2 : ints) {
                for (int i4 : ints2) {
                    if (intOpenHashSet.add(i4)) {
                        double d = i + (i4 & 511) + 1.0;
                        double d2 = i2 + (i4 >> 9 & 511) + 1.0;
                        double d3 = i3 + (i4 >> 18) + 1.0;
                        if (!this.add(d, d3, d2, 2.0F, (byte)1, 0, 255)) {
                            return this.size;
                        }
                    }
                }
            }

            return this.size;
        }

        private void addNearLights(Caverns caveSpaces) {
            int side = caveSpaces.side();
            int i = side * side;
            int[] nearChunkOffsets = this.nearChunkOffsets();

            for (int nearChunkOffset : nearChunkOffsets) {
                int i3 = nearChunkOffset >> 16;
                short s = (short)nearChunkOffset;
                CaveCells caveCells = caveSpaces.chunk(i3, s);
                if (caveCells != null) {
                    for (int j = 0; j < 512; j++) {
                        byte b = caveCells.open[j];
                        if (b != 0) {
                            int i4 = caveSpaces.at(i3, s, j);
                            if (caveSpaces.lit[i4] && !caveSpaces.home[i4]) {
                                float f = Math.min(1.0F, b / 40.0F);
                                float f2 = 1.6F + 2.2F * f;
                                double d = (caveCells.cx << 4) + ((j & 3) << 2) + 2.0;
                                double d2 = (caveCells.cz << 4) + ((j >> 2 & 3) << 2) + 2.0;
                                double d3 = caveCells.base + (j >> 4 << 2) + 2.0;
                                if (!this.add(
                                    d,
                                    d3,
                                    d2,
                                    f2,
                                    lightKind(caveCells.kind[j]),
                                    CaveLights.ROOM_LEVELS[caveCells.room[j]],
                                    Math.min(255, b * 4)
                                )) {
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }

        private void addFarLights(Caverns caveSpaces) {
            int farOffsetRadius = caveSpaces.radius() - 1;
            int[] farChunkOffsets = this.farChunkOffsets(farOffsetRadius);

            for (int farChunkOffset : farChunkOffsets) {
                int i3 = farChunkOffset >> 16;
                short s = (short)farChunkOffset;
                if (Math.max(Math.abs(i3), Math.abs((int)s)) > 4) {
                    CaveCells caveCells = caveSpaces.chunk(i3, s);
                    if (caveCells != null) {
                        for (int b = 0; b < 32; b += 2) {
                            for (int j = 0; j < 4; j++) {
                                int b2 = 0;
                                int i4 = 0;
                                int b3 = 0;
                                int b4 = 0;
                                boolean flag = false;

                                for (int k = 0; k < 8; k++) {
                                    int i5 = CaveCells.index(
                                        (j & 1) * 2 + (k & 1), b + (k >> 2), (j >> 1) * 2 + (k >> 1 & 1)
                                    );
                                    byte b5 = caveCells.open[i5];
                                    if (b5 != 0) {
                                        int i6 = caveSpaces.at(i3, s, i5);
                                        if (caveSpaces.lit[i6] && !caveSpaces.home[i6]) {
                                            flag = true;
                                            b2 += b5;
                                            i4 = Math.max(i4, caveCells.room[i5]);
                                            b3 += caveCells.kind[i5] == 2 ? b5 : 0;
                                            b4 += caveCells.kind[i5] == 3 ? b5 : 0;
                                        }
                                    }
                                }

                                if (flag && b2 >= 24) {
                                    byte i7 = (byte)(b3 * 2 > b2 ? 2 : (b4 * 2 > b2 ? 3 : 0));
                                    float f = 3.0F + 4.0F * Math.min(1.0F, b2 / 256.0F);
                                    double d = (caveCells.cx << 4) + ((j & 1) << 3) + 4.0;
                                    double d2 = (caveCells.cz << 4) + (j >> 1 << 3) + 4.0;
                                    double d3 = caveCells.base + (b << 2) + 4.0;
                                    if (!this.add(
                                        d, d3, d2, f, i7, CaveLights.ROOM_LEVELS[i4], Math.min(255, b2 / 2)
                                    )) {
                                        return;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        private int[] nearChunkOffsets() {
            if (this.nearOffsetRadius != 4) {
                this.nearOffsetRadius = 4;
                this.nearOffsets = ordered(4);
            }

            return this.nearOffsets;
        }

        private int[] farChunkOffsets(int farOffsetRadius) {
            if (this.farOffsetRadius != farOffsetRadius) {
                this.farOffsetRadius = farOffsetRadius;
                this.farOffsets = ordered(farOffsetRadius);
            }

            return this.farOffsets;
        }

        private static int[] ordered(int i) {
            List<int[]> ints = new ArrayList<>();

            for (int j = -i; j <= i; j++) {
                for (int k = -i; k <= i; k++) {
                    ints.add(new int[]{k * k + j * j, k << 16 | j & 65535});
                }
            }

            ints.sort((ints2, ints3) -> Integer.compare(ints2[0], ints3[0]));
            return ints.stream().mapToInt(ints4 -> ints4[1]).toArray();
        }

        private static byte lightKind(byte b) {
            return (byte)(b == 2 ? 2 : (b == 3 ? 3 : 0));
        }
    }
}
