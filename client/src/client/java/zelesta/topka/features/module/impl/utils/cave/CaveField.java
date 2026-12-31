package zelesta.topka.features.module.impl.utils.cave;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
final class CaveField {
    final int radius;
    final int wide;
    final long[] open;
    final long[] solid;
    final long[] dug;
    final long[] lava;
    final long[] shaft;
    final long[] hall;
    int originX;
    int originZ;
    int base;
    boolean compared;
    int dugBlocks;
    private final int[] brickEmptyMasks;
    private final int[] brickHiddenMasks;
    private final int bricksWide;
    boolean veiled;
    private static final int CHUNK_WIDTH = 16;

    CaveField(int radius) {
        this.radius = radius;
        this.wide = 2 * radius + 1 << 4;
        int i = this.wide * this.wide * 2;
        this.open = new long[i];
        this.solid = new long[i];
        this.dug = new long[i];
        this.lava = new long[i];
        this.shaft = new long[i];
        this.hall = new long[i];
        this.bricksWide = this.wide >> 2;
        this.brickEmptyMasks = new int[this.bricksWide * this.bricksWide];
        this.brickHiddenMasks = new int[this.bricksWide * this.bricksWide];
    }

    void load(ServerCallback callback, int i, int i2, boolean compared) {
        this.originX = i - this.radius << 4;
        this.originZ = i2 - this.radius << 4;
        this.compared = compared;
        this.dugBlocks = 0;
        boolean veiled = false;

        for (int j = 0; j <= 2 * this.radius; j++) {
            for (int k = 0; k <= 2 * this.radius; k++) {
                CaveGround caveGround = callback.server(i - this.radius + k, i2 - this.radius + j);
                CaveGround caveGround2 = compared && caveGround != null ? callback.seed(caveGround.cx, caveGround.cz) : null;
                if (caveGround != null) {
                    this.base = caveGround.base;
                }

                veiled |= this.markBricks(caveGround, caveGround2, k << 2, j << 2);

                for (int l = 0; l < 256; l++) {
                    int i3 = caveGround == null ? 0 : (caveGround2 == null ? caveGround.cover[l] : Math.min(caveGround.cover[l], caveGround2.cover[l]));
                    int i4 = (((j << 4) + (l >> 4)) * this.wide + (k << 4) + (l & 15)) * 2;

                    for (int m = 0; m < 2; i4++) {
                        if (caveGround != null && (!compared || caveGround2 != null)) {
                            int i5 = (l << 1) + m;
                            long l2 = ~caveGround.hiddenMask(m);
                            long l3 = CaveGround.under(i3, m) & l2;
                            this.open[i4] = (caveGround.air[i5] | caveGround.water[i5]) & l3;
                            this.solid[i4] = ~caveGround.any(l, m) & l2;
                            this.lava[i4] = caveGround.lava[i5];
                            this.shaft[i4] = caveGround.shaft[i5];
                            this.hall[i4] = caveGround.hall[i5];
                            long l4 = caveGround2 == null ? 0L : caveGround.air[i5] & l3 & ~caveGround2.any(l, m) & ~caveGround.hall[i5];
                            this.dug[i4] = l4;
                            this.dugBlocks = this.dugBlocks + Long.bitCount(l4);
                        } else {
                            this.open[i4] = this.solid[i4] = this.dug[i4] = this.lava[i4] = this.shaft[i4] = this.hall[i4] = 0L;
                        }

                        m++;
                    }
                }
            }
        }

        this.veiled = veiled;
        if (veiled) {
            this.spreadVeil();
        }
    }

    boolean bare(int i, int i2, int i3) {
        return (this.brickEmptyMasks[(i3 >> 2) * this.bricksWide + (i >> 2)] >>> (i2 >> 2) & 1) != 0;
    }

    double bare(int[] ints) {
        int i = 0;

        for (int i2 : ints) {
            i += this.bare(i2 & 511, i2 >> 18, i2 >> 9 & 511) ? 1 : 0;
        }

        return ints.length == 0 ? 0.0 : (double)i / ints.length;
    }

    private boolean markBricks(@Nullable CaveGround caveGround, @Nullable CaveGround caveGround2, int i, int i2) {
        int i3 = 0;

        for (int j = 0; caveGround != null && j < 8; j++) {
            if ((caveGround.hidden >> j & 1) != 0 && (caveGround2 == null || isSliceMostlyEmpty(caveGround2, j))) {
                i3 |= 15 << (j << 2);
            }
        }

        for (int k = 0; k < 4; k++) {
            for (int l = 0; l < 4; l++) {
                long l2 = 0L;
                long l3 = 0L;

                for (int m = 0; caveGround != null && m < 16; m++) {
                    int i4 = ((k << 2) + (m >> 2) << 4 | (l << 2) + (m & 3)) << 1;
                    l2 |= ~caveGround.air[i4] | caveGround.hall[i4] | caveGround.shaft[i4];
                    l3 |= ~caveGround.air[i4 + 1] | caveGround.hall[i4 + 1] | caveGround.shaft[i4 + 1];
                }

                int i5 = (i2 + k) * this.bricksWide + i + l;
                this.brickEmptyMasks[i5] = caveGround == null ? 0 : emptyNibbles(l2) | emptyNibbles(l3) << 16;
                this.brickHiddenMasks[i5] = i3;
            }
        }

        return i3 != 0;
    }

    private static boolean isSliceMostlyEmpty(CaveGround caveGround, int i) {
        long l = 65535L << ((i & 3) << 4);
        int i2 = 0;

        for (byte b = 0; b < 256; b = (byte)(b + 5)) {
            i2 += 16 - Long.bitCount(caveGround.any(b, i >> 2) & l);
        }

        return i2 > 80;
    }

    private static int emptyNibbles(long l) {
        int i = 0;

        for (int j = 0; j < 16; j++) {
            if ((l >>> (j << 2) & 15L) == 0L) {
                i |= 1 << j;
            }
        }

        return i;
    }

    private void spreadVeil() {
        boolean flag = true;

        while (flag) {
            flag = false;

            for (int i = 0; i < this.brickHiddenMasks.length; i++) {
                flag |= this.spreadVeilAt(i);
            }

            for (int j = this.brickHiddenMasks.length - 1; j >= 0; j--) {
                flag |= this.spreadVeilAt(j);
            }
        }

        this.dugBlocks = 0;

        for (int k = 0; k < this.wide * this.wide; k++) {
            int i2 = this.brickHiddenMasks[(k / this.wide >> 2) * this.bricksWide + (k % this.wide >> 2)];
            long l = ~expandNibbles(i2 & 65535);
            long l2 = ~expandNibbles(i2 >>> 16);
            this.open[k * 2] = this.open[k * 2] & l;
            this.open[k * 2 + 1] = this.open[k * 2 + 1] & l2;
            this.dug[k * 2] = this.dug[k * 2] & l;
            this.dug[k * 2 + 1] = this.dug[k * 2 + 1] & l2;
            this.dugBlocks = this.dugBlocks + Long.bitCount(this.dug[k * 2]) + Long.bitCount(this.dug[k * 2 + 1]);
        }
    }

    private boolean spreadVeilAt(int i) {
        int i2 = this.brickHiddenMasks[i];
        int i3 = i % this.bricksWide;
        int i4 = this.brickEmptyMasks[i];
        int i5 = i2;
        if (i3 > 0) {
            i5 = i2 | this.brickHiddenMasks[i - 1];
        }

        if (i3 < this.bricksWide - 1) {
            i5 |= this.brickHiddenMasks[i + 1];
        }

        if (i >= this.bricksWide) {
            i5 |= this.brickHiddenMasks[i - this.bricksWide];
        }

        if (i < this.brickHiddenMasks.length - this.bricksWide) {
            i5 |= this.brickHiddenMasks[i + this.bricksWide];
        }

        i5 = i5 & i4 | i2;

        for (int j = 0; j != i5; i5 |= (i5 << 1 | i5 >>> 1) & i4) {
            j = i5;
        }

        this.brickHiddenMasks[i] = i5;
        return i5 != i2;
    }

    private static long expandNibbles(int i) {
        long l = 0L;

        for (int j = 0; j < 16; j++) {
            l |= (i >> j & 1) == 0 ? 0L : 15L << (j << 2);
        }

        return l;
    }

    int index(int i, int i2) {
        return (i2 * this.wide + i) * 2;
    }

    static boolean bit(long[] longs, int i, int i2) {
        return i2 >= 0 && i2 < 128 && (longs[i + (i2 >> 6)] >>> i2 & 1L) != 0L;
    }

    boolean is(long[] longs, int i, int i2, int i3) {
        return i >= 0 && i3 >= 0 && i < this.wide && i3 < this.wide && bit(longs, this.index(i, i3), i2);
    }

    long[] closedIn(long[] longs) {
        int length = this.open.length;
        long[][] longs2 = new long[6][length];

        for (byte b = 0; b < length; b = (byte)(b + 2)) {
            long l = this.solid[b];
            long l2 = this.solid[b + 1];
            long l3 = l >>> 1 | l2 << 63;
            long l4 = l2 >>> 1;
            long l5 = l << 1;
            long l6 = l2 << 1 | l >>> 63;

            for (byte b2 = 1; b2 < 16; b2 = (byte)(b2 << 1)) {
                l3 |= l3 >>> b2 | l4 << 64 - b2;
                l4 |= l4 >>> b2;
                l6 |= l6 << b2 | l5 >>> 64 - b2;
                l5 |= l5 << b2;
            }

            longs2[0][b] = l3;
            longs2[0][b + 1] = l4;
            longs2[1][b] = l5;
            longs2[1][b + 1] = l6;
        }

        this.smearSolid(longs2[2], 2, true);
        this.smearSolid(longs2[3], 2, false);
        this.smearSolid(longs2[4], 2 * this.wide, true);
        this.smearSolid(longs2[5], 2 * this.wide, false);
        long[] longs3 = new long[length];

        for (int i = 0; i < length; i++) {
            if (longs[i] != 0L) {
                long l7 = longs2[0][i];
                long l8 = longs2[1][i];
                long l9 = longs2[2][i];
                long l10 = longs2[3][i];
                long l11 = longs2[4][i];
                long l12 = longs2[5][i];
                long l13 = l7 ^ l8 ^ l9;
                long l14 = l7 & l8 | l9 & (l7 ^ l8);
                long l15 = l10 ^ l11 ^ l12;
                long l16 = l10 & l11 | l12 & (l10 ^ l11);
                long l17 = l13 & l15;
                longs3[i] = longs[i] & (l14 & l16 | l17 & (l14 ^ l16));
            }
        }

        return longs3;
    }

    private void smearSolid(long[] longs, int i, boolean flag) {
        int length = longs.length;
        if (flag) {
            System.arraycopy(this.solid, i, longs, 0, length - i);

            for (int j = i; j < 16 * i; j <<= 1) {
                for (int k = 0; k + j < length; k++) {
                    longs[k] |= longs[k + j];
                }
            }
        } else {
            Arrays.fill(longs, 0, i, 0L);
            System.arraycopy(this.solid, 0, longs, i, length - i);

            for (int l = i; l < 16 * i; l <<= 1) {
                for (int m = length - 1; m - l >= 0; m--) {
                    longs[m] |= longs[m - l];
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    interface ServerCallback {
        @Nullable
        CaveGround server(int i, int i2);

        @Nullable
        CaveGround seed(int i, int i2);
    }
}
