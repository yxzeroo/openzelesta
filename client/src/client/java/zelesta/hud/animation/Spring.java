package zelesta.hud.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Spring {
    private static final double STEP_SECONDS = 0.004166666666666667;
    private static final double MAX_FRAME_SECONDS = 0.1;
    private double position;
    private double previousPosition;
    private double velocity;
    private double owner;
    private double stiffness;
    private double damping;
    private double accumulator;
    private long lastUpdateNanos = System.nanoTime();

    public Spring(double previousPosition, double d2, double d3) {
        this.position = this.owner = this.previousPosition = previousPosition;
        this.configure(d2, d3);
    }

    public Spring configure(double d, double d2) {
        double d3 = (Math.PI * 2) / Math.max(d, 0.01);
        this.stiffness = d3 * d3;
        this.damping = 2.0 * d2 * d3;
        return this;
    }

    public Spring setOwner(double owner) {
        this.advance();
        this.owner = owner;
        return this;
    }

    public void snap(double previousPosition) {
        this.advance();
        this.position = this.owner = this.previousPosition = previousPosition;
        this.velocity = 0.0;
    }

    public void push(double d) {
        this.advance();
        this.velocity += d;
    }

    public double get() {
        this.advance();
        return this.previousPosition + (this.position - this.previousPosition) * (this.accumulator / STEP_SECONDS);
    }

    public float getFloat() {
        return (float)this.get();
    }

    public double velocity() {
        this.advance();
        return this.velocity;
    }

    public double owner() {
        return this.owner;
    }

    private void advance() {
        long nanoTime = System.nanoTime();
        this.accumulator = this.accumulator + Math.min((nanoTime - this.lastUpdateNanos) / 1.0E9, MAX_FRAME_SECONDS);

        for (this.lastUpdateNanos = nanoTime; this.accumulator >= STEP_SECONDS; this.accumulator -= STEP_SECONDS) {
            this.previousPosition = this.position;
            double d = -this.stiffness * (this.position - this.owner) - this.damping * this.velocity;
            this.velocity += d * STEP_SECONDS;
            this.position = this.position + this.velocity * STEP_SECONDS;
        }
    }
}
