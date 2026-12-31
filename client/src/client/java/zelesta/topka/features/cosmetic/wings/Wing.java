package zelesta.topka.features.cosmetic.wings;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.AnimatedStrip;
import zelesta.topka.features.cosmetic.AttachedModel;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class Wing implements Cosmetic {
    public static final List<Wing> ALL = List.of(
        new Wing("baby_dragon_white", "Baby Dragon (White)", WingStyle.DRACONIC),
        new Wing("angel_white", "Angel (White)", WingStyle.ANGELIC),
        new Wing("demon_red", "Demon (Red)", WingStyle.DEMONIC),
        new Wing("demon_black", "Demon (Black)", WingStyle.DEMONIC),
        new Wing("pulse", "Pulse Wings", WingStyle.PULSE),
        new Wing("dark", "Dark Wings", WingStyle.DARK),
        new Wing("ghoul", "Ghoul Wings", WingStyle.GHOUL),
        new Wing("rocker", "Rocker Wings", WingStyle.ROCKER),
        new Wing("wota", "Wota Wings", WingStyle.WOTA),
        new Wing("trident", "Trident Wings", WingStyle.TRIDENT),
        new Wing("easter", "Easter Wings", WingStyle.EASTER),
        new Wing("blue_dragon", "Dragon Wings (Blue)", WingStyle.BLUE_DRAGON),
        new Wing("spider", "Spider Wings", WingStyle.SPIDER),
        new Wing("vulcano", "Vulcano Wings", WingStyle.VULCANO)
    );
    private static final AnimatedStrip WOTA_STRIP = new AnimatedStrip(10, 150L);
    private final String key;
    private final String displayName;
    public final AttachedModel model;

    private Wing(String key2, String displayName, WingStyle wingStyle) {
        this.key = key2;
        this.displayName = displayName;
        String text = "cosmetic/wings/" + wingStyle.geometry;
        this.model = new AttachedModel(
            text + ".geo.json",
            wingStyle.procedural == null ? () -> CosmeticResources.read(text + ".animation.json") : null,
            wingStyle.procedural,
            CosmeticResources.id("textures/cosmetic/wings/" + key2 + ".png"),
            wingStyle == WingStyle.WOTA ? WOTA_STRIP : AnimatedStrip.STATIC,
            wingStyle.scale,
            0.0F,
            wingStyle.offsetY,
            wingStyle.offsetZ,
            0.0F
        );
    }

    @Override
    public String key() {
        return this.key;
    }

    @Override
    public String displayName() {
        return this.displayName;
    }

    @Override
    public CosmeticSlot slot() {
        return CosmeticSlot.WINGS;
    }
}
