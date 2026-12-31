package zelesta.hud.module.impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.gui.UiSounds;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class SoundsModule extends HudModule {
    private final NumberSetting master = this.add(new NumberSetting("master", 60.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
    private final NumberSetting menu;
    private final NumberSetting hover;
    private final NumberSetting toggles;
    private final NumberSetting notifications;
    private final NumberSetting character;
    private final ActionSetting preview;

    public SoundsModule() {
        super("sounds", HudCategory.SOUNDS, true);
        this.section("categories", 58010);
        this.menu = this.add(new NumberSetting("menu", 100.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
        this.hover = this.add(new NumberSetting("hover", 70.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
        this.toggles = this.add(new NumberSetting("toggles", 100.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
        this.notifications = this.add(new NumberSetting("notifications", 45.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
        this.character = this.add(new NumberSetting("character", 100.0, 0.0, 100.0, 5.0, "zelesta.unit.percent"));
        this.preview = this.add(new ActionSetting("preview", 57660, SoundsModule::playPreviewSounds));
    }

    @Override
    public int icon() {
        return 57771;
    }

    public float volume(UiSounds.Category category) {
        if (!this.isEnabled()) {
            return 0.0F;
        } else {
            NumberSetting numberOption = switch (category) {
                case MENU -> this.menu;
                case HOVER -> this.hover;
                case TOGGLES -> this.toggles;
                case NOTIFICATIONS -> this.notifications;
                case CHARACTER -> this.character;
            };
            return this.master.floatValue() / 100.0F * numberOption.floatValue() / 100.0F;
        }
    }

    private static void playPreviewSounds() {
        UiSounds.play(UiSounds.Sound.TAB);
        UiSounds.play(UiSounds.Sound.TOGGLE_ON);
        UiSounds.play(UiSounds.Sound.NOTIFY);
    }
}
