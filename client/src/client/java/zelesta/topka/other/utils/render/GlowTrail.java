package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GlowTrail {
    private static final double MAX_SEGMENT_LENGTH_SQUARED = 2.25;
    private final double[] pointXs;
    private final double[] pointYs;
    private final double[] pointZs;
    private final long[] times;
    private int size;
    private long lastPointTime;

    public GlowTrail(int i) {
        this.pointXs = new double[i];
        this.pointYs = new double[i];
        this.pointZs = new double[i];
        this.times = new long[i];
    }

    public void push(double d, double d2, double d3, long lastPointTime, long l2, int i) {
        int i2 = Math.max(2, Math.min(i, this.pointXs.length));
        if (this.size > 0) {
            int i3 = this.size - 1;
            double d4 = d - this.pointXs[i3];
            double d5 = d2 - this.pointYs[i3];
            double d6 = d3 - this.pointZs[i3];
            if (d4 * d4 + d5 * d5 + d6 * d6 > MAX_SEGMENT_LENGTH_SQUARED) {
                this.size = 0;
            }
        }

        if (this.size > 1 && lastPointTime - this.lastPointTime < l2) {
            this.setPoint(this.size - 1, d, d2, d3, lastPointTime);
        } else {
            this.lastPointTime = lastPointTime;
            if (this.size >= i2) {
                int i4 = this.size - i2 + 1;
                System.arraycopy(this.pointXs, i4, this.pointXs, 0, this.size - i4);
                System.arraycopy(this.pointYs, i4, this.pointYs, 0, this.size - i4);
                System.arraycopy(this.pointZs, i4, this.pointZs, 0, this.size - i4);
                System.arraycopy(this.times, i4, this.times, 0, this.size - i4);
                this.size -= i4;
            }

            this.setPoint(this.size, d, d2, d3, lastPointTime);
            this.size++;
        }
    }

    public void clear() {
        this.size = 0;
    }

    public int size() {
        return this.size;
    }

    public double x(int i) {
        return this.pointXs[i];
    }

    public double y(int i) {
        return this.pointYs[i];
    }

    public double z(int i) {
        return this.pointZs[i];
    }

    public long time(int i) {
        return this.times[i];
    }

    private void setPoint(int i, double d, double d2, double d3, long l) {
        this.pointXs[i] = d;
        this.pointYs[i] = d2;
        this.pointZs[i] = d3;
        this.times[i] = l;
    }
}
