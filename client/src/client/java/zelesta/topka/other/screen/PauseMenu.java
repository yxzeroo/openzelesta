package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.font.SdfFont;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.Shadow;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class PauseMenu {
    private static final ClientFont TITLE_FONT = Fonts.sf_bold;
    private static final ClientFont LABEL_FONT = Fonts.sf_medium;
    private static final float BUTTON_SIZE = 40.0F;
    private static final float BUTTON_GAP = 18.0F;
    private static final float ROW_GAP = 30.0F;
    private static final float SCREEN_MARGIN = 16.0F;
    private static final Shadow BUTTON_SHADOW = Shadow.soft(1711276032, 14.0F, 3.0F);
    private static final float LABEL_SIZE = 10.0F;
    private static final float TITLE_SIZE = 17.0F;
    private static final int INT_NEG_1 = -1;
    private static final int INT_NEG_38037 = -38037;
    private static final Map<String, Integer> ICONS = Map.ofEntries(
        Map.entry("menu.returnToGame", 57660),
        Map.entry("menu.options", 57684),
        Map.entry("modmenu.title", 57641),
        Map.entry("menu.shareToLan", 57774),
        Map.entry("menu.server_links", 57576),
        Map.entry("menu.returnToMenu", 57664),
        Map.entry("menu.disconnect", 57664)
    );
    private final List<MenuButton> buttons = new ArrayList<>();
    private final float[] buttonHoverProgresses;
    private final long measuringTimeNano = Util.getMeasuringTimeNano();
    private long lastFrameNanos = this.measuringTimeNano;
    private float titleY;

    private PauseMenu(Screen screen) {
        for (Element element : screen.children()) {
            if (element instanceof PressableWidget widget) {
                String translationKey2 = translationKey(widget);
                Integer icon = ICONS.get(translationKey2);
                if (icon == null) {
                    widget.visible = false;
                } else {
                    this.buttons.add(new MenuButton(widget, icon, "menu.returnToMenu".equals(translationKey2) || "menu.disconnect".equals(translationKey2)));
                }
            }
        }

        this.buttonHoverProgresses = new float[this.buttons.size()];
        this.layoutButtons(screen);
    }

    public static PauseMenu of(Screen screen) {
        return new PauseMenu(screen);
    }

    private static String translationKey(PressableWidget pressableWidget) {
        return pressableWidget.getMessage().getContent() instanceof TranslatableTextContent translatableTextContent ? translatableTextContent.getKey() : "";
    }

    private void layoutButtons(Screen screen) {
        int i = Math.max(1, (int)((screen.width - 32.0F + 18.0F) / 58.0F));
        int i2 = Math.max(1, (this.buttons.size() + i - 1) / i);
        int i3 = (this.buttons.size() + i2 - 1) / i2;
        float f = i2 * 40.0F + (i2 - 1) * ROW_GAP;
        float f2 = (screen.height - f) / 2.0F;
        this.titleY = f2 - 44.0F;

        for (int j = 0; j < this.buttons.size(); j++) {
            int i4 = j / i3;
            int i5 = Math.min(i3, this.buttons.size() - i4 * i3);
            float f3 = i5 * 40.0F + (i5 - 1) * 18.0F;
            float f4 = (screen.width - f3) / 2.0F + j % i3 * 58.0F;
            float f5 = f2 + i4 * 70.0F;
            PressableWidget widget = this.buttons.get(j).widget();
            widget.setDimensionsAndPosition(40, 40, Math.round(f4), Math.round(f5));
        }
    }

    public void render(Screen screen, DrawContext context, int i, int i2) {
        long measuringTimeNano = Util.getMeasuringTimeNano();
        float f = MathHelper.clamp((float)(measuringTimeNano - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
        this.lastFrameNanos = measuringTimeNano;
        float f2 = MainMenuScreen.easeOut(MathHelper.clamp((float)(measuringTimeNano - this.measuringTimeNano) / 4.6E8F, 0.0F, 1.0F));
        int client = ColorUtil.client();
        SdfFont textures = zelesta.hud.render.font.Fonts.textures();
        float enterWindowScale = ViewportScale.enterWindowScale();
        Render2D.beginOverlay();
        Draw2D.rect(0.0F, 0.0F, screen.width, screen.height, MainMenuScreen.fade(-1945630708, f2));
        TITLE_FONT.drawCentered(screen.getTitle().getString(), screen.width / 2.0F, this.titleY, TITLE_SIZE, MainMenuScreen.fade(-1, f2));

        for (int j = 0; j < this.buttons.size(); j++) {
            MenuButton data = this.buttons.get(j);
            PressableWidget widget = data.widget();
            MainMenuScreen.Area area = new MainMenuScreen.Area(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
            boolean flag = widget.active && area.contains(i, i2);
            this.buttonHoverProgresses[j] = MainMenuScreen.approach(this.buttonHoverProgresses[j], flag ? 1.0F : 0.0F, f, 14.0F);
            float f3 = this.buttonHoverProgresses[j];
            int i3 = data.exit() ? -38037 : client;
            float f4 = f2 * (widget.active ? 1.0F : 0.4F);
            float f5 = area.w() / 2.0F;
            float f6 = area.x() + f5;
            float f7 = area.y() + f5;
            float f8 = 1.0F + 0.06F * f3;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(f6, f7);
            context.getMatrices().scale(f8, f8);
            context.getMatrices().translate(-f6, -f7);
            Corners corners = Corners.round(f5);
            ShapeBatch.shadow(context, area.x(), area.y(), area.w(), area.h(), corners, BUTTON_SHADOW, f4);
            int i4 = ColorUtil.interpolateColor(-652995044, -434298839, f3);
            ShapeBatch.fill(context, area.x(), area.y(), area.w(), area.h(), corners, i4, i4, i4, i4, f4);
            int i5 = ColorUtil.interpolateColor(536870911, ColorUtil.replAlpha(i3, 0.7F), f3);
            ShapeBatch.border(context, area.x(), area.y(), area.w(), area.h(), corners, 1.0F, i5, f4);
            int argb = MainMenuScreen.fade(ColorUtil.interpolateColor(data.exit() ? -29556 : -218103809, i3, f3), f4);
            if (textures != null) {
                textures.drawIcon(context, data.icon(), f6, f7, SCREEN_MARGIN, argb);
            }

            context.getMatrices().popMatrix();
            if (f3 > 0.01F) {
                LABEL_FONT.drawCentered(
                    widget.getMessage().getString(),
                    area.x() + f5,
                    area.y() + area.h() + 9.0F,
                    LABEL_SIZE,
                    MainMenuScreen.fade(ColorUtil.interpolateColor(-1, i3, 0.6F), f4 * f3)
                );
            }
        }

        Render2D.endOverlay();
        ViewportScale.restore(enterWindowScale);
    }

    @Environment(EnvType.CLIENT)
    private record MenuButton(PressableWidget widget, int icon, boolean exit) {
    }
}
