package zelesta.topka.features.module.api.settings;

import java.util.function.Supplier;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.GroupSetting;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@Getter
public class Setting<Value> implements Hideable, IMinecraft {
    private Runnable onAction;
    private Runnable onSetVisible;
    private Value value;
    public final String name;
    private Supplier<Boolean> visible = () -> true;
    private Module parent;
    private GroupSetting groupParent;
    private final Animation animation = new Animation();
    private final zelesta.topka.other.utils.animation.satoshi.Animation animation1 = new EaseAnimation(300, 1.0);

    public void setGroupParent(GroupSetting groupParent) {
        this.groupParent = groupParent;
    }

    public Setting(String name, Value value2) {
        this.name = name;
        this.value = value2;
    }

    public Setting(Module parent, String name, Value value2) {
        this.parent = parent;
        this.name = name;
        this.value = value2;
        parent.getSettings().add(this);
    }

    public Setting<?> set(Value value2) {
        this.value = value2;
        if (this.onAction != null) {
            this.onAction.run();
        }

        return this;
    }

    @Override
    public Setting<?> setVisible(Supplier<Boolean> visible) {
        this.visible = visible;
        if (this.onSetVisible != null) {
            this.onSetVisible.run();
        }

        return this;
    }

    public Setting<?> onAction(Runnable onAction) {
        this.onAction = onAction;
        return this;
    }

    public Setting<?> onSetVisible(Runnable onSetVisible) {
        this.onSetVisible = onSetVisible;
        return this;
    }
}
