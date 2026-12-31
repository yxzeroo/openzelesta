package zelesta.topka.other.utils.math;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class StopWatch {
    private long startMillis = System.currentTimeMillis();

    public void reset() {
        this.startMillis = System.currentTimeMillis();
    }

    public boolean hasTimePassed(long l) {
        return System.currentTimeMillis() - this.startMillis >= l;
    }

    public long getPassedTime() {
        return System.currentTimeMillis() - this.startMillis;
    }
}
