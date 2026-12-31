package zelesta.topka.other.utils.taskript;

import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
@Getter
public class ScriptTimer {
    private long startTime;

    public ScriptTimer() {
        this.reset();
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

    public void reset() {
        this.startTime = System.currentTimeMillis();
    }

    public long elapsedTime() {
        return System.currentTimeMillis() - this.startTime;
    }

    public void setMs(long ms) {
        this.startTime = System.currentTimeMillis() - ms;
    }
}
