package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.render.hats.HitImages;
import zelesta.topka.other.manager.Theme;
import zelesta.topka.other.screen.clickgui.StandardLayout;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiMusic;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.GrayscalePass;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.ScanLinesPass;

@Environment(EnvType.CLIENT)
public class ClickGuiScreen extends Screen implements IMinecraft {
    public static float S = 1.0F;
    boolean exit = false;
    public Animation glomalAnim = new Animation();
    double lastMouseX;
    private HitImages.Hovered hovered;
    private float lastDragX;
    private float lastDragY;
    double lastMouseY;
    private static ClickGuiScreen instance;
    public static Theme selectedTheme;
    public static Theme preSelectedTheme;
    public static Theme[] themes;
    public static zelesta.topka.other.utils.animation.satoshi.Animation openAnimation = new EaseAnimation(300, 1.0);
    public static boolean searchActive = false;
    private final GrayscalePass grayscalePass = new GrayscalePass();
    private final ScanLinesPass scanLinesPass = new ScanLinesPass();
    private final List<Particle> particles = new ArrayList<>();
    private long lastSpawnTime;
    private long spawnDelayMs = 90L;
    private StandardLayout standardLayout;
    private long openedAt;

    private float guiScale() {
        return 2.0F / mc.getWindow().getScaleFactor();
    }

    private Click toGuiClick(Click click) {
        float guiScale = this.guiScale();
        return new Click(click.x() / guiScale, click.y() / guiScale, click.buttonInfo());
    }

    public static ClickGuiScreen getInstance() {
        return instance;
    }

    public void exitGui() {
        if (!this.exit) {
            GuiSounds.close();
            GuiMusic.stop();
            this.exit = true;
            this.glomalAnim.animate(0.0, 0.3, Easings.IOS);
        }
    }

    public ClickGuiScreen() {
        super(Text.literal("MenuNight"));
    }

    private boolean isEffectEnabled(String text) {
        ClickGui clickGui = Client.get().moduleManager().get(ClickGui.class);
        return clickGui != null && clickGui.effect.getValue(text);
    }

    private void spawnParticles(int i, int i2) {
        if (System.currentTimeMillis() - this.lastSpawnTime >= this.spawnDelayMs) {
            this.lastSpawnTime = System.currentTimeMillis();
            this.spawnDelayMs = 45L + (long)(Math.random() * 60.0);
            if (this.particles.size() <= 90) {
                this.particles
                    .add(new Particle((float)(Math.random() * i), (float)(Math.random() * i2), Math.random() < 0.3));
            }
        }
    }

    private static float smoothstep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }

    private void renderParticles(float f) {
        int client = ColorUtil.client();

        for (int i = this.particles.size() - 1; i >= 0; i--) {
            Particle particle = this.particles.get(i);
            float progress = particle.progress();
            if (progress >= 1.0F) {
                this.particles.remove(i);
            } else {
                float f2 = smoothstep(0.0F, 0.15F, progress) * (1.0F - smoothstep(0.6F, 1.0F, progress));
                float f3 = f2 * f;
                if (!(f3 < 0.004F)) {
                    if (particle.ring) {
                        float f4 = 1.0F - (1.0F - progress) * (1.0F - progress) * (1.0F - progress);
                        float f5 = particle.maxRadius * f4 * S;
                        if (!(f5 < 0.4F)) {
                            float f6 = 1.2F + 2.4F * (1.0F - f4);
                            Draw2D.outline(
                                particle.x - f5,
                                particle.y - f5,
                                f5 * 2.0F,
                                f5 * 2.0F,
                                f6,
                                ColorUtil.replAlpha(client, f3 * 0.85F),
                                Math.max(0.01F, f5 - 0.01F)
                            );
                        }
                    } else {
                        float f7 = particle.x + (float)Math.sin(progress * Math.PI * 2.0 + particle.phase) * particle.sway * S;
                        float f8 = particle.y - particle.drift * progress * S;
                        float f9 = particle.size * S;
                        Draw2D.glow(
                            f7 - f9,
                            f8 - f9,
                            f9 * 2.0F,
                            f9 * 2.0F,
                            ColorUtil.replAlpha(client, f3 * 0.55F),
                            f9,
                            f9 * 3.0F,
                            0.9F
                        );
                        Draw2D.circle(f7, f8, f9, ColorUtil.replAlpha(ColorUtil.interpolate(client, -1, 0.55), f3));
                    }
                }
            }
        }
    }

    @Override
    protected void init() {
        instance = this;
        this.exit = false;
        if (this.standardLayout == null) {
            StandardLayout.create();
        }

        this.standardLayout = StandardLayout.get();
        this.standardLayout.releaseInput();
        this.openedAt = System.currentTimeMillis();
        GuiSounds.open();
        GuiMusic.start(0.15F);
        this.glomalAnim = new Animation();
        this.glomalAnim.animate(1.0, 0.5, Easings.IOS);
        selectedTheme = Client.get().guiManager().getCurrentTheme();
        preSelectedTheme = Client.get().guiManager().getCurrentTheme();
        themes = Theme.values();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        this.closeWhenFadedOut();
        if (this.client == null || this.client.currentScreen == this) {
            this.glomalAnim.update();
            this.lastMouseX = mouseX / this.guiScale();
            this.lastMouseY = mouseY / this.guiScale();
            Render2D.beginOverlay();
            this.renderOverlay(context, null);
        }
    }

    public void renderOverlay(DrawContext context, RenderTickCounter renderTickCounter) {
        int i = (int)(mc.getWindow().getScaledWidth() / this.guiScale());
        int i2 = (int)(mc.getWindow().getScaledHeight() / this.guiScale());
        float glomalAnim = this.glomalAnim.get();
        if (context != null) {
            context.getMatrices().pushMatrix();
        }

        if (this.isEffectEnabled("Gray background")) {
            this.grayscalePass.draw(glomalAnim);
        }

        if (this.isEffectEnabled("Dim the background")) {
            RenderUtil.Textures.texture(
                Identifier.of("client", "textures/frame/background.png"),
                0.0F,
                0.0F,
                i,
                i2,
                ColorUtil.multAlpha(ColorUtil.client(), glomalAnim)
            );
        }

        if (this.isEffectEnabled("Particles")) {
            this.spawnParticles(i, i2);
            this.renderParticles(glomalAnim);
        } else if (!this.particles.isEmpty()) {
            this.particles.clear();
        }

        S = this.standardLayout == null ? 1.0F : this.standardLayout.scale();
        this.standardLayout.render(i, i2, (float)this.lastMouseX, (float)this.lastMouseY, glomalAnim);
        HitImages.Hovered hovered = this.hovered;
        if (hovered == null && !this.standardLayout.contains((float)this.lastMouseX, (float)this.lastMouseY) && !PopupManager.isActive()) {
            hovered = HitImages.at(i, i2, (float)this.lastMouseX, (float)this.lastMouseY);
        }

        HitImages.render(i, i2, 1.0F, hovered);
        Render2D.endOverlay();
        if (context != null) {
            context.getMatrices().popMatrix();
        }
    }

    @Override
    public void removed() {
        StandardLayout.get().releaseInput();
        this.hovered = null;
        HitImages.save();
        super.removed();
        if (Client.get() != null && Client.get().configManager() != null) {
            Client.get().configManager().autoSave();
        }
    }

    private void closeWhenFadedOut() {
        if (this.exit && (this.glomalAnim.isFinished() || this.glomalAnim.get() <= 0.02F)) {
            this.close();
            GuiMusic.stop();
            this.exit = false;
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (this.exit) {
            return true;
        } else {
            Click guiClick = this.toGuiClick(click);
            float lastMouseX = (float)guiClick.x();
            float lastMouseY = (float)guiClick.y();
            this.lastMouseX = lastMouseX;
            this.lastMouseY = lastMouseY;
            if (PopupManager.isActive()) {
                return true;
            } else {
                int i = (int)(mc.getWindow().getScaledWidth() / this.guiScale());
                int i2 = (int)(mc.getWindow().getScaledHeight() / this.guiScale());
                if (guiClick.button() == 0 && !this.standardLayout.contains(lastMouseX, lastMouseY)) {
                    this.hovered = HitImages.at(i, i2, lastMouseX, lastMouseY);
                    if (this.hovered != null) {
                        this.lastDragX = lastMouseX;
                        this.lastDragY = lastMouseY;
                        GuiSounds.sliderGrab();
                        return true;
                    }
                }

                boolean flag = this.standardLayout.mouseClicked(i, i2, guiClick, doubled);
                return flag || super.mouseClicked(click, doubled);
            }
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (this.exit) {
            return true;
        } else {
            Click guiClick = this.toGuiClick(click);
            float lastDragX = (float)guiClick.x();
            float lastDragY = (float)guiClick.y();
            if (this.hovered != null) {
                int i = (int)(mc.getWindow().getScaledWidth() / this.guiScale());
                int i2 = (int)(mc.getWindow().getScaledHeight() / this.guiScale());
                HitImages.move(this.hovered, lastDragX - this.lastDragX, lastDragY - this.lastDragY, i, i2);
                this.lastDragX = lastDragX;
                this.lastDragY = lastDragY;
                return true;
            } else {
                return this.standardLayout.mouseDragged(lastDragX, lastDragY) ? true : super.mouseDragged(click, offsetX, offsetY);
            }
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == 0 && this.hovered != null) {
            this.hovered = null;
            HitImages.save();
            GuiSounds.sliderRelease();
        }

        this.standardLayout.mouseReleased(click.button());
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (this.exit) {
            return true;
        } else if (PopupManager.isActive()) {
            if (key == 256) {
                PopupManager.onEsc();
            }

            return true;
        } else if (key == 256) {
            boolean flag = this.standardLayout.handleEscape();
            System.out.println("[EscDebug] Menu.keyPressed ESC consumed=" + flag);
            if (!flag) {
                this.exitGui();
            }

            return true;
        } else if (this.standardLayout.keyPressed(key)) {
            return true;
        } else {
            ClickGui clickGui = Client.get() != null ? Client.get().moduleManager().get(ClickGui.class) : null;
            int i = clickGui != null ? clickGui.getKey() : -1;
            if ((i <= 0 || key != i) && key != 344) {
                return super.keyPressed(input);
            } else {
                if (System.currentTimeMillis() - this.openedAt > 300L) {
                    this.exitGui();
                }

                return true;
            }
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (this.exit) {
            return true;
        } else {
            return this.standardLayout.charTyped(input) ? true : super.charTyped(input);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.exit) {
            return true;
        } else if (PopupManager.isActive()) {
            return true;
        } else {
            float f = (float)(mouseX / this.guiScale());
            float f2 = (float)(mouseY / this.guiScale());
            if (!this.standardLayout.contains(f, f2)) {
                int i = (int)(mc.getWindow().getScaledWidth() / this.guiScale());
                int i2 = (int)(mc.getWindow().getScaledHeight() / this.guiScale());
                HitImages.Hovered hovered = HitImages.at(i, i2, f, f2);
                if (hovered != null) {
                    HitImages.resize(hovered, verticalAmount);
                    GuiSounds.scroll();
                    return true;
                }
            }

            this.standardLayout.scroll(f, f2, verticalAmount);
            return true;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        final float x;
        final float y;
        final boolean ring;
        final float maxRadius;
        final float size;
        final float lifeMs;
        final float drift;
        final float sway;
        final float phase;
        final long born = System.currentTimeMillis();

        Particle(float x2, float y2, boolean ring) {
            this.x = x2;
            this.y = y2;
            this.ring = ring;
            this.maxRadius = 12.0F + (float)Math.random() * 10.0F;
            this.size = 1.1F + (float)Math.random() * 1.4F;
            this.lifeMs = ring ? 1500.0F + (float)Math.random() * 700.0F : 3200.0F + (float)Math.random() * 2200.0F;
            this.drift = 40.0F + (float)Math.random() * 60.0F;
            this.sway = 4.0F + (float)Math.random() * 8.0F;
            this.phase = (float)(Math.random() * Math.PI * 2.0);
        }

        float progress() {
            return (float)(System.currentTimeMillis() - this.born) / this.lifeMs;
        }
    }
}
