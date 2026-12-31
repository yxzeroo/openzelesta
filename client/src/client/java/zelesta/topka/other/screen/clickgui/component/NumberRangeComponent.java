package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.NumberRangeSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class NumberRangeComponent extends SettingComponent {
    private final NumberRangeSetting numberRangeSetting;
    private final SliderEditor sliderEditor = new SliderEditor();
    private final SliderEditor maxEditor = new SliderEditor();
    private final Spring minGrabSpring = FramePalette.grabSpring();
    private final Spring maxGrab = FramePalette.grabSpring();
    private boolean dragging;
    private boolean draggingMin;

    public NumberRangeComponent(NumberRangeSetting numberRangeSetting) {
        super(numberRangeSetting);
        this.numberRangeSetting = numberRangeSetting;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag3) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.lastHeight = 25.0F * f4;
        boolean flag4 = this.dragging || MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, this.lastHeight);
        float f5 = this.maxEditor
            .render(
                this.numberRangeSetting.getSelectedMax(),
                this.numberRangeSetting.increment,
                lastX + lastWidth,
                lastY,
                f,
                f2,
                f3,
                f4,
                flag3
            );
        float f6 = this.sliderEditor
            .render(
                this.numberRangeSetting.getSelectedMin(),
                this.numberRangeSetting.increment,
                f5 - 7.5F * f4,
                lastY,
                f,
                f2,
                f3,
                f4,
                flag3
            );
        int i = FramePalette.tint(-1962934273, f3);
        Draw2D.rect(f5 - 5.0F * f4, lastY + 6.2F * f4, 2.4F * f4, 0.6F * f4, i);
        FramePalette.label(
            Fonts.sf_medium,
            this.numberRangeSetting.getName(),
            lastX,
            lastY + 6.5F * f4,
            8.6F * f4,
            f6 - lastX - 6.0F * f4,
            FramePalette.tint(flag4 ? -1 : -1107296257, f3)
        );
        float f7 = lastY + 18.5F * f4;
        float f8 = 2.4F * f4;
        float f9 = this.valueX(this.numberRangeSetting.getSelectedMin(), f4);
        float f10 = this.valueX(this.numberRangeSetting.getSelectedMax(), f4);
        Draw2D.rect(lastX, f7 - f8 / 2.0F, lastWidth, f8, FramePalette.tint(385875967, f3), f8 / 2.0F);
        if (f10 > f9) {
            FramePalette.accentFill(f9, f7 - f8 / 2.0F, f10 - f9, f8, 1.0F, f8 / 2.0F, f3);
        }

        float f11 = flag4 ? 1.0F : 0.0F;
        float floatValue = this.minGrabSpring.setOwner(this.dragging && this.draggingMin ? 1.0 : 0.0).getFloat();
        float floatValue2 = this.maxGrab.setOwner(this.dragging && !this.draggingMin ? 1.0 : 0.0).getFloat();
        FramePalette.sliderKnob(f9, f7, f11, floatValue, f4, f3);
        if (f10 != f9) {
            FramePalette.sliderKnob(f10, f7, f11, floatValue2, f4, f3);
        }

        return this.lastHeight;
    }

    private float valueX(float f, float f2) {
        return this.lastX + 3.5F * f2 + this.trackWidth(f2) * this.fraction(f);
    }

    private float fraction(float f) {
        float f2 = this.numberRangeSetting.max - this.numberRangeSetting.min;
        return f2 > 0.0F ? Math.clamp((f - this.numberRangeSetting.min) / f2, 0.0F, 1.0F) : 0.0F;
    }

    private float trackWidth(float f) {
        return Math.max(1.0F, this.lastWidth - 7.0F * f);
    }

    private void dragTo(float f, float f2) {
        float f3 = Math.clamp((f - this.lastX - 3.5F * f2) / this.trackWidth(f2), 0.0F, 1.0F);
        float f4 = this.numberRangeSetting.min + (this.numberRangeSetting.max - this.numberRangeSetting.min) * f3;
        float increment = this.numberRangeSetting.increment;
        if (increment > 0.0F) {
            f4 = this.numberRangeSetting.min + Math.round((f4 - this.numberRangeSetting.min) / increment) * increment;
        }

        float selectedMin = this.numberRangeSetting.getSelectedMin();
        float selectedMax = this.numberRangeSetting.getSelectedMax();
        float f5 = this.draggingMin ? Math.clamp(f4, this.numberRangeSetting.min, selectedMax) : Math.clamp(f4, selectedMin, this.numberRangeSetting.max);
        if (f5 != (this.draggingMin ? selectedMin : selectedMax)) {
            this.numberRangeSetting.set(this.draggingMin ? f5 : selectedMin, this.draggingMin ? selectedMax : f5);
            GuiSounds.sliderTick(f3);
        }
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0 || !MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight)) {
            return false;
        } else if (this.sliderEditor.click(f, f2)) {
            this.maxEditor.finish(this::applyTypedMax);
            return true;
        } else if (this.maxEditor.click(f, f2)) {
            this.sliderEditor.finish(this::applyTypedMin);
            return true;
        } else {
            this.clearKeyboardFocus();
            float f4 = this.valueX(this.numberRangeSetting.getSelectedMin(), f3);
            float f5 = this.valueX(this.numberRangeSetting.getSelectedMax(), f3);
            this.draggingMin = f <= (f4 + f5) / 2.0F;
            this.dragging = true;
            GuiSounds.sliderGrab();
            this.dragTo(f, f3);
            return true;
        }
    }

    @Override
    public boolean wantsKeyboard() {
        return this.sliderEditor.focused() || this.maxEditor.focused();
    }

    @Override
    public void clearKeyboardFocus() {
        this.sliderEditor.finish(this::applyTypedMin);
        this.maxEditor.finish(this::applyTypedMax);
    }

    private void applyTypedMin(double d) {
        this.numberRangeSetting
            .set(
                SliderEditor.snap(
                    d,
                    this.numberRangeSetting.min,
                    this.numberRangeSetting.getSelectedMax(),
                    this.numberRangeSetting.min,
                    this.numberRangeSetting.increment
                ),
                this.numberRangeSetting.getSelectedMax()
            );
    }

    private void applyTypedMax(double d) {
        this.numberRangeSetting
            .set(
                this.numberRangeSetting.getSelectedMin(),
                SliderEditor.snap(
                    d,
                    this.numberRangeSetting.getSelectedMin(),
                    this.numberRangeSetting.max,
                    this.numberRangeSetting.min,
                    this.numberRangeSetting.increment
                )
            );
    }

    @Override
    public boolean keyPressed(int i) {
        return this.sliderEditor.keyPressed(i, this::applyTypedMin) || this.maxEditor.keyPressed(i, this::applyTypedMax);
    }

    @Override
    public boolean charTyped(char c) {
        return this.sliderEditor.charTyped(c) || this.maxEditor.charTyped(c);
    }

    @Override
    public boolean mouseDragged(float f, float f2, float f3) {
        if (!this.dragging) {
            return false;
        } else {
            this.dragTo(f, f3);
            return true;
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
