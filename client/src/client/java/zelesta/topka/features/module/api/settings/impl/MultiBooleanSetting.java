package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class MultiBooleanSetting extends Setting<Map<String, BooleanSetting>> {
    private final Map<String, BooleanSetting> settingsByName = new LinkedHashMap<>();
    @Getter
    public Animation animation = new Animation();
    @Getter
    public zelesta.topka.other.utils.animation.satoshi.Animation expandAnimation = new EaseAnimation(300, 1.0);
    public boolean opened = true;

    public float expandAnim() {
        this.expandAnimation.setDirection(this.opened ? Direction.FORWARDS : Direction.BACKWARDS);
        return this.expandAnimation.getOutput();
    }

    public MultiBooleanSetting(Module module, String name, BooleanSetting... booleanSettings) {
        super(module, name, new LinkedHashMap<>());

        for (BooleanSetting booleanSetting : booleanSettings) {
            this.getValue().put(booleanSetting.getName().toLowerCase(), booleanSetting);
            this.settingsByName.put(booleanSetting.getName().toLowerCase(), booleanSetting);
        }
    }

    public BooleanSetting get(String text) {
        return this.settingsByName.get(text.toLowerCase());
    }

    public boolean getValue(String text) {
        BooleanSetting booleanSetting = this.get(text);
        return booleanSetting != null && booleanSetting.getValue() && this.getVisible().get();
    }

    public Collection<BooleanSetting> getValues() {
        return this.getValue().values();
    }

    public MultiBooleanSetting setVisible(Supplier<Boolean> visible) {
        return (MultiBooleanSetting)super.setVisible(visible);
    }

    public MultiBooleanSetting onAction(Runnable onAction) {
        return (MultiBooleanSetting)super.onAction(onAction);
    }

    public MultiBooleanSetting onSetVisible(Runnable onSetVisible) {
        return (MultiBooleanSetting)super.onSetVisible(onSetVisible);
    }

    public String getNames() {
        List<CharSequence> charSequences = new ArrayList<>();

        for (BooleanSetting booleanSetting : this.getValues()) {
            if (booleanSetting.getValue()) {
                charSequences.add(booleanSetting.getName());
            }
        }

        return String.join(", ", charSequences);
    }

    public boolean isAnyTrue() {
        for (BooleanSetting booleanSetting : this.settingsByName.values()) {
            if (booleanSetting.getValue()) {
                return true;
            }
        }

        return false;
    }
}
