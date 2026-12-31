package zelesta.hud.gui;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.SoundsModule;
import zelesta.hud.sound.EnableSound;
import zelesta.hud.sound.HitSoundPreset;
import zelesta.hud.sound.SoundLibrary;
import zelesta.topka.features.module.impl.utils.Panic;

@Environment(EnvType.CLIENT)
public final class UiSounds {
    private static final Random RANDOM = new Random();
    private static long lastHoverMillis;
    private static long lastSliderMillis;
    private static long lastScrollMillis;
    private static long lastTypingMillis;

    private UiSounds() {
    }

    public static boolean muted(Category category) {
        return categoryVolume(category) <= 0.001F;
    }

    private static float categoryVolume(Category category) {
        if (Panic.isPanicActive()) {
            return 0.0F;
        } else {
            SoundsModule sounds = HudModules.sounds();
            return sounds == null ? 0.6F : sounds.volume(category);
        }
    }

    public static void play(Sound type) {
        play(type, 1.0F);
    }

    public static void play(Sound type, float f) {
        float categoryVolume2 = categoryVolume(type.category);
        if (!(categoryVolume2 <= 0.001F)) {
            long currentTimeMillis = System.currentTimeMillis();
            if (type == Sound.HOVER) {
                if (currentTimeMillis - lastHoverMillis < 70L) {
                    return;
                }

                lastHoverMillis = currentTimeMillis;
            } else if (type == Sound.SLIDER || type == Sound.CREAM_SLIDER) {
                if (currentTimeMillis - lastSliderMillis < 18L) {
                    return;
                }

                lastSliderMillis = currentTimeMillis;
            } else if (type == Sound.SCROLL || type == Sound.CREAM_SCROLL) {
                if (currentTimeMillis - lastScrollMillis < 55L) {
                    return;
                }

                lastScrollMillis = currentTimeMillis;
            } else if (type.category == Category.CHARACTER) {
                if (currentTimeMillis - lastTypingMillis < 12L) {
                    return;
                }

                lastTypingMillis = currentTimeMillis;
            }

            float f3 = Math.min(1.0F, type.gain * categoryVolume2);
            float f4 = type.basePitch * f * type.pitchVariance(RANDOM);
            SoundLibrary.play(type.id, f3, f4);
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Sound {
        OPEN(Category.MENU, HitSoundPreset.UI_OPEN, 0.72F, 1.0F, 0.02F),
        CLOSE(Category.MENU, HitSoundPreset.UI_CLOSE, 0.7F, 1.0F, 0.02F),
        HUD_OPEN(Category.MENU, HitSoundPreset.UI_OPEN, 0.72F, 1.05F, 0.02F),
        HUD_CLOSE(Category.MENU, HitSoundPreset.UI_CLOSE, 0.7F, 0.96F, 0.02F),
        TAB(Category.MENU, HitSoundPreset.UI_TAB, 0.66F, 1.0F, 0.03F),
        HOVER(Category.HOVER, HitSoundPreset.UI_HOVER, 0.5F, 1.0F, 0.04F),
        CLICK(Category.MENU, HitSoundPreset.UI_CLICK, 0.7F, 1.0F, 0.025F),
        PRESS(Category.MENU, HitSoundPreset.UI_CLICK, 0.64F, 0.95F, 0.025F),
        TOGGLE_ON(Category.TOGGLES, HitSoundPreset.UI_TOGGLE_ON, 0.72F, 1.0F, 0.02F),
        TOGGLE_OFF(Category.TOGGLES, HitSoundPreset.UI_TOGGLE_OFF, 0.72F, 1.0F, 0.02F),
        SLIDER(Category.TOGGLES, HitSoundPreset.UI_SLIDER, 0.52F, 1.0F, 0.015F),
        SEARCH(Category.MENU, HitSoundPreset.UI_SELECT, 0.62F, 1.0F, 0.02F),
        CHARACTER(Category.CHARACTER, HitSoundPreset.UI_TYPE, 0.5F, 1.0F, 0.04F),
        CHARACTER_SPACE(Category.CHARACTER, HitSoundPreset.UI_TYPE, 0.54F, 0.9F, 0.03F),
        CHARACTER_ERASE(Category.CHARACTER, HitSoundPreset.UI_TYPE, 0.48F, 0.86F, 0.03F),
        NOTIFY(Category.NOTIFICATIONS, HitSoundPreset.UI_NOTIFY, 0.7F, 1.0F, 0.0F),
        SCROLL(Category.HOVER, HitSoundPreset.UI_SCROLL, 0.48F, 0.96F, 0.03F),
        EXPAND(Category.MENU, HitSoundPreset.UI_OPEN, 0.56F, 1.12F, 0.02F),
        COLLAPSE(Category.MENU, HitSoundPreset.UI_CLOSE, 0.56F, 0.94F, 0.02F),
        CONFIRM(Category.MENU, HitSoundPreset.UI_SELECT, 0.66F, 1.04F, 0.02F),
        CANCEL(Category.MENU, HitSoundPreset.UI_TOGGLE_OFF, 0.56F, 0.94F, 0.02F),
        CREAM_OPEN(Category.MENU, EnableSound.CREAM_OPEN, 0.62F, 1.0F, 0.01F),
        CREAM_CLOSE(Category.MENU, EnableSound.CREAM_RETURN, 0.58F, 1.0F, 0.01F),
        CREAM_TAB(Category.MENU, EnableSound.CREAM_LAND, 0.62F, 1.0F, 0.02F),
        CREAM_CLICK(Category.MENU, EnableSound.CREAM_PRESS, 0.66F, 1.0F, 0.025F),
        CREAM_PRESS(Category.MENU, EnableSound.CREAM_PRESS, 0.56F, 0.92F, 0.02F),
        CREAM_ON(Category.TOGGLES, EnableSound.CREAM_ON, 0.66F, 1.0F, 0.02F),
        CREAM_OFF(Category.TOGGLES, EnableSound.CREAM_OFF, 0.62F, 1.0F, 0.02F),
        CREAM_SLIDER(Category.TOGGLES, EnableSound.CREAM_TICK, 0.36F, 1.0F, 0.01F),
        CREAM_EXPAND(Category.MENU, EnableSound.CREAM_BUBBLE, 0.52F, 1.0F, 0.02F),
        CREAM_COLLAPSE(Category.MENU, EnableSound.CREAM_LAND, 0.5F, 0.9F, 0.02F),
        CREAM_CONFIRM(Category.MENU, EnableSound.CREAM_NOTIFY, 0.52F, 1.0F, 0.0F),
        CREAM_CANCEL(Category.MENU, EnableSound.CREAM_ERASE, 0.56F, 0.9F, 0.02F),
        CREAM_KEY(Category.CHARACTER, EnableSound.CREAM_KEY, 0.44F, 1.0F, 0.05F),
        CREAM_ERASE(Category.CHARACTER, EnableSound.CREAM_ERASE, 0.42F, 1.0F, 0.04F),
        CREAM_SCROLL(Category.HOVER, EnableSound.CREAM_TICK, 0.22F, 0.94F, 0.03F);

        final Category category;
        final String id;
        final float gain;
        final float basePitch;
        private final float pitchJitter;

        private Sound(Category category, HitSoundPreset hitSoundPreset, float gain, float basePitch, float pitchJitter) {
            this(category, hitSoundPreset.id(), gain, basePitch, pitchJitter);
        }

        private Sound(Category category, EnableSound enableSound, float gain, float basePitch, float pitchJitter) {
            this(category, enableSound.id(), gain, basePitch, pitchJitter);
        }

        private Sound(Category category, String id, float gain, float basePitch, float pitchJitter) {
            this.category = category;
            this.id = id;
            this.gain = gain;
            this.basePitch = basePitch;
            this.pitchJitter = pitchJitter;
        }

        float pitchVariance(Random random) {
            return 1.0F + (random.nextFloat() * 2.0F - 1.0F) * Math.max(this.pitchJitter, 0.03F);
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Category {
        MENU,
        HOVER,
        TOGGLES,
        NOTIFICATIONS,
        CHARACTER;
    }
}
