package zelesta.topka.other.utils.animation.satoshi;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class AnimationCalculation {
    private long lastMS = -1L;

    public AnimationCalculation() {
        this.lastMS = System.currentTimeMillis();
    }

    public boolean hasReached(double d) {
        return System.currentTimeMillis() - this.lastMS >= d;
    }

    public boolean hasReached(boolean flag, double d) {
        return flag || this.hasReached(d);
    }

    public long getLastMS() {
        return this.lastMS;
    }

    public void reset() {
        this.lastMS = System.currentTimeMillis();
    }

    public long getTimePassed() {
        return System.currentTimeMillis() - this.lastMS;
    }

    public long getCurrentTime() {
        return System.nanoTime() / 1000000L;
    }

    public void setTime(long time) {
        this.lastMS = time;
    }
}
