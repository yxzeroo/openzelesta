package zelesta.topka.other.screen.clickgui.component;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.KeyName;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class BindComponent extends SettingComponent {
    private final BindSetting bindSetting;
    private final Spring highlightSpring = new Spring(0.0, 0.2, 1.0);
    private boolean wantsKeyboard;

    public BindComponent(BindSetting bindSetting) {
        super(bindSetting);
        this.bindSetting = bindSetting;
    }

    @Override
    public boolean wantsKeyboard() {
        return this.wantsKeyboard;
    }

    public static String formatKey(int i) {
        return i == -1 ? "None" : KeyName.keyName(i);
    }

    public static String shortKey(int i) {
        if (i == -1) {
            return "";
        }

        String formatKey2 = formatKey(i);
        switch (formatKey2) {
            case "INSERT":
                return "Ins";
            case "LSHIFT":
                return "LSh";
            case "LSUPER":
                return "LSup";
            case "MOUSE3":
            case "MOUSEMIDDLE":
                return "MMB";
            case "PAGEUP":
                return "PgUp";
            case "RSHIFT":
                return "RSh";
            case "RSUPER":
                return "RSup";
            case "KPSUBTRACT":
                return "N-";
            case "RCONTROL":
                return "RCtl";
            case "BACKSPACE":
                return "Bksp";
            case "LALT":
                return "LAlt";
            case "RALT":
                return "RAlt";
            case "ENTER":
                return "Ret";
            case "KPADD":
                return "N+";
            case "SPACE":
                return "Spc";
            case "KPENTER":
                return "NRet";
            case "KPEQUAL":
                return "N=";
            case "CAPSLOCK":
                return "Caps";
            case "LCONTROL":
                return "LCtl";
            case "KPMULTIPLY":
                return "N*";
            case "PAGEDOWN":
                return "PgDn";
            case "KPDECIMAL":
                return "N.";
            case "KPDIVIDE":
                return "N/";
            case "DELETE":
                return "Del";
            case "ESCAPE":
                return "Esc";
        }

        return formatKey2.replace("NUMPAD", "N").replaceFirst("^MOUSE", "M");
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.lastHeight = 18.8F * f4;
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, this.lastHeight);
        float f5 = Math.clamp(this.highlightSpring.setOwner(!hovered && !this.wantsKeyboard ? 0.0 : 1.0).getFloat(), 0.0F, 1.0F);
        String shortKey2 = shortKey(this.bindSetting.getValue());
        float f6 = FramePalette.keycapWidth(this.wantsKeyboard ? "..." : shortKey2, f4);
        float f7 = 10.7F * f4;
        float f8 = lastY + this.lastHeight / 2.0F;
        FramePalette.keycap(this, lastX + lastWidth - f6, f8 - f7 / 2.0F, f6, f7, shortKey2, f5, this.wantsKeyboard, f4, f3);
        String text2 = this.wantsKeyboard ? "Press a key, Esc clears" : this.bindSetting.getName();
        FramePalette.label(
            Fonts.sf_medium,
            text2,
            lastX,
            f8,
            8.6F * f4,
            lastWidth - f6 - 6.0F * f4,
            FramePalette.tint(this.wantsKeyboard ? -1962934273 : FramePalette.mix(-1107296257, -1, f5), f3)
        );
        return this.lastHeight;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (this.wantsKeyboard && i != 0 && i != 1) {
            this.bindSetting.set(i);
            this.wantsKeyboard = false;
            GuiSounds.bindSet();
            return true;
        } else if (MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, this.lastHeight)) {
            this.wantsKeyboard = !this.wantsKeyboard;
            if (this.wantsKeyboard) {
                GuiSounds.bindStart();
            }

            return true;
        } else {
            this.wantsKeyboard = false;
            return false;
        }
    }

    @Override
    public boolean keyPressed(int i) {
        if (!this.wantsKeyboard) {
            return false;
        } else {
            if (i != 256 && i != 261 && i != 259) {
                this.bindSetting.set(i);
                GuiSounds.bindSet();
            } else {
                this.bindSetting.set(-1);
                GuiSounds.bindReset();
            }

            this.wantsKeyboard = false;
            return true;
        }
    }

    @Override
    public void clearKeyboardFocus() {
        this.wantsKeyboard = false;
    }
}
