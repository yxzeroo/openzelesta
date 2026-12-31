package zelesta.topka.other.screen.clickgui;

import com.mojang.blaze3d.textures.FilterMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.util.Identifier;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.logo.Logos;
import zelesta.topka.other.utils.render.Draw2D;

@Environment(EnvType.CLIENT)
abstract class Layout {
    static final float LOGO_ASPECT = 1.986755F;
    private static final float LOGO_SIZE_FACTOR = 1.1733333F;
    private static final float LOGO_SUPERSAMPLE = 2.0F;
    final FriendsPage friends;
    final ConfigsPage configs;
    final ThemesPage themes;
    final CosmeticsPage cosmetics;
    final GeneralPage settings;
    private float panelScale;
    private boolean onPanel;
    private int screenWidth;
    private int screenHeight;
    long frameTime;
    Box window;

    Layout(StandardLayout standardWindow) {
        this.friends = standardWindow.friends;
        this.configs = standardWindow.configs;
        this.themes = standardWindow.themes;
        this.cosmetics = standardWindow.cosmetics;
        this.settings = standardWindow.settings;
    }

    abstract float width();

    abstract float height();

    abstract float maxScale();

    float scale() {
        if (this.onPanel) {
            return this.panelScale;
        } else {
            return this.screenWidth > 0 && this.screenHeight > 0
                ? Math.max(
                    0.2F, Math.min(this.maxScale(), Math.min(0.81F * this.screenHeight / this.height(), 0.81F * this.screenWidth / this.width()))
                )
                : this.maxScale();
        }
    }

    void onPanel(float panelScale, Runnable action) {
        boolean onPanel = this.onPanel;
        float panelScale2 = this.panelScale;
        float s2 = ClickGuiScreen.S;
        this.onPanel = true;
        this.panelScale = panelScale;
        ClickGuiScreen.S = panelScale;

        try {
            action.run();
        } finally {
            this.onPanel = onPanel;
            this.panelScale = panelScale2;
            ClickGuiScreen.S = s2;
        }
    }

    void logo(float f, float f2, float f3, boolean flag, int i) {
        float f4 = f3 * LOGO_SIZE_FACTOR;
        Identifier logo = Logos.getLogo();
        float f5 = f - f4 * 27.0F / 352.0F;
        float f6 = f2 - f4 * 176.5F / 352.0F;
        if (!this.onPanel) {
            int i2 = Math.max(1, Math.round(f4 * 2.0F));
            logo = flag ? Logos.crumbLogo(i2) : Logos.brandLogo(i2);
            f4 = i2 / 2.0F;
            f5 = Math.round(f5 * 2.0F) / 2.0F;
            f6 = Math.round(f6 * 2.0F) / 2.0F;
        }

        Draw2D.texture(logo, f5, f6, f4, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, 1.0F, 0.0F, FilterMode.LINEAR, true);
    }

    boolean onPanel() {
        return this.onPanel;
    }

    float windowWidth() {
        return this.width() * this.scale();
    }

    float windowHeight() {
        return this.height() * this.scale();
    }

    float x() {
        return this.onPanel ? 0.0F : Math.round((this.screenWidth - this.windowWidth()) / 2.0F);
    }

    float y() {
        return this.onPanel ? 0.0F : Math.round((this.screenHeight - this.windowHeight()) / 2.0F);
    }

    boolean contains(float f, float f2) {
        return this.window != null && this.window.contains(f, f2);
    }

    float frame(int screenWidth, int screenHeight) {
        if (!this.onPanel) {
            this.screenWidth = screenWidth;
            this.screenHeight = screenHeight;
        }

        long nanoTime = System.nanoTime();
        float f = this.frameTime == 0L ? 0.016666668F : Math.clamp((float)(nanoTime - this.frameTime) / 1.0E9F, 0.0F, 0.06F);
        this.frameTime = nanoTime;
        return 1.0F - (float)Math.exp(-19.0F * f);
    }

    abstract void render(int i, int i2, float f, float f2, float f3);

    abstract boolean mouseClicked(Click click);

    abstract boolean mouseDragged(float f, float f2);

    abstract void mouseReleased(int i);

    abstract void scroll(float f, float f2, double d);

    abstract boolean wantsKeyboard();

    boolean handleEscape() {
        return this.keyPressed(256);
    }

    abstract boolean keyPressed(int i);

    abstract boolean charTyped(CharInput charInput);

    abstract void onConfigLoaded();

    abstract void releaseInput();
}
