package zelesta.topka.other.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.gui.UiSounds;
import zelesta.hud.sound.EnableSound;
import zelesta.hud.sound.SoundLibrary;

@Environment(EnvType.CLIENT)
public class GuiSounds {
    private static final EnableSound[] PRERENDERED_SOUNDS = new EnableSound[]{
        EnableSound.CREAM_PRESS,
        EnableSound.CREAM_LAND,
        EnableSound.CREAM_RETURN,
        EnableSound.CREAM_BUBBLE,
        EnableSound.CREAM_TICK,
        EnableSound.CREAM_ON,
        EnableSound.CREAM_OFF,
        EnableSound.CREAM_KEY,
        EnableSound.CREAM_ERASE,
        EnableSound.CREAM_NOTIFY
    };
    private static long lastPlayedMillis = 0L;
    private static UiSounds.Sound sound;

    private static synchronized boolean tryReserve(UiSounds.Sound type, long l) {
        long currentTimeMillis = System.currentTimeMillis();
        if (type == sound && currentTimeMillis - lastPlayedMillis < l) {
            return false;
        } else if (currentTimeMillis - lastPlayedMillis < 32L) {
            return false;
        } else {
            lastPlayedMillis = currentTimeMillis;
            sound = type;
            return true;
        }
    }

    private static void playAtFullVolume(UiSounds.Sound type) {
        playThrottled(type, 1.0F);
    }

    private static void playThrottled(UiSounds.Sound type, float f) {
        if (tryReserve(type, 55L)) {
            UiSounds.play(type, f);
        }
    }

    private static float stepFraction(int i, int i2) {
        return i2 <= 1 ? 0.0F : (float)i / (i2 - 1);
    }

    public static void open() {
        SoundLibrary.prerender(PRERENDERED_SOUNDS);
        UiSounds.play(UiSounds.Sound.CREAM_OPEN);
    }

    public static void close() {
        UiSounds.play(UiSounds.Sound.CREAM_CLOSE);
    }

    public static void editor() {
        UiSounds.play(UiSounds.Sound.HUD_OPEN);
    }

    public static void category(int i, int i2) {
        UiSounds.play(UiSounds.Sound.CREAM_TAB, 0.92F + 0.16F * stepFraction(i, i2));
    }

    public static void theme(int i, int i2) {
        playThrottled(UiSounds.Sound.CREAM_TAB, 0.94F + 0.16F * stepFraction(i, i2));
    }

    public static void expand(boolean flag) {
        playAtFullVolume(flag ? UiSounds.Sound.CREAM_EXPAND : UiSounds.Sound.CREAM_COLLAPSE);
    }

    public static void toggle(boolean flag) {
        playAtFullVolume(flag ? UiSounds.Sound.CREAM_ON : UiSounds.Sound.CREAM_OFF);
    }

    public static void chip(int i, int i2) {
        playThrottled(UiSounds.Sound.CREAM_TAB, 0.95F + 0.15F * stepFraction(i, i2));
    }

    public static void chipMulti(boolean flag) {
        playAtFullVolume(flag ? UiSounds.Sound.CREAM_ON : UiSounds.Sound.CREAM_OFF);
    }

    public static void button() {
        playAtFullVolume(UiSounds.Sound.CREAM_CLICK);
    }

    public static void sliderGrab() {
        UiSounds.play(UiSounds.Sound.CREAM_PRESS, 1.06F);
    }

    public static void sliderTick(float f) {
        UiSounds.play(UiSounds.Sound.CREAM_SLIDER, 0.84F + 0.32F * Math.max(0.0F, Math.min(1.0F, f)));
    }

    public static void sliderRelease() {
        UiSounds.play(UiSounds.Sound.CREAM_COLLAPSE, 1.1F);
    }

    public static void bindStart() {
        playAtFullVolume(UiSounds.Sound.CREAM_PRESS);
    }

    public static void bindSet() {
        playAtFullVolume(UiSounds.Sound.CREAM_CONFIRM);
    }

    public static void bindReset() {
        playAtFullVolume(UiSounds.Sound.CREAM_CANCEL);
    }

    public static void editStart() {
        playAtFullVolume(UiSounds.Sound.CREAM_CLICK);
    }

    public static void editCommit() {
        playAtFullVolume(UiSounds.Sound.CREAM_CONFIRM);
    }

    public static void editCancel() {
        playAtFullVolume(UiSounds.Sound.CREAM_CANCEL);
    }

    public static void type() {
        UiSounds.play(UiSounds.Sound.CREAM_KEY);
    }

    public static void erase() {
        UiSounds.play(UiSounds.Sound.CREAM_ERASE);
    }

    public static void searchClear() {
        playAtFullVolume(UiSounds.Sound.CREAM_CANCEL);
    }

    public static void picker(boolean flag) {
        playAtFullVolume(flag ? UiSounds.Sound.CREAM_EXPAND : UiSounds.Sound.CREAM_COLLAPSE);
    }

    public static void colorTick(float f) {
        UiSounds.play(UiSounds.Sound.CREAM_SLIDER, 0.84F + 0.32F * Math.max(0.0F, Math.min(1.0F, f)));
    }

    public static void scroll() {
        UiSounds.play(UiSounds.Sound.CREAM_SCROLL);
    }
}
