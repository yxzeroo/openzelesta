package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class GroupSetting extends Setting<String> {
    @Getter
    private final List<Setting<?>> children = new ArrayList<>();
    @Getter
    public Animation expandAnimation = new EaseAnimation(300, 1.0);
    public boolean opened = true;

    public GroupSetting(Module module, String name, Setting<?>... settings) {
        super(module, name, "");

        for (Setting setting : settings) {
            setting.setGroupParent(this);
            this.children.add(setting);
            module.getSettings().remove(setting);
        }

        module.getSettings().addAll(this.children);
    }

    public float expandAnim() {
        this.expandAnimation.setDirection(this.opened ? Direction.FORWARDS : Direction.BACKWARDS);
        return this.expandAnimation.getOutput();
    }

    public GroupSetting setVisible(Supplier<Boolean> visible) {
        return (GroupSetting)super.setVisible(visible);
    }

    public GroupSetting onAction(Runnable onAction) {
        return (GroupSetting)super.onAction(onAction);
    }

    public GroupSetting onSetVisible(Runnable onSetVisible) {
        return (GroupSetting)super.onSetVisible(onSetVisible);
    }
}
