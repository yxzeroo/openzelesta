package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String text, boolean defaultValue) {
        super(text, defaultValue);
    }

    public boolean isOn() {
        return this.get();
    }

    public void toggle() {
        this.setter(!this.get());
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isBoolean()) {
            this.setter(jsonElement.getAsBoolean());
        }
    }
}
