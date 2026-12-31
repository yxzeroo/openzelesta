package zelesta.topka.features.module.impl.utils.cave;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CaveGround {
    static final int HEIGHT = 128;
    static final int WORDS = 2;
    static final int SIZE = 512;
    static final int SECTIONS = 8;
    final int cx;
    final int cz;
    final int base;
    final long[] air = new long[512];
    final long[] water = new long[512];
    final long[] lava = new long[512];
    final long[] shaft;
    final long[] hall;
    private static final long[] LONGS = new long[512];
    int hidden;
    final byte[] cover = new byte[256];

    CaveGround(int cx, int cz, int base, boolean flag) {
        this.shaft = flag ? new long[512] : LONGS;
        this.hall = flag ? new long[512] : LONGS;
        this.cx = cx;
        this.cz = cz;
        this.base = base;
    }

    static int index(int i, int i2, int i3) {
        return ((i3 << 4 | i) << 1) + (i2 >> 6);
    }

    static boolean get(long[] longs, int i, int i2, int i3) {
        return (longs[index(i, i2, i3)] >>> i2 & 1L) != 0L;
    }

    static void set(long[] longs, int i, int i2, int i3) {
        longs[index(i, i2, i3)] |= 1L << i2;
    }

    static void clear(long[] longs, int i, int i2, int i3) {
        longs[index(i, i2, i3)] &= ~(1L << i2);
    }

    static long under(int i, int i2) {
        int i3 = i - (i2 << 6);
        return i3 <= 0 ? 0L : (i3 >= 64 ? -1L : (1L << i3) - 1L);
    }

    long any(int i, int i2) {
        int i3 = (i << 1) + i2;
        return this.air[i3] | this.water[i3] | this.lava[i3];
    }

    long caves(int i, int i2) {
        int i3 = (i << 1) + i2;
        return (this.air[i3] | this.water[i3] | this.lava[i3]) & under(this.cover[i], i2) & ~this.hiddenMask(i2);
    }

    long dry(int i, int i2) {
        return this.air[(i << 1) + i2] & under(this.cover[i], i2) & ~this.hiddenMask(i2);
    }

    long hiddenMask(int i) {
        if (this.hidden == 0) {
            return 0L;
        } else {
            int i2 = this.hidden >> (i << 2) & 15;
            long l = 0L;

            for (int j = 0; j < 4; j++) {
                if ((i2 >> j & 1) != 0) {
                    l |= 65535L << (j << 4);
                }
            }

            return l;
        }
    }
}
