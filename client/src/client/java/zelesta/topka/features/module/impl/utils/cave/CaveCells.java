package zelesta.topka.features.module.impl.utils.cave;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CaveCells {
    static final int SIDE = 4;
    static final int LAYERS = 32;
    static final int COUNT = 512;
    static final int ROOMIEST = 8;
    static final byte DRY = 0;
    static final byte WATER = 2;
    static final byte LAVA = 3;
    final int cx;
    final int cz;
    final int base;
    final byte[] open = new byte[512];
    final byte[] room = new byte[512];
    final byte[] kind = new byte[512];
    final byte[] flight = new byte[512];
    final byte[] spots = new byte[512];
    final short[] spot = new short[512];
    int born;

    private CaveCells(int cx, int cz, int base) {
        this.cx = cx;
        this.cz = cz;
        this.base = base;
    }

    static int index(int i, int i2, int i3) {
        return i2 << 4 | i3 << 2 | i;
    }

    @Environment(EnvType.CLIENT)
    static final class Builder {
        private static final int MARGIN = 8;
        private static final int SPAN = 32;
        private final long[] caveMasks = new long[2048];
        private final long[] dryMasks = new long[2048];
        private final long[] narrowedMasks = new long[2048];
        private final long[] erodedMasks = new long[2048];

        CaveCells make(CaveGround[] caveGrounds) {
            CaveGround caveGround = caveGrounds[4];
            CaveCells caveCells = new CaveCells(caveGround.cx, caveGround.cz, caveGround.base);

            for (int i = 0; i < 32; i++) {
                for (int j = 0; j < 32; j++) {
                    int i2 = j - 8;
                    int i3 = i - 8;
                    CaveGround caveGround2 = caveGrounds[((i3 >> 4) + 1) * 3 + (i2 >> 4) + 1];
                    int i4 = (i3 & 15) << 4 | i2 & 15;
                    int i5 = (i * 32 + j) * 2;

                    for (int k = 0; k < 2; k++) {
                        this.caveMasks[i5 + k] = caveGround2 == null ? 0L : caveGround2.caves(i4, k);
                        this.dryMasks[i5 + k] = caveGround2 == null ? 0L : caveGround2.dry(i4, k);
                    }
                }
            }

            this.countOpenBlocks(caveGround, caveCells);
            this.measureRoominess(this.caveMasks, caveCells, caveCells.room, caveCells.spot);
            this.measureRoominess(this.dryMasks, caveCells, caveCells.flight, null);
            return caveCells;
        }

        private void countOpenBlocks(CaveGround caveGround, CaveCells caveCells) {
            for (int i = 0; i < 512; i++) {
                int i2 = i & 3;
                int i3 = i >> 2 & 3;
                int i4 = (i >> 4) * 4;
                int i5 = i4 >> 6;
                long l = 15L << i4;
                int i6 = 0;
                int i7 = 0;
                int i8 = 0;

                for (int j = 0; j < 16; j++) {
                    int i9 = (i3 << 2) + (j >> 2) << 4 | (i2 << 2) + (j & 3);
                    int i10 = (i9 << 1) + i5;
                    long l2 = l & CaveGround.under(caveGround.cover[i9], i5);
                    i6 += Long.bitCount(caveGround.air[i10] & l2);
                    i7 += Long.bitCount(caveGround.water[i10] & l2);
                    i8 += Long.bitCount(caveGround.lava[i10] & l2);
                }

                caveCells.open[i] = (byte)(i6 + i7 + i8);
                caveCells.kind[i] = (byte)(i6 >= i7 + i8 ? 0 : (i7 >= i8 ? 2 : 3));
            }
        }

        private void measureRoominess(long[] longs, CaveCells caveCells, byte[] bytes, short[] s) {
            long[] longs2 = longs;

            for (int i = 1; i <= 8; i++) {
                if (i > 1) {
                    this.erode(longs2, i - 1);
                    longs2 = longs;
                }

                boolean flag = false;

                for (int j = 0; j < 512; j++) {
                    if (i <= 1 || bytes[j] >= i - 1) {
                        int i2 = 8 + (j & 3) * 4;
                        int i3 = 8 + (j >> 2 & 3) * 4;
                        int i4 = (j >> 4) * 4;
                        int i5 = i4 >> 6;
                        int maxValue = Integer.MAX_VALUE;
                        int i6 = 0;
                        int i7 = 0;

                        for (int k = 0; k < 16; k++) {
                            int i8 = i2 + (k & 3);
                            int i9 = i3 + (k >> 2);
                            long l = longs2[(i9 * 32 + i8) * 2 + i5] >>> i4 & 15L;

                            while (l != 0L) {
                                int i10 = Long.numberOfTrailingZeros(l);
                                l &= l - 1L;
                                i7++;
                                int i11 = 2 * (k & 3) - 3;
                                int i12 = 2 * (k >> 2) - 3;
                                int i13 = 2 * i10 - 3;
                                int i14 = i11 * i11 + i13 * i13 + i12 * i12;
                                if (i14 < maxValue) {
                                    maxValue = i14;
                                    i6 = i8 - 8 | i9 - 8 << 4 | i4 + i10 << 8;
                                }
                            }
                        }

                        if (i7 > 0) {
                            flag = true;
                            bytes[j] = (byte)i;
                            if (s != null) {
                                s[j] = (short)i6;
                            } else if (i == 2) {
                                caveCells.spots[j] = (byte)i7;
                            }
                        }
                    }
                }

                if (!flag) {
                    return;
                }
            }
        }

        private void erode(long[] longs, int i) {
            int i3 = 32 - i;

            for (int j = i - 1; j < i3 + 1; j++) {
                for (int k = i; k < i3; k++) {
                    int i4 = (j * 32 + k) * 2;
                    this.narrowedMasks[i4] = longs[i4 - 2] & longs[i4] & longs[i4 + 2];
                    this.narrowedMasks[i4 + 1] = longs[i4 - 1] & longs[i4 + 1] & longs[i4 + 3];
                }
            }

            for (int l = i; l < i3; l++) {
                for (int m = i; m < i3; m++) {
                    int i5 = (l * 32 + m) * 2;
                    long l2 = this.narrowedMasks[i5 - 64] & this.narrowedMasks[i5] & this.narrowedMasks[i5 + 64];
                    long l3 = this.narrowedMasks[i5 + 1 - 64] & this.narrowedMasks[i5 + 1] & this.narrowedMasks[i5 + 1 + 64];
                    this.erodedMasks[i5] = l2 & l2 << 1 & (l2 >>> 1 | l3 << 63);
                    this.erodedMasks[i5 + 1] = l3 & (l3 << 1 | l2 >>> 63) & l3 >>> 1;
                }
            }

            for (int n = i; n < i3; n++) {
                System.arraycopy(this.erodedMasks, (n * 32 + i) * 2, longs, (n * 32 + i) * 2, (i3 - i) * 2);
            }
        }
    }
}
