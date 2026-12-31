package zelesta.topka.other.utils.animation.satoshi;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.utils.animation.Easings;

@Environment(EnvType.CLIENT)
public class EaseAnimation extends Animation {
    private static final float DURATION_SCALE = 1.5F;

    public EaseAnimation(int i, double endPoint) {
        super(Math.round(i * 1.5F), endPoint);
    }

    public EaseAnimation(int i, double endPoint, Direction direction) {
        super(Math.round(i * 1.5F), endPoint, direction);
    }

    @Override
    protected boolean correctOutput() {
        return true;
    }

    @Override
    protected double getEquation(double d) {
        return Easings.IOS.ease(Math.min(d / this.duration, 1.0));
    }
}
