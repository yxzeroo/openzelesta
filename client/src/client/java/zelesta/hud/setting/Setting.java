package zelesta.hud.setting;

import com.google.gson.JsonElement;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.config.HudConfig;
import zelesta.hud.module.HudModule;

@Environment(EnvType.CLIENT)
public abstract class Setting<T> {
    private final String id;
    private final T defaultValue;
    private T value;
    private HudModule scoreHolderName;
    private String section = "";
    private String translatedAs;
    private BooleanSupplier visibleWhen = () -> true;
    private Runnable onChange = () -> {};

    protected Setting(String id, T defaultValue) {
        this.id = id;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public final String id() {
        return this.id;
    }

    public String name() {
        String translationKey = this.getTranslationKey();
        return I18n.hasTranslation(translationKey) ? I18n.translate(translationKey) : HudModule.humanize(this.id);
    }

    public String description() {
        String key = this.getTranslationKey() + ".description";
        return I18n.hasTranslation(key) ? I18n.translate(key) : "";
    }

    protected final String getTranslationKey() {
        String text;
        if (this.translatedAs != null) {
            text = this.translatedAs + "." + this.id;
        } else {
            text = this.scoreHolderName == null ? "unknown" : this.scoreHolderName.id();
            text = "zelesta.module." + text + "." + this.id;
        }

        return text;
    }

    public <S extends Setting<T>> S translatedAs(String translatedAs) {
        this.translatedAs = translatedAs;
        return (S)this;
    }

    public T get() {
        return this.value;
    }

    public T getDefaultValue() {
        return this.defaultValue;
    }

    public void setter(T value2) {
        Object sanitize = this.sanitize(value2);
        if (!Objects.equals(this.value, sanitize)) {
            this.value = (T)sanitize;
            this.onChange.run();
            HudConfig.markDirty();
        }
    }

    public void clearCurrent() {
        this.setter(this.defaultValue);
    }

    public boolean isDefault() {
        return Objects.equals(this.value, this.defaultValue);
    }

    protected T sanitize(T value2) {
        return value2;
    }

    public boolean visible() {
        return this.visibleWhen.getAsBoolean();
    }

    public <S extends Setting<T>> S visibleWhen(BooleanSupplier visibleWhen) {
        this.visibleWhen = visibleWhen;
        return (S)this;
    }

    public <S extends Setting<T>> S onChange(Runnable onChange) {
        this.onChange = onChange;
        return (S)this;
    }

    public void attach(HudModule scoreHolderName) {
        this.scoreHolderName = scoreHolderName;
    }

    public HudModule scoreHolderName() {
        return this.scoreHolderName;
    }

    public String section() {
        return this.section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement jsonElement);
}
