package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class StringComponent extends SettingComponent {
    private final StringSetting stringSetting;
    private final Spring focusSpring = new Spring(0.0, 0.2, 1.0);
    private boolean wantsKeyboard;

    public StringComponent(StringSetting stringSetting) {
        super(stringSetting);
        this.stringSetting = stringSetting;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.lastHeight = 18.8F * f4;
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, this.lastHeight);
        float f5 = Math.clamp(this.focusSpring.setOwner(this.wantsKeyboard ? 1.0 : (hovered ? 0.4 : 0.0)).getFloat(), 0.0F, 1.0F);
        float f6 = Math.min(lastWidth * 0.52F, 78.0F * f4);
        float f7 = 12.7F * f4;
        float f8 = lastX + lastWidth - f6;
        float f9 = lastY + (this.lastHeight - f7) / 2.0F;
        float f10 = lastY + this.lastHeight / 2.0F;
        FramePalette.label(
            Fonts.sf_medium,
            this.stringSetting.getName(),
            lastX,
            f10,
            8.6F * f4,
            f8 - lastX - 6.0F * f4,
            FramePalette.tint(!hovered && !this.wantsKeyboard ? -1107296257 : -1, f3)
        );
        FramePalette.card(f8, f9, f6, f7, -1946157056, FramePalette.mix(352321535, 1090519039, f5), f4, f3);
        float f11 = f8 + f6 - 7.0F * f4;
        IconGlyphs.draw("#37", f11, f10, 6.5F * f4, FramePalette.tint(-1962934273, f3));
        String stringSetting = this.stringSetting.getValue();
        float f12 = 8.0F * f4;
        float f13 = f8 + 5.0F * f4;
        float f14 = f11 - 5.0F * f4 - f13;
        if (stringSetting != null && !stringSetting.isEmpty()) {
            Fonts.sf_medium
                .drawFadingTextReverse(
                    stringSetting, f13, FramePalette.capY(Fonts.sf_medium, f10, f12), f14, FramePalette.tint(-1, f3), f12
                );
        } else if (!this.wantsKeyboard) {
            FramePalette.label(Fonts.sf_regular, "Empty", f13, f10, f12, f14, FramePalette.tint(1728053247, f3));
        }

        if (this.wantsKeyboard && System.currentTimeMillis() / 500L % 2L == 0L) {
            float f15 = stringSetting == null ? 0.0F : Fonts.sf_medium.getWidth(stringSetting, f12);
            Draw2D.rect(
                Math.min(f13 + f15 + f4, f11 - 5.0F * f4),
                f10 - 4.0F * f4,
                0.6F * f4,
                8.0F * f4,
                FramePalette.tint(-1, f3),
                0.3F * f4
            );
        }

        return this.lastHeight;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else {
            boolean hovered = MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight);
            if (hovered && !this.wantsKeyboard) {
                GuiSounds.editStart();
            }

            this.wantsKeyboard = hovered;
            return hovered;
        }
    }

    @Override
    public boolean wantsKeyboard() {
        return this.wantsKeyboard;
    }

    @Override
    public void clearKeyboardFocus() {
        this.wantsKeyboard = false;
    }

    @Override
    public boolean keyPressed(int i) {
        if (!this.wantsKeyboard) {
            return false;
        } else if (i != 256 && i != 257 && i != 335) {
            if (i == 259) {
                String stringSetting = this.stringSetting.getValue();
                if (stringSetting != null && !stringSetting.isEmpty()) {
                    this.stringSetting.set(stringSetting.substring(0, stringSetting.length() - 1));
                    GuiSounds.erase();
                }
            }

            return true;
        } else {
            this.wantsKeyboard = false;
            GuiSounds.editCommit();
            return true;
        }
    }

    @Override
    public boolean charTyped(char c) {
        if (!this.wantsKeyboard) {
            return false;
        } else {
            if (c >= ' ' && c != 127) {
                String stringSetting = this.stringSetting.getValue();
                this.stringSetting.set((stringSetting == null ? "" : stringSetting) + c);
                GuiSounds.type();
            }

            return true;
        }
    }
}
