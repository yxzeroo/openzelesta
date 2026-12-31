package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class BooleanComponent extends SettingComponent {
    private final BooleanSetting booleanSetting;
    private final Spring switchSpring;
    private final Spring hoverSpring = new Spring(0.0, 0.2, 1.0);

    public BooleanComponent(BooleanSetting booleanSetting) {
        super(booleanSetting);
        this.booleanSetting = booleanSetting;
        this.switchSpring = FramePalette.switchSpring(booleanSetting.getValue());
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.lastHeight = 18.8F * f4;
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, this.lastHeight);
        float f5 = Math.clamp(this.hoverSpring.setOwner(hovered ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        float floatValue = this.switchSpring.setOwner(this.booleanSetting.getValue() ? 1.0 : 0.0).getFloat();
        float f6 = lastY + this.lastHeight / 2.0F;
        float f7 = 10.5F * f4;
        FramePalette.checkbox(lastX + lastWidth - f7, f6 - f7 / 2.0F, f7, floatValue, f5, f4, f3);
        FramePalette.label(
            Fonts.sf_medium,
            this.booleanSetting.getName(),
            lastX,
            f6,
            8.6F * f4,
            lastWidth - f7 - 6.0F * f4,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, Math.max(f5, Math.clamp(floatValue, 0.0F, 1.0F))), f3)
        );
        return this.lastHeight;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i == 0 && MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight)) {
            this.booleanSetting.set(!this.booleanSetting.getValue());
            GuiSounds.toggle(this.booleanSetting.getValue());
            return true;
        } else {
            return false;
        }
    }
}
