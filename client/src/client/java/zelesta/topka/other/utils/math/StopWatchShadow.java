package zelesta.topka.other.utils.math;

import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
@Getter
public class StopWatchShadow {
    private long startTime;
    public long lastMS = System.currentTimeMillis();

    public StopWatchShadow() {
        this.reset();
    }

    public void reset() {
        this.lastMS = System.currentTimeMillis();
    }

    public boolean isReached(long l) {
        return System.currentTimeMillis() - this.lastMS > l;
    }

    public void setLastMS(long lastMS) {
        this.lastMS = System.currentTimeMillis() + lastMS;
    }

    public void setTime(long time) {
        this.lastMS = time;
    }

    public boolean finished(double d) {
        return System.currentTimeMillis() - d >= this.startTime;
    }

    public long getTime() {
        return System.currentTimeMillis() - this.lastMS;
    }

    public boolean isRunning() {
        return System.currentTimeMillis() - this.lastMS <= 0L;
    }

    public boolean hasTimeElapsed(long l) {
        return System.currentTimeMillis() - this.lastMS > l;
    }

    public boolean hasTimeElapsed() {
        return this.lastMS < System.currentTimeMillis();
    }

    public boolean hasTimeElapsed(long l, boolean flag) {
        boolean flag2 = System.currentTimeMillis() - this.lastMS >= l;
        if (flag2 && flag) {
            this.reset();
        }

        return flag2;
    }
}
