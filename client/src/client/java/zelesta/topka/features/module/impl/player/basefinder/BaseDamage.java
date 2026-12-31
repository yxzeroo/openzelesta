package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BaseDamage {
    public static final int RANGE = 24;
    public static final int HEIGHT = 14;
    public static final byte UNKNOWN = 0;
    public static final byte AIR = 1;
    public static final byte SOLID = 2;
    public static final byte STORAGE = 3;
    public static final byte OBSIDIAN = 4;
    public static final byte OTHER = 5;
    private static final int WIDTH = 49;
    private static final int LAYER_SIZE = 2401;
    private static final int[] AXIS_STRIDES = new int[]{1, 49, LAYER_SIZE};
    private final byte[] cells = new byte[69629];
    private final List<Integer> storageCells = new ArrayList<>();
    private final List<Integer> obsidianCells = new ArrayList<>();
    private boolean crystalNearby;

    private static int cellIndex(int i, int i2, int i3) {
        return (i2 + 14) * LAYER_SIZE + (i3 + 24) * 49 + i + 24;
    }

    public void put(int i, int i2, int i3, byte b) {
        int i4 = cellIndex(i, i2, i3);
        this.cells[i4] = b;
        if (b == 3) {
            this.storageCells.add(i4);
        }

        if (b == 4) {
            this.obsidianCells.add(i4);
        }
    }

    private static boolean isWithin(int i, int i2, int i3) {
        return Math.abs(i / LAYER_SIZE - i2 / LAYER_SIZE) <= Math.min(6, i3)
            && Math.abs(i % 49 - i2 % 49) <= i3
            && Math.abs(i / 49 % 49 - i2 / 49 % 49) <= i3;
    }

    private boolean isNearBase(int i) {
        if (isWithin(i, cellIndex(0, 0, 0), 9)) {
            return true;
        } else {
            for (int storageCell : this.storageCells) {
                if (isWithin(i, storageCell, 6)) {
                    return true;
                }
            }

            return false;
        }
    }

    public void crystal(int i, int i2, int i3, boolean flag2) {
        if (Math.abs(i) <= 24 && Math.abs(i3) <= 24 && Math.abs(i2) <= 14) {
            int i4 = cellIndex(i, i2, i3);
            if (this.isNearBase(i4) && (!flag2 || this.obsidianCells.stream().anyMatch(i5 -> isWithin(i4, i5, 3)))) {
                this.crystalNearby = true;
            }
        }
    }

    private byte cellAlong(int i, int i2, int i3) {
        int i4 = i + i2 * i3;
        return i4 >= 0 && i4 < this.cells.length && isWithin(i, i4, Math.abs(i3)) ? this.cells[i4] : 0;
    }

    private boolean hasStorageGap(int i, int i2) {
        if (this.cellAlong(i, i2, -1) == 3 && this.cellAlong(i, i2, 1) == 1) {
            int i3 = this.cellAlong(i, i2, 2) == 1 ? 3 : 2;
            return this.cellAlong(i, i2, i3) == 3
                && this.cellAlong(i, i2, i3 + 1) == 3
                && (this.cellAlong(i, i2, -2) == 3 || this.cellAlong(i, i2, i3 + 2) == 3);
        } else {
            return false;
        }
    }

    private boolean isShellBlock(int i) {
        return this.cells[i] == 2 || this.cells[i] == 4;
    }

    private boolean isHollowRoom(int i, int i2, int i3, int i4, int i5) {
        if (this.isShellBlock(i - i5 * i2)
            && this.isShellBlock(i + i5 * i2)
            && this.isShellBlock(i - i5 * i3)
            && this.isShellBlock(i + i5 * i3)) {
            int i6 = 0;
            int i7 = 0;
            int i8 = 0;
            int i9 = 0;

            for (int j = -i5; j <= i5; j++) {
                for (int k = -i5; k <= i5; k++) {
                    int i10 = i + j * i2 + k * i3;
                    byte b = this.cells[i10];
                    if (b == 0) {
                        return false;
                    }

                    if (Math.abs(j) != i5 && Math.abs(k) != i5) {
                        if (b == 1) {
                            i6++;
                        }
                    } else if (this.isShellBlock(i10)) {
                        i7++;
                        if (this.cells[i10 + i4] == 1) {
                            i8++;
                        }

                        if (this.cells[i10 - i4] == 1) {
                            i9++;
                        }
                    }
                }
            }

            return i7 >= i5 * 6 + 1 && i6 >= (i5 == 2 ? 5 : 12) && Math.max(i8, i9) >= i5 * 4;
        } else {
            return false;
        }
    }

    public Type reason() {
        if (this.crystalNearby) {
            return Type.CRYSTAL;
        } else {
            int i = 0;

            for (int obsidianCell : this.obsidianCells) {
                int i3 = 0;

                for (int i4 : AXIS_STRIDES) {
                    if (this.cellAlong(obsidianCell, i4, 1) == 4) {
                        i3++;
                    }

                    if (this.cellAlong(obsidianCell, i4, -1) == 4) {
                        i3++;
                    }
                }

                if (i3 == 0 && this.isNearBase(obsidianCell)) {
                    if (++i >= 3) {
                        return Type.DEBRIS;
                    }
                }
            }

            int i5 = 0;

            for (int storageCell : this.storageCells) {
                boolean flag2 = false;

                for (int i7 : AXIS_STRIDES) {
                    if (this.hasStorageGap(storageCell, i7)) {
                        return Type.MISSING_STORAGE;
                    }

                    for (int j = 1; j <= 2; j++) {
                        if (this.cellAlong(storageCell, i7, j) == 3 || this.cellAlong(storageCell, i7, -j) == 3) {
                            flag2 = true;
                        }
                    }
                }

                if (!flag2) {
                    i5++;
                }
            }

            int i8 = this.storageCells.size();
            if ((i8 < 6 || i5 * 2 < i8) && (i <= 0 || i5 < 2 || i5 * 3 < i8)) {
                for (int k = -12; k <= 12; k++) {
                    for (int l = -22; l <= 22; l++) {
                        for (int m = -22; m <= 22; m++) {
                            int i9 = cellIndex(m, k, l);
                            if (this.cells[i9] == 1) {
                                boolean flag3 = Math.abs(m) <= 21 && Math.abs(l) <= 21 && Math.abs(k) <= 11;

                                for (int n = 0; n < 3; n++) {
                                    int i10 = AXIS_STRIDES[n];
                                    int i11 = AXIS_STRIDES[(n + 1) % 3];
                                    int i12 = AXIS_STRIDES[(n + 2) % 3];
                                    if (this.cells[i9 + i10] == 1
                                        && this.cells[i9 + i11] == 1
                                        && (
                                            this.isHollowRoom(i9, i10, i11, i12, 2)
                                                || flag3 && this.isHollowRoom(i9, i10, i11, i12, 3)
                                        )
                                        && this.isNearBase(i9)) {
                                        return Type.BREACH;
                                    }
                                }
                            }
                        }
                    }
                }

                return Type.CLEAR;
            } else {
                return Type.SCATTERED;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        CLEAR,
        CRYSTAL,
        DEBRIS,
        MISSING_STORAGE,
        SCATTERED,
        BREACH;
    }
}
