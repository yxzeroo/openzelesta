package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class ModeSetting extends Setting<String> {
    public List<String> values;
    private String effectiveValue;
    public final LinkedHashSet<String> extra = new LinkedHashSet<>();
    public Supplier<Boolean> multiPick;
    private boolean overridden;
    private final Map<String, String> aliases = new HashMap<>();
    public Animation animation = new EaseAnimation(300, 1.0);
    public Animation animation2 = new EaseAnimation(300, 1.0);
    public Animation expandAnimation = new EaseAnimation(300, 1.0);
    public boolean opened = true;

    public ModeSetting(Module module, String name, String... strings) {
        super(module, name, strings[0]);
        this.values = List.of(strings);
        this.set(strings[0]);
        this.effectiveValue = strings[0];
    }

    public ModeSetting alias(String text2, String text3) {
        this.aliases.put(text2.toLowerCase(Locale.ROOT), text3);
        return this;
    }

    private String resolveAlias(String text2) {
        return this.aliases.getOrDefault(text2.toLowerCase(Locale.ROOT), text2);
    }

    public ModeSetting multiPick(Supplier<Boolean> multiPick) {
        this.multiPick = multiPick;
        return this;
    }

    public boolean multiOn() {
        return this.multiPick != null && this.multiPick.get();
    }

    public boolean picked(String text2) {
        if (this.getValue().equalsIgnoreCase(text2)) {
            return true;
        } else if (!this.overridden && this.multiOn()) {
            for (String text3 : this.extra) {
                if (text3.equalsIgnoreCase(text2)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public List<String> pickedValues() {
        List<String> texts = new ArrayList<>();
        texts.add(super.getValue());
        if (this.multiOn()) {
            texts.addAll(this.extra);
        }

        return texts;
    }

    public List<String> pickedValuesAll() {
        List<String> texts = new ArrayList<>();
        texts.add(super.getValue());
        texts.addAll(this.extra);
        return texts;
    }

    public void load(String text2) {
        String[] strings = text2.split("[|]");
        String string = this.resolveAlias(strings[0]);
        this.values.stream().filter(string::equalsIgnoreCase).findFirst().ifPresent(this::set);
        this.extra.clear();

        for (int i = 1; i < strings.length; i++) {
            String alias = this.resolveAlias(strings[i]);
            this.values
                .stream()
                .filter(alias::equalsIgnoreCase)
                .filter(text3 -> !text3.equalsIgnoreCase(super.getValue()))
                .findFirst()
                .ifPresent(this.extra::add);
        }
    }

    public void togglePick(String text2) {
        if (text2.equalsIgnoreCase(super.getValue())) {
            if (!this.extra.isEmpty()) {
                this.set(this.extra.iterator().next());
            }
        } else {
            if (!this.extra.remove(text2)) {
                this.extra.add(text2);
            }
        }
    }

    public void pretend(String text2) {
        this.overridden = text2 != null;
        this.effectiveValue = this.overridden ? text2 : super.getValue();
    }

    public float expandAnim() {
        this.expandAnimation.setDirection(this.opened ? Direction.FORWARDS : Direction.BACKWARDS);
        return this.expandAnimation.getOutput();
    }

    public int getIndex() {
        int i = 0;

        for (String text2 : this.values) {
            if (text2.equalsIgnoreCase(this.getValue())) {
                return i;
            }

            i++;
        }

        return 0;
    }

    public boolean is(String text2) {
        return this.picked(text2) && this.getVisible().get();
    }

    public ModeSetting set(String text2) {
        if (this.extra != null) {
            this.extra.remove(text2);
        }

        ModeSetting modeSetting = (ModeSetting)super.set(text2);
        this.effectiveValue = super.getValue();
        return modeSetting;
    }

    public ModeSetting setVisible(Supplier<Boolean> visible) {
        return (ModeSetting)super.setVisible(visible);
    }

    public ModeSetting onAction(Runnable action) {
        return (ModeSetting)super.onAction(() -> {
            action.run();
            this.effectiveValue = super.getValue();
        });
    }

    public ModeSetting onSetVisible(Runnable onSetVisible) {
        return (ModeSetting)super.onSetVisible(onSetVisible);
    }

    public String getValue() {
        if (this.effectiveValue == null) {
            this.effectiveValue = super.getValue();
        }

        return this.effectiveValue;
    }
}
