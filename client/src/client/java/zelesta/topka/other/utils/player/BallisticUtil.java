package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BallisticUtil {
    private static final int MAX_FLIGHT_TICKS = 160;
    private static final double DRAG = 0.99;
    private static final double MAX_PITCH_RADIANS = Math.toRadians(89.0);
    private static final double HEIGHT_TOLERANCE = 0.75;

    private BallisticUtil() {
    }

    public static Solution solve(double d, double d2, double d3, double d4, boolean flag) {
        if (d < 0.5) {
            float pitch = (float)(-Math.toDegrees(Math.atan2(d2, d)));
            return new Solution(pitch, Math.max(1, (int)Math.ceil(Math.abs(d2) / d3)));
        } else {
            double d5 = -MAX_PITCH_RADIANS;
            double doubleValue = MAX_PITCH_RADIANS;

            for (int i = 0; i < 40; i++) {
                double d6 = (d5 + doubleValue) * 0.5;
                Impact data = simulate(d, d3, d6, d4, flag);
                boolean flag2 = data == null ? d6 <= Math.PI / 4 : data.height() < d2;
                if (flag2) {
                    d5 = d6;
                } else {
                    doubleValue = d6;
                }
            }

            double d7 = (d5 + doubleValue) * 0.5;
            Impact data22 = simulate(d, d3, d7, d4, flag);
            return data22 != null && !(Math.abs(data22.height() - d2) > HEIGHT_TOLERANCE)
                ? new Solution((float)(-Math.toDegrees(d7)), data22.ticks())
                : null;
        }
    }

    public static double dragSum(int i) {
        return (1.0 - Math.pow(0.99, i)) / 0.010000000000000009;
    }

    private static Impact simulate(double d, double d2, double d3, double d4, boolean flag) {
        double d5 = Math.cos(d3) * d2;
        double d6 = Math.sin(d3) * d2;
        double d7 = 0.0;
        double d8 = 0.0;

        for (int i = 1; i <= MAX_FLIGHT_TICKS; i++) {
            if (flag) {
                d6 = (d6 - d4) * 0.99;
                d5 *= 0.99;
            }

            double d9 = d7 + d5;
            double d10 = d8 + d6;
            if (d9 >= d) {
                double d11 = (d - d7) / (d9 - d7);
                return new Impact(d8 + (d10 - d8) * d11, i);
            }

            d7 = d9;
            d8 = d10;
            if (!flag) {
                d5 *= 0.99;
                d6 = d6 * 0.99 - d4;
            }
        }

        return null;
    }

    @Environment(EnvType.CLIENT)
    public record Solution(float pitch, int ticks) {
    }

    @Environment(EnvType.CLIENT)
    private record Impact(double height, int ticks) {
    }
}
