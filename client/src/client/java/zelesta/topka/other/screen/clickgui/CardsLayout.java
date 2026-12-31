package zelesta.topka.other.screen.clickgui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.DrawBatcher;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class CardsLayout extends Layout {
    private static final float MAX_SCALE = 1.4F;
    private static final float TABS_START_X = 43.0F;
    private static final float TYPE_TAB_SPACING = 22.0F;
    private static final float SEARCH_RIGHT_X = 550.0F - 22.0F * Type.values().length - 6.0F;
    private static final float SEARCH_EXPANDED_WIDTH = 170.0F;
    private static final float SEARCH_HEIGHT = 20.0F;
    private static final float COMPACT_TAB_WIDTH = 26.0F;
    private static final Category[] CATEGORIES = new Category[]{
        Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.OTHER
    };
    private final ModulesPage modulesPage = new ModulesPage();
    private final float[] tabHoverProgresses = new float[CATEGORIES.length + Type.values().length];
    private final Spring tabHighlightSpring = new Spring(43.0, 0.42, 0.86);
    private final Spring categoryHighlightRight = new Spring(103.0, 0.24, 0.86);
    private final Spring typeHighlightLeft = new Spring(550.0F - 22.0F * Type.values().length, 0.42, 0.86);
    private final Spring typeHighlightRight = new Spring(550.0F - 22.0F * (Type.values().length - 1), 0.24, 0.86);
    private final Spring searchExpansion = new Spring(0.0, 0.4, 0.8);
    private final Spring searchFocus = new Spring(0.0, 0.24, 1.0);
    private final Spring pageSlide = new Spring(0.0, 0.38, 0.9);
    private FramePage framePage = this.modulesPage;
    private Category category = Category.RENDER;
    private String searchText = "";
    private boolean swallowSlash;
    private boolean searchAllSelected;
    private float searchHover;
    private float clearHover;
    private int slideDirection = 1;
    private long lastTypedNanos;

    CardsLayout(StandardLayout standardWindow) {
        super(standardWindow);
    }

    @Override
    float width() {
        return 560.0F;
    }

    @Override
    float height() {
        return 358.0F;
    }

    @Override
    float maxScale() {
        return MAX_SCALE;
    }

    private boolean isSearching() {
        return ClickGuiScreen.searchActive || !this.searchText.isEmpty();
    }

    @Override
    void render(int screenWidth, int screenHeight, float f, float f2, float f3) {
        if (!(f3 <= 0.001F)) {
            float f4 = this.frame(screenWidth, screenHeight);
            float scale = this.scale();
            float f5 = Math.clamp(f3, 0.0F, 1.0F);
            this.window = new Box(this.x(), this.y() - (1.0F - f5) * 10.0F * scale, this.windowWidth(), this.windowHeight());
            DrawBatcher.flushPending();
            FramePalette.updateSurface();
            FramePalette.glass(this.window, scale, f5);
            FramePalette.lift(this.window.x(), this.window.y() + 35.7F * scale, this.window.w(), 0.6F * scale, 0.0F, 0.09F, f5);
            this.modulesPage.scope(this.category, this.searchText, this::clearSearch);
            this.drawTabBar(f, f2, f5, f4);
            this.drawPage(f, f2, scale, f5, f4);
            DrawBatcher.flushPending();
            ThemeTransition.render();
        }
    }

    private void drawPage(float mouseX, float mouseY, float scale, float f4, float step) {
        float floatValue = this.pageSlide.setOwner(0.0).getFloat();
        float alpha = f4 * Math.clamp(1.0F - Math.abs(floatValue) * 1.1F, 0.0F, 1.0F);
        float f7 = floatValue * 26.0F * this.slideDirection * scale;
        Box window = new Box(this.window.x() + f7, this.window.y(), this.window.w(), this.window.h());
        Box head = placeBox(window, 10.0F, 36.0F, 540.0F, 32.0F);
        float f8 = 177.33333F;
        float f9 = 68.0F;
        float f10 = 358.0F - f9 - 10.0F;
        Box main = placeBox(window, 10.0F, f9, this.framePage.sidePanel() ? f8 * 2.0F + 4.0F : 540.0F, f10);
        Box side = placeBox(window, 10.0F + (f8 + 4.0F) * 2.0F, f9, f8, f10);
        ScissorUtil.enable(this.window.x(), this.window.y() + 36.0F * scale, this.window.w(), this.window.h() - 36.0F * scale);
        if (this.framePage != this.modulesPage) {
            FramePalette.label(
                Fonts.sf_bold, this.framePage.title(), head.x() + scale, head.cy(), 10.4F * scale, 140.0F * scale, FramePalette.tint(-1, alpha)
            );
            if (this.framePage.sidePanel()) {
                FramePalette.panel(side, 0.0F, 0.0F, scale, alpha);
            }
        }

        this.framePage.render(window, main, side, head, mouseX, mouseY, scale, alpha, step);
        ScissorUtil.disable();
    }

    private static Box placeBox(Box box, float f, float f2, float f3, float f4) {
        float f5 = box.w() / 560.0F;
        return new Box(box.x() + f * f5, box.y() + f2 * f5, f3 * f5, f4 * f5);
    }

    private float categoryTabWidth(int i) {
        float f = 33.0F + Fonts.sf_bold.getWidth(CATEGORIES[i].getName(), 9.0F);
        return f + (26.0F - f) * Math.clamp(this.searchExpansion.getFloat(), 0.0F, 1.0F);
    }

    private float categoryTabX(int i) {
        float f = TABS_START_X;

        for (int j = 0; j < i; j++) {
            f += this.categoryTabWidth(j);
        }

        return f;
    }

    private static float typeTabX(int i) {
        return 550.0F - 22.0F * (Type.values().length - i);
    }

    private int selectedTabIndex() {
        if (this.framePage == this.modulesPage) {
            return categoryIndex(this.category);
        } else {
            Type[] types = Type.values();

            for (int i = 0; i < types.length; i++) {
                if (this.pageFor(types[i]) == this.framePage) {
                    return CATEGORIES.length + i;
                }
            }

            return 0;
        }
    }

    private static int categoryIndex(Category category) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i] == category) {
                return i;
            }
        }

        return 0;
    }

    private Box tabBox(int i) {
        float f = 18.0F;
        return i < CATEGORIES.length
            ? placeBox(this.window, this.categoryTabX(i), f - 12.0F, this.categoryTabWidth(i), 24.0F)
            : placeBox(this.window, typeTabX(i - CATEGORIES.length), f - 12.0F, 22.0F, 24.0F);
    }

    private Box searchBox() {
        float f = 26.0F + Fonts.sf_medium.getWidth("Search", 8.4F);
        float f2 = f + (SEARCH_EXPANDED_WIDTH - f) * this.searchExpansion.getFloat();
        return placeBox(this.window, SEARCH_RIGHT_X - f2, 8.0F, f2, 20.0F);
    }

    private Box clearSearchBox() {
        Box box = this.searchBox();
        float scale = this.scale();
        return new Box(box.right() - 20.0F * scale, box.y(), 20.0F * scale, box.h());
    }

    private void drawTabBar(float f, float f2, float f3, float f4) {
        float scale = this.scale();
        float f5 = this.window.y() + 18.0F * scale;
        boolean isSearching = this.isSearching();
        int selectedTabIndex = this.selectedTabIndex();
        float floatValue = this.searchExpansion.setOwner(isSearching ? 1.0 : 0.0).getFloat();
        float f6 = Math.clamp(1.0F - floatValue * 2.2F, 0.0F, 1.0F);
        this.logo(this.window.x() + 10.0F * scale, f5, 23.0F * scale, false, FramePalette.tint(-1, f3));

        for (int j = 0; j < this.tabHoverProgresses.length; j++) {
            this.tabHoverProgresses[j] += ((this.tabBox(j).contains(f, f2) ? 1.0F : 0.0F) - this.tabHoverProgresses[j]) * f4;
        }

        float f7 = Math.clamp(floatValue, 0.0F, 1.0F);
        int i2 = Math.min(selectedTabIndex, CATEGORIES.length - 1);
        this.drawTabHighlight(
            this.tabHighlightSpring,
            this.categoryHighlightRight,
            this.categoryTabX(i2),
            this.categoryTabWidth(i2),
            f5,
            f3 * f6 * (selectedTabIndex < CATEGORIES.length ? 0.13F : 0.0F)
        );

        for (int k = 0; k < CATEGORIES.length; k++) {
            Box tabBox = this.tabBox(k);
            boolean flag4 = k == selectedTabIndex && !isSearching;
            int i3 = flag4 ? -1 : FramePalette.mix(-1962934273, -1, 0.6F * this.tabHoverProgresses[k]);
            FramePalette.accentIcon(
                ModuleGroups.categoryIcon(CATEGORIES[k]),
                tabBox.x() + (14.5F - 1.5F * f7) * scale,
                f5,
                12.0F * scale,
                i3,
                flag4 ? 1.0F : 0.0F,
                f3
            );
            if (f6 > 0.004F) {
                FramePalette.label(
                    Fonts.sf_bold,
                    CATEGORIES[k].getName(),
                    tabBox.x() + 25.0F * scale,
                    f5,
                    9.0F * scale,
                    tabBox.w() - 25.0F * scale,
                    FramePalette.tint(i3, f3 * f6)
                );
            }
        }

        if (selectedTabIndex >= CATEGORIES.length) {
            this.drawTabHighlight(this.typeHighlightLeft, this.typeHighlightRight, typeTabX(selectedTabIndex - CATEGORIES.length), 22.0F, f5, f3 * 0.13F);
        } else {
            this.typeHighlightLeft.snap(typeTabX(0));
            this.typeHighlightRight.snap(typeTabX(0) + 22.0F);
        }

        Type[] types = Type.values();

        for (int l = 0; l < types.length; l++) {
            int i4 = CATEGORIES.length + l;
            Box box = this.tabBox(i4);
            boolean flag5 = i4 == selectedTabIndex;
            FramePalette.accentIcon(
                types[l].icon,
                box.cx(),
                f5,
                12.0F * scale,
                FramePalette.mix(-1962934273, -1, 0.6F * this.tabHoverProgresses[i4]),
                flag5 ? 1.0F : 0.0F,
                f3
            );
        }

        this.drawSearchField(f, f2, f3, f4, floatValue);
    }

    private void drawTabHighlight(Spring spring, Spring spring9, float owner, float f2, float f3, float f4) {
        float scale = this.scale();
        float floatValue = spring.configure(owner > spring.get() ? 0.42 : 0.24, 0.86).setOwner(owner).getFloat();
        float floatValue2 = spring9.configure(owner + f2 > spring9.get() ? 0.24 : 0.42, 0.86).setOwner(owner + f2).getFloat();
        if (!(f4 < 0.002F)) {
            FramePalette.lift(
                this.window.x() + floatValue * scale,
                f3 - 12.0F * scale,
                Math.max(4.0F, floatValue2 - floatValue) * scale,
                24.0F * scale,
                7.0F * scale,
                1.0F,
                f4
            );
        }
    }

    private void drawSearchField(float f, float f2, float f3, float f4, float f5) {
        float scale = this.scale();
        Box box = this.searchBox();
        float f6 = box.cy();
        float f7 = Math.clamp(f5, 0.0F, 1.0F);
        float f8 = Math.clamp((f5 - 0.35F) * 2.0F, 0.0F, 1.0F);
        boolean flag3 = box.contains(f, f2);
        this.searchHover = this.searchHover + ((flag3 ? 1.0F : 0.0F) - this.searchHover) * f4;
        float f9 = Math.clamp(this.searchFocus.setOwner(ClickGuiScreen.searchActive ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        float f10 = this.searchHover * (1.0F - f7);
        FramePalette.card(
            box,
            FramePalette.mix(285212671, 536870911, f10),
            FramePalette.mix(352321535, FramePalette.accent(), 0.85F * f9 * f8),
            scale,
            f3
        );
        IconGlyphs.draw(
            "I",
            box.x() + 10.5F * scale,
            f6,
            9.5F * scale,
            FramePalette.tint(FramePalette.mix(-1962934273, -1, Math.max(f10, f8 * 0.5F)), f3)
        );
        float f11 = f3 * f8;
        float f12 = box.x() + 19.0F * scale;
        float f13 = 8.4F * scale;
        if (this.searchText.isEmpty()) {
            FramePalette.label(
                Fonts.sf_medium,
                "Search",
                f12 + 2.5F * scale * f9,
                f6,
                f13,
                box.right() - f12,
                FramePalette.tint(FramePalette.mix(FramePalette.mix(-1962934273, -1, f10), 1728053247, f9), f3)
            );
        }

        if (!(f8 < 0.01F)) {
            float f14 = box.w() - 39.0F * scale;
            if (!this.searchText.isEmpty()) {
                float width = Fonts.sf_medium.getWidth(this.searchText, f13);
                if (ClickGuiScreen.searchActive && this.searchAllSelected) {
                    Draw2D.rect(
                        f12,
                        f6 - 5.5F * scale,
                        Math.min(f14, width),
                        11.0F * scale,
                        FramePalette.tint(FramePalette.accent(), f11 * 0.3F),
                        2.0F * scale
                    );
                }

                float f15 = FramePalette.capY(Fonts.sf_medium, f6, f13);
                if (width > f14) {
                    Fonts.sf_medium.drawFadingTextReverse(this.searchText, f12, f15, f14, FramePalette.tint(-1, f11), f13);
                } else {
                    float f16 = Math.clamp(1.0F - (float)(System.nanoTime() - this.lastTypedNanos) / 1.6E8F, 0.0F, 1.0F);
                    f16 *= f16;
                    int i = this.searchText.offsetByCodePoints(this.searchText.length(), -1);
                    String text2 = this.searchText.substring(0, i);
                    Fonts.sf_medium.draw(text2, f12, f15, f13, FramePalette.tint(-1, f11));
                    Fonts.sf_medium
                        .draw(
                            this.searchText.substring(i),
                            f12 + Fonts.sf_medium.getWidth(text2, f13),
                            f15 - f16 * 1.8F * scale,
                            f13,
                            FramePalette.tint(FramePalette.mix(-1, FramePalette.accent(), f16 * 0.6F), f11)
                        );
                }
            }

            if (ClickGuiScreen.searchActive && !this.searchAllSelected) {
                float f17 = f12 + Math.min(f14, Fonts.sf_medium.getWidth(this.searchText, f13)) + 0.8F * scale;
                float f18 = (float)(Math.sin(System.nanoTime() / 1.8E8) * 0.5 + 0.5);
                Draw2D.rect(
                    f17,
                    f6 - 5.0F * scale,
                    0.8F * scale,
                    10.0F * scale,
                    FramePalette.tint(FramePalette.accent(), f11 * (0.3F + 0.7F * f18)),
                    0.4F * scale
                );
            }

            Box findBox = this.clearSearchBox();
            this.clearHover = this.clearHover + ((findBox.contains(f, f2) ? 1.0F : 0.0F) - this.clearHover) * f4;
            IconGlyphs.draw("#38", findBox.cx(), f6, 9.0F * scale, FramePalette.tint(FramePalette.mix(-1962934273, -1, this.clearHover), f11));
        }
    }

    private FramePage pageFor(Type type) {
        return (switch (type) {
            case FRIENDS -> this.friends;
            case CONFIGS -> this.configs;
            case THEMES -> this.themes;
            case COSMETICS -> this.cosmetics;
            case SETTINGS -> this.settings;
        });
    }

    private void openPage(FramePage framePage, int i, int i2) {
        this.framePage.blur();
        this.slideDirection = i2 >= i ? 1 : -1;
        this.pageSlide.snap(1.0);
        this.framePage = framePage;
        framePage.opened();
    }

    @Override
    boolean mouseClicked(Click click) {
        if (this.window == null) {
            return false;
        } else {
            float mouseX = (float)click.x();
            float mouseY = (float)click.y();
            int button = click.button();
            if (this.framePage == this.modulesPage && this.modulesPage.binding() && button >= 2) {
                return this.modulesPage.mouseClicked(mouseX, mouseY, button);
            } else if (!this.searchBox().contains(mouseX, mouseY)) {
                if (ClickGuiScreen.searchActive) {
                    ClickGuiScreen.searchActive = false;
                    this.searchAllSelected = false;
                }

                if (button == 0 && this.clickTab(mouseX, mouseY)) {
                    return true;
                } else {
                    return this.framePage.mouseClicked(mouseX, mouseY, button) ? true : this.window.contains(mouseX, mouseY);
                }
            } else {
                if (this.isSearching() && this.clearSearchBox().contains(mouseX, mouseY)) {
                    this.clearSearch();
                    GuiSounds.searchClear();
                } else if (button == 0) {
                    this.startSearch();
                }

                return true;
            }
        }
    }

    private boolean clickTab(float f, float f2) {
        int selectedTabIndex = this.selectedTabIndex();
        boolean isSearching = this.isSearching();

        for (int j = 0; j < CATEGORIES.length; j++) {
            if (this.tabBox(j).contains(f, f2)) {
                if (this.framePage != this.modulesPage || this.category != CATEGORIES[j] || isSearching) {
                    if (isSearching) {
                        this.clearSearch();
                    }

                    this.category = CATEGORIES[j];
                    this.openPage(this.modulesPage, selectedTabIndex, j);
                    GuiSounds.category(j, CATEGORIES.length);
                }

                return true;
            }
        }

        Type[] types = Type.values();

        for (int k = 0; k < types.length; k++) {
            if (this.tabBox(CATEGORIES.length + k).contains(f, f2)) {
                FramePage pageFor = this.pageFor(types[k]);
                if (this.framePage != pageFor || isSearching) {
                    this.searchText = "";
                    ClickGuiScreen.searchActive = false;
                    this.openPage(pageFor, selectedTabIndex, CATEGORIES.length + k);
                    GuiSounds.category(CATEGORIES.length + k, CATEGORIES.length + types.length);
                }

                return true;
            }
        }

        return false;
    }

    @Override
    boolean mouseDragged(float f, float f2) {
        return this.framePage.mouseDragged(f, f2);
    }

    @Override
    void mouseReleased(int i) {
        this.framePage.mouseReleased(i);
    }

    @Override
    void scroll(float f, float f2, double d) {
        if (this.window != null) {
            this.framePage.scroll(f, f2, (float)d);
        }
    }

    @Override
    boolean wantsKeyboard() {
        return ClickGuiScreen.searchActive || this.framePage.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (ClickGuiScreen.searchActive) {
            this.handleSearchKey(i);
            return true;
        } else if (this.framePage.wantsKeyboard()) {
            return this.framePage.keyPressed(i);
        } else if (i == 256 && !this.searchText.isEmpty()) {
            this.clearSearch();
            GuiSounds.searchClear();
            return true;
        } else if (i == 47) {
            this.startSearch();
            this.swallowSlash = true;
            return true;
        } else {
            return this.framePage.keyPressed(i);
        }
    }

    private void handleSearchKey(int i) {
        this.swallowSlash = false;
        boolean controlDown = FramePage.controlDown();
        if (controlDown && i == 65) {
            this.searchAllSelected = !this.searchText.isEmpty();
        } else if (controlDown && i == 86) {
            this.insertSearchText(MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[\\p{Cntrl}]", ""));
        } else {
            switch (i) {
                case 256:
                    if (this.searchText.isEmpty()) {
                        ClickGuiScreen.searchActive = false;
                    } else {
                        this.clearSearch();
                        GuiSounds.searchClear();
                    }

                    this.searchAllSelected = false;
                    break;
                case 257:
                case 335:
                    ClickGuiScreen.searchActive = false;
                    this.searchAllSelected = false;
                    this.modulesPage.scope(this.category, this.searchText, this::clearSearch);
                    this.modulesPage.activateSearchResult();
                    break;
                case 259:
                case 261:
                    if (this.searchText.isEmpty()) {
                        return;
                    }

                    if (this.searchAllSelected || controlDown) {
                        this.setSearchText("");
                    } else if (i == 259) {
                        this.setSearchText(this.searchText.substring(0, this.searchText.offsetByCodePoints(this.searchText.length(), -1)));
                    }

                    GuiSounds.erase();
            }
        }
    }

    @Override
    boolean charTyped(CharInput charInput) {
        if (!charInput.isValidChar()) {
            return false;
        } else if (ClickGuiScreen.searchActive) {
            if (this.swallowSlash) {
                this.swallowSlash = false;
                if ("/".equals(charInput.asString())) {
                    return true;
                }
            }

            this.insertSearchText(charInput.asString());
            return true;
        } else if (this.framePage.wantsKeyboard()) {
            return this.framePage.charTyped(charInput);
        } else {
            String asString = charInput.asString();
            if (!asString.isEmpty() && Character.isLetterOrDigit(asString.codePointAt(0))) {
                this.startSearch();
                this.insertSearchText(asString);
                return true;
            } else {
                return this.framePage.charTyped(charInput);
            }
        }
    }

    private void startSearch() {
        if (this.framePage != this.modulesPage) {
            this.openPage(this.modulesPage, this.selectedTabIndex(), categoryIndex(this.category));
        }

        if (!ClickGuiScreen.searchActive) {
            GuiSounds.editStart();
        }

        ClickGuiScreen.searchActive = true;
        this.searchAllSelected = false;
    }

    private void clearSearch() {
        this.setSearchText("");
        ClickGuiScreen.searchActive = false;
    }

    private void insertSearchText(String text2) {
        String text3 = this.searchAllSelected ? "" : this.searchText;
        int i = 60 - text3.codePointCount(0, text3.length());
        int i2 = Math.min(i, text2.codePointCount(0, text2.length()));
        if (i2 >= 1) {
            this.setSearchText(text3 + text2.substring(0, text2.offsetByCodePoints(0, i2)));
            this.lastTypedNanos = System.nanoTime();
            GuiSounds.type();
        }
    }

    private void setSearchText(String searchText) {
        this.searchAllSelected = false;
        this.searchText = searchText;
    }

    @Override
    void onConfigLoaded() {
        this.modulesPage.configLoaded();
    }

    @Override
    void releaseInput() {
        this.framePage.blur();
        this.modulesPage.cancelBinding();
        ClickGuiScreen.searchActive = false;
        this.swallowSlash = false;
        this.searchAllSelected = false;
        this.searchFocus.snap(0.0);
        this.searchExpansion.snap(this.searchText.isEmpty() ? 0.0 : 1.0);
        this.frameTime = 0L;
        this.window = null;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        FRIENDS("F"),
        CONFIGS("#5"),
        THEMES("#7"),
        COSMETICS("S"),
        SETTINGS("H");

        final String icon;

        private Type(String icon) {
            this.icon = icon;
        }
    }
}
