package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class ButtonComponent extends SettingComponent {
    private final ButtonSetting buttonSetting;
    private final Spring hoverSpring = new Spring(0.0, 0.2, 1.0);

    public ButtonComponent(ButtonSetting buttonSetting) {
        super(buttonSetting);
        this.buttonSetting = buttonSetting;
    }

    @Override
    public float render(float lastX, float f, float lastWidth, float f2, float f3, float f4, float f5, boolean flag) {
        this.lastX = lastX;
        this.lastY = f + 1.5F * f5;
        this.lastWidth = lastWidth;
        float lastHeight = 16.0F * f5;
        boolean hovered = MathUtil.isHovered(f2, f3, lastX, this.lastY, lastWidth, lastHeight);
        float f6 = Math.clamp(this.hoverSpring.setOwner(hovered ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        FramePalette.card(lastX, this.lastY, lastWidth, lastHeight, FramePalette.mix(285212671, 536870911, f6), 352321535, f5, f4);
        FramePalette.center(
            Fonts.sf_medium,
            Fonts.sf_medium.fit(this.buttonSetting.getName(), 8.0F * f5, lastWidth - 10.0F * f5),
            lastX + lastWidth / 2.0F,
            this.lastY + lastHeight / 2.0F,
            8.0F * f5,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, f6), f4)
        );
        this.lastHeight = lastHeight;
        return lastHeight + 3.0F * f5;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i == 0 && MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight)) {
            this.buttonSetting.press();
            GuiSounds.button();
            return true;
        } else {
            return false;
        }
    }
}
