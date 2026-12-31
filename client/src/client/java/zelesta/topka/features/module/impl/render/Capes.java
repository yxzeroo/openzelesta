package zelesta.topka.features.module.impl.render;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import zelesta.topka.features.cosmetic.cape.CustomCape;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Capes",
    category = Category.RENDER,
    desc = "Switchable client capes"
)
@Environment(EnvType.CLIENT)
public class Capes extends Module {
    private static final String CUSTOM_CAPE = "Custom Cape";
    private static final String CAPE_TEXTURE_DIR = "textures/cosmetic/capes/mojang/";
    private static final Map<String, Identifier> CAPES = new LinkedHashMap<>();
    private final ModeSetting cape = new ModeSetting(this, "Cape", getCapeNames());
    private final BooleanSetting applyToFriends = new BooleanSetting(this, "Apply to friends", true);
    private final SliderSetting gravity = new SliderSetting(this, "Gravity", 2.0F, 2.0F, 10.0F, 0.5F);
    private final StringSetting fileUrl = new StringSetting(this, "File / URL", "").setVisible(() -> this.cape.is(CUSTOM_CAPE));
    private final ButtonSetting loadReload = new ButtonSetting(this, "Load / Reload", () -> CustomCape.load(this.fileUrl.getValue()))
        .setVisible(() -> this.cape.is(CUSTOM_CAPE));
    private final ButtonSetting openFolder = new ButtonSetting(this, "Open Folder", CustomCape::openFolder)
        .setVisible(() -> this.cape.is(CUSTOM_CAPE));

    public static Capes get() {
        return Instance.get(Capes.class);
    }

    private static void registerCape(String text, String text2) {
        CAPES.put(text, Identifier.of("zelesta", CAPE_TEXTURE_DIR + text2 + ".png"));
    }

    private static String[] getCapeNames() {
        String[] strings = CAPES.keySet().toArray(new String[CAPES.size() + 1]);
        strings[CAPES.size()] = CUSTOM_CAPE;
        return strings;
    }

    public Identifier capeFor(boolean flag, boolean flag2) {
        if (this.isEnabled() && (flag || flag2 && this.applyToFriends.getValue())) {
            return this.cape.is(CUSTOM_CAPE)
                ? CustomCape.texture(this.fileUrl.getValue())
                : CAPES.getOrDefault(this.cape.getValue(), CAPES.get("Client White"));
        } else {
            return null;
        }
    }

    public Identifier animatedCape() {
        return this.capeFor(true, false);
    }

    public float weight() {
        return this.gravity.getValue() / 2.0F;
    }

    @Override
    protected void onDisable() {
        CustomCape.release();
        super.onDisable();
    }

    static {
        CAPES.put("Client White", Identifier.of("zelesta", "textures/cosmetic/capes/client_white.png"));
        CAPES.put("Client Black", Identifier.of("zelesta", "textures/cosmetic/capes/client_black.png"));
        registerCape("15th Anniversary", "15th_anniversary");
        registerCape("Bacon", "bacon");
        registerCape("Birthday", "birthday");
        registerCape("Cherry Blossom", "cherry_blossom");
        registerCape("Cobalt", "cobalt");
        registerCape("Common", "common");
        registerCape("Danny Bstyle", "danny_bstyle");
        registerCape("Followers", "followers");
        registerCape("Home", "home");
        registerCape("MCC 15th", "mcc_15th_years");
        registerCape("Menace", "menace");
        registerCape("Migrator", "migrator");
        registerCape("Millionth Customer", "millionth_customer");
        registerCape("Minecon 2011", "minecon_2011");
        registerCape("Minecon 2012", "minecon_2012");
        registerCape("Minecon 2013", "minecon_2013");
        registerCape("Minecon 2014", "minecon_2014");
        registerCape("Minecon 2015", "minecon_2015");
        registerCape("Minecon 2016", "minecon_2016");
        registerCape("Minecon 2017", "minecon_2017");
        registerCape("Minecon 2018", "minecon_2018");
        registerCape("Minecon 2019", "minecon_2019");
        registerCape("Experience", "minecraft_experience");
        registerCape("Mojang", "mojang");
        registerCape("Mojang Old", "mojang_old");
        registerCape("Mojang Studios", "mojang_studios");
        registerCape("Mojira Moderator", "mojira_moderator");
        registerCape("New Year 2010", "new_years_2010");
        registerCape("New Year 2011", "new_years_2011");
        registerCape("Office", "office");
        registerCape("Pancake", "pancake");
        registerCape("Prismarine", "prismarine");
        registerCape("Purple Heart", "purple_heart");
        registerCape("Realms New", "realms_new");
        registerCape("Realms Old", "realms_old");
        registerCape("Scrolls", "scrolls");
        registerCape("Snowman", "snowman");
        registerCape("Spade", "spade");
        registerCape("Test", "test");
        registerCape("Translator", "translator");
        registerCape("Turtle", "turtle");
        registerCape("Valentine", "valentine");
        registerCape("Vanilla", "vanilla");
        registerCape("Yearn", "yearn");
    }
}
