package zelesta.topka.other.screen.clickgui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.other.utils.logo.Logos;

@Environment(EnvType.CLIENT)
public final class StandardLayout {
    public static final Identifier ZELESTA_LOGO = Identifier.of("client", "textures/gui/clickgui/zelesta_logo.png");
    private static StandardLayout standardLayout;
    final FriendsPage friends = new FriendsPage();
    final ConfigsPage configs = new ConfigsPage();
    final ThemesPage themes = new ThemesPage();
    final CosmeticsPage cosmetics = new CosmeticsPage();
    final GeneralPage settings = new GeneralPage();
    private final ClassicLayout classicLayout = new ClassicLayout(this);
    private final CardsLayout cardsLayout = new CardsLayout(this);
    private Layout layout;
    private boolean swallowChar;

    private StandardLayout() {
    }

    public static StandardLayout get() {
        if (standardLayout == null) {
            standardLayout = new StandardLayout();
        }

        return standardLayout;
    }

    public static void create() {
        get();
        Logos.loadAsync();
    }

    private Layout activeLayout() {
        ClickGui clickGui = GuiGlass.clickGui();
        Object layout = clickGui != null && clickGui.layout.is("Cards") ? this.cardsLayout : this.classicLayout;
        if (this.layout != layout) {
            if (this.layout != null) {
                this.layout.releaseInput();
            }

            this.layout = (Layout)layout;
        }

        return this.layout;
    }

    public float scale() {
        return this.activeLayout().scale();
    }

    public void onPanel(float panelScale, Runnable action) {
        this.activeLayout().onPanel(panelScale, action);
    }

    public float windowWidth() {
        return this.activeLayout().windowWidth();
    }

    public float windowHeight() {
        return this.activeLayout().windowHeight();
    }

    public float x() {
        return this.activeLayout().x();
    }

    public float y() {
        return this.activeLayout().y();
    }

    public boolean contains(float f, float f2) {
        return this.activeLayout().contains(f, f2);
    }

    public void render(int i, int i2, float f, float f2, float f3) {
        this.activeLayout().render(i, i2, f, f2, f3);
    }

    public boolean mouseClicked(int i, int i2, Click click, boolean flag2) {
        return this.activeLayout().mouseClicked(click);
    }

    public boolean mouseDragged(float f, float f2) {
        return this.activeLayout().mouseDragged(f, f2);
    }

    public void mouseReleased(int i) {
        this.activeLayout().mouseReleased(i);
    }

    public void scroll(float f, float f2, double d) {
        this.activeLayout().scroll(f, f2, d);
    }

    public boolean wantsKeyboard() {
        return this.activeLayout().wantsKeyboard();
    }

    public boolean handleEscape() {
        this.swallowChar = false;
        return this.activeLayout().handleEscape();
    }

    public boolean keyPressed(int i) {
        Layout activeLayout = this.activeLayout();
        boolean wantsKeyboard = activeLayout.wantsKeyboard();
        boolean keyPressed = activeLayout.keyPressed(i);
        this.swallowChar = wantsKeyboard && !activeLayout.wantsKeyboard();
        return keyPressed;
    }

    public boolean charTyped(CharInput charInput) {
        if (this.swallowChar) {
            this.swallowChar = false;
            return true;
        } else {
            return this.activeLayout().charTyped(charInput);
        }
    }

    public void onConfigLoaded() {
        this.classicLayout.onConfigLoaded();
        this.cardsLayout.onConfigLoaded();
    }

    public void releaseInput() {
        this.swallowChar = false;
        this.activeLayout().releaseInput();
    }
}
