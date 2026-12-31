package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.util.InputUtil.Type;

@Environment(EnvType.CLIENT)
public class KeySetting extends Setting<Integer> {
    public static final int NONE = -1;

    public KeySetting(String text, int defaultValue) {
        super(text, defaultValue);
    }

    public boolean hasKeyAndValue() {
        return this.get() != -1;
    }

    public String keyName() {
        if (!this.hasKeyAndValue()) {
            return I18n.translate("zelesta.key.none");
        } else {
            int code = this.get();
            if (code >= 0 && code <= 7) {
                return "MB" + (code + 1);
            } else {
                return Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
            }
        }
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            this.setter(jsonElement.getAsInt());
        }
    }
}
