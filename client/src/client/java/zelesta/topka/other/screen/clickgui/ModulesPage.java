package zelesta.topka.other.screen.clickgui;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.other.config.ConfigManager;
import zelesta.topka.other.screen.clickgui.component.SettingComponent;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ModulesPage extends FramePage {
    private final ModuleGrid grid = new ModuleGrid();
    private Category category = Category.RENDER;
    private String query = "";
    private Module module;
    private Runnable clearSearch;

    @Override
    String title() {
        return "Modules";
    }

    @Override
    boolean sidePanel() {
        return false;
    }

    ModuleGrid grid() {
        return this.grid;
    }

    void scope(Category category, String query, Runnable clearSearch) {
        this.category = category;
        this.query = query;
        this.clearSearch = clearSearch;
    }

    @Override
    void opened() {
        super.opened();
        this.module = null;
        this.grid.reset();
    }

    void configLoaded() {
        this.grid.reset();
        this.module = null;
    }

    @Override
    protected void draw() {
        this.grid.update(this.category, this.query);
        this.grid.render(this.window, this.mouseX, this.mouseY, this.scale, this.alpha, this.module);
        if (this.grid.shown() <= 0 && !this.query.isBlank()) {
            float f = this.window.cx();
            float f2 = this.window.y() + 164.0F * this.scale;
            FramePalette.center(
                Fonts.sf_bold,
                "No module called \"" + Fonts.sf_bold.fit(this.query.strip(), 10.0F * this.scale, 200.0F * this.scale) + "\"",
                f,
                f2,
                10.0F * this.scale,
                FramePalette.tint(-1, this.alpha)
            );
            this.button(
                "clear search",
                new Box(f - 40.0F * this.scale, f2 + 13.0F * this.scale, 80.0F * this.scale, 18.0F * this.scale),
                null,
                "Clear search",
                Type.NORMAL,
                this.clearSearch
            );
        }
    }

    void activateSearchResult() {
        if (!this.query.isBlank()) {
            this.grid.update(this.category, this.query);
            Module module = this.grid.first();
            if (module != null) {
                toggleModule(module);
            }
        }
    }

    private void toggleBinding(Module module) {
        this.module = this.module == module ? null : module;
        if (this.module != null) {
            GuiSounds.bindStart();
        }
    }

    private void finishBinding(int i) {
        this.module.setKey(i);
        this.module = null;
        if (i == -1) {
            GuiSounds.bindReset();
        } else {
            GuiSounds.bindSet();
        }
    }

    private static void toggleModule(Module module) {
        boolean toggled = module.isToggled();
        module.toggle();
        if (toggled != module.isToggled() && MinecraftClient.getInstance().player == null) {
            GuiSounds.toggle(module.isToggled());
        }
    }

    private void reset(Module module) {
        ConfigManager configManager = Client.get().configManager();
        if (configManager.hasModuleDefaults(module)) {
            PopupManager.show("Reset module settings", "Restore the default settings for " + module.getBigName() + "?", "Reset", () -> {
                configManager.resetModuleSettings(module);
                this.grid.refresh(module);
            });
        }
    }

    @Override
    boolean mouseClicked(float mouseX, float mouseY, int i) {
        if (this.module != null && i >= 2) {
            this.finishBinding(i);
            return true;
        } else if (super.mouseClicked(mouseX, mouseY, i)) {
            return true;
        } else {
            ModuleGrid.Row row = this.grid.hit(mouseX, mouseY, this.module);
            List<SettingComponent> openSettings = this.grid.openSettings();
            if (row == null || row.part() != ModuleGrid.Part.SETTINGS) {
                openSettings.forEach(SettingComponent::clearKeyboardFocus);
            }

            if (row == null) {
                return false;
            } else {
                Module module = row.module();
                switch (row.part()) {
                    case SETTINGS:
                        for (SettingComponent settingComponent : this.grid.settingsOf(module)) {
                            if (settingComponent.isVisible() && settingComponent.mouseClicked(mouseX, mouseY, i, this.scale)) {
                                for (SettingComponent openSetting : openSettings) {
                                    if (openSetting != settingComponent) {
                                        openSetting.clearKeyboardFocus();
                                    }
                                }

                                return true;
                            }
                        }

                        return true;
                    case BIND:
                        this.toggleBinding(module);
                        break;
                    case RESET:
                        if (i == 0) {
                            this.reset(module);
                        }
                        break;
                    case EXPAND:
                        if (i <= 1) {
                            this.grid.toggleOpen(module);
                        }
                        break;
                    case TOGGLE:
                        if (i == 2) {
                            this.toggleBinding(module);
                        } else if (i == 1) {
                            this.grid.toggleOpen(module);
                        } else {
                            this.grid.hold(module);
                            toggleModule(module);
                        }
                }

                return true;
            }
        }
    }

    @Override
    boolean mouseDragged(float f, float f2) {
        if (super.mouseDragged(f, f2)) {
            return true;
        } else {
            for (SettingComponent openSetting : this.grid.openSettings()) {
                if (openSetting.mouseDragged(f, f2, this.scale)) {
                    return true;
                }
            }

            return false;
        }
    }

    @Override
    void mouseReleased(int i) {
        super.mouseReleased(i);
        this.grid.hold(null);

        for (SettingComponent openSetting : this.grid.openSettings()) {
            openSetting.mouseReleased(i);
        }
    }

    @Override
    boolean scroll(float f, float f2, float f3) {
        for (SettingComponent openSetting : this.grid.openSettings()) {
            if (openSetting.isVisible() && openSetting.mouseScrolled(f, f2, f3)) {
                return true;
            }
        }

        return this.grid.scroll(f3);
    }

    @Override
    void blur() {
        super.blur();

        for (SettingComponent openSetting : this.grid.openSettings()) {
            openSetting.clearKeyboardFocus();
        }
    }

    boolean binding() {
        return this.module != null;
    }

    void cancelBinding() {
        this.module = null;
    }

    private SettingComponent typingSetting() {
        for (SettingComponent openSetting : this.grid.openSettings()) {
            if (openSetting.isVisible() && openSetting.wantsKeyboard()) {
                return openSetting;
            }
        }

        return null;
    }

    @Override
    boolean wantsKeyboard() {
        return this.module != null || this.typingSetting() != null || super.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (this.module == null) {
            SettingComponent settingComponent = this.typingSetting();
            return settingComponent != null ? settingComponent.keyPressed(i) : super.keyPressed(i);
        } else {
            this.finishBinding(i != 256 && i != 259 && i != 261 ? i : -1);
            return true;
        }
    }

    @Override
    boolean charTyped(CharInput charInput) {
        if (this.module != null) {
            return true;
        } else {
            SettingComponent settingComponent = this.typingSetting();
            return settingComponent == null ? super.charTyped(charInput) : charInput.isValidChar() && settingComponent.charTyped(charInput.asString().charAt(0));
        }
    }
}
