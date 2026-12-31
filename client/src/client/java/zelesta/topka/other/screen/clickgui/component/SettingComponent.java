package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public abstract class SettingComponent {
    protected static final float ROW = 18.8F;
    protected static final float LABEL_ROW = 12.0F;
    protected final Setting<?> setting;
    protected float lastX;
    protected float lastY;
    protected float lastWidth;
    protected float lastHeight;

    public SettingComponent(Setting<?> setting) {
        this.setting = setting;
    }

    public Setting<?> getSetting() {
        return this.setting;
    }

    public boolean isVisible() {
        return this.setting != null && (this.setting.getVisible() == null || this.setting.getVisible().get());
    }

    public abstract float render(float f, float f2, float f3, float f4, float f5, float f6, float f7, boolean flag);

    public abstract boolean mouseClicked(float f, float f2, int i, float f3);

    public boolean mouseReleased(int i) {
        return false;
    }

    public boolean mouseDragged(float f, float f2, float f3) {
        return false;
    }

    public boolean mouseScrolled(float f, float f2, float f3) {
        return false;
    }

    public boolean keyPressed(int i) {
        return false;
    }

    public boolean charTyped(char c) {
        return false;
    }

    public boolean wantsKeyboard() {
        return false;
    }

    public void clearKeyboardFocus() {
    }

    public boolean isExpanded() {
        return false;
    }

    public float currentHeight(float f) {
        return this.lastHeight;
    }
}
