package zelesta.topka.features.module.impl.utils.cave;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class TunnelFinder {
    private static final double DRILL_WIDTH = 3.0;
    private static final double MAX_WIDTH = 5.6;
    private static final double MIN_LENGTH = 7.0;
    private static final int MAX_SIDE_STEPS = 8;
    private static final int MAX_MISSED_SLICES = 3;
    private static final double MAX_JOIN_DISTANCE = 15.0;
    private static final double MAX_BEND_JOIN_DISTANCE = 6.0;
    private int[] rowStarts = new int[0];
    private byte[] runBottoms = new byte[16384];
    private byte[] runHeights = new byte[16384];
    private boolean[] routedRuns = new boolean[16384];
    private boolean[] rejectedRuns = new boolean[16384];
    private int stretches;
    private CaveField caveField;
    private boolean comparedWithSeed;
    private double leftOffset;
    private double rightOffset;
    private double sliceFloor;
    private int sliceHeight;
    private boolean sliceFlat;
    private static final int SAMPLE_CENTER = 400;
    private final double[] centerOffsets = new double[801];
    private final double[] sliceFloors = new double[801];
    private final double[] sliceWidths = new double[801];
    private final boolean[] sliceMatches = new boolean[801];
    private final double[] sortedWidths = new double[801];

    List<Spot> find(CaveField caveField, boolean flag3, double d) {
        this.caveField = caveField;
        this.comparedWithSeed = caveField.compared;
        this.indexRuns(caveField.compared ? caveField.dug : caveField.open);
        boolean flag4 = flag3 && this.comparedWithSeed;
        ArrayList<Segment> helpers = new ArrayList<>();
        int wide = caveField.wide;

        for (int i = 0; i < wide * wide; i++) {
            if ((i % wide + i / wide & 1) == 0) {
                for (int j = this.rowStarts[i]; j < this.rowStarts[i + 1]; j++) {
                    if (!this.routedRuns[j] && !this.rejectedRuns[j] && this.runHeights[j] >= (flag4 ? 2 : 3)) {
                        Segment helper = this.traceSegment(i % wide, i / wide, j, flag4);
                        if (helper != null) {
                            this.claimRuns(helper);
                            helpers.add(helper);
                        } else {
                            this.rejectAround(i % wide, i / wide, this.runBottoms[j]);
                        }
                    }
                }
            }
        }

        List<Spot> spots = this.join(helpers, d);
        if (!caveField.veiled) {
            return spots;
        } else {
            ArrayList<Spot> spots2 = new ArrayList<>();

            for (Spot spot : spots) {
                if (caveField.bare(spot.light()) < 0.3) {
                    spots2.add(spot);
                }
            }

            return spots2;
        }
    }

    private void rejectAround(int i, int i2, int i3) {
        for (int j = 0; j < 9; j++) {
            int i4 = this.nearestRunAt(i + j % 3 - 1, i2 + j / 3 - 1, i3, 1.0);
            if (i4 >= 0) {
                this.rejectedRuns[i4] = true;
            }
        }
    }

    private void indexRuns(long[] longs) {
        int i = this.caveField.wide * this.caveField.wide;
        if (this.rowStarts.length != i + 1) {
            this.rowStarts = new int[i + 1];
        }

        int stretches = 0;

        for (int j = 0; j < i; j++) {
            this.rowStarts[j] = stretches;
            long l = longs[j * 2] & ~this.caveField.hall[j * 2];
            long l2 = longs[j * 2 + 1] & ~this.caveField.hall[j * 2 + 1];

            while ((l | l2) != 0L) {
                int i2 = l != 0L ? Long.numberOfTrailingZeros(l) : 64 + Long.numberOfTrailingZeros(l2);
                int i3 = i2;

                while (i3 < 128 && ((i3 < 64 ? l : l2) >>> i3 & 1L) != 0L) {
                    i3++;
                }

                l &= ~CaveGround.under(i3, 0);
                l2 &= ~CaveGround.under(i3, 1);
                if (i3 - i2 >= 2 && i3 - i2 <= (this.comparedWithSeed ? 6 : 4) && (this.comparedWithSeed || this.isBoundedBySolid(j, i2, i3))) {
                    if (stretches == this.runBottoms.length) {
                        this.runBottoms = Arrays.copyOf(this.runBottoms, stretches * 2);
                        this.runHeights = Arrays.copyOf(this.runHeights, stretches * 2);
                        this.routedRuns = new boolean[stretches * 2];
                        this.rejectedRuns = new boolean[stretches * 2];
                    }

                    this.runBottoms[stretches] = (byte)i2;
                    this.runHeights[stretches++] = (byte)(i3 - i2);
                }
            }
        }

        this.rowStarts[i] = stretches;
        this.stretches = stretches;
        Arrays.fill(this.routedRuns, 0, stretches, false);
        Arrays.fill(this.rejectedRuns, 0, stretches, false);
    }

    private boolean isBoundedBySolid(int i, int i2, int i3) {
        return CaveField.bit(this.caveField.solid, i * 2, i2 - 1) && CaveField.bit(this.caveField.solid, i * 2, i3);
    }

    private int nearestRunAt(int i, int i2, double d, double d2) {
        int wide = this.caveField.wide;
        if (i >= 0 && i2 >= 0 && i < wide && i2 < wide) {
            int i3 = i2 * wide + i;
            int i4 = -1;

            for (int j = this.rowStarts[i3]; j < this.rowStarts[i3 + 1]; j++) {
                double d3 = Math.abs(this.runBottoms[j] - d);
                if (d3 <= d2) {
                    d2 = d3;
                    i4 = j;
                }
            }

            return i4;
        } else {
            return -1;
        }
    }

    private Segment traceSegment(int i, int i2, int i3, boolean flag3) {
        Segment helper = new Segment();
        byte b = this.runBottoms[i3];
        double d = 0.0;
        double d2 = 0.0;
        double d3 = 0.0;
        double d4 = 0.0;
        double d5 = 0.0;
        double d6 = 0.0;
        double d7 = 0.0;
        double d8 = 0.0;
        double d9 = 0.0;

        for (int j = -6; j <= 6; j++) {
            for (int k = -6; k <= 6; k++) {
                int i4 = Math.max(Math.abs(k), Math.abs(j));
                int i5 = this.nearestRunAt(i + k, i2 + j, b, 1.0 + i4 * 0.75);
                if (i5 >= 0 && this.runHeights[i5] >= (flag3 ? 2 : 3)) {
                    double d10 = this.runBottoms[i5] - b;
                    d++;
                    d2 += k;
                    d3 += j;
                    d4 += k * k;
                    d5 += j * j;
                    d6 += k * j;
                    d7 += d10;
                    d8 += k * d10;
                    d9 += j * d10;
                }
            }
        }

        if (!(d < 7.0) && !(d > 110.0)) {
            double d11 = d2 / d;
            double d12 = d3 / d;
            double d13 = d4 / d - d11 * d11;
            double d14 = d5 / d - d12 * d12;
            double d15 = d6 / d - d11 * d12;
            double d16 = (d13 + d14) / 2.0;
            double d17 = Math.sqrt((d13 - d14) * (d13 - d14) / 4.0 + d15 * d15);
            if (d16 - d17 > 0.42 * (d16 + d17)) {
                return null;
            } else {
                double d18 = 0.5 * Math.atan2(2.0 * d15, d13 - d14);
                helper.dirX = Math.cos(d18);
                helper.dirZ = Math.sin(d18);
                helper.x = i + 0.5 + d11;
                helper.z = i2 + 0.5 + d12;
                double d19 = d7 / d;
                double d20 = (d8 / d - d11 * d19) * helper.dirX + (d9 / d - d12 * d19) * helper.dirZ;
                helper.rise = Math.clamp(d20 / Math.max(0.5, d16 + d17), -1.2, 1.2);
                helper.floor = b + d19;

                for (int l = 0; l < 7; l++) {
                    int to = this.walkSegment(helper, 1, flag3);
                    int from = -this.walkSegment(helper, -1, flag3);
                    if (to - from < 4) {
                        return null;
                    }

                    boolean flag4 = from < helper.from || to > helper.to;
                    helper.from = from;
                    helper.to = to;
                    if (!this.refitSegment(helper) || !flag4 && l > 0) {
                        break;
                    }
                }

                return this.isTunnel(helper, flag3) ? helper : null;
            }
        } else {
            return null;
        }
    }

    private int walkSegment(Segment helper, int i, boolean flag3) {
        int i2 = 0;
        int i3 = 0;

        for (int j = 0; j <= 400; j++) {
            int i4 = 400 + j * i;
            this.sliceMatches[i4] = this.measureSlice(helper, j * i, flag3);
            this.recordSlice(j * i);
            if (this.sliceMatches[i4]) {
                i2 = j;
                i3 = 0;
            } else if (++i3 > 3) {
                break;
            }
        }

        return i2;
    }

    private void recordSlice(int i) {
        int i2 = 400 + i;
        this.centerOffsets[i2] = (this.leftOffset + this.rightOffset) / 2.0;
        this.sliceWidths[i2] = this.rightOffset - this.leftOffset + 0.5;
        this.sliceFloors[i2] = this.sliceFloor;
    }

    private boolean measureSlice(Segment helper, double d, boolean flag3) {
        double d2 = helper.x + helper.dirX * d;
        double d3 = helper.z + helper.dirZ * d;
        double sliceFloor = helper.floor + helper.rise * d;
        this.leftOffset = this.rightOffset = 0.0;
        this.sliceFloor = sliceFloor;
        double d5 = 1.3 + Math.abs(helper.rise);
        int i = 0;
        int i2 = -1;

        for (int j = 0; j <= 4 && i2 < 0; j++) {
            i = (j & 1) == 0 ? j / 2 : -(j + 1) / 2;
            i2 = this.runBeside(d2, d3, helper, i, sliceFloor, d5);
        }

        if (i2 < 0) {
            return false;
        } else {
            int i3 = i;
            int i4 = i;
            byte b = this.runHeights[i2];
            int i5 = this.runBottoms[i2];
            int i6 = i5;
            int i7 = b;
            double d6 = this.runBottoms[i2];

            double d7;
            for (d7 = 1.0; i4 - i < 8 && (i2 = this.runBeside(d2, d3, helper, i4 + 1, sliceFloor, d5)) >= 0; d7++) {
                i4++;
                d6 += this.runBottoms[i2];
                b += this.runHeights[i2];
                i5 = Math.min(i5, this.runBottoms[i2]);
                i6 = Math.max(i6, this.runBottoms[i2]);
                i7 = Math.max(i7, this.runHeights[i2]);
            }

            while (i - i3 < 8 && (i2 = this.runBeside(d2, d3, helper, i3 - 1, sliceFloor, d5)) >= 0) {
                i3--;
                d6 += this.runBottoms[i2];
                b += this.runHeights[i2];
                i5 = Math.min(i5, this.runBottoms[i2]);
                i6 = Math.max(i6, this.runBottoms[i2]);
                i7 = Math.max(i7, this.runHeights[i2]);
                d7++;
            }

            this.leftOffset = i3 * 0.5;
            this.rightOffset = i4 * 0.5;
            this.sliceFloor = d6 / d7;
            this.sliceHeight = (int)Math.round(b / d7);
            int i8 = Math.abs(helper.rise) > 0.08 ? 1 : 0;
            this.sliceFlat = i6 - i5 <= i8 && i7 <= 3 + i8;
            double d8 = this.rightOffset - this.leftOffset + 0.5;
            return d8 <= 6.0 && (flag3 || d8 >= 1.5);
        }
    }

    private int runBeside(double d, double d2, Segment helper, int i, double d3, double d4) {
        double d5 = i * 0.5;
        return this.nearestRunAt((int)Math.floor(d - helper.dirZ * d5), (int)Math.floor(d2 + helper.dirX * d5), d3, d4);
    }

    private boolean refitSegment(Segment helper) {
        double d = 0.0;
        double d2 = 0.0;
        double d3 = 0.0;
        double d4 = 0.0;
        double d5 = 0.0;
        double d6 = 0.0;
        double d7 = 0.0;

        for (int i = helper.from; i <= helper.to; i++) {
            int i2 = 400 + i;
            if (this.sliceMatches[i2]) {
                d++;
                d2 += i;
                d3 += (double)i * i;
                d4 += this.centerOffsets[i2];
                d5 += i * this.centerOffsets[i2];
                d6 += this.sliceFloors[i2];
                d7 += i * this.sliceFloors[i2];
            }
        }

        double d8 = d3 - d2 * d2 / d;
        if (!(d < 4.0) && !(d8 < 4.0)) {
            double d9 = (d5 - d2 * d4 / d) / d8;
            double d10 = (d4 - d9 * d2) / d;
            double d11 = (d7 - d2 * d6 / d) / d8;
            double floor = (d6 - d11 * d2) / d;
            helper.x = helper.x - helper.dirZ * d10;
            helper.z = helper.z + helper.dirX * d10;
            double d12 = helper.dirX - helper.dirZ * d9;
            double d13 = helper.dirZ + helper.dirX * d9;
            double d14 = Math.sqrt(d12 * d12 + d13 * d13);
            helper.dirX = d12 / d14;
            helper.dirZ = d13 / d14;
            helper.rise = Math.clamp(d11, -1.2, 1.2);
            helper.floor = floor;
            return true;
        } else {
            return false;
        }
    }

    private boolean isTunnel(Segment helper, boolean flag3) {
        int from = helper.from;
        int to = helper.to;
        int i = 0;
        int i2 = to - from + 1;
        if (i2 < 7.0) {
            return false;
        } else {
            int i3 = 0;
            int i4 = 0;
            int i5 = 0;
            int i6 = 0;
            int i7 = 0;
            int i8 = 0;
            int i9 = 0;
            double d = 0.0;

            for (int j = from; j <= to; j++) {
                int i10 = 400 + j;
                this.sliceMatches[i10] = this.measureSlice(helper, j, flag3);
                this.recordSlice(j);
                if (this.sliceMatches[i10]) {
                    this.sortedWidths[i++] = this.sliceWidths[i10];
                    i3 += this.sliceHeight >= 3 ? 1 : 0;
                    i9 += this.sliceFlat && Math.abs(this.centerOffsets[i10]) <= 1.0 ? 1 : 0;
                    d += Math.abs(this.centerOffsets[i10]);
                    double d2 = helper.x + helper.dirX * j;
                    double d3 = helper.z + helper.dirZ * j;
                    int i11 = (int)Math.round(this.sliceFloor);
                    i4 += (this.hasWallAt(d2, d3, helper, this.leftOffset - 1.0, i11) ? 1 : 0)
                        + (this.hasWallAt(d2, d3, helper, this.rightOffset + 1.0, i11) ? 1 : 0);
                    double d4 = this.centerOffsets[i10];
                    int i12 = (int)Math.floor(d2 - helper.dirZ * d4);
                    int i13 = (int)Math.floor(d3 + helper.dirX * d4);
                    int i14 = this.nearestRunAt(i12, i13, this.sliceFloor, 2.5);
                    if (i14 >= 0) {
                        int i15 = this.runBottoms[i14] + this.runHeights[i14];
                        i5 += this.caveField.is(this.caveField.solid, i12, this.runBottoms[i14] - 1, i13)
                                && this.caveField.is(this.caveField.solid, i12, i15, i13)
                            ? 1
                            : 0;
                        i8 += this.routedRuns[i14] ? 1 : 0;
                    }

                    for (int k = 0; k < 5; k++) {
                        double d5 = k == 0
                            ? this.leftOffset - 0.8
                            : (k == 1 ? this.rightOffset + 0.8 : (k == 2 ? this.leftOffset : (k == 3 ? this.rightOffset : d4)));
                        int i16 = (int)Math.floor(d2 - helper.dirZ * d5);
                        int i17 = (int)Math.floor(d3 + helper.dirX * d5);

                        for (int l = i11 - 1; l <= i11 + 3; l++) {
                            if (this.caveField.is(this.caveField.solid, i16, l, i17)) {
                                i6 += this.caveField.is(this.caveField.shaft, i16, l, i17) ? 1 : 0;
                                i7 += this.caveField.is(this.caveField.hall, i16, l, i17) ? 1 : 0;
                            }
                        }
                    }
                }
            }

            if (i >= 5 && !(i < 0.78 * i2) && !(i8 > 0.5 * i)) {
                Arrays.sort(this.sortedWidths, 0, i);
                double width = this.sortedWidths[i / 2];
                int i18 = 0;

                for (int m = 0; m < i; m++) {
                    i18 += Math.abs(this.sortedWidths[m] - width) <= 1.1 ? 1 : 0;
                }

                helper.width = width;
                helper.drill = width >= 3.0 * Math.max(Math.abs(helper.dirX), Math.abs(helper.dirZ)) - 0.45 && i3 >= 0.75 * i;
                if (i2 < 7.0 + width || d / i > 0.8) {
                    return false;
                } else if (i6 > 0.45 * i || i7 > 1.2 * i) {
                    return false;
                } else if (!helper.drill && !flag3) {
                    return false;
                } else {
                    return this.comparedWithSeed
                        ? i18 >= 0.62 * i && i4 >= 0.8 * i && i5 >= 0.4 * i
                        : Math.abs(helper.rise) < 0.03
                            && i2 >= 16
                            && i >= 0.9 * i2
                            && i9 >= 0.88 * i
                            && i18 >= 0.88 * i
                            && i4 >= 1.7 * i
                            && i5 >= 0.94 * i;
                }
            } else {
                return false;
            }
        }
    }

    private boolean hasWallAt(double d, double d2, Segment helper, double d3, int i) {
        for (double d4 = 0.0; d4 <= 0.5; d4 += 0.5) {
            double d5 = d3 < 0.0 ? d3 - d4 : d3 + d4;
            int i2 = (int)Math.floor(d - helper.dirZ * d5);
            int i3 = (int)Math.floor(d2 + helper.dirX * d5);
            if (this.caveField.is(this.caveField.solid, i2, i, i3)
                && this.caveField.is(this.caveField.solid, i2, i + 1, i3)) {
                return true;
            }
        }

        return false;
    }

    private void claimRuns(Segment helper) {
        double d = helper.width / 2.0 + 1.0;

        for (int i = helper.from - 1; i <= helper.to + 1; i++) {
            double d2 = helper.x + helper.dirX * i;
            double d3 = helper.z + helper.dirZ * i;
            double d4 = helper.floor + helper.rise * i;

            for (double d5 = -d; d5 <= d; d5 += 0.5) {
                int i2 = this.nearestRunAt(
                    (int)Math.floor(d2 - helper.dirZ * d5), (int)Math.floor(d3 + helper.dirX * d5), d4, 2.0 + Math.abs(helper.rise)
                );
                if (i2 >= 0) {
                    this.routedRuns[i2] = true;
                }
            }
        }
    }

    private List<Spot> join(List<Segment> helpers, double d) {
        int i = helpers.size();
        ArrayList<Link> datas = new ArrayList<>();

        for (int j = 0; j < i; j++) {
            for (int k = j + 1; k < i; k++) {
                Segment helper = helpers.get(j);
                Segment helper2 = helpers.get(k);
                if (helper.drill == helper2.drill || !(Math.abs(helper.width - helper2.width) > 1.5)) {
                    for (int l = 0; l < 4; l++) {
                        boolean aFar = (l & 1) != 0;
                        boolean bFar = (l & 2) != 0;
                        double d2 = helper2.endX(bFar) - helper.endX(aFar);
                        double d3 = helper2.endZ(bFar) - helper.endZ(aFar);
                        double d4 = helper2.endY(bFar) - helper.endY(aFar);
                        double d5 = Math.sqrt(d2 * d2 + d3 * d3);
                        if (!(d5 > MAX_JOIN_DISTANCE) && !(Math.abs(d4) > 3.5 + d5 * 0.6)) {
                            double d6 = aFar ? helper.dirX : -helper.dirX;
                            double d7 = aFar ? helper.dirZ : -helper.dirZ;
                            double d8 = bFar ? -helper2.dirX : helper2.dirX;
                            double d9 = bFar ? -helper2.dirZ : helper2.dirZ;
                            double d10 = d6 * d8 + d7 * d9;
                            boolean flag3 = d10 > 0.9 && (d5 < 3.0 || (d2 * d6 + d3 * d7) / d5 > 0.85);
                            if (flag3 || d5 <= 6.0 && d10 > -0.35) {
                                datas.add(new Link(j, aFar, k, bFar, d5 + (1.0 - d10) * 6.0 + Math.abs(d4)));
                            }
                        }
                    }
                }
            }
        }

        datas.sort((data, data2) -> Double.compare(data.cost, data2.cost));
        int[][] ints = new int[i][2];
        int[] ints2 = new int[i];

        for (int m = 0; m < i; ints2[m] = m++) {
            ints[m][0] = ints[m][1] = -1;
        }

        for (Link data3 : datas) {
            int i2 = data3.aFar ? 1 : 0;
            int i3 = data3.bFar ? 1 : 0;
            if (ints[data3.a][i2] < 0 && ints[data3.b][i3] < 0 && rootOf(ints2, data3.a) != rootOf(ints2, data3.b)) {
                ints[data3.a][i2] = data3.b << 1 | i3;
                ints[data3.b][i3] = data3.a << 1 | i2;
                ints2[rootOf(ints2, data3.a)] = rootOf(ints2, data3.b);
            }
        }

        ArrayList<Spot> spots = new ArrayList<>();

        for (int n = 0; n < i; n++) {
            Segment helper3 = helpers.get(n);
            if (!helper3.used && (ints[n][0] < 0 || ints[n][1] < 0)) {
                Spot spot = this.assembleTunnel(helpers, ints, n, ints[n][0] >= 0);
                if (spot.length >= d) {
                    spots.add(spot);
                }
            }
        }

        spots.sort((spot2, spot3) -> Double.compare(spot3.length, spot2.length));
        return spots;
    }

    private static int rootOf(int[] ints, int i) {
        while (ints[i] != i) {
            i = ints[i] = ints[ints[i]];
        }

        return i;
    }

    private Spot assembleTunnel(List<Segment> helpers, int[][] ints, int i, boolean flag3) {
        ArrayList<double[]> doubles = new ArrayList<>();
        Int2IntOpenHashMap int2IntOpenHashMap = new Int2IntOpenHashMap();
        double length = 0.0;
        double d = 0.0;
        double d2 = 0.0;
        double d3 = 0.0;
        double d4 = 0.0;
        double d5 = 0.0;
        From from = this.classifyEnd(helpers.get(i), flag3);
        int i2 = i;

        while (true) {
            Segment helper = helpers.get(i2);
            helper.used = true;
            double d6 = helper.length();
            d += d6;
            length += d6;
            d2 += helper.width * d6;
            d5 += helper.drill ? d6 : 0.0;
            double degrees = Math.toDegrees(Math.atan2(Math.abs(helper.dirZ), Math.abs(helper.dirX)));
            d3 += Math.min(degrees, 90.0 - degrees) * d6;
            d4 += Math.toDegrees(Math.atan(Math.abs(helper.rise))) * d6;
            double[] doubles2 = new double[]{helper.endX(flag3), helper.endY(flag3), helper.endZ(flag3)};
            double[] doubles3 = new double[]{helper.endX(!flag3), helper.endY(!flag3), helper.endZ(!flag3)};
            if (!doubles.isEmpty()) {
                double[] doubles4 = doubles.get(doubles.size() - 1);
                double d7 = Math.sqrt(
                    (doubles2[0] - doubles4[0]) * (doubles2[0] - doubles4[0])
                        + (doubles2[1] - doubles4[1]) * (doubles2[1] - doubles4[1])
                        + (doubles2[2] - doubles4[2]) * (doubles2[2] - doubles4[2])
                );
                length += d7;
                if (d7 < 5.0) {
                    for (int j = 0; j < 3; j++) {
                        doubles4[j] = (doubles4[j] + doubles2[j]) / 2.0;
                    }
                } else {
                    doubles.add(doubles2);
                }
            } else {
                doubles.add(doubles2);
            }

            doubles.add(doubles3);
            this.collectCells(helper, int2IntOpenHashMap, length - d6, flag3);
            int i3 = ints[i2][flag3 ? 0 : 1];
            if (i3 < 0) {
                From to = this.classifyEnd(helper, !flag3);
                int i4 = doubles.size();
                double[] x = new double[i4];
                double[] y = new double[i4];
                double[] z = new double[i4];

                for (int k = 0; k < i4; k++) {
                    x[k] = this.caveField.originX + doubles.get(k)[0];
                    y[k] = this.caveField.base + doubles.get(k)[1];
                    z[k] = this.caveField.originZ + doubles.get(k)[2];
                }

                int[] intArray = int2IntOpenHashMap.keySet().toIntArray();
                int[] along = new int[intArray.length];

                for (int l = 0; l < intArray.length; l++) {
                    along[l] = int2IntOpenHashMap.get(intArray[l]);
                }

                return new Spot(
                    x, y, z, length, d2 / d, d5 > d * 0.4, d3 / d, d4 / d, from, to, intArray, along
                );
            }

            i2 = i3 >> 1;
            flag3 = (i3 & 1) != 0;
        }
    }

    private From classifyEnd(Segment helper, boolean flag3) {
        int i = flag3 ? 1 : -1;
        int i2 = flag3 ? helper.to : helper.from;
        int i3 = 0;
        int i4 = 0;

        for (int j = 1; j <= 3; j++) {
            double d = i2 + i * (j + 0.5);
            int i5 = (int)Math.floor(helper.x + helper.dirX * d);
            int i6 = (int)Math.floor(helper.z + helper.dirZ * d);
            int i7 = (int)Math.round(helper.floor + helper.rise * d) + 1;
            if (this.caveField.is(this.caveField.solid, i5, i7, i6)) {
                i3++;
            } else if (!this.caveField.is(this.caveField.open, i5, i7, i6)
                && !this.caveField.is(this.caveField.lava, i5, i7, i6)) {
                i4++;
            }
        }

        return i3 >= 2 ? From.DEAD : (i4 >= 2 ? From.EDGE : From.OPEN);
    }

    private void collectCells(Segment helper, Int2IntOpenHashMap int2IntOpenHashMap, double d, boolean flag3) {
        double d2 = helper.width / 2.0 + 0.5;

        for (int i = helper.from; i <= helper.to; i++) {
            double d3 = helper.x + helper.dirX * i;
            double d4 = helper.z + helper.dirZ * i;
            double d5 = helper.floor + helper.rise * i;

            for (double d6 = -d2; d6 <= d2; d6 += 0.5) {
                int i2 = (int)Math.floor(d3 - helper.dirZ * d6);
                int i3 = (int)Math.floor(d4 + helper.dirX * d6);
                int i4 = this.nearestRunAt(i2, i3, d5, 2.0 + Math.abs(helper.rise));
                if (i4 >= 0) {
                    for (int k = this.runBottoms[i4]; k < this.runBottoms[i4] + this.runHeights[i4]; k++) {
                        int2IntOpenHashMap.putIfAbsent(
                            i2 & -2 | (i3 & -2) << 9 | (k & -2) << 18, (int)(d + (flag3 ? helper.to - i : i - helper.from))
                        );
                    }
                }
            }
        }
    }

    int stretches() {
        return this.stretches;
    }

    @Environment(EnvType.CLIENT)
    private record Link(int a, boolean aFar, int b, boolean bFar, double cost) {
    }

    @Environment(EnvType.CLIENT)
    static enum From {
        DEAD,
        OPEN,
        EDGE;
    }

    @Environment(EnvType.CLIENT)
    private static final class Segment {
        double x;
        double z;
        double dirX;
        double dirZ;
        double floor;
        double rise;
        int from;
        int to;
        double width;
        boolean drill;
        boolean used;

        double endX(boolean flag3) {
            return this.x + this.dirX * (flag3 ? this.to : this.from);
        }

        double endZ(boolean flag3) {
            return this.z + this.dirZ * (flag3 ? this.to : this.from);
        }

        double endY(boolean flag3) {
            return this.floor + this.rise * (flag3 ? this.to : this.from);
        }

        double length() {
            double d = this.to - this.from + 1;
            return d * Math.sqrt(1.0 + this.rise * this.rise);
        }
    }

    @Environment(EnvType.CLIENT)
    record Spot(
        double[] x,
        double[] y,
        double[] z,
        double length,
        double width,
        boolean drill,
        double slant,
        double climb,
        From from,
        From to,
        int[] light,
        int[] along
    ) {
        double middle(double[] doubles) {
            double d = this.length / 2.0;

            for (int i = 1; i < doubles.length; i++) {
                double d2 = Math.sqrt(
                    square(this.x[i] - this.x[i - 1])
                        + square(this.y[i] - this.y[i - 1])
                        + square(this.z[i] - this.z[i - 1])
                );
                if (d <= d2 || i == doubles.length - 1) {
                    double d3 = d2 < 1.0E-6 ? 0.0 : Math.min(1.0, d / d2);
                    return doubles[i - 1] + (doubles[i] - doubles[i - 1]) * d3;
                }

                d -= d2;
            }

            return doubles[0];
        }

        private static double square(double d) {
            return d * d;
        }
    }
}
