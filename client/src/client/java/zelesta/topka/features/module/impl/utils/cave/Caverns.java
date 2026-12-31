package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;

@Environment(EnvType.CLIENT)
final class Caverns {
    private static final int[] RATING_THRESHOLDS = new int[]{60, 250, 800, 2500, 8000, 25000, 80000};
    static final int BEST = 7;
    private static final int MIN_LIT_VOLUME = 160;
    private final int radius;
    private final int side;
    private final CaveCells[] cells;
    final boolean[] lit;
    final boolean[] home;
    private int homeCount;
    private final int[] queue;
    private final byte[] visitFlags;
    private int originX;
    private int originZ;

    Caverns(int radius) {
        this.radius = radius;
        this.side = (2 * radius + 1) * 4;
        this.cells = new CaveCells[(2 * radius + 1) * (2 * radius + 1)];
        int i = this.side * this.side * 32;
        this.lit = new boolean[i];
        this.home = new boolean[i];
        this.visitFlags = new byte[i];
        this.queue = new int[i];
    }

    void clearHome() {
        if (this.homeCount != 0) {
            Arrays.fill(this.home, false);
            this.homeCount = 0;
        }
    }

    void markHome(int i, int i2, int i3) {
        this.clearHome();
        int i4 = i - this.originX >> 2;
        int i5 = i3 - this.originZ >> 2;
        int i6 = i2 - -64 >> 2;
        if (i4 >= 0 && i5 >= 0 && i6 >= 0 && i4 < this.side && i5 < this.side && i6 < 32) {
            int i7 = (i6 * this.side + i5) * this.side + i4;
            int i8 = this.side * this.side;
            int i9 = 0;
            this.queue[0] = i7;
            int i10 = 1;
            if (this.lit[i7]) {
                this.home[this.queue[0]] = true;
                this.homeCount = 1;
                int i11 = this.queue[0] % this.side;
                int i12 = this.queue[0] / this.side % this.side;
                int i13 = this.queue[0] / i8;

                while (i9 < i10) {
                    int i14 = this.queue[i9++];
                    int i15 = i14 % this.side;
                    int i16 = i14 / this.side % this.side;
                    int i17 = i14 / i8;

                    for (int j = 0; j < 6; j++) {
                        int i18 = i15 + (j == 0 ? -1 : (j == 1 ? 1 : 0));
                        int i19 = i16 + (j == 2 ? -1 : (j == 3 ? 1 : 0));
                        int i20 = i17 + (j == 4 ? -1 : (j == 5 ? 1 : 0));
                        if (i18 >= 0
                            && i19 >= 0
                            && i20 >= 0
                            && i18 < this.side
                            && i19 < this.side
                            && i20 < 32
                            && Math.abs(i18 - i11) <= 6
                            && Math.abs(i19 - i12) <= 6
                            && Math.abs(i20 - i13) <= 6) {
                            int i21 = (i20 * this.side + i19) * this.side + i18;
                            if (this.lit[i21] && !this.home[i21]) {
                                this.home[i21] = true;
                                this.homeCount++;
                                this.queue[i10++] = i21;
                            }
                        }
                    }
                }
            }
        }
    }

    int radius() {
        return this.radius;
    }

    CaveCells chunk(int i, int i2) {
        return this.cells[(i2 + this.radius) * (2 * this.radius + 1) + i + this.radius];
    }

    int at(int i, int i2, int i3) {
        int i4 = (i + this.radius) * 4 + (i3 & 3);
        int i5 = (i2 + this.radius) * 4 + (i3 >> 2 & 3);
        return ((i3 >> 4) * this.side + i5) * this.side + i4;
    }

    private CaveCells cellsAt(int i) {
        int i2 = i % this.side;
        int i3 = i / this.side % this.side;
        return this.cells[(i3 >> 2) * (2 * this.radius + 1) + (i2 >> 2)];
    }

    private int localIndex(int i) {
        int i2 = i % this.side;
        int i3 = i / this.side % this.side;
        int i4 = i / (this.side * this.side);
        return i4 << 4 | (i3 & 3) << 2 | i2 & 3;
    }

    int roomAt(int i) {
        CaveCells caveCells = this.cellsAt(i);
        return caveCells == null ? 0 : caveCells.room[this.localIndex(i)];
    }

    int side() {
        return this.side;
    }

    List<Spot> look(Long2ObjectMap<CaveCells> long2ObjectMap, int i, int i2) {
        int i3 = 2 * this.radius + 1;
        this.originX = i - this.radius << 4;
        this.originZ = i2 - this.radius << 4;

        for (int j = 0; j < i3; j++) {
            for (int k = 0; k < i3; k++) {
                this.cells[j * i3 + k] = long2ObjectMap.get(
                    ChunkPos.toLong(i - this.radius + k, i2 - this.radius + j)
                );
            }
        }

        Arrays.fill(this.lit, false);
        Arrays.fill(this.visitFlags, (byte)0);
        ArrayList<Spot> spots = new ArrayList<>();

        for (int l = 0; l < this.visitFlags.length; l++) {
            if ((this.visitFlags[l] & 1) == 0) {
                this.markLitRegion(l);
            }

            if ((this.visitFlags[l] & 2) == 0) {
                Spot spot = this.measureCave(l);
                if (spot != null) {
                    spots.add(spot);
                }
            }
        }

        spots.sort((spot2, spot3) -> Integer.compare(spot3.spots, spot2.spots));
        return spots;
    }

    private void markLitRegion(int i) {
        if (this.openness(i, false) <= 0) {
            this.visitFlags[i] = (byte)(this.visitFlags[i] | 1);
        } else {
            int i2 = this.floodRegion(i, 1, false);
            byte b = 0;
            boolean flag = false;

            for (int j = 0; j < i2; j++) {
                int i3 = this.queue[j];
                b += this.cellsAt(i3).open[this.localIndex(i3)];
                int i4 = i3 % this.side;
                int i5 = i3 / this.side % this.side;
                flag |= i4 == 0 || i5 == 0 || i4 == this.side - 1 || i5 == this.side - 1;
            }

            if (b >= MIN_LIT_VOLUME || flag) {
                for (int k = 0; k < i2; k++) {
                    this.lit[this.queue[k]] = true;
                }
            }
        }
    }

    private int openness(int i, boolean flag) {
        CaveCells caveCells = this.cellsAt(i);
        if (caveCells == null) {
            return 0;
        } else {
            int localIndex = this.localIndex(i);
            return flag ? caveCells.flight[localIndex] - 2 : caveCells.open[localIndex];
        }
    }

    private int floodRegion(int i, int i2, boolean flag) {
        int i3 = 1;
        this.queue[0] = i;
        this.visitFlags[i] = (byte)(this.visitFlags[i] | (byte)i2);
        int i4 = this.side * this.side;

        for (int j = 0; j < i3; j++) {
            int i5 = this.queue[j];
            int i6 = i5 % this.side;
            int i7 = i5 / this.side % this.side;
            int i8 = i5 / i4;

            for (int k = 0; k < 6; k++) {
                int i9 = switch (k) {
                    case 0 -> i6 > 0 ? i5 - 1 : -1;
                    case 1 -> i6 < this.side - 1 ? i5 + 1 : -1;
                    case 2 -> i7 > 0 ? i5 - this.side : -1;
                    case 3 -> i7 < this.side - 1 ? i5 + this.side : -1;
                    case 4 -> i8 > 0 ? i5 - i4 : -1;
                    default -> i8 < 31 ? i5 + i4 : -1;
                };
                if (i9 >= 0 && (this.visitFlags[i9] & i2) == 0 && this.openness(i9, flag) > 0) {
                    this.visitFlags[i9] = (byte)(this.visitFlags[i9] | (byte)i2);
                    this.queue[i3++] = i9;
                }
            }
        }

        return i3;
    }

    private Spot measureCave(int i) {
        if (this.openness(i, true) <= 0) {
            this.visitFlags[i] = (byte)(this.visitFlags[i] | 2);
            return null;
        } else {
            int i2 = this.floodRegion(i, 2, true);
            byte spots = 0;
            int i3 = -1;
            byte b = 0;
            byte b2 = 0;
            int maxValue = Integer.MAX_VALUE;
            int i4 = 0;
            int maxValue2 = Integer.MAX_VALUE;
            int i5 = 0;
            int maxValue3 = Integer.MAX_VALUE;
            int i6 = 0;

            for (int j = 0; j < i2; j++) {
                int i7 = this.queue[j];
                int localIndex = this.localIndex(i7);
                CaveCells caveCells = this.cellsAt(i7);
                spots += caveCells.spots[localIndex];
                if (caveCells.flight[localIndex] > b
                    || caveCells.flight[localIndex] == b && (caveCells.spots[localIndex] > b2 || caveCells.spots[localIndex] == b2 && i7 < i3)) {
                    b = caveCells.flight[localIndex];
                    b2 = caveCells.spots[localIndex];
                    i3 = i7;
                }

                int i9 = i7 % this.side;
                int i10 = i7 / this.side % this.side;
                int i11 = i7 / (this.side * this.side);
                maxValue = Math.min(maxValue, i9);
                i4 = Math.max(i4, i9);
                maxValue2 = Math.min(maxValue2, i11);
                i5 = Math.max(i5, i11);
                maxValue3 = Math.min(maxValue3, i10);
                i6 = Math.max(i6, i10);
            }

            int rating2 = rating(spots);
            if (rating2 == 0) {
                return null;
            } else {
                CaveCells cellsAt = this.cellsAt(i3);
                short s = cellsAt.spot[this.localIndex(i3)];
                return new Spot(
                    (cellsAt.cx << 4) + (s & 15) + 0.5,
                    cellsAt.base + (s >> 8) + 0.5,
                    (cellsAt.cz << 4) + (s >> 4 & 15) + 0.5,
                    rating2,
                    (i4 - maxValue + 1) * 4,
                    (i6 - maxValue3 + 1) * 4,
                    (i5 - maxValue2 + 1) * 4,
                    cellsAt.base + maxValue2 * 4,
                    spots
                );
            }
        }
    }

    static int rating(int i) {
        int i2 = 0;

        while (i2 < BEST && i >= RATING_THRESHOLDS[i2]) {
            i2++;
        }

        return i2;
    }

    int originX() {
        return this.originX;
    }

    int originZ() {
        return this.originZ;
    }

    @Environment(EnvType.CLIENT)
    record Spot(double x, double y, double z, int rating, int width, int depth, int height, int floorY, int spots) {
    }
}
