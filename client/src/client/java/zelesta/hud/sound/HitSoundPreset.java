package zelesta.hud.sound;

import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public enum HitSoundPreset {
    HIT_SOFT,
    HIT_PUNCH,
    HIT_METAL,
    HIT_WOOD,
    HIT_GLASS,
    HIT_BELL,
    HIT_PLATE,
    HIT_PLUCK,
    HIT_TICK,
    HIT_DROP,
    SLICE,
    CRIT_ZAP,
    CRIT_PHASER,
    CRIT_GLASS,
    CRIT_HIGH,
    WIN_STEEL,
    WIN_PIZZI,
    WIN_NES,
    WIN_POWER,
    COINS,
    JOIN_CONFIRM,
    DEATH_DOWN,
    ALARM,
    TOTEM_CHIME,
    LEVEL_UP,
    PAGE,
    UI_CLICK,
    UI_HOVER,
    UI_TOGGLE_ON,
    UI_TOGGLE_OFF,
    UI_OPEN,
    UI_CLOSE,
    UI_SELECT,
    UI_SCROLL,
    UI_SLIDER,
    UI_TYPE,
    UI_TAB,
    UI_NOTIFY;

    private static final List<HitSoundPreset> choosable = List.of(values())
        .stream()
        .filter(hitSoundPreset -> !hitSoundPreset.name().startsWith("UI_"))
        .toList();

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Identifier file() {
        return Identifier.of("zelesta", "sounds/" + this.id() + ".ogg");
    }

    public static HitSoundPreset get(String text) {
        for (HitSoundPreset hitSoundPreset : values()) {
            if (hitSoundPreset.id().equals(text)) {
                return hitSoundPreset;
            }
        }

        return null;
    }

    public static List<HitSoundPreset> choosable() {
        return choosable;
    }
}
