package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BasePlan {
    static final int CELL = 4;
    public final List<Bounds> rects;
    public final int x0;
    public final int z0;
    public final int width;
    public final int depth;
    final byte[] cells;
    private int totalCells;
    private int seenCells;
    private List<int[]> route = new ArrayList<>();
    private int routeIndex;

    public BasePlan(List<Bounds> bounds) {
        this.rects = List.copyOf(bounds);
        int maxValue = Integer.MAX_VALUE;
        int maxValue2 = Integer.MAX_VALUE;
        int minValue = Integer.MIN_VALUE;
        int minValue2 = Integer.MIN_VALUE;

        for (Bounds bound : bounds) {
            maxValue = Math.min(maxValue, bound.minX);
            maxValue2 = Math.min(maxValue2, bound.minZ);
            minValue = Math.max(minValue, bound.maxX);
            minValue2 = Math.max(minValue2, bound.maxZ);
        }

        this.x0 = Math.floorDiv(maxValue, 4);
        this.z0 = Math.floorDiv(maxValue2, 4);
        this.width = Math.floorDiv(minValue, 4) - this.x0 + 1;
        this.depth = Math.floorDiv(minValue2, 4) - this.z0 + 1;
        this.cells = new byte[this.width * this.depth];
        int i = 0;

        for (int j = 0; j < this.depth; j++) {
            for (int k = 0; k < this.width; k++) {
                double d = (this.x0 + k + 0.5) * 4.0;
                double d2 = (this.z0 + j + 0.5) * 4.0;

                for (Bounds bounds3 : bounds) {
                    if (bounds3.contains(d, d2)) {
                        this.cells[j * this.width + k] = 1;
                        i++;
                        break;
                    }
                }
            }
        }

        this.totalCells = Math.max(1, i);
    }

    public void lay(double d, double d2, double d3) {
        List<int[]> ints = List.of();
        double maxValue = Double.MAX_VALUE;

        for (int i = 0; i < 8; i++) {
            List<int[]> route = this.buildRoute(d, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0);
            double d4 = 0.0;
            double d5 = d2;
            double d6 = d3;

            for (int j = 0; j < route.size(); j++) {
                int[] ints2 = route.get(j);
                d4 += Math.hypot(ints2[0] - d5, ints2[1] - d6) * (j == 0 ? 0.15 : 1.0);
                d5 = ints2[0];
                d6 = ints2[1];
            }

            if (!route.isEmpty() && d4 < maxValue) {
                maxValue = d4;
                ints = route;
            }
        }

        this.route = new ArrayList<>(ints);
        this.routeIndex = 0;
    }

    private List<int[]> buildRoute(double d, boolean flag, boolean flag2, boolean flag3) {
        int i = flag ? this.width : this.depth;
        int i2 = flag ? this.depth : this.width;
        double d2 = Math.max(6.0, d - 4.0);
        int i3 = Math.max(1, (int)Math.ceil((i * 4 - 8) / (2.0 * d2)));
        double d3 = i * 4.0 / i3;
        ArrayList<int[]> ints = new ArrayList<>();
        boolean flag4 = flag3;

        for (int j = 0; j < i3; j++) {
            int i4 = flag2 ? i3 - 1 - j : j;
            double d4 = (i4 + 0.5) * d3;
            int maxValue = Integer.MAX_VALUE;
            int minValue = Integer.MIN_VALUE;

            for (int k = 0; k < i2; k++) {
                for (int l = (int)Math.floor((d4 - d3 / 2.0) / 4.0); l < (d4 + d3 / 2.0) / 4.0; l++) {
                    if (l >= 0 && l < i && this.cells[flag ? k * this.width + l : l * this.width + k] == 1) {
                        maxValue = Math.min(maxValue, k);
                        minValue = Math.max(minValue, k);
                        break;
                    }
                }
            }

            if (minValue >= maxValue) {
                double d5 = Math.sqrt(Math.max(0.0, d * d - d3 * d3 / 4.0)) * 0.85;
                double d6 = maxValue * 4 + d5;
                double d7 = (minValue + 1) * 4 - d5;
                if (d6 > d7) {
                    d6 = d7 = (maxValue + minValue + 1) * 4 / 2.0;
                }

                double[] doubles = flag4 ? new double[]{d7, d6} : new double[]{d6, d7};

                for (int m = 0; m < (d7 - d6 < 3.0 ? 1 : 2); m++) {
                    double d8 = flag ? d4 : doubles[m];
                    double d9 = flag ? doubles[m] : d4;
                    int i5 = this.x0 * 4 + (int)Math.floor(d8);
                    int i6 = this.z0 * 4 + (int)Math.floor(d9);
                    int[] ints2 = this.nearestPending(i5, i6, d);
                    if (ints2 != null) {
                        ints.add(ints2);
                    }
                }

                flag4 = !flag4;
            }
        }

        return ints;
    }

    public void see(double d, double d2, double d3) {
        int i = (int)Math.ceil(d3 / 4.0) + 1;
        int i2 = (int)Math.floor(d / 4.0) - this.x0;
        int i3 = (int)Math.floor(d2 / 4.0) - this.z0;

        for (int j = Math.max(0, i3 - i); j <= Math.min(this.depth - 1, i3 + i); j++) {
            for (int k = Math.max(0, i2 - i); k <= Math.min(this.width - 1, i2 + i); k++) {
                int i4 = j * this.width + k;
                if (this.cells[i4] == 1) {
                    double d4 = (this.x0 + k + 0.5) * 4.0 - d;
                    double d5 = (this.z0 + j + 0.5) * 4.0 - d2;
                    if (d4 * d4 + d5 * d5 <= d3 * d3) {
                        this.cells[i4] = 2;
                        this.seenCells++;
                    }
                }
            }
        }
    }

    public boolean contains(double d, double d2) {
        int i = (int)Math.floor(d / 4.0) - this.x0;
        int i2 = (int)Math.floor(d2 / 4.0) - this.z0;
        if (i >= 0 && i < this.width && i2 >= 0 && i2 < this.depth && this.cells[i2 * this.width + i] != 0) {
            for (Bounds rect : this.rects) {
                if (rect.contains(d, d2)) {
                    return true;
                }
            }
        }

        return false;
    }

    public void retain(BaseSites.Callback callback) {
        for (int i = 0; i < this.cells.length; i++) {
            if (this.cells[i] != 0 && !callback.includes(this.x0 + i % this.width >> 2, this.z0 + i / this.width >> 2)) {
                if (this.cells[i] == 2) {
                    this.seenCells--;
                }

                this.cells[i] = 0;
                this.totalCells--;
            }
        }

        this.totalCells = Math.max(1, this.totalCells);
    }

    public boolean pending(int i, int i2) {
        int i3 = Math.floorDiv(i, 4) - this.x0;
        int i4 = Math.floorDiv(i2, 4) - this.z0;
        return i3 >= 0 && i3 < this.width && i4 >= 0 && i4 < this.depth && this.cells[i4 * this.width + i3] == 1;
    }

    private int[] nearestPending(int i, int i2, double d) {
        if (this.pending(i, i2)) {
            return new int[]{i, i2};
        } else {
            int i3 = Math.floorDiv(i, 4) - this.x0;
            int i4 = Math.floorDiv(i2, 4) - this.z0;
            int i5 = (int)Math.ceil(d / 4.0);
            double d2 = d * d;
            int[] ints = null;

            for (int j = Math.max(0, i4 - i5); j <= Math.min(this.depth - 1, i4 + i5); j++) {
                for (int k = Math.max(0, i3 - i5); k <= Math.min(this.width - 1, i3 + i5); k++) {
                    if (this.cells[j * this.width + k] == 1) {
                        int i6 = (this.x0 + k) * 4 + 2;
                        int i7 = (this.z0 + j) * 4 + 2;
                        double d3 = (i6 - i) * (i6 - i) + (i7 - i2) * (i7 - i2);
                        if (d3 < d2) {
                            d2 = d3;
                            ints = new int[]{i6, i7};
                        }
                    }
                }
            }

            return ints;
        }
    }

    public void blocked(int[] ints) {
        if (this.pending(ints[0], ints[1])) {
            int i = Math.floorDiv(ints[0], 4) - this.x0;
            int i2 = Math.floorDiv(ints[1], 4) - this.z0;
            this.cells[i2 * this.width + i] = 3;
        }

        this.passed();
    }

    public void known(AtFunction atFunction) {
        for (int i = 0; i < this.depth; i++) {
            for (int j = 0; j < this.width; j++) {
                int i2 = i * this.width + j;
                if ((this.cells[i2] == 1 || this.cells[i2] == 3) && atFunction.at(this.x0 + j, this.z0 + i)) {
                    this.cells[i2] = 2;
                    this.seenCells++;
                }
            }
        }
    }

    public double done() {
        return (double)this.seenCells / this.totalCells;
    }

    public int[] next(double d, double d2, double d3) {
        while (this.routeIndex < this.route.size()) {
            int[] ints = this.route.get(this.routeIndex);
            int[] ints2 = this.nearestPending(ints[0], ints[1], d3);
            if (ints2 != null) {
                return ints2;
            }

            this.routeIndex++;
        }

        return this.bestPendingPoint(d, d2, d3);
    }

    public boolean worth(int[] ints, double d) {
        return this.countPendingAround(ints[0] + 0.5, ints[1] + 0.5, d) > 0;
    }

    public void passed() {
        this.routeIndex++;
    }

    private int[] bestPendingPoint(double d, double d2, double d3) {
        if (this.seenCells == this.totalCells) {
            return null;
        } else {
            int[] ints = null;
            double d4 = 0.0;

            for (int i = 0; i < this.depth; i++) {
                for (int j = 0; j < this.width; j++) {
                    if (this.cells[i * this.width + j] == 1) {
                        double d5 = (this.x0 + j + 0.5) * 4.0;
                        double d6 = (this.z0 + i + 0.5) * 4.0;
                        double d7 = this.countPendingAround(d5, d6, d3 * 0.9) / (Math.hypot(d5 - d, d6 - d2) + 10.0);
                        if (d7 > d4) {
                            d4 = d7;
                            ints = new int[]{(int)Math.floor(d5), (int)Math.floor(d6)};
                        }
                    }
                }
            }

            return ints;
        }
    }

    private int countPendingAround(double d, double d2, double d3) {
        int i = 0;
        int i2 = (int)Math.ceil(d3 / 4.0);
        int i3 = (int)Math.floor(d / 4.0) - this.x0;
        int i4 = (int)Math.floor(d2 / 4.0) - this.z0;

        for (int j = Math.max(0, i4 - i2); j <= Math.min(this.depth - 1, i4 + i2); j++) {
            for (int k = Math.max(0, i3 - i2); k <= Math.min(this.width - 1, i3 + i2); k++) {
                double d4 = (this.x0 + k + 0.5) * 4.0 - d;
                double d5 = (this.z0 + j + 0.5) * 4.0 - d2;
                if (this.cells[j * this.width + k] == 1 && d4 * d4 + d5 * d5 <= d3 * d3) {
                    i++;
                }
            }
        }

        return i;
    }

    @Environment(EnvType.CLIENT)
    public interface AtFunction {
        boolean at(int i, int i2);
    }

    @Environment(EnvType.CLIENT)
    public record Bounds(int minX, int minZ, int maxX, int maxZ) {
        public boolean contains(double d, double d2) {
            return d >= this.minX && d < this.maxX + 1 && d2 >= this.minZ && d2 < this.maxZ + 1;
        }

        public double middleX() {
            return (this.minX + this.maxX + 1) / 2.0;
        }

        public double middleZ() {
            return (this.minZ + this.maxZ + 1) / 2.0;
        }
    }
}
