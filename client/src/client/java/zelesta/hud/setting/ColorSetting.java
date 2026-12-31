package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.config.HudConfig;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public class ColorSetting extends Setting<Integer> {
    private static final long RAINBOW_PERIOD_MILLIS = 6000L;
    private final boolean hasAlpha;
    private boolean rainbow;

    public ColorSetting(String text, int defaultValue, boolean hasAlpha) {
        super(text, defaultValue);
        this.hasAlpha = hasAlpha;
    }

    public boolean hasAlpha() {
        return this.hasAlpha;
    }

    public boolean isRainbow() {
        return this.rainbow;
    }

    public void setRainbow(boolean rainbow) {
        if (this.rainbow != rainbow) {
            this.rainbow = rainbow;
            HudConfig.markDirty();
        }
    }

    @Override
    public void clearCurrent() {
        this.setRainbow(false);
        super.clearCurrent();
    }

    @Override
    public boolean isDefault() {
        return super.isDefault() && !this.rainbow;
    }

    public int getColor() {
        int i = this.get();
        if (!this.rainbow) {
            return i;
        } else {
            float[] hsb = ArgbUtil.toHsb(i);
            float f = (float)(System.currentTimeMillis() % RAINBOW_PERIOD_MILLIS) / 6000.0F;
            return ArgbUtil.hsb(hsb[0] + f, Math.max(hsb[1], 0.5F), Math.max(hsb[2], 0.6F), ArgbUtil.getAlpha(i));
        }
    }

    protected Integer sanitize(Integer i) {
        return i == null ? this.getDefaultValue() : (this.hasAlpha ? i : i | 0xFF000000);
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("color", String.format(Locale.ROOT, "#%08X", this.get()));
        json.addProperty("rainbow", this.rainbow);
        return json;
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonObject()) {
            JsonObject json = jsonElement.getAsJsonObject();
            if (json.has("color") && json.get("color").isJsonPrimitive()) {
                String text = json.get("color").getAsString().replace("#", "");

                try {
                    this.setter(Integer.parseUnsignedInt(text, 16));
                } catch (NumberFormatException ignored) {
                }
            }

            if (json.has("rainbow") && json.get("rainbow").isJsonPrimitive()) {
                this.rainbow = json.get("rainbow").getAsBoolean();
            }
        }
    }
}
