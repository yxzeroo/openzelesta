package zelesta.topka.features.module.api;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.apache.commons.lang3.NotImplementedException;
import zelesta.engine.Client;
import zelesta.hud.gui.UiSounds;
import zelesta.hud.module.impl.hud.NotificationsHudModule;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.features.module.impl.utils.VoiceAssistant;
import zelesta.topka.other.screen.clickgui.ModuleIcons;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@ToString
public abstract class Module implements IMinecraft {
    @Getter
    private final List<Setting<?>> settings = new ObjectArrayList<>();
    @Getter
    @Setter
    private ModuleInfo moduleInfo;
    @Getter
    @Setter
    private String name;
    @Getter
    @Setter
    private String bigName;
    @Getter
    @Setter
    private String desc;
    @Getter
    @Setter
    private Category category;
    private boolean enabled;
    @Getter
    private boolean suppressed;
    @Getter
    @Setter
    private boolean autoEnabled;
    @Getter
    @Setter
    private boolean allowDisable;
    @Getter
    @Setter
    private boolean hidden;
    @Getter
    @Setter
    private int key;
    @Getter
    public final Animation animation_new = new Animation();
    @Getter
    public final Animation animation_new_1 = new Animation();
    @Getter
    public final Animation toggleAnimation = new Animation();
    @Getter
    public final Animation hoverModule = new Animation();
    @Getter
    public final Animation expandedAnimation = new Animation();
    @Getter
    public final Animation animtoP7 = new Animation();
    @Getter
    public final Animation animtoP8 = new Animation();
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation1 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation2 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation3 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation12 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation14 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation15 = new EaseAnimation(300, 1.0);
    @Getter
    @Setter
    public zelesta.topka.other.utils.animation.satoshi.Animation animation16 = new EaseAnimation(300, 1.0);
    private boolean expanded;

    public Module() {
        Class<? extends Module> classValue = this.getClass();
        ModuleInfo annotation = classValue.getAnnotation(ModuleInfo.class);
        if (annotation == null) {
            throw new NotImplementedException("@ModuleInfo annotation not found on " + classValue.getSimpleName());
        } else {
            this.moduleInfo = annotation;
            this.name = annotation.name().trim().replaceAll(" ", "");
            this.bigName = annotation.name();
            this.desc = annotation.desc();
            this.category = annotation.category();
            this.autoEnabled = annotation.autoEnabled();
            this.allowDisable = annotation.allowDisable();
            this.hidden = annotation.hidden();
            this.key = annotation.key();
            this.setup();
        }
    }

    public boolean isEnabled() {
        return this.enabled && !this.suppressed;
    }

    public boolean isToggled() {
        return this.enabled;
    }

    public void setSuppressed(boolean suppressed) {
        if (this.suppressed != suppressed) {
            this.suppressed = suppressed;
            if (this.enabled) {
                if (suppressed) {
                    this.unsubscribeEvents();
                } else {
                    this.subscribeEvents();
                }
            }
        }
    }

    public void toggle() {
        this.setEnabled(!this.enabled);
    }

    public void setEnabled(boolean enabled) {
        this.setEnabled(enabled, true);
    }

    public void setEnabled(boolean enabled, boolean flag) {
        if (this.enabled != enabled && (this.allowDisable || enabled)) {
            this.enabled = enabled;
            NotificationsHudModule.push(this.name, enabled, ModuleIcons.cell(this.getBigName()));
            if (enabled) {
                this.activate();
                if (mc.player != null && flag) {
                    UiSounds.play(UiSounds.Sound.TOGGLE_ON);
                    VoiceAssistant.moduleToggled(true);
                }
            } else {
                this.deactivate();
                if (mc.player != null && flag) {
                    UiSounds.play(UiSounds.Sound.TOGGLE_OFF);
                    VoiceAssistant.moduleToggled(false);
                }
            }
        }
    }

    private void subscribeEvents() {
        if (!this.suppressed) {
            Client.eventHandler().subscribe(this);
        }
    }

    private void unsubscribeEvents() {
        Client.eventHandler().unsubscribe(this);
    }

    private void activate() {
        if (mc.player != null) {
            this.onEnable();
        }

        this.subscribeEvents();
    }

    public boolean isExpanded() {
        return this.expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    private void deactivate() {
        if (mc.player != null) {
            this.onDisable();
        }

        this.unsubscribeEvents();
    }

    public void setup() {
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    @Override
    public final boolean equals(Object object) {
        return this == object;
    }

    @Override
    public final int hashCode() {
        return System.identityHashCode(this);
    }
}
