package zelesta.hud.module;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;

@Environment(EnvType.CLIENT)
public enum HudCategory {
    INTERFACE(58406),
    HUD(57791),
    VISUALS(58199),
    WORLD(57576),
    SOUNDS(58714);

    private final int icon;

    private HudCategory(int icon) {
        this.icon = icon;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String displayName() {
        return I18n.translate("zelesta.category." + this.id());
    }

    public int icon() {
        return this.icon;
    }
}
