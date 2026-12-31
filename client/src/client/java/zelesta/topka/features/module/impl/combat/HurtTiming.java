package zelesta.topka.features.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class HurtTiming {
    static final int TICKS_PER_SECOND = 20;
    private int intervalTicks;
    private double carriedTicks;
    private int sampledCps;
    private int attacksAtSampledCps;

    void reset() {
        this.intervalTicks = 0;
        this.carriedTicks = 0.0;
        this.attacksAtSampledCps = 0;
    }

    int ticksUntilAttack(int i) {
        return Math.max(0, this.intervalTicks - i);
    }

    void recordAttack(int i, int i2, int i3, boolean flag) {
        int i4 = Math.clamp((long)i2, 1, 20);
        int i5 = Math.clamp((long)i3, i4, 20);
        ThreadLocalRandom current = ThreadLocalRandom.current();
        if (this.attacksAtSampledCps == 0 || this.sampledCps < i4 || this.sampledCps > i5 || i >= this.intervalTicks + 20) {
            double d = (current.nextDouble() + current.nextDouble()) / 2.0;
            this.sampledCps = i4 + (int)Math.round((i5 - i4) * d);
            this.attacksAtSampledCps = this.sampledCps;
        }

        this.attacksAtSampledCps--;
        double d2 = 20.0 / this.sampledCps;
        if (flag) {
            d2 += current.nextDouble(-1.0, 1.0) * Math.min(1.0, d2 - 1.0);
        }

        if (i == this.intervalTicks) {
            d2 += this.carriedTicks;
        }

        this.intervalTicks = Math.max(1, (int)Math.round(d2));
        this.carriedTicks = d2 - this.intervalTicks;
    }
}
