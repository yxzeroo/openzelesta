package zelesta.topka.other.screen.clickgui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleManager;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.screen.clickgui.component.SettingComponent;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ModuleGrid {
    private static final float CARD_WIDTH = 177.33333F;
    private static final float GRID_TOP = 44.0F;
    private static final float VIEWPORT_HEIGHT = 314.0F;
    private final Map<Category, Integer> categoryCounts = new EnumMap<>(Category.class);
    private final Map<Module, ModuleCard> cards = new LinkedHashMap<>();
    private final List<ModuleCard> shownCards = new ArrayList<>();
    private final List<ModuleCard> fadingCards = new ArrayList<>();
    private final Spring scrollSpring = new Spring(0.0, 0.28, 1.0);
    private Category category;
    private String query;
    private String layoutSignature = "";
    private float scrollTarget;
    private float maxScroll;
    private Module hold;
    private Box viewport;
    private float scale = 1.0F;

    void update(Category category, String text3) {
        ModuleManager moduleManager = Client.get().moduleManager();
        if (this.cards.size() != moduleManager.size()) {
            this.cards.clear();
            this.categoryCounts.clear();

            for (Module module : moduleManager.values()) {
                this.cards.put(module, new ModuleCard(module));
                this.categoryCounts.merge(module.getCategory(), 1, Integer::sum);
            }

            this.query = null;
        }

        String query = text3.strip().toLowerCase(Locale.ROOT);
        if (category != this.category || !query.equals(this.query)) {
            boolean flag = category != this.category && query.isEmpty() || this.query == null;
            this.category = category;
            this.query = query;
            this.layoutSignature = category.name() + "/" + query;
            this.shownCards.clear();
            if (query.isEmpty()) {
                List<String> order = ModuleGroups.order(category);

                for (ModuleCard helper : this.cards.values()) {
                    if (helper.module.getCategory() == category) {
                        this.shownCards.add(helper);
                    }
                }

                this.shownCards
                    .sort(
                        Comparator.<ModuleCard>comparingInt(helper2 -> order.indexOf(ModuleGroups.group(helper2.module)))
                            .thenComparing(helper3 -> helper3.module.getBigName(), String.CASE_INSENSITIVE_ORDER)
                    );
            } else {
                for (ModuleCard helper4 : this.cards.values()) {
                    if (helper4.rank(query) != Integer.MAX_VALUE) {
                        this.shownCards.add(helper4);
                    }
                }

                this.shownCards
                    .sort(
                        Comparator.<ModuleCard>comparingInt(helper5 -> helper5.rank(query))
                            .thenComparing(helper6 -> helper6.module.getBigName(), String.CASE_INSENSITIVE_ORDER)
                    );
            }

            if (flag) {
                for (ModuleCard helper7 : this.cards.values()) {
                    helper7.placed = false;
                    helper7.listed = false;
                }

                this.fadingCards.clear();
            }

            this.scrollTarget = 0.0F;
            this.scrollSpring.snap(0.0);
        }
    }

    int count(Category category) {
        return this.categoryCounts.getOrDefault(category, 0);
    }

    int total() {
        return this.cards.size();
    }

    int shown() {
        return this.shownCards.size();
    }

    Module first() {
        return this.shownCards.isEmpty() ? null : this.shownCards.getFirst().module;
    }

    void toggleOpen(Module module) {
        ModuleCard helper = this.cards.get(module);
        if (helper != null) {
            helper.open = !helper.open;
            GuiSounds.expand(helper.open);
        }
    }

    boolean isOpen(Module module) {
        ModuleCard helper = this.cards.get(module);
        return helper != null && helper.open;
    }

    void hold(Module hold) {
        this.hold = hold;
    }

    void render(Box box, float f, float f2, float scale, float f4, Module module) {
        this.scale = scale;
        this.viewport = new Box(box.x(), box.y() + 44.0F * scale, box.w(), VIEWPORT_HEIGHT * scale - 0.6F * scale);
        float[] floats = new float[3];
        float[] floats2 = new float[3];
        boolean flag = true;

        for (ModuleCard helper : this.shownCards) {
            if (helper.placed) {
                flag = false;
            }
        }

        List<ModuleCard> helpers = new ArrayList<>();

        for (ModuleCard helper2 : this.cards.values()) {
            if (helper2.listed) {
                helpers.add(helper2);
            }
        }

        for (ModuleCard shownCard : this.shownCards) {
            shownCard.listed = true;
        }

        for (ModuleCard helper4 : helpers) {
            if (!this.shownCards.contains(helper4)) {
                helper4.listed = false;
                helper4.shown.configure(0.22, 1.0).setOwner(0.0);
                if (!this.fadingCards.contains(helper4)) {
                    this.fadingCards.add(helper4);
                }
            }
        }

        for (int i = 0; i < this.shownCards.size(); i++) {
            ModuleCard helper5 = this.shownCards.get(i);
            int i2 = i % 3;
            float f5 = i2 * 181.33333F;
            float f6 = floats[i2];
            float estimate = helper5.estimate();
            float f7 = Math.max(0.0F, helper5.grow.setOwner(helper5.open ? estimate : 0.0).getFloat());
            floats[i2] += 25.0F + f7 + 4.0F;
            floats2[i2] += 25.0F + (helper5.open ? estimate : 0.0F) + 4.0F;
            this.fadingCards.remove(helper5);
            if (!helper5.placed) {
                helper5.placed = true;
                helper5.signature = this.layoutSignature;
                helper5.offsetX.snap(0.0);
                helper5.offsetY.snap(0.0);
                helper5.shown.configure(0.28, 1.0).snap(flag ? 1.0 : 0.0);
            } else if (!this.layoutSignature.equals(helper5.signature)) {
                helper5.offsetX.snap(helper5.x - f5);
                helper5.offsetY.snap(helper5.y - f6);
                helper5.signature = this.layoutSignature;
            }

            helper5.shown.configure(0.28, 1.0).setOwner(1.0);
            helper5.x = f5 + helper5.offsetX.setOwner(0.0).getFloat();
            helper5.y = f6 + helper5.offsetY.setOwner(0.0).getFloat();
        }

        float f8 = Math.max(floats2[0], Math.max(floats2[1], floats2[2]));
        this.maxScroll = Math.max(0.0F, f8 - 4.0F + 10.0F + 4.0F - VIEWPORT_HEIGHT);
        this.scrollTarget = Math.min(this.scrollTarget, this.maxScroll);
        float floatValue = this.scrollSpring.setOwner(this.scrollTarget).getFloat();
        ScissorUtil.enable(this.viewport.x(), this.viewport.y(), this.viewport.w(), this.viewport.h());
        this.fadingCards.removeIf(helper6 -> {
            float floatValue2 = helper6.shown.getFloat();
            if (floatValue2 < 0.02F) {
                helper6.placed = false;
                return true;
            } else {
                this.drawCard(helper6, box, floatValue, Float.NEGATIVE_INFINITY, f2, scale, f4 * floatValue2, module);
                return false;
            }
        });
        boolean flag2 = this.viewport.contains(f, f2);

        for (ModuleCard helper7 : this.shownCards) {
            float f9 = Math.min(1.0F, helper7.shown.getFloat());
            this.drawCard(helper7, box, floatValue, flag2 ? f : Float.NEGATIVE_INFINITY, f2, scale, f4 * f9, module);
        }

        ScissorUtil.disable();
    }

    private Box cardBox(ModuleCard helper, Box box, float f, float f2) {
        float f3 = 25.0F + Math.max(0.0F, helper.grow.getFloat());
        return new Box(box.x() + (10.0F + helper.x) * f2, box.y() + (44.0F + helper.y - f) * f2, CARD_WIDTH * f2, f3 * f2);
    }

    private void drawCard(ModuleCard helper, Box box, float f, float f2, float f3, float f4, float f5, Module module) {
        Box box3 = this.cardBox(helper, box, f, f4);
        if (!(box3.y() > this.viewport.bottom()) && !(box3.bottom() < this.viewport.y()) && !(f5 < 0.004F)) {
            boolean toggled = helper.module.isToggled();
            float f6 = Math.clamp(helper.on.setOwner(toggled ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
            helper.hover = helper.hover + ((box3.contains(f2, f3) ? 1.0F : 0.0F) - helper.hover) * 0.25F;
            float f7 = Math.clamp(helper.press.setOwner(helper.module == this.hold ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
            float estimate = helper.estimate();
            float f8 = Math.max(0.0F, helper.grow.getFloat());
            float f9 = estimate <= 0.0F ? 0.0F : Math.clamp(f8 / estimate, 0.0F, 1.0F);
            FramePalette.panel(box3, f6, helper.hover, f4, f5);
            ScissorUtil.enable(box3.x(), box3.y(), box3.w(), box3.h());
            float f10 = box3.x();
            float f11 = box3.y();
            float f12 = box3.w();
            float f13 = f11 + 12.5F * f4;
            if (f8 > 0.5F) {
                this.drawCardSettings(helper, box3, f2, f3, f4, f5, module);
            }

            String keyLabel = helper.keyLabel();
            boolean listening = helper.module == module;
            float f14 = keyLabel.isEmpty() && !listening ? 0.0F : FramePalette.keycapWidth(listening ? "..." : keyLabel, f4) + 3.0F * f4;
            FramePalette.tile(helper.icon, f10 + 5.0F * f4, f11 + 4.5F * f4, 16.0F * f4, f6, f5);
            FramePalette.label(
                Fonts.sf_bold,
                helper.module.getBigName(),
                f10 + 26.0F * f4,
                f13,
                9.8F * f4,
                f12 - 26.0F * f4 - 40.0F * f4 - f14,
                FramePalette.tint(FramePalette.mix(-1107296257, -1, Math.max(f6, f9 * 0.9F)), f5)
            );
            FramePalette.toggle(
                f10 + f12 - 25.0F * f4,
                f13 - 5.5F * f4,
                19.0F * f4,
                11.0F * f4,
                helper.on.getFloat(),
                helper.hover,
                f7,
                f4,
                f5
            );
            IconGlyphs.chevron(
                f10 + f12 - 34.0F * f4,
                f13,
                9.4F * f4,
                1.0F - 2.0F * f9,
                FramePalette.tint(FramePalette.mix(1560281087, -1, f9), f5)
            );
            if (f14 > 0.0F) {
                float f15 = f14 - 3.0F * f4;
                FramePalette.keycap(
                    helper, f10 + f12 - 42.0F * f4 - f15, f13 - 6.5F * f4, f15, 13.0F * f4, keyLabel, 0.0F, listening, f4, f5
                );
            }

            ScissorUtil.disable();
        }
    }

    private void drawCardSettings(ModuleCard helper, Box box, float f, float f2, float f3, float f4, Module module) {
        float f5 = box.x() + 10.0F * f3;
        float f6 = box.w() - 20.0F * f3;
        float f7 = box.y() + 26.0F * f3;
        float f8 = f7;

        for (SettingComponent setting : helper.settings()) {
            if (setting.isVisible()) {
                f7 += setting.render(f5, f7, f6, f, f2, f4, f3, true) + 2.0F * f3;
            }
        }

        helper.full = (f7 - f8) / f3 + 28.0F;
        float f9 = box.y() + (25.0F + helper.full - 15.0F) * f3;
        FramePalette.label(Fonts.sf_medium, "Keybind", f5, f9, 8.6F * f3, f6 - 60.0F * f3, FramePalette.tint(-1107296257, f4));
        Box box3 = resetKeyBox(helper, box, f3);
        IconGlyphs.reset(box3.cx(), box3.cy(), 9.4F * f3, FramePalette.tint(box3.contains(f, f2) ? -1 : -1962934273, f4));
        Box box4 = keycapBox(helper, box, f3, helper.module == module);
        FramePalette.keycap(
            helper.module,
            box4.x(),
            box4.y(),
            box4.w(),
            box4.h(),
            helper.keyLabel().isEmpty() ? "None" : helper.keyLabel(),
            box4.contains(f, f2) ? 1.0F : 0.0F,
            helper.module == module,
            f3,
            f4
        );
    }

    private static Box resetKeyBox(ModuleCard helper, Box box, float f) {
        float f2 = box.y() + (25.0F + helper.full - 15.0F) * f;
        return new Box(box.right() - 24.0F * f, f2 - 9.0F * f, 18.0F * f, 18.0F * f);
    }

    private static Box keycapBox(ModuleCard helper, Box box, float f, boolean flag) {
        String text3 = helper.keyLabel().isEmpty() ? "None" : helper.keyLabel();
        float w = FramePalette.keycapWidth(flag ? "..." : text3, f);
        float f2 = box.y() + (25.0F + helper.full - 15.0F) * f;
        return new Box(box.right() - 26.0F * f - w, f2 - 6.5F * f, w, 13.0F * f);
    }

    Row hit(float f, float f2, Module module) {
        if (this.viewport != null && this.viewport.contains(f, f2)) {
            float scale = this.scale;
            Box box = new Box(this.viewport.x(), this.viewport.y() - 44.0F * scale, this.viewport.w(), 0.0F);
            float floatValue = this.scrollSpring.getFloat();

            for (ModuleCard helper : this.shownCards) {
                Box box3 = this.cardBox(helper, box, floatValue, scale);
                if (box3.contains(f, f2)) {
                    if (!(f2 < box3.y() + 25.0F * scale)) {
                        if (!helper.open) {
                            return null;
                        }

                        if (keycapBox(helper, box3, scale, helper.module == module).contains(f, f2)) {
                            return new Row(helper.module, Part.BIND);
                        }

                        if (resetKeyBox(helper, box3, scale).contains(f, f2)) {
                            return new Row(helper.module, Part.RESET);
                        }

                        return new Row(helper.module, Part.SETTINGS);
                    }

                    String keyLabel = helper.keyLabel();
                    if (!keyLabel.isEmpty() || helper.module == module) {
                        float f4 = FramePalette.keycapWidth(helper.module == module ? "..." : keyLabel, scale);
                        if (f >= box3.right() - 42.0F * scale - f4 && f < box3.right() - 42.0F * scale) {
                            return new Row(helper.module, Part.BIND);
                        }
                    }

                    if (f >= box3.right() - 42.0F * scale && f < box3.right() - 27.0F * scale) {
                        return new Row(helper.module, Part.EXPAND);
                    }

                    return new Row(helper.module, Part.TOGGLE);
                }
            }

            return null;
        } else {
            return null;
        }
    }

    List<SettingComponent> openSettings() {
        List<SettingComponent> settingComponents = new ArrayList<>();

        for (ModuleCard helper : this.shownCards) {
            if (helper.open && helper.settings != null) {
                settingComponents.addAll(helper.settings);
            }
        }

        return settingComponents;
    }

    List<SettingComponent> settingsOf(Module module) {
        ModuleCard helper = this.cards.get(module);
        return helper == null ? List.of() : helper.settings();
    }

    void refresh(Module module) {
        ModuleCard helper = this.cards.get(module);
        if (helper != null) {
            helper.settings = null;
        }
    }

    boolean scroll(float f) {
        if (this.maxScroll <= 0.0F) {
            return false;
        } else {
            this.scrollTarget = Math.clamp(this.scrollTarget - f * 40.0F, 0.0F, this.maxScroll);
            GuiSounds.scroll();
            return true;
        }
    }

    void reset() {
        this.query = null;
        this.category = null;
        this.scrollTarget = 0.0F;
        this.scrollSpring.snap(0.0);
        this.fadingCards.clear();

        for (ModuleCard helper : this.cards.values()) {
            helper.placed = false;
            helper.listed = false;
            helper.settings = null;
        }
    }

    @Environment(EnvType.CLIENT)
    static final class ModuleCard {
        final Module module;
        final String name;
        final String display;
        final String words;
        final String icon;
        final Spring on;
        final Spring grow = new Spring(0.0, 0.36, 0.86);
        final Spring offsetX = new Spring(0.0, 0.42, 0.84);
        final Spring offsetY = new Spring(0.0, 0.42, 0.84);
        final Spring shown = new Spring(0.0, 0.28, 1.0);
        final Spring press = new Spring(0.0, 0.22, 0.9);
        List<SettingComponent> settings;
        boolean open;
        boolean placed;
        boolean listed;
        String signature;
        float x;
        float y;
        float full;
        float hover;
        int key = Integer.MIN_VALUE;
        String keyLabel;

        ModuleCard(Module module) {
            this.module = module;
            this.name = module.getName().toLowerCase(Locale.ROOT);
            this.display = module.getBigName().toLowerCase(Locale.ROOT);
            this.words = " " + this.display;
            this.icon = ModuleIcons.of(module.getBigName(), ModuleGroups.categoryIcon(module.getCategory()));
            this.on = FramePalette.switchSpring(module.isToggled());
        }

        int rank(String text3) {
            if (this.name.equals(text3) || this.display.equals(text3)) {
                return 0;
            } else if (!this.name.startsWith(text3) && !this.display.startsWith(text3)) {
                if (this.words.contains(" " + text3)) {
                    return 2;
                } else {
                    return !this.name.contains(text3) && !this.display.contains(text3) ? Integer.MAX_VALUE : 3;
                }
            } else {
                return 1;
            }
        }

        String keyLabel() {
            if (this.key != this.module.getKey()) {
                this.key = this.module.getKey();
                this.keyLabel = BindComponent.shortKey(this.key);
            }

            return this.keyLabel;
        }

        List<SettingComponent> settings() {
            if (this.settings == null) {
                this.settings = SettingsPanel.createComponents(this.module);
            }

            return this.settings;
        }

        float estimate() {
            if (this.full > 0.0F) {
                return this.full;
            } else {
                int i = 0;

                for (SettingComponent setting : this.settings()) {
                    if (setting.isVisible()) {
                        i++;
                    }
                }

                return i * 22.0F + 28.0F;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    static enum Part {
        TOGGLE,
        EXPAND,
        BIND,
        RESET,
        SETTINGS;
    }

    @Environment(EnvType.CLIENT)
    record Row(Module module, Part part) {
    }
}
