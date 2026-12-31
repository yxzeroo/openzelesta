package zelesta.topka.other.screen.clickgui;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ListEditor;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.NumberRangeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.api.settings.impl.VisualModeSetting;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.screen.clickgui.component.BlockItemListComponent;
import zelesta.topka.other.screen.clickgui.component.BooleanComponent;
import zelesta.topka.other.screen.clickgui.component.ButtonComponent;
import zelesta.topka.other.screen.clickgui.component.ColorComponent;
import zelesta.topka.other.screen.clickgui.component.ModeComponent;
import zelesta.topka.other.screen.clickgui.component.NumberRangeComponent;
import zelesta.topka.other.screen.clickgui.component.OptionListComponent;
import zelesta.topka.other.screen.clickgui.component.SettingComponent;
import zelesta.topka.other.screen.clickgui.component.SliderComponent;
import zelesta.topka.other.screen.clickgui.component.StringComponent;
import zelesta.topka.other.screen.clickgui.component.VisualModeComponent;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class SettingsPanel {
    private static final float ROW_GAP = 1.5F;
    private Module module;
    private final List<SettingComponent> components = new ArrayList<>();
    private Box bounds;
    private float scale = 1.0F;
    private float scrollOffset;
    private float scrollTarget;
    private float maxScroll;
    private long openedNanos;

    public Module getModule() {
        return this.module;
    }

    public void open(Module module) {
        if (module != null) {
            this.module = module;
            this.scrollOffset = this.scrollTarget = 0.0F;
            this.openedNanos = System.nanoTime();
            this.components.clear();
            this.components.addAll(createComponents(module));
        }
    }

    public void reset() {
        this.module = null;
        this.components.clear();
        this.scrollOffset = this.scrollTarget = 0.0F;
        this.bounds = null;
    }

    public static List<SettingComponent> createComponents(Module module) {
        List<SettingComponent> settingComponents = new ArrayList<>();

        for (Setting setting : module.getSettings()) {
            if (setting instanceof BooleanSetting booleanSetting) {
                settingComponents.add(new BooleanComponent(booleanSetting));
            } else if (setting instanceof SliderSetting sliderSetting) {
                settingComponents.add(new SliderComponent(sliderSetting));
            } else if (setting instanceof NumberRangeSetting numberRangeSetting) {
                settingComponents.add(new NumberRangeComponent(numberRangeSetting));
            } else if (setting instanceof ModeSetting modeSetting) {
                settingComponents.add(new OptionListComponent(modeSetting));
            } else if (setting instanceof VisualModeSetting visualModeSetting) {
                settingComponents.add(new VisualModeComponent(visualModeSetting));
            } else if (setting instanceof MultiBooleanSetting multiBooleanSetting) {
                settingComponents.add(new ModeComponent(multiBooleanSetting));
            } else if (setting instanceof ColorSetting colorSetting) {
                settingComponents.add(new ColorComponent(colorSetting));
            } else if (setting instanceof BindSetting bindSetting) {
                settingComponents.add(new BindComponent(bindSetting));
            } else if (setting instanceof StringSetting stringSetting) {
                settingComponents.add(new StringComponent(stringSetting));
            } else if (setting instanceof ButtonSetting buttonSetting) {
                settingComponents.add(new ButtonComponent(buttonSetting));
            } else if (setting instanceof ListEditor) {
                settingComponents.add(new BlockItemListComponent(setting));
            }
        }

        return settingComponents;
    }

    public void render(Box bounds, float f, float f2, float f3, float scale, float f5) {
        this.bounds = bounds;
        this.scale = scale;
        if (this.module != null) {
            this.scrollOffset = this.scrollOffset + (this.scrollTarget - this.scrollOffset) * FramePalette.glide(f5);
            if (Math.abs(this.scrollOffset - this.scrollTarget) < 0.05F) {
                this.scrollOffset = this.scrollTarget;
            }

            ScissorUtil.enable(bounds.x() - 4.0F * scale, bounds.y(), bounds.w() + 8.0F * scale, bounds.h());
            boolean flag = bounds.contains(f, f2);
            float f6 = flag ? f : Float.NEGATIVE_INFINITY;
            float f7 = bounds.y() - this.scrollOffset;
            float f8 = (float)(System.nanoTime() - this.openedNanos) / 1000000.0F;
            int i = 0;
            int i2 = 0;

            for (SettingComponent settingComponent : this.components) {
                if (settingComponent.isVisible()) {
                    i2++;
                    float f9 = Math.clamp((f8 - i++ * 22.0F) / 220.0F, 0.0F, 1.0F);
                    float f10 = 1.0F - (1.0F - f9) * (1.0F - f9) * (1.0F - f9);
                    float f11 = settingComponent.render(
                        bounds.x(), f7 + (1.0F - f10) * 6.0F * scale, bounds.w(), f6, f2, f3 * f10, scale, true
                    );
                    f7 += f11 + ROW_GAP * scale;
                }
            }

            ScissorUtil.disable();
            if (i2 == 0) {
                FramePalette.center(
                    Fonts.sf_medium, "No settings", bounds.cx(), bounds.y() + 26.0F * scale, 8.4F * scale, FramePalette.tint(-1962934273, f3)
                );
            }

            float f12 = f7 + this.scrollOffset - bounds.y();
            this.maxScroll = Math.max(0.0F, f12 - bounds.h() + 4.0F * scale);
            this.scrollTarget = Math.min(this.scrollTarget, this.maxScroll);
            Box box = new Box(bounds.x(), bounds.y(), bounds.w() + 3.5F * scale, bounds.h());
            FramePalette.scrollbar(box, f12, this.scrollOffset, this.maxScroll, scale, f3);
        }
    }

    public boolean mouseClicked(float f, float f2, int i) {
        if (this.module != null && this.bounds != null && this.bounds.contains(f, f2)) {
            for (SettingComponent settingComponent : this.components) {
                if (settingComponent.isVisible() && settingComponent.mouseClicked(f, f2, i, this.scale)) {
                    if (i == 0) {
                        for (SettingComponent component : this.components) {
                            if (component != settingComponent) {
                                component.clearKeyboardFocus();
                            }
                        }
                    }

                    return true;
                }
            }

            if (i == 0) {
                this.components.forEach(SettingComponent::clearKeyboardFocus);
            }

            return true;
        } else {
            this.components.forEach(SettingComponent::clearKeyboardFocus);
            return false;
        }
    }

    public boolean mouseDragged(float f, float f2) {
        for (SettingComponent settingComponent : this.components) {
            if (settingComponent.mouseDragged(f, f2, this.scale)) {
                return true;
            }
        }

        return false;
    }

    public void mouseReleased(int i) {
        for (SettingComponent settingComponent : this.components) {
            settingComponent.mouseReleased(i);
        }
    }

    public boolean keyPressed(int i) {
        for (SettingComponent settingComponent : this.components) {
            if (settingComponent.isVisible() && settingComponent.keyPressed(i)) {
                return true;
            }
        }

        return false;
    }

    public boolean charTyped(char c) {
        for (SettingComponent settingComponent : this.components) {
            if (settingComponent.isVisible() && settingComponent.charTyped(c)) {
                return true;
            }
        }

        return false;
    }

    public boolean wantsKeyboard() {
        return this.components.stream().anyMatch(settingComponent -> settingComponent.isVisible() && settingComponent.wantsKeyboard());
    }

    public void clearFocus() {
        this.components.forEach(SettingComponent::clearKeyboardFocus);
        this.mouseReleased(0);
    }

    public boolean scroll(float f, float f2, float f3) {
        if (this.bounds != null && this.bounds.contains(f, f2)) {
            for (SettingComponent settingComponent : this.components) {
                if (settingComponent.isVisible() && settingComponent.mouseScrolled(f, f2, f3)) {
                    return true;
                }
            }

            this.scrollTarget = Math.clamp(this.scrollTarget - f3 * 40.0F * this.scale, 0.0F, this.maxScroll);
            return true;
        } else {
            return false;
        }
    }
}
