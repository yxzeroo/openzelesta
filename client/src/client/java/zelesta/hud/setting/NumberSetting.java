package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Language;

@Environment(EnvType.CLIENT)
public class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double unitVector;
    private final String suffixKey;

    public NumberSetting(String text2, double defaultValue, double min, double max, double unitVector, String suffixKey) {
        super(text2, defaultValue);
        this.min = min;
        this.max = max;
        this.unitVector = unitVector;
        this.suffixKey = suffixKey;
    }

    public double getMin() {
        return this.min;
    }

    public double getMax() {
        return this.max;
    }

    public double getUnitVector() {
        return this.unitVector;
    }

    public float floatValue() {
        return this.get().floatValue();
    }

    public int intValue() {
        return (int)Math.round(this.get());
    }

    public double normalized() {
        return this.max > this.min ? (this.get() - this.min) / (this.max - this.min) : 0.0;
    }

    public void setNormalized(double normalized) {
        this.setter(this.min + (this.max - this.min) * normalized);
    }

    public String format() {
        int decimalPlaces = this.decimalPlaces();
        String text2 = decimalPlaces == 0 ? Long.toString(Math.round(this.get())) : String.format(Locale.ROOT, "%." + decimalPlaces + "f", this.get());
        return this.suffixKey.isEmpty() ? text2 : text2 + Language.getInstance().get(this.suffixKey);
    }

    protected Double sanitize(Double d) {
        if (d != null && !d.isNaN()) {
            double d2 = Math.clamp(d, this.min, this.max);
            if (this.unitVector > 0.0) {
                d2 = this.min + Math.round((d2 - this.min) / this.unitVector) * this.unitVector;
                d2 = BigDecimal.valueOf(d2).setScale(this.decimalPlaces(), RoundingMode.HALF_UP).doubleValue();
                d2 = Math.clamp(d2, this.min, this.max);
            }

            return d2;
        } else {
            return this.getDefaultValue();
        }
    }

    private int decimalPlaces() {
        return this.unitVector <= 0.0 ? 2 : Math.max(0, BigDecimal.valueOf(this.unitVector).stripTrailingZeros().scale());
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            this.setter(jsonElement.getAsDouble());
        }
    }
}
