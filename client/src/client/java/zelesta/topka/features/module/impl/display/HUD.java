package zelesta.topka.features.module.impl.display;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.HudSettingsModule;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.DelimiterSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "HUD",
    desc = "HUD editor & toggles",
    category = Category.RENDER,
    key = -1,
    autoEnabled = true,
    allowDisable = false
)
@Environment(EnvType.CLIENT)
public class HUD extends Module {
    private final ModeSetting style = new ModeSetting(this, "Style", "Classic", "Tint Glass").alias("Liquid Glass", "Tint Glass");
    private String lastStyle;
    private final BooleanSetting hudGlint = new BooleanSetting(this, "HUD Glint", true);
    private Boolean booleanValue;
    private final DelimiterSetting elements = new DelimiterSetting(this, "Elements");
    private final Map<BooleanSetting, String> elementIds = new LinkedHashMap<>();
    private final Map<BooleanSetting, Boolean> lastToggleStates = new LinkedHashMap<>();

    public static HUD get() {
        return Instance.get(HUD.class);
    }

    public HUD() {
        this.addElementToggle("Watermark", "watermark");
        this.addElementToggle("Hotbar", "hotbar");
        this.addElementToggle("Keybinds", "keybinds");
        this.addElementToggle("Target HUD", "target_hud");
        this.addElementToggle("Potions", "potions");
        this.addElementToggle("Cooldowns", "cooldowns");
        this.addElementToggle("Armor", "armor");
        this.addElementToggle("Inventory", "inventory");
        this.addElementToggle("Coordinates", "coordinates");
        this.addElementToggle("Speed", "speed");
        this.addElementToggle("Music", "music");
        this.addElementToggle("Lyrics", "lyrics");
        this.addElementToggle("Notifications", "notifications");
        this.addElementToggle("Staff list", "staff");
        this.addElementToggle("Scoreboard", "scoreboard");
    }

    private void addElementToggle(String text, String text2) {
        this.elementIds.put(new BooleanSetting(this, text, true), text2);
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.syncStyle();
        this.syncGlint();

        for (Entry<BooleanSetting, String> entry : this.elementIds.entrySet()) {
            this.syncElement(entry.getKey(), entry.getValue());
        }
    }

    private void syncStyle() {
        HudSettingsModule hud = HudModules.hud();
        if (hud != null) {
            String string = styleName(hud.style());
            if (this.lastStyle == null) {
                this.style.set(string);
            } else if (!this.style.getValue().equals(this.lastStyle)) {
                hud.setStyle(styleByName(this.style.getValue()));
            } else if (!string.equals(this.lastStyle)) {
                this.style.set(string);
            }

            this.lastStyle = this.style.getValue();
        }
    }

    private static String styleName(HudSettingsModule.Style style) {
        return style == HudSettingsModule.Style.LIQUID_GLASS ? "Tint Glass" : "Classic";
    }

    private static HudSettingsModule.Style styleByName(String text) {
        return "Tint Glass".equals(text) ? HudSettingsModule.Style.LIQUID_GLASS : HudSettingsModule.Style.CLASSIC;
    }

    private void syncGlint() {
        if (HudModules.hud() != null) {
            boolean glint = HudModules.hud().glint();
            if (this.booleanValue == null) {
                this.hudGlint.set(glint);
            } else if (this.hudGlint.rawValue() != this.booleanValue) {
                HudModules.hud().setGlint(this.hudGlint.rawValue());
            } else if (glint != this.booleanValue) {
                this.hudGlint.set(glint);
            }

            this.booleanValue = this.hudGlint.rawValue();
        }
    }

    private void syncElement(BooleanSetting booleanSetting, String text) {
        HudModule hudModule = HudModules.byId(text);
        if (hudModule != null) {
            boolean rawValue = booleanSetting.rawValue();
            Boolean lastToggleState = this.lastToggleStates.get(booleanSetting);
            if (lastToggleState == null) {
                booleanSetting.set(hudModule.isEnabled());
            } else if (rawValue != lastToggleState) {
                hudModule.setState(rawValue);
            } else if (hudModule.isEnabled() != lastToggleState) {
                booleanSetting.set(hudModule.isEnabled());
            }

            this.lastToggleStates.put(booleanSetting, booleanSetting.rawValue());
        }
    }
}
