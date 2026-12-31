package zelesta.topka.other.utils.animation;

import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
@UtilityClass
public class Easings {
    public static final double BACK_OVERSHOOT = 1.70158;
    public static final double BACK_IN_OUT_OVERSHOOT = 2.5949095;
    public static final double BACK_CUBIC_FACTOR = 2.70158;
    public static final double ELASTIC_PERIOD = Math.PI * 2.0 / 3.0;
    public static final double ELASTIC_IN_OUT_PERIOD = Math.PI * 4.0 / 9.0;
    public static final Easing LINEAR = d -> d;
    public static final Easing IOS = bezier(0.32, 0.72, 0.0, 1.0);
    public static final Easing IOS_SPRING = spring(11.0, 0.72);
    public static final Easing QUAD_IN = powIn(2);
    public static final Easing QUAD_OUT = powOut(2);
    public static final Easing QUAD_IN_OUT = powIN_OUT(2.0);
    public static final Easing CUBIC_IN = powIn(3);
    public static final Easing CUBIC_OUT = powOut(3);
    public static final Easing CUBIC_IN_OUT = powIN_OUT(3.0);
    public static final Easing QUART_IN = powIn(4);
    public static final Easing QUART_OUT = powOut(4);
    public static final Easing QUART_IN_OUT = powIN_OUT(4.0);
    public static final Easing QUINT_IN = powIn(5);
    public static final Easing QUINT_OUT = powOut(5);
    public static final Easing QUINT_IN_OUT = powIN_OUT(5.0);
    public static final Easing SINE_IN = d -> 1.0 - Math.cos(d * Math.PI / 2.0);
    public static final Easing SINE_OUT = d -> Math.sin(d * Math.PI / 2.0);
    public static final Easing SINE_IN_OUT = d -> -(Math.cos(Math.PI * d) - 1.0) / 2.0;
    public static final Easing CIRC_IN = d -> 1.0 - Math.sqrt(1.0 - Math.pow(d, 2.0));
    public static final Easing CIRC_OUT = d -> Math.sqrt(1.0 - Math.pow(d - 1.0, 2.0));
    public static final Easing CIRC_IN_OUT = d -> d < 0.5
        ? (1.0 - Math.sqrt(1.0 - Math.pow(2.0 * d, 2.0))) / 2.0
        : (Math.sqrt(1.0 - Math.pow(-2.0 * d + 2.0, 2.0)) + 1.0) / 2.0;
    public static final Easing ELASTIC_IN = d -> d != 0.0 && d != 1.0
        ? Math.pow(-2.0, 10.0 * d - 10.0) * Math.sin((d * 10.0 - 10.75) * (Math.PI * 2.0 / 3.0))
        : d;
    public static final Easing ELASTIC_OUT = d -> d != 0.0 && d != 1.0
        ? Math.pow(2.0, -10.0 * d) * Math.sin((d * 10.0 - 0.75) * (Math.PI * 2.0 / 3.0)) + 1.0
        : d;
    public static final Easing ELASTIC_IN_OUT = d -> {
        if (d != 0.0 && d != 1.0) {
            return d < 0.5
                ? -(Math.pow(2.0, 20.0 * d - 10.0) * Math.sin((20.0 * d - 11.125) * (Math.PI * 4.0 / 9.0))) / 2.0
                : Math.pow(2.0, -20.0 * d + 10.0) * Math.sin((20.0 * d - 11.125) * (Math.PI * 4.0 / 9.0)) / 2.0 + 1.0;
        } else {
            return d;
        }
    };
    public static final Easing EXPO_IN = d -> d != 0.0 ? Math.pow(2.0, 10.0 * d - 10.0) : d;
    public static final Easing EXPO_OUT = d -> d != 1.0 ? 1.0 - Math.pow(2.0, -10.0 * d) : d;
    public static final Easing EXPO_IN_OUT = d -> {
        if (d != 0.0 && d != 1.0) {
            return d < 0.5 ? Math.pow(2.0, 20.0 * d - 10.0) / 2.0 : (2.0 - Math.pow(2.0, -20.0 * d + 10.0)) / 2.0;
        } else {
            return d;
        }
    };
    public static final Easing BACK_IN = d -> BACK_CUBIC_FACTOR * Math.pow(d, 3.0) - BACK_OVERSHOOT * Math.pow(d, 2.0);
    public static final Easing BACK_OUT_SMOOTH = d -> 1.0 + BACK_CUBIC_FACTOR * Math.pow(d - 1.0, 3.0) + BACK_OVERSHOOT * Math.pow(d - 1.0, 2.0);
    public static final Easing BACK_OUT = d -> 1.0 + BACK_CUBIC_FACTOR * Math.pow(d - 1.0, 3.0) + BACK_OVERSHOOT * Math.pow(d - 1.0, 2.0);
    public static final Easing BACK_IN_OUT = d -> d < 0.5
        ? Math.pow(2.0 * d, 2.0) * (7.189819 * d - BACK_IN_OUT_OVERSHOOT) / 2.0
        : (Math.pow(2.0 * d - 2.0, 2.0) * (3.5949095 * (d * 2.0 - 2.0) + BACK_IN_OUT_OVERSHOOT) + 2.0) / 2.0;
    public static final Easing BOUNCE_OUT = d -> {
        double d2 = 7.5625;
        double d3 = 2.75;
        if (d < 1.0 / d3) {
            return d2 * Math.pow(d, 2.0);
        } else if (d < 2.0 / d3) {
            return d2 * Math.pow(d - 1.5 / d3, 2.0) + 0.75;
        } else {
            return d < 2.5 / d3
                ? d2 * Math.pow(d - 2.25 / d3, 2.0) + 0.9375
                : d2 * Math.pow(d - 2.625 / d3, 2.0) + 0.984375;
        }
    };
    public static final Easing BOUNCE_IN = d -> 1.0 - BOUNCE_OUT.ease(1.0 - d);
    public static final Easing BOUNCE_IN_OUT = d -> d < 0.5
        ? (1.0 - BOUNCE_OUT.ease(1.0 - 2.0 * d)) / 2.0
        : (1.0 + BOUNCE_OUT.ease(2.0 * d - 1.0)) / 2.0;

    public static Easing bezier(double d, double d2, double d3, double d4) {
        return d5 -> {
            if (!(d5 <= 0.0) && !(d5 >= 1.0)) {
                double d6 = 0.0;
                double d7 = 1.0;
                double d8 = d5;

                for (int i = 0; i < 16; i++) {
                    d8 = (d6 + d7) / 2.0;
                    if (cubicBezier(d8, d, d3) < d5) {
                        d6 = d8;
                    } else {
                        d7 = d8;
                    }
                }

                return cubicBezier(d8, d2, d4);
            } else {
                return Math.clamp(d5, 0.0, 1.0);
            }
        };
    }

    private static double cubicBezier(double d, double d2, double d3) {
        double d4 = 1.0 - d;
        return 3.0 * d4 * d4 * d * d2 + 3.0 * d4 * d * d * d3 + d * d * d;
    }

    public static Easing spring(double d, double d2) {
        double d3 = d2 * d;
        double d4 = d * Math.sqrt(1.0 - d2 * d2);
        return d5 -> d5 >= 1.0
            ? 1.0
            : 1.0 - Math.exp(-d3 * d5) * (Math.cos(d4 * d5) + d3 / d4 * Math.sin(d4 * d5));
    }

    public static Easing powIn(double d) {
        return d2 -> Math.pow(d2, d);
    }

    public static Easing powIn(int i) {
        return powIn((double)i);
    }

    public static Easing powOut(double d) {
        return d2 -> 1.0 - Math.pow(1.0 - d2, d);
    }

    public static Easing powOut(int i) {
        return powOut((double)i);
    }

    public static Easing powIN_OUT(double d) {
        return d2 -> d2 < 0.5 ? Math.pow(2.0, d - 1.0) * Math.pow(d2, d) : 1.0 - Math.pow(-2.0 * d2 + 2.0, d) / 2.0;
    }
}
