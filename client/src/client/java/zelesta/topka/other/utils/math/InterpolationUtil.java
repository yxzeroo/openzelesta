package zelesta.topka.other.utils.math;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class InterpolationUtil {
    public static <T extends Number> T lerp(T value, T value2, double d) {
        double doubleValue = value.doubleValue();
        double doubleValue2 = value2.doubleValue();
        double d2 = doubleValue + d * (doubleValue2 - doubleValue);
        if (value instanceof Integer) {
            return (T)Integer.valueOf((int)Math.round(d2));
        } else if (value instanceof Double) {
            return (T)Double.valueOf(d2);
        } else if (value instanceof Float) {
            return (T)Float.valueOf((float)d2);
        } else if (value instanceof Long) {
            return (T)Long.valueOf(Math.round(d2));
        } else if (value instanceof Short) {
            return (T)Short.valueOf((short)Math.round(d2));
        } else if (value instanceof Byte) {
            return (T)Byte.valueOf((byte)Math.round(d2));
        } else {
            throw new IllegalArgumentException("Unsupported type: " + value.getClass().getSimpleName());
        }
    }
}
