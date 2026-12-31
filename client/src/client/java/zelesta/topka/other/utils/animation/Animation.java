package zelesta.topka.other.utils.animation;

import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Util;

@Environment(EnvType.CLIENT)
@Getter
public class Animation {
    private long start;
    private double duration;
    private double fromValue;
    private double toValue;
    private double value;
    private double prevValue;
    private Easing easing = Easings.LINEAR;
    private boolean debug = false;
    private Runnable finishAction;

    public Animation animate(double toValue, double d2) {
        return this.animate(toValue, d2, Easings.LINEAR, false);
    }

    public Animation animate(double toValue, double d2, Easing easing) {
        return this.animate(toValue, d2, easing, false);
    }

    public Animation animate(double toValue, double d2, boolean flag) {
        return this.animate(toValue, d2, Easings.LINEAR, flag);
    }

    public Animation animate(double toValue, double d2, Easing easing, boolean flag) {
        if (this.isAlreadyHeadingTo(flag, toValue)) {
            if (this.isDebug()) {
                System.out.println("Animate cancelled due to target val equals from val");
            }
        } else {
            this.setEasing(easing)
                .setDuration(d2 * 1000.0)
                .setStart(Util.getMeasuringTimeMs())
                .setFromValue(this.getValue())
                .setToValue(toValue);
            if (this.isDebug()) {
                System.out
                    .println(
                        "#animate {\n    to value: "
                            + this.getToValue()
                            + "\n    from value: "
                            + this.getValue()
                            + "\n    duration: "
                            + this.getDuration()
                            + "\n}"
                    );
            }
        }

        return this;
    }

    public boolean update() {
        this.setPrevValue(this.getValue());
        boolean alive = this.isAlive();
        if (alive) {
            this.setValue(this.interpolate(this.getFromValue(), this.getToValue(), this.getEasing().ease(this.calculatePart())));
        } else {
            this.setStart(0L);
            this.setValue(this.getToValue());
            if (this.finishAction != null) {
                this.finishAction.run();
                this.finishAction = null;
            }
        }

        return alive;
    }

    public boolean isAlive() {
        return !this.isFinished();
    }

    public boolean isFinished() {
        return this.calculatePart() >= 1.0;
    }

    public double calculatePart() {
        return (Util.getMeasuringTimeMs() - this.getStart()) / this.getDuration();
    }

    public boolean isAlreadyHeadingTo(boolean flag, double d) {
        return flag && this.isAlive() && (d == this.getFromValue() || d == this.getToValue() || d == this.getValue());
    }

    public double interpolate(double d, double d2, double d3) {
        return d + (d2 - d) * d3;
    }

    public Animation setStart(long start) {
        this.start = start;
        return this;
    }

    public Animation setDuration(double duration) {
        this.duration = duration;
        return this;
    }

    public Animation setFromValue(double fromValue) {
        this.fromValue = fromValue;
        return this;
    }

    public Animation setToValue(double toValue) {
        this.toValue = toValue;
        return this;
    }

    public Animation setValue(double value2) {
        this.value = value2;
        return this;
    }

    public Animation setPrevValue(double prevValue) {
        this.prevValue = prevValue;
        return this;
    }

    public Animation setEasing(Easing easing) {
        this.easing = easing;
        return this;
    }

    public Animation setDebug(boolean debug) {
        this.debug = debug;
        return this;
    }

    public Animation onFinished(Runnable finishAction) {
        this.finishAction = finishAction;
        return this;
    }

    public float get() {
        return (float)this.getValue();
    }

    public float getPrev() {
        return (float)this.getPrevValue();
    }

    public void set(double d) {
        this.animate(d, 0.0);
        this.update();
        this.setValue(d);
    }
}
