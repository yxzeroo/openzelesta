package zelesta.hud.module.impl;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;
import zelesta.hud.hud.HudLayouts;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.notify.Notifications;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class HudSettingsModule extends HudModule {
    private final ChoiceSetting<Style> style;
    private final BooleanSetting snap;
    private final BooleanSetting grid;
    private final NumberSetting gridSize;
    private final BooleanSetting hideDebug;
    private final BooleanSetting animations;
    private final BooleanSetting glint;

    public HudSettingsModule() {
        super("hud", HudCategory.HUD, true, 348);
        this.section("style", 57821);
        this.style = this.add(new ChoiceSetting<>("style", Style.CLASSIC));
        this.style.alias("TINT_GLASS", "LIQUID_GLASS");
        this.section("editor", 57633);
        this.snap = this.add(new BooleanSetting("snap", true));
        this.grid = this.add(new BooleanSetting("grid", false));
        this.gridSize = this.add(new NumberSetting("grid_size", 8.0, 4.0, 32.0, 1.0, "zelesta.unit.pixels"));
        this.section("layouts", 57793);
        this.add(new ActionSetting("layout_classic", 57793, () -> this.applyLayout(HudLayouts.Type.CLASSIC)));
        this.add(new ActionSetting("layout_minimal", 57793, () -> this.applyLayout(HudLayouts.Type.MINIMAL)));
        this.add(new ActionSetting("layout_focus", 57793, () -> this.applyLayout(HudLayouts.Type.FOCUS)));
        this.add(new ActionSetting("reset_layout", 57672, () -> {
            HudLayouts.resetPlacements();
            Notifications.show(Notifications.Kind.NEUTRAL, this.name(), I18n.translate("zelesta.hud.editor.reset_done"));
        }));
        this.section("behavior", 57530);
        this.hideDebug = this.add(new BooleanSetting("hide_debug", true));
        this.animations = this.add(new BooleanSetting("animations", true));
        this.glint = this.add(new BooleanSetting("glint", true));
    }

    private void applyLayout(HudLayouts.Type type) {
        HudLayouts.apply(type);
        Notifications.show(Notifications.Kind.SUCCESS, I18n.translate("zelesta.hud.layout." + type.name().toLowerCase(Locale.ROOT)), I18n.translate("zelesta.hud.editor.layout_applied"));
    }

    @Override
    public int icon() {
        return 57793;
    }

    @Override
    public boolean isAlwaysOn() {
        return true;
    }

    public Style style() {
        return this.style.get();
    }

    public void setStyle(Style style) {
        this.style.setter(style);
    }

    public boolean snap() {
        return this.snap.isOn();
    }

    public void setSnap(boolean snap) {
        this.snap.setter(snap);
    }

    public boolean grid() {
        return this.grid.isOn();
    }

    public void setGrid(boolean grid) {
        this.grid.setter(grid);
    }

    public int gridSize() {
        return this.gridSize.intValue();
    }

    public boolean hideWithDebug() {
        return this.hideDebug.isOn();
    }

    public boolean animations() {
        return this.animations.isOn();
    }

    public boolean glint() {
        return this.glint.isOn();
    }

    public void setGlint(boolean glint) {
        this.glint.setter(glint);
    }

    @Environment(EnvType.CLIENT)
    public static enum Style {
        CLASSIC,
        LIQUID_GLASS;
    }
}
