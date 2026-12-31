package zelesta.topka.other.utils.other;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class TimerUtil {
    @Getter
    private long startTime;
    public long lastMS = System.currentTimeMillis();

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

    public boolean every(double d) {
        boolean finished = this.finished(d);
        if (finished) {
            this.reset();
        }

        return finished;
    }

    public long elapsedTime() {
        return System.currentTimeMillis() - this.startTime;
    }

    public void setMs(long ms) {
        this.startTime = System.currentTimeMillis() - ms;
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
        if (System.currentTimeMillis() - this.lastMS > l) {
            if (flag) {
                this.reset();
            }

            return true;
        } else {
            return false;
        }
    }

    public boolean hasReached(double d) {
        return this.getTimePassed() >= d;
    }

    public long getTimePassed() {
        return System.currentTimeMillis() - this.lastMS;
    }

    public long setTimePassed(int timePassed) {
        return System.currentTimeMillis() + timePassed;
    }

    public long getLastMS() {
        return this.lastMS;
    }

    public void setLastMC() {
        this.lastMS = System.currentTimeMillis();
    }

    public boolean finished(long l) {
        return System.currentTimeMillis() - this.lastMS >= l;
    }

    public boolean every(long l) {
        if (System.currentTimeMillis() - this.lastMS >= l) {
            this.reset();
            return true;
        } else {
            return false;
        }
    }

    public boolean passed(long l) {
        return System.currentTimeMillis() - this.lastMS >= l;
    }

    @Environment(EnvType.CLIENT)
    public static class Stopwatch {
        @Setter
        private long lastMS;

        private Stopwatch() {
            this.reset();
        }

        public static Stopwatch create() {
            return new Stopwatch();
        }

        public void reset() {
            this.lastMS = System.currentTimeMillis();
        }

        public long elapsedTime() {
            return System.currentTimeMillis() - this.lastMS;
        }

        public boolean hasReached(long l) {
            return this.elapsedTime() >= l;
        }

        public boolean hasReached(long l, boolean flag) {
            boolean flag2 = this.elapsedTime() >= l;
            if (flag2 && flag) {
                this.reset();
            }

            return flag2;
        }

        public boolean hasReached(double d) {
            return this.elapsedTime() >= d;
        }

        public boolean delay(long l) {
            boolean flag = this.elapsedTime() - l >= 0L;
            if (flag) {
                this.reset();
            }

            return flag;
        }
    }
}
