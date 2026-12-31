package zelesta.hud.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.config.HudConfig;
import zelesta.hud.notify.Notifications;
import zelesta.hud.setting.KeySetting;
import zelesta.hud.setting.Setting;

@Environment(EnvType.CLIENT)
public abstract class HudModule {
    private final String id;
    private final HudCategory category;
    private final boolean enabledByDefault;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final KeySetting key;
    private final Map<String, Integer> sectionIcons = new HashMap<>();
    private String section = "";
    private boolean enabled;
    private boolean favorite;

    protected HudModule(String text, HudCategory hudCategory, boolean enabledByDefault) {
        this(text, hudCategory, enabledByDefault, -1);
    }

    protected HudModule(String id, HudCategory category, boolean enabledByDefault, int i) {
        this.id = id;
        this.category = category;
        this.enabledByDefault = enabledByDefault;
        this.key = new KeySetting("key", i);
        this.key.attach(this);
    }

    public final String id() {
        return this.id;
    }

    public String name() {
        String key2 = "zelesta.module." + this.id;
        return I18n.hasTranslation(key2) ? I18n.translate(key2) : humanize(this.id);
    }

    public static String humanize(String text) {
        if (text != null && !text.isEmpty()) {
            String text2 = text.replace('_', ' ');
            return Character.toUpperCase(text2.charAt(0)) + text2.substring(1);
        } else {
            return "";
        }
    }

    public String description() {
        String key2 = "zelesta.module." + this.id + ".description";
        return I18n.hasTranslation(key2) ? I18n.translate(key2) : "";
    }

    public final HudCategory category() {
        return this.category;
    }

    public final boolean enabledByDefault() {
        return this.enabledByDefault;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(this.settings);
    }

    public final KeySetting key() {
        return this.key;
    }

    public final boolean isFavorite() {
        return this.favorite;
    }

    public final void setFavorite(boolean favorite) {
        if (this.favorite != favorite) {
            this.favorite = favorite;
            HudConfig.markDirty();
        }
    }

    public void resetSettings() {
        for (Setting option : this.settings) {
            option.clearCurrent();
        }

        this.key.clearCurrent();
        this.onConfigLoaded();
    }

    public boolean isAlwaysOn() {
        return false;
    }

    public boolean hasKeybind() {
        return !this.isAlwaysOn();
    }

    public final boolean isEnabled() {
        return this.isAlwaysOn() || this.enabled;
    }

    public final void setState(boolean state) {
        if (!this.isAlwaysOn() && this.enabled != state) {
            this.enabled = state;
            if (state) {
                this.onEnable();
            } else {
                this.onDisable();
            }

            HudConfig.markDirty();
        }
    }

    public final void toggle() {
        if (!this.isAlwaysOn()) {
            this.setState(!this.enabled);
            Notifications.moduleToggled(this);
        }
    }

    public void onKeyBind() {
        this.toggle();
    }

    public void onRawKey(int i) {
    }

    public int icon() {
        return 57684;
    }

    protected final void section(String section) {
        this.section = section;
    }

    protected final void section(String section, int i) {
        this.section(section);
        this.sectionIcons.put(section, i);
    }

    public final int sectionIcon(String text) {
        return this.sectionIcons.getOrDefault(text, 0);
    }

    protected final <S extends Setting<?>> S add(S value) {
        value.attach(this);
        value.setSection(this.section);
        this.settings.add(value);
        return value;
    }

    protected void onRegistered() {
    }

    final void registered() {
        this.onRegistered();
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public void onConfigLoaded() {
    }

    public void onTick() {
    }

    public void onHud(DrawContext context, RenderTickCounter renderTickCounter) {
    }
}
