package zelesta.launcher.ui;

import javafx.animation.AnimationTimer;
import javafx.beans.property.DoubleProperty;

final class Spring {
    static boolean reduced;
    private static final double SUBSTEP_SECONDS = 0.004166666666666667;
    private static final double FIRST_FRAME_SECONDS = 0.016666666666666666;
    private static final double MAX_FRAME_SECONDS = 0.1;
    private final DoubleProperty property;
    private double stiffness;
    private double damping;
    private final AnimationTimer animationTimer;
    private double velocity;
    private double target;
    private long lastFrameNanos;
    private boolean moving;
    private Runnable onRest;

    Spring(DoubleProperty doubleProperty, double d, double d2) {
        this.property = doubleProperty;
        this.tune(d, d2);
        this.target = doubleProperty.get();
        this.animationTimer = new AnimationTimer() {
            @Override
            public void handle(long lastFrameNanos) {
                Spring.this.step(lastFrameNanos);
            }
        };
    }

    Spring tune(double d, double d2) {
        double d3 = (Math.PI * 2) / d2;
        this.stiffness = d3 * d3;
        this.damping = 2.0 * d * d3;
        return this;
    }

    Spring to(double target) {
        if (reduced) {
            this.snap(target);
            if (this.onRest != null) {
                this.onRest.run();
            }

            return this;
        } else {
            this.target = target;
            this.start();
            return this;
        }
    }

    Spring kick(double d) {
        if (reduced) {
            return this;
        } else {
            this.velocity += d;
            this.start();
            return this;
        }
    }

    void snap(double target) {
        this.animationTimer.stop();
        this.moving = false;
        this.velocity = 0.0;
        this.target = target;
        this.property.set(target);
    }

    double target() {
        return this.target;
    }

    boolean moving() {
        return this.moving;
    }

    void onRest(Runnable onRest) {
        this.onRest = onRest;
    }

    private void start() {
        if (!this.moving) {
            this.moving = true;
            this.lastFrameNanos = 0L;
            this.animationTimer.start();
            this.step(System.nanoTime());
        }
    }

    private void step(long lastFrameNanos) {
        double d = this.lastFrameNanos == 0L ? FIRST_FRAME_SECONDS : Math.min((lastFrameNanos - this.lastFrameNanos) / 1.0E9, MAX_FRAME_SECONDS);
        this.lastFrameNanos = lastFrameNanos;
        double doubleProperty = this.property.get();

        for (double d3 = 0.0; d3 < d; d3 += SUBSTEP_SECONDS) {
            double d4 = Math.min(SUBSTEP_SECONDS, d - d3);
            this.velocity = this.velocity + (-this.stiffness * (doubleProperty - this.target) - this.damping * this.velocity) * d4;
            doubleProperty += this.velocity * d4;
        }

        if (Math.abs(doubleProperty - this.target) < 0.001 && Math.abs(this.velocity) < 0.01) {
            this.property.set(this.target);
            this.velocity = 0.0;
            this.moving = false;
            this.animationTimer.stop();
            if (this.onRest != null) {
                this.onRest.run();
            }
        } else {
            this.property.set(doubleProperty);
        }
    }
}
