package zelesta.hud.module.impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class NotificationSettingsModule extends HudModule {
    private final BooleanSetting toggles = this.add(new BooleanSetting("toggles", true));
    private final NumberSetting duration = this.add(new NumberSetting("duration", 2.2, 0.8, 8.0, 0.1, "zelesta.unit.seconds"));
    private final BooleanSetting updates = this.add(new BooleanSetting("updates", true));

    public NotificationSettingsModule() {
        super("notification_settings", HudCategory.INTERFACE, true);
    }

    @Override
    public int icon() {
        return 57433;
    }

    public boolean showToggles() {
        return this.toggles.isOn();
    }

    public boolean checkUpdates() {
        return this.updates.isOn();
    }

    public long durationMs() {
        return Math.round(this.duration.get() * 1000.0);
    }
}
