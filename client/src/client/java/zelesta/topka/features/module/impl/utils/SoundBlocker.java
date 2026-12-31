package zelesta.topka.features.module.impl.utils;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.SoundManagerAccessor;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Sound Blocker",
    desc = "Mutes or dampens game sounds",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class SoundBlocker extends Module {
    private final MultiBooleanSetting categories = new MultiBooleanSetting(
        this,
        "Categories",
        BooleanSetting.of("Music", false),
        BooleanSetting.of("Records", false),
        BooleanSetting.of("Weather", false),
        BooleanSetting.of("Blocks", false),
        BooleanSetting.of("Hostile", false),
        BooleanSetting.of("Neutral", false),
        BooleanSetting.of("Players", false),
        BooleanSetting.of("Ambient", false),
        BooleanSetting.of("Voice", false),
        BooleanSetting.of("UI", false)
    );
    private final ModeSetting groupAction = new ModeSetting(this, "Group action", "Mute", "Dampen");
    private final SliderSetting dampenVolume = new SliderSetting(this, "Dampen volume", 0.3F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.groupAction.is("Dampen"));
    private final MultiBooleanSetting bell = new MultiBooleanSetting(
        this,
        "Sound groups",
        BooleanSetting.of("Splash potion", false),
        BooleanSetting.of("Lingering potion", false),
        BooleanSetting.of("XP orb", true),
        BooleanSetting.of("Creeper", false),
        BooleanSetting.of("TNT", false),
        BooleanSetting.of("Explosions", true),
        BooleanSetting.of("Anvil", true),
        BooleanSetting.of("Bell", false),
        BooleanSetting.of("Arrow", false),
        BooleanSetting.of("Ghast", false),
        BooleanSetting.of("Skeleton", false),
        BooleanSetting.of("Portal", true),
        BooleanSetting.of("Ender dragon", false),
        BooleanSetting.of("Wither", false),
        BooleanSetting.of("Phantom", false),
        BooleanSetting.of("Trident", false),
        BooleanSetting.of("Totem", false),
        BooleanSetting.of("Warden", false),
        BooleanSetting.of("Sculk", false),
        BooleanSetting.of("Steps", false),
        BooleanSetting.of("Block break", false),
        BooleanSetting.of("Block place", false),
        BooleanSetting.of("Water & Lava", false),
        BooleanSetting.of("Fire", false),
        BooleanSetting.of("Hit & Swing", false),
        BooleanSetting.of("Doors & Chests", false),
        BooleanSetting.of("Eating & Drinking", false),
        BooleanSetting.of("Thunder & Rain", true),
        BooleanSetting.of("Minecart", false),
        BooleanSetting.of("UI Clicks", false)
    );
    private static final List<String[]> SOUND_GROUPS = List.of(
        new String[]{"Splash potion", "splash_potion"},
        new String[]{"Lingering potion", "lingering_potion"},
        new String[]{"XP orb", "experience_orb", "player.levelup"},
        new String[]{"Creeper", "creeper"},
        new String[]{"TNT", "tnt"},
        new String[]{"Explosions", "explode", "explosion"},
        new String[]{"Anvil", "anvil"},
        new String[]{"Bell", "block.bell"},
        new String[]{"Arrow", "arrow"},
        new String[]{"Ghast", "ghast"},
        new String[]{"Skeleton", "skeleton"},
        new String[]{"Portal", "portal"},
        new String[]{"Ender dragon", "ender_dragon"},
        new String[]{"Wither", "entity.wither."},
        new String[]{"Phantom", "phantom"},
        new String[]{"Trident", "trident"},
        new String[]{"Totem", "totem"},
        new String[]{"Warden", "warden"},
        new String[]{"Sculk", "sculk"},
        new String[]{"Steps", ".step"},
        new String[]{"Block break", ".break"},
        new String[]{"Block place", ".place"},
        new String[]{"Water & Lava", "block.water", "block.lava", ".swim", ".splash", "bucket."},
        new String[]{"Fire", "block.fire", "extinguish_fire", "campfire", "firecharge", "flintandsteel"},
        new String[]{"Hit & Swing", "player.attack", ".hurt"},
        new String[]{"Doors & Chests", "door.", "trapdoor.", "chest.", "barrel.", "shulker_box."},
        new String[]{"Eating & Drinking", "generic.eat", "generic.drink", "burp"},
        new String[]{"Thunder & Rain", "weather.rain", "lightning_bolt"},
        new String[]{"Minecart", "minecart"},
        new String[]{"UI Clicks", "ui.button.click"}
    );
    private static final int SETTINGS_CHECK_INTERVAL_TICKS = 10;
    private int ticksUntilCheck;
    private String lastSettingsSignature = "";

    public static SoundBlocker get() {
        return Client.get() != null && Client.get().moduleManager() != null ? Instance.get(SoundBlocker.class) : null;
    }

    public static boolean shouldMute(SoundInstance soundInstance) {
        SoundBlocker soundBlocker = get();
        return soundBlocker != null && soundBlocker.isEnabled() && soundBlocker.groupAction.is("Mute") && soundBlocker.shouldBlock(soundInstance.getCategory(), soundInstance.getId().getPath());
    }

    public static float scaleVolume(SoundInstance soundInstance, float f) {
        SoundBlocker soundBlocker = get();
        if (!(f <= 0.0F) && soundBlocker != null && soundBlocker.isEnabled() && soundBlocker.shouldBlock(soundInstance.getCategory(), soundInstance.getId().getPath())) {
            return soundBlocker.groupAction.is("Mute") ? 0.0F : f * soundBlocker.dampenVolume.getValue();
        } else {
            return f;
        }
    }

    @Override
    protected void onEnable() {
        super.onEnable();
        this.ticksUntilCheck = 0;
        this.lastSettingsSignature = "";
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        refreshVolumes();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (--this.ticksUntilCheck <= 0) {
            this.ticksUntilCheck = SETTINGS_CHECK_INTERVAL_TICKS;
            String lastSettingsSignature = this.groupAction.getValue()
                + this.dampenVolume.getValue()
                + this.categories.getNames()
                + "/"
                + this.bell.getNames();
            if (!lastSettingsSignature.equals(this.lastSettingsSignature)) {
                this.lastSettingsSignature = lastSettingsSignature;
                refreshVolumes();
            }
        }
    }

    private static void refreshVolumes() {
        ((SoundManagerAccessor)mc.getSoundManager()).getSoundSystem().refreshSoundVolumes(SoundCategory.MASTER);
    }

    private boolean shouldBlock(SoundCategory soundCategory, String text2) {
        return this.isBlockedCategory(soundCategory) || this.isBlockedSoundId(text2);
    }

    private boolean isBlockedCategory(SoundCategory soundCategory) {
        if (soundCategory == null) {
            return false;
        } else {
            return switch (soundCategory) {
                case MUSIC -> this.categories.getValue("Music");
                case RECORDS -> this.categories.getValue("Records");
                case WEATHER -> this.categories.getValue("Weather");
                case BLOCKS -> this.categories.getValue("Blocks");
                case HOSTILE -> this.categories.getValue("Hostile");
                case NEUTRAL -> this.categories.getValue("Neutral");
                case PLAYERS -> this.categories.getValue("Players");
                case AMBIENT -> this.categories.getValue("Ambient");
                case VOICE -> this.categories.getValue("Voice");
                case UI -> this.categories.getValue("UI");
                default -> false;
            };
        }
    }

    private boolean isBlockedSoundId(String text2) {
        if (text2 != null && !text2.isEmpty()) {
            for (String[] strings : SOUND_GROUPS) {
                if (this.bell.getValue(strings[0])) {
                    for (int i = 1; i < strings.length; i++) {
                        if (text2.contains(strings[i])) {
                            return true;
                        }
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }
}
