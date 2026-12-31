package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class RoomTracker {
    private static final int MIN_BLOCKS = 40;
    private static final int MAX_DUG_BLOCKS = 400000;
    private static final int MIN_UNVEILED_BLOCKS = 16;
    private int[] blockQueue = new int[16384];

    List<Spot> find(CaveField caveExtent, List<TunnelFinder.Spot> spots) {
        ArrayList<Spot> spots2 = new ArrayList<>();
        if (caveExtent.compared && caveExtent.dugBlocks >= 40 && caveExtent.dugBlocks <= MAX_DUG_BLOCKS) {
            long[] closedIn = caveExtent.closedIn(caveExtent.dug);
            int wide = caveExtent.wide;

            for (TunnelFinder.Spot spot : spots) {
                for (int i : spot.light()) {
                    int i2 = i & 511;
                    int i3 = i >> 9 & 511;
                    int i4 = i >> 18;

                    for (int j = -1; j <= 2; j++) {
                        for (int k = -1; k <= 2; k++) {
                            if (i2 + k >= 0 && i3 + j >= 0 && i2 + k < wide && i3 + j < wide) {
                                for (int l = 0; l <= 1; l++) {
                                    if (i4 + l < 128) {
                                        closedIn[caveExtent.index(i2 + k, i3 + j) + (i4 + l >> 6)] &= ~(1L << i4 + l);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            for (int m = 0; m < closedIn.length; m++) {
                while (closedIn[m] != 0L) {
                    int i5 = Long.numberOfTrailingZeros(closedIn[m]) + ((m & 1) << 6);
                    int i6 = m >> 1;
                    Spot spot2 = this.floodRoom(caveExtent, closedIn, i6 % wide, i5, i6 / wide);
                    if (spot2 != null) {
                        spots2.add(spot2);
                    }
                }
            }

            return spots2;
        } else {
            return spots2;
        }
    }

    private Spot floodRoom(CaveField caveExtent, long[] longs, int i, int i2, int i3) {
        int wide = caveExtent.wide;
        int blocks = 0;
        this.blockQueue[blocks++] = i3 * wide + i << 7 | i2;
        longs[caveExtent.index(i, i3) + (i2 >> 6)] &= ~(1L << i2);
        int i4 = 0;
        int i5 = 0;
        int i6 = 0;
        int i7 = 0;
        int i8 = 0;
        int i9 = i;
        int i10 = i;
        int i11 = i2;
        int i12 = i2;
        int i13 = i3;
        int i14 = i3;
        long l = 0L;
        long l2 = 0L;
        long l3 = 0L;

        for (int j = 0; j < blocks; j++) {
            int i15 = this.blockQueue[j];
            int i16 = i15 & 127;
            int i17 = i15 >> 7;
            int i18 = i17 % wide;
            int i19 = i17 / wide;
            i9 = Math.min(i9, i18);
            i10 = Math.max(i10, i18);
            i11 = Math.min(i11, i16);
            i12 = Math.max(i12, i16);
            i13 = Math.min(i13, i19);
            i14 = Math.max(i14, i19);
            l += i18;
            l2 += i16;
            l3 += i19;
            if (CaveField.bit(caveExtent.shaft, i17 * 2, i16)) {
                i5++;
            }

            if (caveExtent.veiled && caveExtent.bare(i18, i16, i19)) {
                i8++;
            }

            for (int k = 0; k < 6; k++) {
                int i20 = i18 + (k == 0 ? -1 : (k == 1 ? 1 : 0));
                int i21 = i16 + (k == 2 ? -1 : (k == 3 ? 1 : 0));
                int i22 = i19 + (k == 4 ? -1 : (k == 5 ? 1 : 0));
                if (i20 >= 0 && i22 >= 0 && i21 >= 0 && i20 < wide && i22 < wide && i21 < 128) {
                    int i23 = caveExtent.index(i20, i22) + (i21 >> 6);
                    long l4 = 1L << i21;
                    if ((longs[i23] & l4) != 0L) {
                        longs[i23] &= ~l4;
                        if (blocks == this.blockQueue.length) {
                            this.blockQueue = Arrays.copyOf(this.blockQueue, blocks * 2);
                        }

                        this.blockQueue[blocks++] = i22 * wide + i20 << 7 | i21;
                    } else if ((caveExtent.solid[i23] & l4) != 0L) {
                        i4++;
                        i5 += (caveExtent.shaft[i23] & l4) != 0L ? 1 : 0;
                        i6 += (caveExtent.hall[i23] & l4) != 0L ? 1 : 0;
                    } else if ((caveExtent.lava[i23] & l4) != 0L) {
                        i4++;
                        i7++;
                    }
                }
            }
        }

        if (blocks >= 40 && i12 != i11 && (!caveExtent.veiled || blocks - i8 >= MIN_UNVEILED_BLOCKS) && !natural(blocks, i4, i5, i6, i7)) {
            Arrays.sort(this.blockQueue, 0, blocks);
            return new Spot(
                caveExtent.originX + (double)l / blocks + 0.5,
                caveExtent.base + (double)l2 / blocks + 0.5,
                caveExtent.originZ + (double)l3 / blocks + 0.5,
                blocks,
                i10 - i9 + 1,
                i14 - i13 + 1,
                i12 - i11 + 1,
                caveExtent.base + i11,
                this.lightCells(wide, blocks)
            );
        } else {
            return null;
        }
    }

    static boolean natural(int i, int i2, int i3, int i4, int i5) {
        if (i2 == 0) {
            return true;
        } else {
            double d = i2;
            return i3 / d > 0.02 && i3 / d < 0.45 || i4 / d > 0.05 || i5 / d > 0.06 && i < 900;
        }
    }

    private int[] lightCells(int i, int i2) {
        IntOpenHashSet intOpenHashSet = new IntOpenHashSet();

        for (int j = 0; j < i2; j++) {
            int i3 = this.blockQueue[j];
            int i4 = i3 & 127;
            int i5 = i3 >> 7;
            intOpenHashSet.add(i5 % i & -2 | (i5 / i & -2) << 9 | (i4 & -2) << 18);
        }

        return intOpenHashSet.toIntArray();
    }

    @Environment(EnvType.CLIENT)
    record Spot(double x, double y, double z, int blocks, int width, int depth, int height, int floorY, int[] light) {
    }
}
