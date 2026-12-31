package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class TextSetting extends Setting<String> {
    private final int maxLength;

    public TextSetting(String text, String defaultValue, int maxLength) {
        super(text, defaultValue);
        this.maxLength = maxLength;
    }

    public int maxLength() {
        return this.maxLength;
    }

    protected String sanitize(String text) {
        if (text == null) {
            return "";
        } else {
            String text2 = text.replace('\n', ' ').replace('\r', ' ');
            return text2.length() > this.maxLength ? text2.substring(0, this.maxLength) : text2;
        }
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            this.setter(jsonElement.getAsString());
        }
    }
}
