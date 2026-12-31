package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Removals",
    desc = "Hides overlays & FX",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Removals extends Module {
    private final MultiBooleanSetting tridentThrowSound = new MultiBooleanSetting(
        this,
        "Elements",
        new BooleanSetting("Hurt cam", true),
        new BooleanSetting("Hand sway", false),
        new BooleanSetting("Nausea", true),
        new BooleanSetting("Portal overlay", true),
        new BooleanSetting("Fire overlay", false),
        new BooleanSetting("In-wall overlay", false),
        new BooleanSetting("Water overlay", false),
        new BooleanSetting("Lava fog", false),
        new BooleanSetting("Blindness and darkness", false),
        new BooleanSetting("Vignette", false),
        new BooleanSetting("Totem pop animation", false),
        new BooleanSetting("All particles", false),
        new BooleanSetting("Break particles", false),
        new BooleanSetting("Weather particles", false),
        new BooleanSetting("Weather", false),
        new BooleanSetting("Explosions", false),
        new BooleanSetting("Glow", true),
        new BooleanSetting("Entity fire", true),
        new BooleanSetting("Entity shadows", false),
        new BooleanSetting("Holograms", false),
        new BooleanSetting("Item frames", false),
        new BooleanSetting("XP bottles", false),
        new BooleanSetting("XP orbs", false),
        new BooleanSetting("View bobbing", true),
        new BooleanSetting("Dynamic FOV", true),
        new BooleanSetting("Camera through blocks", false),
        new BooleanSetting("Scoreboard", false),
        new BooleanSetting("Bossbar", false),
        new BooleanSetting("Experience bar", false),
        new BooleanSetting("Attack indicator", false),
        new BooleanSetting("Wither spawn sound", false),
        new BooleanSetting("Music disc sound", false),
        new BooleanSetting("Trident throw sound", false)
    );

    public static boolean hides(String text) {
        if (Client.get() != null && Client.get().moduleManager() != null) {
            Removals removals = Instance.get(Removals.class);
            return removals != null && removals.isEnabled() && removals.tridentThrowSound.getValue(text);
        } else {
            return false;
        }
    }

    public static boolean mutes(Identifier identifier) {
        return identifier.equals(SoundEvents.ENTITY_WITHER_SPAWN.id()) && hides("Wither spawn sound")
            || identifier.getNamespace().equals("minecraft") && identifier.getPath().startsWith("music_disc.") && hides("Music disc sound")
            || identifier.equals(SoundEvents.ITEM_TRIDENT_THROW.value().id()) && hides("Trident throw sound");
    }
}
