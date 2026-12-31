package zelesta.hud.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.module.HudModule;

@Environment(EnvType.CLIENT)
public class ChoiceSetting<E extends Enum<E>> extends Setting<E> {
    private final E[] choices;
    private final Map<String, String> aliases = new HashMap<>();

    public ChoiceSetting(String text, E defaultValue) {
        super(text, defaultValue);
        this.choices = defaultValue.getDeclaringClass().getEnumConstants();
    }

    public ChoiceSetting<E> alias(String text, String text2) {
        this.aliases.put(text.toUpperCase(Locale.ROOT), text2);
        return this;
    }

    public E[] friendlyFlags() {
        return (E[])((Enum[])this.choices.clone());
    }

    public String getName(E value) {
        String key = this.getTranslationKey() + "." + value.name().toLowerCase(Locale.ROOT);
        return I18n.hasTranslation(key) ? I18n.translate(key) : HudModule.humanize(value.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get().name());
    }

    @Override
    public void fromJson(JsonElement jsonElement) {
        if (jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            String text = jsonElement.getAsString();
            String text2 = this.aliases.getOrDefault(text.toUpperCase(Locale.ROOT), text);

            for (Enum enumValue : this.choices) {
                if (enumValue.name().equalsIgnoreCase(text2)) {
                    this.setter((E)enumValue);
                    return;
                }
            }
        }
    }
}
