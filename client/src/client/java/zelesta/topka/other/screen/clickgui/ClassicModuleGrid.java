package zelesta.topka.other.screen.clickgui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleManager;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ClassicModuleGrid {
    private static final float ROW_HEIGHT = 19.5F;
    private static final float HEADER_HEIGHT = 22.0F;
    private static final float SECTION_PADDING = 2.5F;
    private static final float SECTION_GAP = 7.0F;
    private static final float APPEAR_OFFSET = 6.0F;
    private static final float LABEL_SIZE = 8.6F;
    private final Map<Category, Integer> categoryCounts = new EnumMap<>(Category.class);
    private final List<ModuleEntry> entries = new ArrayList<>();
    private final List<ModuleEntry> matches = new ArrayList<>();
    private final List<Section> sections = new ArrayList<>();
    private final Map<String, Slot> slots = new HashMap<>();
    private final List<FadingSection> fadingSections = new ArrayList<>();
    private Category category;
    private String query;
    private Type type;
    private float scrollOffset;
    private float scrollTarget;
    private float maxScroll;
    private long rebuildNanos;
    private long lastFrameNanos;
    private boolean snapSlots = true;

    void update(Category category, String query, Type type) {
        ModuleManager moduleManager = Client.get().moduleManager();
        if (this.query == null || this.entries.size() != moduleManager.size()) {
            this.entries.clear();
            this.categoryCounts.clear();

            for (Module module : moduleManager.values()) {
                this.entries.add(new ModuleEntry(module));
                this.categoryCounts.merge(module.getCategory(), 1, Integer::sum);
            }

            this.entries.sort(Comparator.comparing(helper -> helper.module.getBigName(), String.CASE_INSENSITIVE_ORDER));
            this.query = null;
        }

        boolean flag2 = category != this.category || !query.equals(this.query);
        if (flag2) {
            this.updateMatches(category, query.strip().toLowerCase(Locale.ROOT));
        }

        boolean flag3 = false;

        for (ModuleEntry match : this.matches) {
            boolean toggled = match.module.isToggled();
            flag3 |= match.enabled != toggled;
            match.enabled = toggled;
        }

        if (flag2 || type != this.type || flag3 && type != Type.ALL) {
            boolean flag4 = this.query != null && type == this.type && (!query.equals(this.query) || category == this.category);
            if (flag2 || type != this.type) {
                this.scrollOffset = this.scrollTarget = 0.0F;
            }

            if (!flag4) {
                this.rebuildNanos = System.nanoTime();
            }

            this.category = category;
            this.query = query;
            this.type = type;
            this.rebuild(category, type, !query.isBlank(), flag4);
        }
    }

    private void updateMatches(Category category, String text2) {
        this.matches.clear();
        if (text2.isEmpty()) {
            for (ModuleEntry helper : this.entries) {
                if (helper.module.getCategory() == category) {
                    this.matches.add(helper);
                }
            }
        } else {
            for (ModuleEntry helper2 : this.entries) {
                int rank = helper2.searchRank(text2);
                if (rank == 0) {
                    this.matches.clear();
                    this.matches.add(helper2);
                    return;
                }

                if (rank != Integer.MAX_VALUE) {
                    this.matches.add(helper2);
                }
            }

            this.matches.sort(Comparator.comparingInt(helper3 -> helper3.searchRank(text2)));
        }
    }

    private void rebuild(Category category, Type type, boolean flag2, boolean flag3) {
        List<Section> sections = new ArrayList<>(this.sections);
        this.sections.clear();
        Map<String, List<ModuleEntry>> map3 = new LinkedHashMap<>();
        Map<String, String> map4 = new LinkedHashMap<>();
        if (!flag2) {
            for (String text2 : ModuleGroups.order(category)) {
                map3.put(text2, new ArrayList());
            }
        }

        for (ModuleEntry helper : this.matches) {
            if (type == Type.ALL || helper.enabled == (type == Type.ON)) {
                String text3 = flag2 ? helper.module.getCategory().getName() : ModuleGroups.group(helper.module);
                map3.computeIfAbsent(text3, text4 -> new ArrayList<>()).add(helper);
                map4.putIfAbsent(
                    text3, flag2 ? ModuleGroups.categoryIcon(helper.module.getCategory()) : ModuleGroups.groupIcon(text3, helper.module)
                );
            }
        }

        for (Entry<String, List<ModuleEntry>> entry : map3.entrySet()) {
            if (!((List)entry.getValue()).isEmpty()) {
                this.sections
                    .add(
                        new Section(
                            entry.getKey(), map4.get(entry.getKey()), entry.getValue()
                        )
                    );
            }
        }

        if (!flag3) {
            this.slots.clear();
            this.fadingSections.clear();
            this.snapSlots = true;
        }

        Set<String> set = new HashSet<>();

        for (Section section : this.sections) {
            set.add(section.title());

            for (ModuleEntry row : section.rows()) {
                if (!flag3 || !section.title().equals(row.section)) {
                    row.placed = false;
                }

                row.section = section.title();
            }
        }

        if (flag3) {
            for (Section section2 : sections) {
                Slot slot = this.slots.get(section2.title());
                if (!set.contains(section2.title()) && slot != null) {
                    this.slots.remove(section2.title());
                    this.fadingSections.add(new FadingSection(section2, slot));
                }
            }
        }
    }

    int count(Category category) {
        return this.categoryCounts.getOrDefault(category, 0);
    }

    int total() {
        return this.entries.size();
    }

    Module first() {
        return this.sections.isEmpty() ? null : this.sections.getFirst().rows().getFirst().module;
    }

    boolean contains(Module module) {
        for (Section section : this.sections) {
            for (ModuleEntry row : section.rows()) {
                if (row.module == module) {
                    return true;
                }
            }
        }

        return false;
    }

    private float sectionHeight(Section section) {
        return 22.0F + ROW_HEIGHT * section.rows().size() + 2.5F;
    }

    void render(Box box, Box box2, float f, float f2, float f3, float f4, float f5, Module module, Module module2) {
        long nanoTime = System.nanoTime();
        float f6 = this.lastFrameNanos == 0L ? 0.0F : Math.min(0.1F, (float)(nanoTime - this.lastFrameNanos) / 1.0E9F);
        this.lastFrameNanos = nanoTime;
        float f7 = 1.0F - (float)Math.exp(-16.0F * f6);
        float f8 = 1.0F - (float)Math.exp(-20.0F * f6);
        float f9 = (box2.w() / f3 - 7.0F) / 2.0F;
        float f10 = 0.0F;
        float f11 = 0.0F;

        for (Section section : this.sections) {
            boolean flag2 = f10 <= f11;
            float f12 = flag2 ? f10 : f11;
            float h = this.sectionHeight(section);
            Slot slot = this.slots.get(section.title());
            if (slot == null) {
                slot = new Slot();
                slot.x = flag2 ? 0.0F : f9 + 7.0F;
                slot.y = this.snapSlots ? f12 : f12 + 6.0F;
                slot.h = h;
                slot.alpha = this.snapSlots ? 1.0F : 0.0F;
                this.slots.put(section.title(), slot);
            }

            slot.x = slot.x + ((flag2 ? 0.0F : f9 + 7.0F) - slot.x) * f7;
            slot.y = slot.y + (f12 - slot.y) * f7;
            slot.h = slot.h + (h - slot.h) * f7;
            slot.alpha = slot.alpha + (1.0F - slot.alpha) * f8;

            for (int i = 0; i < section.rows().size(); i++) {
                ModuleEntry helper = section.rows().get(i);
                float f13 = 22.0F + ROW_HEIGHT * i;
                if (!helper.placed) {
                    helper.placed = true;
                    helper.slotY = this.snapSlots ? f13 : f13 + 6.0F;
                    helper.slotAlpha = this.snapSlots ? 1.0F : 0.0F;
                }

                helper.slotY = helper.slotY + (f13 - helper.slotY) * f7;
                helper.slotAlpha = helper.slotAlpha + (1.0F - helper.slotAlpha) * f8;
            }

            if (flag2) {
                f10 += h + 7.0F;
            } else {
                f11 += h + 7.0F;
            }
        }

        this.snapSlots = false;
        this.fadingSections.removeIf(data -> {
            Slot slot2 = data.slot();
            return (slot2.alpha = slot2.alpha - data.slot().alpha * f8) < 0.01F;
        });
        float f14 = Math.max(0.0F, (Math.max(f10, f11) - 7.0F) * f3);
        this.maxScroll = Math.max(0.0F, f14 - box2.h());
        this.scrollTarget = Math.min(this.scrollTarget, this.maxScroll);
        this.scrollOffset = Math.min(this.maxScroll, this.scrollOffset + (this.scrollTarget - this.scrollOffset) * FramePalette.glide(f5));
        if (Math.abs(this.scrollOffset - this.scrollTarget) < 0.1F * f3) {
            this.scrollOffset = this.scrollTarget;
        }

        if (this.sections.isEmpty() && this.fadingSections.isEmpty()) {
            FramePalette.center(Fonts.sf_medium, "No modules found", box2.cx(), box2.cy(), 8.4F * f3, FramePalette.tint(-1962934273, f4));
        } else {
            ScissorUtil.enable(box2.x() - f3, box2.y(), box2.w() + 2.0F * f3, box2.h());
            if (!box2.contains(f, f2)) {
                f = Float.NEGATIVE_INFINITY;
            }

            for (FadingSection fadingSection : this.fadingSections) {
                Box box3 = this.slotBox(fadingSection.slot(), box2, f9, f3);
                if (box3.bottom() > box2.y() && box3.y() < box2.bottom()) {
                    this.drawSection(
                        fadingSection.section(),
                        box3,
                        box2,
                        Float.NEGATIVE_INFINITY,
                        f2,
                        f3,
                        f4 * fadingSection.slot().alpha,
                        f5,
                        module,
                        module2,
                        false
                    );
                }
            }

            float f15 = (float)(nanoTime - this.rebuildNanos) / 1000000.0F;
            int i2 = 0;

            for (Section section2 : this.sections) {
                Slot slot3 = this.slots.get(section2.title());
                float f16 = Math.clamp((f15 - i2++ * 40.0F) / 260.0F, 0.0F, 1.0F);
                float f17 = 1.0F - (1.0F - f16) * (1.0F - f16) * (1.0F - f16);
                Box box4 = this.slotBox(slot3, box2, f9, f3);
                box4 = new Box(box4.x(), box4.y() + (1.0F - f17) * 8.0F * f3, box4.w(), box4.h());
                float f18 = f4 * f17 * slot3.alpha;
                if (f18 > 0.004F && box4.bottom() > box2.y() && box4.y() < box2.bottom()) {
                    this.drawSection(section2, box4, box2, f, f2, f3, f18, f5, module, module2, true);
                }
            }

            ScissorUtil.disable();
            float f19 = Math.min(1.0F, (this.maxScroll - this.scrollOffset) / (20.0F * f3));
            if (f19 > 0.01F) {
                FramePalette.fadeOut(
                    new Box(box2.x() - f3, box2.bottom() - 30.0F * f3, box2.w() + 2.0F * f3, 30.0F * f3), box, f4 * f19
                );
            }

            FramePalette.scrollbar(box2, f14, this.scrollOffset, this.maxScroll, f3, f4);
        }
    }

    private Box slotBox(Slot slot, Box box, float f, float f2) {
        return new Box(box.x() + slot.x * f2, box.y() - this.scrollOffset + slot.y * f2, f * f2, slot.h * f2);
    }

    private void drawSection(
        Section section,
        Box box,
        Box box2,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        Module module,
        Module module2,
        boolean flag2
    ) {
        FramePalette.panel(box, 0.0F, 0.0F, f3, f4);
        float f6 = box.y() + 22.0F * f3 / 2.0F + 0.5F * f3;
        FramePalette.accentIcon(section.icon(), box.x() + 10.7F * f3, f6, 8.6F * f3, -1107296257, 0.55F, f4);
        int i = 0;

        for (ModuleEntry row : section.rows()) {
            if (row.module.isToggled()) {
                i++;
            }
        }

        String text2 = i + "/" + section.rows().size();
        float width = Fonts.sf_regular.getWidth(text2, 7.8F * f3);
        FramePalette.label(
            Fonts.sf_bold,
            section.title(),
            box.x() + 19.3F * f3,
            f6,
            8.6F * f3,
            box.w() - width - 30.0F * f3,
            FramePalette.tint(-1, f4)
        );
        FramePalette.right(Fonts.sf_regular, text2, box.right() - 7.0F * f3, f6, 7.8F * f3, FramePalette.tint(-1962934273, f4));

        for (int j = 0; j < section.rows().size(); j++) {
            ModuleEntry helper = section.rows().get(j);
            float f7 = box.y() + (flag2 ? helper.slotY : 22.0F + ROW_HEIGHT * j) * f3;
            float f8 = flag2 ? helper.slotAlpha : 1.0F;
            if (f7 < box2.bottom() && f7 + ROW_HEIGHT * f3 > box2.y() && f8 > 0.004F) {
                this.drawRow(
                    helper, rowBox(box, f7, f3), f, f2, f3, f4 * f8, f5, helper.module == module, helper.module == module2
                );
            }
        }
    }

    private void drawRow(
        ModuleEntry helper, Box box, float f, float f2, float f3, float f4, float f5, boolean flag2, boolean listening
    ) {
        helper.hover = helper.hover + ((box.contains(f, f2) ? 1.0F : 0.0F) - helper.hover) * f5;
        if (helper.shownState != helper.module.isToggled()) {
            helper.shownState = helper.module.isToggled();
            helper.flash = 1.0F;
        }

        helper.flash = Math.max(0.0F, helper.flash - f5 * 0.5F);
        float f6 = Math.max(flag2 ? 1.0F : 0.0F, helper.hover * 0.8F);
        if (f6 > 0.02F || helper.flash > 0.01F) {
            int i = flag2 ? 402653183 : 184549375;
            Draw2D.roundedWidget(
                box.x(),
                box.y() + 0.8F * f3,
                box.w(),
                box.h() - 1.6F * f3,
                3.5F * f3,
                FramePalette.tint(i, f4 * Math.min(1.0F, f6 + 0.8F * helper.flash)),
                0
            );
        }

        Box box2 = toggleBox(box, f3);
        FramePalette.toggle(
            box2.x(),
            box2.y(),
            box2.w(),
            box2.h(),
            helper.progress.setOwner(helper.module.isToggled() ? 1.0 : 0.0).getFloat(),
            helper.hover,
            f3,
            f4
        );
        String keyLabel = helper.keyLabel();
        Box box3 = keycapBox(helper, box, f3, listening);
        float f7 = !listening && keyLabel.isEmpty() ? helper.hover : 1.0F;
        if (f7 > 0.02F) {
            FramePalette.keycap(
                helper, box3.x(), box3.y(), box3.w(), box3.h(), keyLabel, box3.contains(f, f2) ? 1.0F : 0.0F, listening, f3, f4 * f7
            );
        }

        boolean toggled = helper.module.isToggled();
        float f8 = (f7 > 0.02F ? box3.x() : box2.x()) - 4.0F * f3;
        FramePalette.label(
            Fonts.sf_medium,
            helper.module.getBigName(),
            box.x() + 4.2F * f3,
            box.cy(),
            8.6F * f3,
            f8 - box.x() - 4.2F * f3,
            FramePalette.tint(toggled ? -1 : FramePalette.mix(-1962934273, -1107296257, flag2 ? 1.0F : 0.15F + 0.85F * helper.hover), f4)
        );
    }

    Row hit(Box box, float f, float f2, float f3, Module module) {
        if (!box.contains(f, f2)) {
            return null;
        } else {
            float f4 = (box.w() / f3 - 7.0F) / 2.0F;

            for (Section section : this.sections) {
                Slot slot = this.slots.get(section.title());
                if (slot != null) {
                    Box box2 = this.slotBox(slot, box, f4, f3);
                    if (box2.contains(f, f2)) {
                        for (ModuleEntry row : section.rows()) {
                            Box box3 = rowBox(box2, box2.y() + row.slotY * f3, f3);
                            if (box3.contains(f, f2)) {
                                Box box4 = toggleBox(box3, f3);
                                boolean toggle = f >= box4.x() - 2.0F * f3;
                                return new Row(
                                    row.module, keycapBox(row, box3, f3, row.module == module).contains(f, f2), toggle
                                );
                            }
                        }

                        return null;
                    }
                }
            }

            return null;
        }
    }

    private static Box rowBox(Box box, float y, float f) {
        return new Box(box.x() + 2.5F * f, y, box.w() - 5.0F * f, ROW_HEIGHT * f);
    }

    private static Box toggleBox(Box box, float f) {
        return new Box(box.right() - 20.5F * f, box.cy() - 4.75F * f, 16.5F * f, 9.5F * f);
    }

    private static Box keycapBox(ModuleEntry helper, Box box, float f, boolean flag2) {
        float w = FramePalette.keycapWidth(flag2 ? "..." : helper.keyLabel(), f);
        return new Box(toggleBox(box, f).x() - w - 5.3F * f, box.cy() - 5.35F * f, w, 10.7F * f);
    }

    void scroll(float f, float f2) {
        this.scrollTarget = Math.clamp(this.scrollTarget - f * 40.0F * f2, 0.0F, this.maxScroll);
    }

    void reset() {
        this.query = null;
        this.slots.clear();
        this.fadingSections.clear();
        this.snapSlots = true;
        this.scrollTarget = this.scrollOffset = 0.0F;
    }

    @Environment(EnvType.CLIENT)
    private record FadingSection(Section section, Slot slot) {
    }

    @Environment(EnvType.CLIENT)
    private static final class ModuleEntry {
        final Module module;
        final String name;
        final String displayName;
        boolean enabled;
        final Spring progress;
        float hover;
        float flash;
        boolean shownState;
        int key = Integer.MIN_VALUE;
        String keyLabel;
        String section;
        boolean placed;
        float slotY;
        float slotAlpha;

        ModuleEntry(Module module) {
            this.module = module;
            this.name = module.getName().toLowerCase(Locale.ROOT);
            this.displayName = module.getBigName().toLowerCase(Locale.ROOT);
            this.enabled = module.isToggled();
            this.shownState = this.enabled;
            this.progress = FramePalette.switchSpring(this.enabled);
        }

        int searchRank(String text2) {
            if (this.name.equals(text2) || this.displayName.equals(text2)) {
                return 0;
            } else if (this.name.startsWith(text2) || this.displayName.startsWith(text2)) {
                return 1;
            } else {
                return !this.name.contains(text2) && !this.displayName.contains(text2) ? Integer.MAX_VALUE : 2;
            }
        }

        String keyLabel() {
            if (this.key != this.module.getKey()) {
                this.key = this.module.getKey();
                this.keyLabel = BindComponent.shortKey(this.key);
            }

            return this.keyLabel;
        }
    }

    @Environment(EnvType.CLIENT)
    record Row(Module module, boolean bind, boolean toggle) {
    }

    @Environment(EnvType.CLIENT)
    private record Section(String title, String icon, List<ModuleEntry> rows) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Slot {
        float x;
        float y;
        float h;
        float alpha;
    }

    @Environment(EnvType.CLIENT)
    static enum Type {
        ALL("All"),
        ON("On"),
        OFF("Off");

        final String label;

        private Type(String label) {
            this.label = label;
        }
    }
}
