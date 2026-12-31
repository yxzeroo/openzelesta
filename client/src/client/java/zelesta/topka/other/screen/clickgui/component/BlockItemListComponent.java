package zelesta.topka.other.screen.clickgui.component;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.features.module.api.settings.impl.ListEditor;
import zelesta.topka.other.screen.clickgui.Box;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class BlockItemListComponent extends SettingComponent {
    private final ListEditor listEditor;
    private final Spring expandSpring = new Spring(0.0, 0.3, 1.0);
    private final Spring headerHover = new Spring(0.0, 0.2, 1.0);
    private final Spring searchHover = new Spring(0.0, 0.2, 1.0);
    private boolean expanded;
    private boolean wantsKeyboard;
    private String query = "";
    private List<String> results = new ArrayList<>();
    private String resultsQuery = null;
    private int resultsSelectionHash = -1;
    private float scrollTarget;
    private float scrollOffset;
    private float maxScroll;
    private long lastFrameNanos;
    private Box fieldBox = new Box(0.0F, 0.0F, 0.0F, 0.0F);
    private Box listBox = new Box(0.0F, 0.0F, 0.0F, 0.0F);
    private float rowHeight;
    private float dropdownBottom;
    private final List<Chip> chips = new ArrayList<>();

    public BlockItemListComponent(Setting<?> listEditor) {
        super(listEditor);
        this.listEditor = (ListEditor)listEditor;
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    private List<String> searchResults() {
        List<String> ids = this.listEditor.getIds();
        int hashCode = ids.hashCode();
        if (this.resultsQuery != null && this.resultsQuery.equals(this.query) && hashCode == this.resultsSelectionHash && this.results != null) {
            return this.results;
        } else {
            List<String> search = this.listEditor.search(this.query);
            List<String> results = new ArrayList<>(search.size());
            List<String> texts3 = new ArrayList<>(search.size());

            for (String text3 : search) {
                if (ids.contains(text3)) {
                    results.add(text3);
                } else {
                    texts3.add(text3);
                }
            }

            results.addAll(texts3);
            this.results = results;
            this.resultsQuery = this.query;
            this.resultsSelectionHash = hashCode;
            return results;
        }
    }

    private void invalidateResults() {
        this.resultsQuery = null;
        this.resultsSelectionHash = -1;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        float f5 = Math.clamp(this.expandSpring.setOwner(this.expanded ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, 18.8F * f4);
        float f6 = Math.clamp(this.headerHover.setOwner(!hovered && !this.expanded ? 0.0 : 1.0).getFloat(), 0.0F, 1.0F);
        List<String> ids = this.listEditor.getIds();
        String text3 = ids.isEmpty() ? "None" : ids.size() + " selected";
        float f7 = 8.0F * f4;
        float f8 = Fonts.sf_medium.getWidth(text3, f7) + 22.0F * f4;
        float f9 = lastX + lastWidth - f8;
        float f10 = lastY + 18.8F * f4 / 2.0F;
        FramePalette.label(
            Fonts.sf_regular,
            this.setting.getName(),
            lastX,
            f10,
            8.6F * f4,
            f9 - lastX - 6.0F * f4,
            FramePalette.tint(-1107296257, f3)
        );
        FramePalette.card(
            f9, f10 - 6.5F * f4, f8, 13.0F * f4, FramePalette.mix(-1946157056, 402653183, f6 * 0.5F), 352321535, f4, f3
        );
        FramePalette.label(
            Fonts.sf_medium,
            text3,
            f9 + 6.0F * f4,
            f10,
            f7,
            f8 - 19.0F * f4,
            FramePalette.tint(ids.isEmpty() ? -1107296257 : -1, f3)
        );
        IconGlyphs.chevron(
            lastX + lastWidth - 7.0F * f4,
            f10,
            6.0F * f4,
            1.0F - 2.0F * f5,
            FramePalette.tint(FramePalette.mix(-1962934273, -1, f6), f3)
        );
        float f11 = this.drawChips(ids, lastX, lastY + 18.8F * f4, lastWidth, f, f2, f4, f3);
        if (f5 > 0.01F) {
            f11 = this.drawDropdown(ids, lastX, f11 + 2.0F * f4, lastWidth, f, f2, f4, f3, f5);
        } else {
            this.dropdownBottom = 0.0F;
        }

        this.lastHeight = f11 - lastY;
        return this.lastHeight;
    }

    private float drawChips(List<String> texts, float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        this.chips.clear();
        if (texts.isEmpty()) {
            return f2;
        } else {
            float f8 = 4.0F * f6;
            float f9 = 4.0F * f6;
            float f10 = 8.0F * f6;
            float closeS = 12.0F * f6;
            float f11 = f9 + f10 + f8;
            float f12 = f11 + f8 + closeS + 2.0F * f6;
            float f13 = f;
            float f14 = f2 + 2.0F * f6;
            float f15 = 0.0F;

            for (String id : texts) {
                String displayName = this.listEditor.displayName(id);
                float f16 = 6.8F * f6;
                float width = Fonts.sf_medium.getWidth(displayName, f16);
                float f17 = Math.min(f12 + width + 0.5F * f6, f3);
                float f18 = f17 - f12;
                if (f18 <= 0.0F) {
                    break;
                }

                boolean flag = width > f18;
                if (flag) {
                    for (String text4 : displayName.split(" ")) {
                        float width2 = Fonts.sf_medium.getWidth(text4, f16);
                        if (width2 > f18) {
                            f16 *= f18 / (width2 + 0.1F * f6);
                        }
                    }
                }

                float f19 = flag
                    ? Math.max(15.0F * f6, Fonts.sf_medium.getWrappedHeight(displayName, f18, f16) + 2.0F * f9)
                    : 15.0F * f6;
                if (f13 + f17 > f + f3 && f13 > f) {
                    f13 = f;
                    f14 += f15 + f8;
                    f15 = 0.0F;
                }

                float f20 = f14 + f19 / 2.0F;
                float closeX = f13 + f17 - closeS - 2.0F * f6;
                float closeY = f20 - closeS / 2.0F;
                this.chips.add(new Chip(id, closeX, closeY, closeS));
                boolean hovered = MathUtil.isHovered(f4, f5, closeX, closeY, closeS, closeS);
                FramePalette.card(f13, f14, f17, f19, 285212671, 352321535, f6, f7);
                ItemRender.drawSpriteIcon(this.listEditor.stackFor(id), f13 + f9, f20 - f10 / 2.0F, f10, f7);
                if (flag) {
                    Fonts.sf_medium.drawWrappedText(displayName, f13 + f11, f14 + f9, f18, FramePalette.tint(-1, f7), f16);
                } else {
                    FramePalette.label(Fonts.sf_medium, displayName, f13 + f11, f20, f16, f18, FramePalette.tint(-1, f7));
                }

                if (hovered) {
                    Draw2D.rect(closeX, closeY, closeS, closeS, FramePalette.tint(184549375, f7), 3.5F * f6);
                }

                IconGlyphs.draw("J", closeX + closeS / 2.0F, f20, 7.0F * f6, FramePalette.tint(hovered ? -38045 : -1962934273, f7));
                f13 += f17 + f8;
                f15 = Math.max(f15, f19);
            }

            return f14 + f15 + f8;
        }
    }

    private float drawDropdown(
        List<String> texts, float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8
    ) {
        List<String> results = this.searchResults();
        float f9 = 3.0F * f6;
        this.fieldBox = new Box(f + f9, f2 + f9, f3 - 2.0F * f9, 15.0F * f6);
        this.rowHeight = 15.0F * f6;
        float h = Math.clamp((long)results.size(), 2, 6) * this.rowHeight;
        this.listBox = new Box(this.fieldBox.x(), this.fieldBox.bottom() + 3.0F * f6, this.fieldBox.w() - 4.0F * f6, h);
        float f10 = this.listBox.bottom() + f9 - f2;
        this.dropdownBottom = f2 + f10 * f8;
        float f11 = f7 * f8;
        ScissorUtil.enable(f, f2, f3, f10 * f8);
        FramePalette.card(f, f2, f3, f10, 1241513984, 352321535, f6, f11);
        this.drawSearchBox(f4, f5, f6, f11);
        this.drawResultList(results, texts, f4, f5, f6, f11);
        ScissorUtil.disable();
        return this.dropdownBottom + 3.0F * f6 * f8;
    }

    private Box clearButton(float f) {
        float w = 11.0F * f;
        return new Box(this.fieldBox.right() - w - 2.0F * f, this.fieldBox.cy() - w / 2.0F, w, w);
    }

    private void drawSearchBox(float f, float f2, float f3, float f4) {
        boolean flag = f2 < this.dropdownBottom && this.fieldBox.contains(f, f2);
        float f5 = Math.clamp(this.searchHover.setOwner(!flag && !this.wantsKeyboard ? 0.0 : 1.0).getFloat(), 0.0F, 1.0F);
        int i = this.wantsKeyboard
            ? FramePalette.tint(FramePalette.mix(FramePalette.accent(), FramePalette.accentEnd(), 0.5F), 0.65F)
            : 352321535;
        FramePalette.card(this.fieldBox, -1946157056, i, f3, f4);
        FramePalette.accentIcon(
            "I", this.fieldBox.x() + 7.0F * f3, this.fieldBox.cy(), 8.0F * f3, -1962934273, this.wantsKeyboard ? 1.0F : 0.0F, f4
        );
        Box box = this.clearButton(f3);
        float f6 = this.fieldBox.x() + 14.0F * f3;
        float f7 = box.x() - f6 - 2.0F * f3;
        float f8 = 6.8F * f3;
        if (this.query.isEmpty()) {
            FramePalette.label(
                Fonts.sf_regular, "Search by name or ID", f6, this.fieldBox.cy(), f8, f7, FramePalette.tint(-1962934273, f4)
            );
        } else {
            Fonts.sf_regular
                .drawFadingText(
                    this.query, f6, FramePalette.capY(Fonts.sf_regular, this.fieldBox.cy(), f8), f7, FramePalette.tint(-1, f4), f8
                );
            boolean flag2 = f2 < this.dropdownBottom && box.contains(f, f2);
            if (flag2) {
                Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(184549375, f4), 3.5F * f3);
            }

            IconGlyphs.draw("J", box.cx(), box.cy(), 7.0F * f3, FramePalette.tint(flag2 ? -1 : -1962934273, f4));
        }

        if (this.wantsKeyboard && System.currentTimeMillis() / 450L % 2L == 0L) {
            float f9 = f6 + Fonts.sf_regular.getWidth(this.query, f8);
            float f10 = Math.min(f9 + 0.8F * f3, f6 + f7);
            Draw2D.rect(
                f10, this.fieldBox.cy() - 3.5F * f3, 0.65F * f3, 7.0F * f3, FramePalette.tint(FramePalette.accent(), f4), 0.3F * f3
            );
        }
    }

    private void drawResultList(List<String> texts, List<String> texts2, float f, float f2, float f3, float f4) {
        float f5 = texts.size() * this.rowHeight;
        this.maxScroll = Math.max(0.0F, f5 - this.listBox.h());
        this.scrollTarget = Math.clamp(this.scrollTarget, 0.0F, this.maxScroll);
        long nanoTime = System.nanoTime();
        float f6 = this.lastFrameNanos == 0L ? 0.016666668F : Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.06F);
        this.lastFrameNanos = nanoTime;
        float glide = FramePalette.glide(1.0F - (float)Math.exp(-19.0F * f6));
        this.scrollOffset = Math.clamp(this.scrollOffset + (this.scrollTarget - this.scrollOffset) * glide, 0.0F, this.maxScroll);
        if (texts.isEmpty()) {
            FramePalette.center(
                Fonts.sf_regular,
                "No matches",
                this.listBox.cx() + 2.0F * f3,
                this.listBox.cy(),
                7.8F * f3,
                FramePalette.tint(-1962934273, f4)
            );
        } else {
            ScissorUtil.enable(this.listBox.x(), this.listBox.y(), this.listBox.w(), this.listBox.h());
            int i = Math.max(0, (int)(this.scrollOffset / this.rowHeight));
            int i2 = Math.min(texts.size(), (int)Math.ceil((this.scrollOffset + this.listBox.h()) / this.rowHeight));

            for (int j = i; j < i2; j++) {
                String text3 = texts.get(j);
                float f8 = this.listBox.y() + j * this.rowHeight - this.scrollOffset;
                float f9 = f8 + this.rowHeight / 2.0F;
                boolean flag = f2 < this.dropdownBottom
                    && this.listBox.contains(f, f2)
                    && MathUtil.isHovered(f, f2, this.listBox.x(), f8, this.listBox.w(), this.rowHeight);
                boolean flag2 = texts2.contains(text3);
                if (flag2 || flag) {
                    Draw2D.rect(
                        this.listBox.x(),
                        f8 + 0.5F * f3,
                        this.listBox.w(),
                        this.rowHeight - f3,
                        FramePalette.tint(flag2 ? 402653183 : 184549375, f4),
                        3.5F * f3
                    );
                }

                float f10 = 9.0F * f3;
                ItemRender.drawSpriteIcon(
                    this.listEditor.stackFor(text3), this.listBox.x() + 4.0F * f3, f9 - f10 / 2.0F, f10, f4
                );
                float f11 = this.listBox.x() + 17.0F * f3;
                FramePalette.label(
                    flag2 ? Fonts.sf_medium : Fonts.sf_regular,
                    this.listEditor.displayName(text3),
                    f11,
                    f9,
                    8.0F * f3,
                    this.listBox.right() - f11 - 16.0F * f3,
                    FramePalette.tint(!flag2 && !flag ? -1107296257 : -1, f4)
                );
                float f12 = 8.0F * f3;
                FramePalette.checkbox(
                    this.listBox.right() - 4.0F * f3 - f12,
                    f9 - f12 / 2.0F,
                    f12,
                    flag2 ? 1.0F : 0.0F,
                    flag ? 1.0F : 0.0F,
                    f3,
                    f4
                );
            }

            ScissorUtil.disable();
            FramePalette.scrollbar(this.listBox, f5, this.scrollOffset, this.maxScroll, f3, f4);
        }
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else {
            float f4 = 18.8F * f3;
            if (MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, f4)) {
                this.expanded = !this.expanded;
                if (!this.expanded) {
                    this.wantsKeyboard = false;
                }

                GuiSounds.button();
                return true;
            } else {
                for (Chip data : this.chips) {
                    if (MathUtil.isHovered(f, f2, data.closeX, data.closeY, data.closeS, data.closeS)) {
                        this.listEditor.remove(data.id);
                        this.invalidateResults();
                        GuiSounds.button();
                        return true;
                    }
                }

                if (this.expanded && f2 < this.dropdownBottom) {
                    if (this.fieldBox.contains(f, f2)) {
                        if (!this.query.isEmpty() && this.clearButton(f3).contains(f, f2)) {
                            this.setQuery("");
                            this.wantsKeyboard = true;
                            GuiSounds.button();
                            return true;
                        }

                        this.wantsKeyboard = true;
                        return true;
                    }

                    if (this.listBox.contains(f, f2)) {
                        this.wantsKeyboard = false;
                        List<String> results = this.searchResults();
                        float f5 = f2 - this.listBox.y() + this.scrollOffset;
                        int i2 = (int)Math.floor(f5 / this.rowHeight);
                        if (i2 >= 0 && i2 < results.size()) {
                            String text3 = results.get(i2);
                            boolean flag = this.listEditor.toggle(text3);
                            this.invalidateResults();
                            GuiSounds.toggle(flag);
                            return true;
                        }

                        return true;
                    }

                    this.wantsKeyboard = false;
                }

                return false;
            }
        }
    }

    @Override
    public boolean mouseScrolled(float f, float f2, float f3) {
        if (this.expanded && f2 < this.dropdownBottom && this.listBox.contains(f, f2)) {
            this.scrollTarget = Math.clamp(this.scrollTarget - f3 * 2.0F * this.rowHeight, 0.0F, this.maxScroll);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean wantsKeyboard() {
        return this.wantsKeyboard;
    }

    @Override
    public void clearKeyboardFocus() {
        this.wantsKeyboard = false;
    }

    @Override
    public boolean keyPressed(int i) {
        if (!this.wantsKeyboard) {
            return false;
        } else if (i == 256 || i == 257) {
            this.wantsKeyboard = false;
            return true;
        } else if (i == 259) {
            if (!this.query.isEmpty()) {
                this.setQuery(this.query.substring(0, this.query.length() - 1));
            }

            return true;
        } else {
            return false;
        }
    }

    private void setQuery(String query) {
        this.query = query;
        this.scrollTarget = this.scrollOffset = 0.0F;
        this.invalidateResults();
    }

    @Override
    public boolean charTyped(char c) {
        if (!this.wantsKeyboard) {
            return false;
        } else if (c >= ' ' && c != 127) {
            this.setQuery(this.query + c);
            return true;
        } else {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Chip(String id, float closeX, float closeY, float closeS) {
    }
}
