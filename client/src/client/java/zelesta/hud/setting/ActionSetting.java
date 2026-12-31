package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;

@Environment(EnvType.CLIENT)
public class ActionSetting extends Setting<Boolean> {
    private final int icon;
    private final Runnable action;

    public ActionSetting(String text, int icon, Runnable runnable) {
        super(text, false);
        this.icon = icon;
        this.action = runnable;
    }

    public int icon() {
        return this.icon;
    }

    public void run() {
        this.action.run();
    }

    public String buttonLabel() {
        return I18n.translate(this.getTranslationKey() + ".button");
    }

    @Override
    public boolean isDefault() {
        return true;
    }

    @Override
    public JsonElement toJson() {
        return JsonNull.INSTANCE;
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
    }
}
