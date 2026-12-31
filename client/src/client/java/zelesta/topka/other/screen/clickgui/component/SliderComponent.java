package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class SliderComponent extends SettingComponent {
    private final SliderSetting sliderSetting;
    private final SliderEditor sliderEditor = new SliderEditor();
    static final float HEIGHT = 25.0F;
    static final float TRACK_Y = 18.5F;
    private final Spring highlightSpring = new Spring(0.0, 0.2, 1.0);
    private boolean dragging;
    private float dragFraction;
    private Spring fillSpring;
    private final Spring grabSpring = FramePalette.grabSpring();

    public SliderComponent(SliderSetting sliderSetting) {
        super(sliderSetting);
        this.sliderSetting = sliderSetting;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag2) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.lastHeight = HEIGHT * f4;
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, this.lastHeight);
        float f5 = Math.clamp(this.highlightSpring.setOwner(!hovered && !this.dragging ? 0.0 : 1.0).getFloat(), 0.0F, 1.0F);
        float f6 = this.sliderEditor
            .render(this.sliderSetting.getValue(), this.sliderSetting.increment, lastX + lastWidth, lastY, f, f2, f3, f4, flag2);
        FramePalette.label(
            Fonts.sf_medium,
            this.sliderSetting.getName(),
            lastX,
            lastY + 6.5F * f4,
            8.6F * f4,
            f6 - lastX - 6.0F * f4,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, f5), f3)
        );
        float min = this.sliderSetting.min;
        float max = this.sliderSetting.max;
        float owner = max - min <= 1.0E-4F ? 0.0F : Math.clamp((this.sliderSetting.getValue() - min) / (max - min), 0.0F, 1.0F);
        if (this.fillSpring == null) {
            this.fillSpring = new Spring(owner, 0.32, 1.0);
        }

        if (this.dragging) {
            this.fillSpring.configure(0.08, 1.0).setOwner(this.dragFraction);
        } else {
            this.fillSpring.configure(0.32, 0.86).setOwner(owner);
        }

        float floatValue = this.grabSpring.setOwner(this.dragging ? 1.0 : 0.0).getFloat();
        FramePalette.sliderTrack(
            this.trackX(f4), lastY + TRACK_Y * f4, this.trackWidth(f4), this.fillSpring.getFloat(), f5, floatValue, f4, f3
        );
        return this.lastHeight;
    }

    private float trackX(float f) {
        return this.lastX + 3.5F * f;
    }

    private float trackWidth(float f) {
        return this.lastWidth - 7.0F * f;
    }

    private void dragTo(float f, float f2) {
        float trackX = this.trackX(f2);
        float trackWidth = this.trackWidth(f2);
        if (!(trackWidth <= 0.5F)) {
            float dragFraction = Math.clamp((f - trackX) / trackWidth, 0.0F, 1.0F);
            this.dragFraction = dragFraction;
            float min = this.sliderSetting.min;
            float max = this.sliderSetting.max;
            float f6 = min + (max - min) * dragFraction;
            float increment = this.sliderSetting.increment;
            if (increment > 0.0F) {
                f6 = Math.round((f6 - min) / increment) * increment + min;
            }

            float f7 = Math.clamp(f6, min, max);
            if (f7 != this.sliderSetting.getValue()) {
                this.sliderSetting.set(f7);
                GuiSounds.sliderTick(dragFraction);
            }
        }
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else if (this.sliderEditor.click(f, f2)) {
            return true;
        } else {
            this.finishEditing();
            if (MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight)) {
                this.dragging = true;
                GuiSounds.sliderGrab();
                this.dragTo(f, f3);
                return true;
            } else {
                return false;
            }
        }
    }

    @Override
    public boolean wantsKeyboard() {
        return this.sliderEditor.focused();
    }

    @Override
    public void clearKeyboardFocus() {
        this.finishEditing();
    }

    private void finishEditing() {
        this.sliderEditor.finish(this::applyTypedValue);
    }

    private void applyTypedValue(double boundedInternal) {
        this.sliderSetting
            .setBounded(
                SliderEditor.snap(
                    boundedInternal, this.sliderSetting.min, this.sliderSetting.manualMax(), this.sliderSetting.min, this.sliderSetting.increment
                )
            );
    }

    @Override
    public boolean keyPressed(int i) {
        return this.sliderEditor.keyPressed(i, this::applyTypedValue);
    }

    @Override
    public boolean charTyped(char c) {
        return this.sliderEditor.charTyped(c);
    }

    @Override
    public boolean mouseDragged(float f, float f2, float f3) {
        if (this.dragging) {
            this.dragTo(f, f3);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean mouseReleased(int i) {
        if (i == 0 && this.dragging) {
            this.dragging = false;
            GuiSounds.sliderRelease();
            return true;
        } else {
            return false;
        }
    }
}
