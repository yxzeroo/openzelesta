package zelesta.topka.other.screen.clickgui;

import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.hud.animation.Spring;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.other.profile.AvatarPicker;
import zelesta.topka.other.profile.ClientAccount;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.DrawBatcher;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ClassicLayout extends Layout {
    private static final float WINDOW_WIDTH = 594.0F;
    private static final float WINDOW_HEIGHT = 380.0F;
    private static final float SIDEBAR_WIDTH = 128.0F;
    private static final float HEADER_HEIGHT = 36.5F;
    private static final float CONTENT_X = 133.0F;
    private static final float ENTRY_TEXT_SIZE = 8.6F;
    private static final float MAX_SCALE = 1.32F;
    private static final float ROW_SPACING = 20.7F;
    private static final float ROW_HEIGHT = 18.7F;
    private static final float ACCOUNT_CARD_Y = 347.0F;
    private static final float CARD_HEIGHT = 27.0F;
    private static final float MENU_OVERHANG = 42.0F;
    private static final float CONFIG_CARD_Y = 316.0F;
    private static final int MAX_CONFIG_ENTRIES = 8;
    private static final float MENU_ROW_HEIGHT = 16.0F;
    private static final Category[] CATEGORIES = new Category[]{
        Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.PLAYER, Category.OTHER
    };
    private final ClassicModulesPage classicModulesPage = new ClassicModulesPage();
    private final float[] tabHoverProgresses = new float[CATEGORIES.length + Type.values().length];
    private final float[] tabSelectProgresses = new float[CATEGORIES.length + Type.values().length];
    private final Spring accountMenuSpring = new Spring(0.0, 0.31, 1.0);
    private FramePage framePage = this.classicModulesPage;
    private Category category = Category.RENDER;
    private String searchText = "";
    private boolean swallowSlash;
    private boolean searchAllSelected;
    private float searchFocusAmount;
    private float searchHover;
    private float caretX = -1.0F;
    private long lastTypedNanos;
    private final Spring configMenuSpring = new Spring(0.0, 0.31, 1.0);
    private boolean configMenuOpen;
    private float configMenuOpenness;
    private float configHover;
    private boolean accountMenuOpen;
    private float accountMenuOpenness;
    private float accountHover;
    private String breadcrumbKey;
    private float breadcrumbFade = 1.0F;

    ClassicLayout(StandardLayout standardWindow) {
        super(standardWindow);
    }

    @Override
    float width() {
        return WINDOW_WIDTH;
    }

    @Override
    float height() {
        return 380.0F;
    }

    @Override
    float maxScale() {
        return MAX_SCALE;
    }

    @Override
    void render(int screenWidth, int screenHeight, float f, float mouseY, float f3) {
        if (!(f3 <= 0.001F)) {
            float step = this.frame(screenWidth, screenHeight);
            float scale = this.scale();
            float alpha = Math.clamp(f3, 0.0F, 1.0F);
            this.window = new Box(this.x(), this.y() - (1.0F - alpha) * 10.0F * scale, this.windowWidth(), this.windowHeight());
            this.accountMenuOpenness = Math.clamp(this.accountMenuSpring.setOwner(this.accountMenuOpen ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
            this.configMenuOpenness = Math.clamp(this.configMenuSpring.setOwner(this.configMenuOpen ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
            this.searchFocusAmount = this.searchFocusAmount + ((ClickGuiScreen.searchActive ? 1.0F : 0.0F) - this.searchFocusAmount) * step;
            DrawBatcher.flushPending();
            FramePalette.updateSurface();
            FramePalette.glass(this.window, scale, alpha);
            this.drawDividers(alpha);
            float mouseX = !this.accountMenuOpen && !this.configMenuOpen ? f : Float.NEGATIVE_INFINITY;
            this.classicModulesPage.scope(this.category, this.searchText);
            this.drawSidebar(mouseX, mouseY, alpha, step);
            float f7 = this.framePage.sidePanel() ? 278.0F : 451.0F;
            Box head = this.scaledBox(CONTENT_X, 0.0F, f7, HEADER_HEIGHT);
            this.drawBreadcrumb(head, alpha, step);
            Box main = this.scaledBox(CONTENT_X, 41.0F, f7, 331.0F);
            Box side = this.scaledBox(416.0F, 0.0F, 178.0F, 380.0F);
            this.framePage.render(this.window, main, side, head, mouseX, mouseY, scale, alpha, step);
            DrawBatcher.flushPending();
            this.drawConfigCard(f, mouseY, alpha, step);
            this.drawAccountCard(this.configMenuOpen ? Float.NEGATIVE_INFINITY : f, mouseY, alpha, step);
            this.drawMenus(f, mouseY, alpha);
            ThemeTransition.render();
        }
    }

    private void drawDividers(float f) {
        float scale = this.scale();
        int i = FramePalette.tint(234881023, f);
        Draw2D.rect(this.window.x() + 128.0F * scale, this.window.y(), 0.55F * scale, this.window.h(), i);
        Draw2D.rect(
            this.window.x() + 128.0F * scale,
            this.window.y() + HEADER_HEIGHT * scale,
            (this.framePage != this.friends && this.framePage != this.themes ? 466.0F : 288.0F) * scale,
            0.55F * scale,
            i
        );
        if (this.framePage.sidePanel()) {
            Draw2D.rect(this.window.x() + 416.0F * scale, this.window.y(), 0.55F * scale, this.window.h(), i);
        }
    }

    private Box scaledBox(float f, float f2, float f3, float f4) {
        float scale = this.scale();
        return new Box(this.window.x() + f * scale, this.window.y() + f2 * scale, f3 * scale, f4 * scale);
    }

    private Box sidebarBox(float f, float f2) {
        return this.scaledBox(5.0F, f, 118.0F, f2);
    }

    private Box searchBox() {
        return this.sidebarBox(33.0F, 17.0F);
    }

    private Box categoryRow(int i) {
        return this.sidebarBox(72.0F + ROW_SPACING * i, ROW_HEIGHT);
    }

    private Box managerRow(int i) {
        return this.sidebarBox(192.0F + ROW_SPACING * i, ROW_HEIGHT);
    }

    private Box accountBox() {
        return this.sidebarBox(ACCOUNT_CARD_Y, 27.0F);
    }

    private Box accountMenuBox() {
        Box accountBox = this.accountBox();
        float scale = this.scale();
        float h = 38.0F * scale;
        return this.onPanel() ? this.placeMenu(accountBox, h) : new Box(accountBox.x(), accountBox.bottom() + 4.0F * scale, accountBox.w(), h);
    }

    private Box accountMenuRow(int i) {
        return this.menuRow(this.accountMenuBox(), i);
    }

    private Box configBox() {
        return this.sidebarBox(CONFIG_CARD_Y, 27.0F);
    }

    private List<String> configMenuEntries() {
        List<String> entries = this.configs.entries();
        return entries.subList(0, Math.min(MAX_CONFIG_ENTRIES, entries.size()));
    }

    private Box configMenuBox(int i) {
        Box configBox = this.configBox();
        float scale = this.scale();
        return this.placeMenu(configBox, (6.0F + 16.0F * i) * scale);
    }

    private Box placeMenu(Box box, float h) {
        float scale = this.scale();
        float f = this.window.bottom() + (this.onPanel() ? -4.0F : MENU_OVERHANG) * scale;
        return new Box(this.window.x() + 131.0F * scale, Math.min(box.y(), f - h), box.w(), h);
    }

    @Override
    boolean contains(float f, float f2) {
        return super.contains(f, f2)
            || this.window != null
                && (
                    this.accountMenuOpen && this.accountMenuBox().contains(f, f2)
                        || this.configMenuOpen && this.configMenuBox(this.configMenuEntries().size()).contains(f, f2)
                );
    }

    private Box menuRow(Box box, int i) {
        float scale = this.scale();
        return new Box(box.x() + 3.0F * scale, box.y() + (3.0F + 16.0F * i) * scale, box.w() - 6.0F * scale, 16.0F * scale);
    }

    private void drawSidebar(float f, float f2, float f3, float f4) {
        float scale = this.scale();
        float f5 = 24.834438F * scale;
        float f6 = 7.0F * scale;
        float f7 = 12.4F * scale;
        float f8 = f5 + f6 + Fonts.sf_bold.getWidth("Zelesta", f7);
        float f9 = this.window.x() + (128.0F * scale - f8) / 2.0F;
        float f10 = this.window.y() + 17.0F * scale;
        this.logo(f9, f10, f5, false, FramePalette.tint(-1, f3));
        FramePalette.label(Fonts.sf_bold, "Zelesta", f9 + f5 + f6, f10, f7, f8, FramePalette.tint(-1, f3));
        this.drawSearchField(f, f2, f3, f4);
        this.drawSectionHeader("MODULES", 64.0F, Integer.toString(this.classicModulesPage.grid().total()), f3);

        for (int i = 0; i < CATEGORIES.length; i++) {
            Category category = CATEGORIES[i];
            this.drawSidebarEntry(
                this.categoryRow(i),
                i,
                category.getName(),
                ModuleGroups.categoryIcon(category),
                Integer.toString(this.classicModulesPage.grid().count(category)),
                this.framePage == this.classicModulesPage && this.searchText.isBlank() && this.category == category,
                f,
                f2,
                f3,
                f4
            );
        }

        this.drawSectionHeader("MANAGER", 184.0F, null, f3);
        Type[] types = Type.values();

        for (int j = 0; j < types.length; j++) {
            Type type = types[j];

            String text3 = switch (type) {
                case FRIENDS -> Integer.toString(Client.get().friendManager().getFriends().size());
                case CONFIGS -> Integer.toString(this.configs.count());
                default -> null;
            };
            this.drawSidebarEntry(
                this.managerRow(j),
                CATEGORIES.length + j,
                type.label,
                type.icon,
                text3,
                this.framePage == this.pageFor(type),
                f,
                f2,
                f3,
                f4
            );
        }
    }

    private void drawSectionHeader(String text3, float f, String text4, float f2) {
        float scale = this.scale();
        Box box = this.sidebarBox(f - 5.0F, 10.0F);
        FramePalette.label(
            Fonts.sf_bold, text3, box.x() + 6.0F * scale, box.cy(), 6.4F * scale, 70.0F * scale, FramePalette.tint(-1962934273, f2)
        );
        if (text4 != null) {
            FramePalette.right(Fonts.sf_medium, text4, box.right() - 6.0F * scale, box.cy(), 6.4F * scale, FramePalette.tint(-1962934273, f2));
        }
    }

    private void drawSidebarEntry(
        Box box, int i, String text3, String text4, String text5, boolean flag5, float f, float f2, float f3, float f4
    ) {
        float scale = this.scale();
        float f5 = this.tabHoverProgresses[i] += ((box.contains(f, f2) ? 1.0F : 0.0F) - this.tabHoverProgresses[i]) * f4;
        float f6 = this.tabSelectProgresses[i] += ((flag5 ? 1.0F : 0.0F) - this.tabSelectProgresses[i]) * f4;
        if (f6 > 0.015F) {
            FramePalette.accentCard(box, scale, f3 * f6);
            float f7 = 9.0F * scale * f6;
            int i2 = FramePalette.tint(FramePalette.light(FramePalette.accent()), f3 * f6);
            int i3 = FramePalette.tint(FramePalette.light(FramePalette.accentEnd()), f3 * f6);
            Draw2D.gradientRect(
                this.window.x(), box.cy() - f7 / 2.0F, 2.0F * scale, f7, new int[]{i2, i2, i3, i3}, scale
            );
        }

        if (f5 > 0.02F && f6 < 0.98F) {
            Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(184549375, f3 * f5 * (1.0F - f6)), 4.5F * scale);
        }

        float f8 = Math.max(f6, f5 * 0.7F);
        FramePalette.accentIcon(
            text4, box.x() + 11.0F * scale, box.cy(), 9.0F * scale, FramePalette.mix(-1962934273, -1107296257, f8), f6, f3
        );
        FramePalette.label(
            Fonts.sf_medium,
            text3,
            box.x() + 22.0F * scale,
            box.cy(),
            ENTRY_TEXT_SIZE * scale,
            box.w() - 44.0F * scale,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, f8), f3)
        );
        if (text5 != null) {
            FramePalette.right(
                Fonts.sf_medium,
                text5,
                box.right() - 6.0F * scale,
                box.cy(),
                7.8F * scale,
                FramePalette.tint(FramePalette.mix(-1962934273, -1, f6), f3)
            );
        }
    }

    private void drawSearchField(float f, float f2, float f3, float f4) {
        Box findBox = this.searchBox();
        float scale = this.scale();
        boolean flag5 = findBox.contains(f, f2);
        this.searchHover = this.searchHover + ((!flag5 && !ClickGuiScreen.searchActive ? 0.0F : 1.0F) - this.searchHover) * f4;
        int accent = FramePalette.accent();
        int i = FramePalette.mix(16777215, accent, this.searchHover * (ClickGuiScreen.searchActive ? 0.85F : 0.3F));
        FramePalette.card(findBox, FramePalette.mix(-1946157056, 536870911, this.searchHover * 0.15F), i, scale, f3);
        FramePalette.accentIcon("I", findBox.x() + 9.0F * scale, findBox.cy(), 8.0F * scale, -1962934273, this.searchHover, f3);
        float f5 = 8.0F * scale;
        float f6 = findBox.x() + 18.0F * scale;
        float f7 = findBox.w() - 34.0F * scale;
        if (this.searchText.isEmpty() && !ClickGuiScreen.searchActive) {
            this.caretX = -1.0F;
            FramePalette.label(Fonts.sf_regular, "Search modules", f6, findBox.cy(), f5, f7, FramePalette.tint(1728053247, f3));
            float f8 = 10.5F * scale;
            FramePalette.keycap(findBox.right() - f8 - 3.5F * scale, findBox.cy() - f8 / 2.0F, f8, f8, "/", 0.0F, false, scale, f3);
        } else {
            float width = Fonts.sf_regular.getWidth(this.searchText, f5);
            if (ClickGuiScreen.searchActive && this.searchAllSelected && !this.searchText.isEmpty()) {
                Draw2D.rect(
                    f6,
                    findBox.cy() - 4.5F * scale,
                    Math.min(f7, width),
                    9.0F * scale,
                    FramePalette.tint(FramePalette.mix(1090519039, accent, 0.25F), f3 * 0.6F),
                    1.5F * scale
                );
            }

            float f9 = FramePalette.capY(Fonts.sf_regular, findBox.cy(), f5);
            if (width > f7) {
                Fonts.sf_regular.drawFadingTextReverse(this.searchText, f6, f9, f7, FramePalette.tint(-1, f3), f5);
            } else {
                float f10 = Math.clamp(1.0F - (float)(System.nanoTime() - this.lastTypedNanos) / 1.6E8F, 0.0F, 1.0F);
                f10 *= f10;
                int i2 = this.searchText.isEmpty() ? 0 : this.searchText.offsetByCodePoints(this.searchText.length(), -1);
                String text3 = this.searchText.substring(0, i2);
                String text4 = this.searchText.substring(i2);
                Fonts.sf_regular.draw(text3, f6, f9, f5, FramePalette.tint(-1, f3));
                Fonts.sf_regular
                    .draw(
                        text4,
                        f6 + Fonts.sf_regular.getWidth(text3, f5),
                        f9 - f10 * 1.8F * scale,
                        f5,
                        FramePalette.tint(FramePalette.mix(-1, accent, f10 * 0.6F), f3)
                    );
            }

            if (ClickGuiScreen.searchActive) {
                float f11 = f6 + Math.min(f7, width) + scale;
                this.caretX = this.caretX < 0.0F ? f11 : this.caretX + (f11 - this.caretX) * Math.min(1.0F, f4 * 1.3F);
                if (!this.searchAllSelected) {
                    float f12 = (float)(Math.sin(System.nanoTime() / 1.8E8) * 0.5 + 0.5);
                    Draw2D.rect(
                        this.caretX,
                        findBox.cy() - 4.0F * scale,
                        0.7F * scale,
                        8.0F * scale,
                        FramePalette.tint(accent, f3 * (0.25F + 0.75F * f12)),
                        0.35F * scale
                    );
                }
            } else {
                this.caretX = -1.0F;
            }

            if (!this.searchText.isEmpty()) {
                Box box = this.clearSearchBox();
                boolean flag6 = box.contains(f, f2);
                if (flag6) {
                    Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(536870911, f3), 3.5F * scale);
                }

                IconGlyphs.draw("#38", box.cx(), box.cy(), 6.5F * scale, FramePalette.tint(flag6 ? -1 : -1962934273, f3));
            }
        }
    }

    private Box clearSearchBox() {
        Box box = this.searchBox();
        float scale = this.scale();
        return new Box(box.right() - 14.0F * scale, box.cy() - 5.5F * scale, 11.0F * scale, 11.0F * scale);
    }

    private void drawBreadcrumb(Box box, float f, float f2) {
        float scale = this.scale();
        String text3 = this.framePage == this.classicModulesPage ? (this.searchText.isBlank() ? this.category.getName() : "Search") : null;
        String title = this.framePage.title();
        String breadcrumbKey = title + "/" + text3;
        if (!breadcrumbKey.equals(this.breadcrumbKey)) {
            this.breadcrumbFade = this.breadcrumbKey == null ? 1.0F : 0.0F;
            this.breadcrumbKey = breadcrumbKey;
        }

        this.breadcrumbFade = this.breadcrumbFade + (1.0F - this.breadcrumbFade) * f2;
        float f3 = 8.2F * scale;
        float f4 = box.x() + 3.0F * scale;
        float f5 = box.cy();
        String text5 = "  /  ";
        float f6 = 14.701987F * scale;
        this.logo(f4, f5, f6, true, FramePalette.tint(-419430401, f));
        f4 += f6 + 4.5F * scale;
        f4 = this.drawCrumbText("Zelesta", f4, f5, f3, -1962934273, f);
        f4 = this.drawCrumbText(text5, f4, f5, f3, 1728053247, f);
        float f7 = f * this.breadcrumbFade;
        float f8 = (1.0F - this.breadcrumbFade) * 5.0F * scale;
        if (text3 == null) {
            this.drawCurrentCrumb(this.framePage.icon(), title, f4 + f8, f5, f3, f7);
        } else {
            f4 = this.drawCrumbText(title, f4, f5, f3, -1962934273, f);
            f4 = this.drawCrumbText(text5, f4, f5, f3, 1728053247, f);
            this.drawCurrentCrumb(
                this.searchText.isBlank() ? ModuleGroups.categoryIcon(this.category) : "I", text3, f4 + f8, f5, f3, f7
            );
        }
    }

    private void drawCurrentCrumb(String text3, String text4, float f, float f2, float f3, float f4) {
        float scale = this.scale();
        FramePalette.accentIcon(text3, f + 4.0F * scale, f2, 8.0F * scale, -1107296257, 0.55F, f4);
        this.drawCrumbText(text4, f + 11.0F * scale, f2, f3, -1, f4);
    }

    private float drawCrumbText(String text3, float f, float f2, float f3, int i, float f4) {
        Fonts.sf_medium.draw(text3, f, FramePalette.capY(Fonts.sf_medium, f2, f3), f3, FramePalette.tint(i, f4));
        return f + Fonts.sf_medium.getWidth(text3, f3);
    }

    private void drawAccountCard(float f, float f2, float f3, float f4) {
        float scale = this.scale();
        Box accountBox = this.accountBox();
        boolean flag5 = !this.accountMenuOpen && accountBox.contains(f, f2);
        this.accountHover = this.accountHover + ((!flag5 && !this.accountMenuOpen ? 0.0F : 1.0F) - this.accountHover) * f4;
        FramePalette.card(accountBox, FramePalette.mix(-1946157056, 536870911, 0.15F * this.accountHover), 0, scale, f3);
        ClientAccount avatarManager = ClientAccount.get();
        float f5 = 17.0F * scale;
        float f6 = accountBox.x() + 5.0F * scale;
        float f7 = accountBox.cy() - f5 / 2.0F;
        drawAccountAvatar(avatarManager, f6, f7, f5, f3, scale);
        float f8 = f6 + f5 + 6.0F * scale;
        float f9 = accountBox.right() - 18.0F * scale - f8;
        String name = avatarManager.name();
        if (name == null || name.isBlank()) {
            name = MinecraftClient.getInstance().getSession().getUsername();
        }

        FramePalette.label(Fonts.sf_bold, name, f8, accountBox.cy() - 4.3F * scale, 8.2F * scale, f9, FramePalette.tint(-1, f3));
        String text3 = avatarManager.source() == ClientAccount.Source.CUSTOM ? "Custom picture" : "Discord picture";
        FramePalette.label(Fonts.sf_regular, text3, f8, accountBox.cy() + 4.8F * scale, 7.8F * scale, f9, FramePalette.tint(-1962934273, f3));
        this.drawSelectorChevrons(accountBox, this.accountHover, f3);
    }

    private void drawSelectorChevrons(Box box, float f, float f2) {
        float scale = this.scale();
        int i = FramePalette.tint(FramePalette.mix(-1962934273, -1, f), f2);
        IconGlyphs.chevron(box.right() - 9.0F * scale, box.cy() - 2.2F * scale, 6.0F * scale, -1.0F, i);
        IconGlyphs.chevron(box.right() - 9.0F * scale, box.cy() + 2.2F * scale, 6.0F * scale, 1.0F, i);
    }

    private void drawConfigCard(float f, float f2, float f3, float f4) {
        float scale = this.scale();
        Box configBox = this.configBox();
        boolean flag5 = !this.accountMenuOpen && !this.configMenuOpen && configBox.contains(f, f2);
        this.configHover = this.configHover + ((!flag5 && !this.configMenuOpen ? 0.0F : 1.0F) - this.configHover) * f4;
        FramePalette.card(configBox, FramePalette.mix(-1946157056, 536870911, 0.15F * this.configHover), 0, scale, f3);
        String loaded = this.configs.loaded();
        boolean flag6 = loaded != null;
        float w = 17.0F * scale;
        Box box = new Box(configBox.x() + 5.0F * scale, configBox.cy() - w / 2.0F, w, w);
        FramePalette.card(box, flag6 ? -15583194 : 285212671, flag6 ? 1079692166 : 352321535, scale, f3);
        IconGlyphs.draw("#15", box.cx(), box.cy(), 9.0F * scale, FramePalette.tint(flag6 ? -10826874 : -1962934273, f3));
        float f5 = box.right() + 6.0F * scale;
        float f6 = configBox.right() - 18.0F * scale - f5;
        FramePalette.label(
            Fonts.sf_bold, flag6 ? loaded : "No config", f5, configBox.cy() - 4.3F * scale, 8.2F * scale, f6, FramePalette.tint(-1, f3)
        );
        String text3 = flag6 ? "Saved · " + this.configs.age(loaded).toLowerCase(Locale.ROOT) : "Pick one to load";

        FramePalette.label(Fonts.sf_regular, text3, f5, configBox.cy() + 4.8F * scale, 7.8F * scale, f6, FramePalette.tint(-1962934273, f3));
        this.drawSelectorChevrons(configBox, this.configHover, f3);
    }

    private float beginMenu(Box box, float f, float f2) {
        float scale = this.scale();
        float f3 = box.h() * f;
        ScissorUtil.enable(box.x() - scale, box.y() - scale, box.w() + 2.0F * scale, f3 + 2.0F * scale);
        FramePalette.card(box, FramePalette.menu(), 352321535, scale, f2 * f);
        return f2 * f;
    }

    private void drawMenus(float f, float f2, float f3) {
        if (this.configMenuOpenness >= 0.01F) {
            List<String> configMenuEntries = this.configMenuEntries();
            Box configMenuBox = this.configMenuBox(configMenuEntries.size());
            float f4 = this.beginMenu(configMenuBox, this.configMenuOpenness, f3);

            for (int i = 0; i < configMenuEntries.size(); i++) {
                String text3 = configMenuEntries.get(i);
                this.drawMenuItem(this.menuRow(configMenuBox, i), text3, "#15", text3.equals(this.configs.loaded()), f, f2, f4);
            }

            ScissorUtil.disable();
        }

        if (!(this.accountMenuOpenness < 0.01F)) {
            ClientAccount avatarManager = ClientAccount.get();
            float f5 = this.beginMenu(this.accountMenuBox(), this.accountMenuOpenness, f3);
            this.drawMenuItem(this.accountMenuRow(0), "Discord", "R", avatarManager.source() == ClientAccount.Source.DISCORD, f, f2, f5);
            this.drawMenuItem(
                this.accountMenuRow(1),
                AvatarPicker.busy() ? "Choosing..." : "Custom picture",
                "K",
                avatarManager.source() == ClientAccount.Source.CUSTOM,
                f,
                f2,
                f5
            );
            ScissorUtil.disable();
        }
    }

    private void drawMenuItem(Box box, String text3, String text4, boolean flag5, float f, float f2, float f3) {
        float scale = this.scale();
        if (box.contains(f, f2)) {
            Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(184549375, f3), 3.5F * scale);
        }

        IconGlyphs.draw(text4, box.x() + 9.0F * scale, box.cy(), 8.0F * scale, FramePalette.tint(flag5 ? -1 : -1962934273, f3));
        FramePalette.label(
            Fonts.sf_medium,
            text3,
            box.x() + 19.0F * scale,
            box.cy(),
            8.0F * scale,
            box.w() - 34.0F * scale,
            FramePalette.tint(flag5 ? -1 : -1107296257, f3)
        );
        if (flag5) {
            IconGlyphs.checkmark(box.right() - 8.0F * scale, box.cy(), 7.0F * scale, FramePalette.tint(-1, f3));
        }
    }

    static void drawAccountAvatar(ClientAccount avatarManager, float f, float f2, float f3, float f4, float f5) {
        int i = FramePalette.tint(-1, f4);
        if (avatarManager.hasAvatar()) {
            Draw2D.texture(avatarManager.avatarTexture(), f, f2, f3, f3, 1.2F, f3 / 2.0F, i, true);
        } else {
            Identifier identifier = localSkinTexture();
            if (identifier != null) {
                PlayerHeads.draw(identifier, f, f2, f3, f3 / 2.0F, f4);
            } else {
                Draw2D.rect(f, f2, f3, f3, FramePalette.tint(536870911, f4), f3 / 2.0F);
                String name = avatarManager.name();
                String text3 = name != null && !name.isBlank() ? name.substring(0, 1).toUpperCase(Locale.ROOT) : "?";
                FramePalette.center(Fonts.sf_bold, text3, f + f3 / 2.0F, f2 + f3 / 2.0F, 6.5F * f5, i);
            }
        }
    }

    private static Identifier localSkinTexture() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null ? client.player.getSkin().body().texturePath() : DefaultSkinHelper.getTexture();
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

    private void openPage(FramePage framePage) {
        this.framePage.blur();
        this.framePage = framePage;
        ClickGuiScreen.searchActive = false;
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
            if (this.framePage == this.classicModulesPage && this.classicModulesPage.binding() && button >= 2) {
                return this.classicModulesPage.mouseClicked(mouseX, mouseY, button);
            } else if (this.configMenuOpen) {
                this.configMenuOpen = false;
                List<String> configMenuEntries = this.configMenuEntries();
                Box configMenuBox = this.configMenuBox(configMenuEntries.size());

                for (int i = 0; button == 0 && i < configMenuEntries.size(); i++) {
                    if (this.menuRow(configMenuBox, i).contains(mouseX, mouseY)) {
                        this.configs.load(configMenuEntries.get(i));
                        GuiSounds.button();
                        break;
                    }
                }

                return true;
            } else if (this.accountMenuOpen) {
                this.accountMenuOpen = false;
                Box accountMenuBox = this.accountMenuBox();
                if (button == 0 && accountMenuBox.contains(mouseX, mouseY)) {
                    if (this.accountMenuRow(0).contains(mouseX, mouseY)) {
                        ClientAccount.get().useDiscord();
                        GuiSounds.button();
                    }

                    if (this.accountMenuRow(1).contains(mouseX, mouseY)) {
                        GuiSounds.button();
                        AvatarPicker.pick(text3 -> Notifications.show(Notifications.Kind.ERROR, "Profile picture", text3));
                    }
                }

                return true;
            } else if (button == 0 && this.accountBox().contains(mouseX, mouseY)) {
                ClickGuiScreen.searchActive = false;
                this.framePage.blur();
                this.accountMenuOpen = true;
                GuiSounds.expand(true);
                return true;
            } else if (button == 0 && this.configBox().contains(mouseX, mouseY)) {
                ClickGuiScreen.searchActive = false;
                this.framePage.blur();
                this.configMenuOpen = !this.configMenuEntries().isEmpty();
                GuiSounds.expand(true);
                return true;
            } else if (!this.searchBox().contains(mouseX, mouseY)) {
                ClickGuiScreen.searchActive = false;
                if (button == 0 && this.clickSidebar(mouseX, mouseY)) {
                    return true;
                } else {
                    return this.framePage.mouseClicked(mouseX, mouseY, button) ? true : this.window.contains(mouseX, mouseY);
                }
            } else {
                if (button != 0 || !this.searchText.isEmpty() && this.clearSearchBox().contains(mouseX, mouseY)) {
                    this.setSearchText("");
                    if (button == 0) {
                        this.startSearch();
                    } else {
                        ClickGuiScreen.searchActive = false;
                    }

                    GuiSounds.searchClear();
                } else {
                    this.startSearch();
                }

                return true;
            }
        }
    }

    private boolean clickSidebar(float f, float f2) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (this.categoryRow(i).contains(f, f2)) {
                Category category = CATEGORIES[i];
                if (this.framePage != this.classicModulesPage || this.category != category || !this.searchText.isEmpty()) {
                    this.category = category;
                    this.searchText = "";
                    this.openPage(this.classicModulesPage);
                    GuiSounds.category(i, CATEGORIES.length);
                }

                return true;
            }
        }

        Type[] types = Type.values();

        for (int j = 0; j < types.length; j++) {
            if (this.managerRow(j).contains(f, f2)) {
                FramePage pageFor = this.pageFor(types[j]);
                if (this.framePage != pageFor) {
                    this.openPage(pageFor);
                    GuiSounds.category(CATEGORIES.length + j, CATEGORIES.length + types.length);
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
        if (!this.accountMenuOpen && !this.configMenuOpen && this.window != null) {
            this.framePage.scroll(f, f2, (float)d);
        }
    }

    @Override
    boolean wantsKeyboard() {
        return ClickGuiScreen.searchActive || this.accountMenuOpen || this.configMenuOpen || this.framePage.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (!this.accountMenuOpen && !this.configMenuOpen) {
            if (ClickGuiScreen.searchActive) {
                this.handleSearchKey(i);
                return true;
            } else if (this.framePage.wantsKeyboard()) {
                return this.framePage.keyPressed(i);
            } else if (i == 47) {
                this.startSearch();
                this.swallowSlash = true;
                return true;
            } else {
                return this.framePage.keyPressed(i);
            }
        } else {
            if (i == 256) {
                this.accountMenuOpen = this.configMenuOpen = false;
            }

            return true;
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
                    ClickGuiScreen.searchActive = false;
                    this.searchAllSelected = false;
                    break;
                case 257:
                case 335:
                    ClickGuiScreen.searchActive = false;
                    this.searchAllSelected = false;
                    this.classicModulesPage.scope(this.category, this.searchText);
                    this.classicModulesPage.activateSearchResult();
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
        if (!charInput.isValidChar() || this.accountMenuOpen || this.configMenuOpen) {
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
        } else {
            return this.framePage.charTyped(charInput);
        }
    }

    private void startSearch() {
        if (this.framePage != this.classicModulesPage) {
            this.openPage(this.classicModulesPage);
        }

        if (!ClickGuiScreen.searchActive) {
            GuiSounds.editStart();
        }

        ClickGuiScreen.searchActive = true;
        this.searchAllSelected = false;
    }

    private void insertSearchText(String text3) {
        String text4 = this.searchAllSelected ? "" : this.searchText;
        int i = 60 - text4.codePointCount(0, text4.length());
        int i2 = Math.min(i, text3.codePointCount(0, text3.length()));
        if (i2 >= 1) {
            this.setSearchText(text4 + text3.substring(0, text3.offsetByCodePoints(0, i2)));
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
        this.classicModulesPage.configLoaded();
    }

    @Override
    void releaseInput() {
        this.framePage.blur();
        this.classicModulesPage.cancelBinding();
        ClickGuiScreen.searchActive = false;
        this.swallowSlash = false;
        this.searchAllSelected = false;
        this.accountMenuOpen = this.configMenuOpen = false;
        this.accountMenuOpenness = this.configMenuOpenness = this.searchFocusAmount = 0.0F;
        this.accountMenuSpring.snap(0.0);
        this.configMenuSpring.snap(0.0);
        this.frameTime = 0L;
        this.window = null;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        FRIENDS("Friends", "F"),
        CONFIGS("Configs", "#5"),
        THEMES("Themes", "#7"),
        COSMETICS("Cosmetics", "S"),
        SETTINGS("Settings", "H");

        final String label;
        final String icon;

        private Type(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }
}
