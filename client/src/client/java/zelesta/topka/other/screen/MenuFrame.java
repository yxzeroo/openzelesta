package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.Window;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class MenuFrame {
    private static final float MIN_CONTENT_WIDTH = 320.0F;
    private static final float MIN_CONTENT_HEIGHT = 240.0F;
    private static final float ROOMY_CONTENT_WIDTH = 440.0F;
    private static final float ROOMY_CONTENT_HEIGHT = 320.0F;
    private static final float MAX_SCALE = 1.5F;
    private static final float SLIDE_IN_MS = 460.0F;
    private static final float SLIDE_IN_OFFSET = 14.0F;
    private static Screen opened;
    private static long measuringTimeMs;

    private MenuFrame() {
    }

    public static boolean active(Screen screen) {
        MainMenuScreen frameHost = MainMenuScreen.frameHost();
        return frameHost != null
            && screen != frameHost
            && !(screen instanceof TitleScreen)
            && MenuOverlay.menuContext()
            && !MenuOverlay.dialog(screen)
            && VanillaScreens.vanillaOrSodium(screen);
    }

    public static boolean menuText() {
        Screen currentScreen = MinecraftClient.getInstance().currentScreen;
        return currentScreen != null && (MenuOverlay.styled() || MenuOverlay.handles(currentScreen));
    }

    private static MainMenuScreen.Area currentFrame() {
        Window window = MinecraftClient.getInstance().getWindow();
        return MainMenuScreen.frameHost().frameBox(window.getScaledWidth(), window.getScaledHeight());
    }

    static int offsetX() {
        return Math.round(currentFrame().x());
    }

    static int offsetY() {
        return Math.round(currentFrame().y());
    }

    static float scale() {
        MainMenuScreen.Area area = currentFrame();
        float f = Math.min(area.w() / 320.0F, area.h() / MIN_CONTENT_HEIGHT);
        float f2 = Math.clamp(Math.min(area.w() / ROOMY_CONTENT_WIDTH, area.h() / 320.0F), 1.0F, MAX_SCALE);
        float scaleFactor = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return Math.max(1.0F, (float)Math.round((f < 1.0F ? f : f2) * scaleFactor)) / scaleFactor;
    }

    public static int width(Screen screen, int i) {
        return active(screen) ? (int)(currentFrame().w() / scale()) : i;
    }

    public static int height(Screen screen, int i) {
        return active(screen) ? (int)(currentFrame().h() / scale()) : i;
    }

    public static void opened(Screen screen) {
        opened = screen;
        measuringTimeMs = Util.getMeasuringTimeMs();
    }

    public static void begin(Screen screen, DrawContext context, float deltaTicks) {
        MainMenuScreen.frameHost().renderFrame(context, deltaTicks);
        float scale2 = scale();
        float f2 = screen == opened
            ? (1.0F - MainMenuScreen.easeOut(MathHelper.clamp((float)(Util.getMeasuringTimeMs() - measuringTimeMs) / SLIDE_IN_MS, 0.0F, 1.0F)))
                * SLIDE_IN_OFFSET
            : 0.0F;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(offsetX(), offsetY() + f2);
        context.getMatrices().scale(scale2, scale2);
    }

    public static void end(DrawContext context) {
        context.getMatrices().popMatrix();
    }

    public static boolean leave(Click click, boolean doubled) {
        return MainMenuScreen.frameHost().frameClick(click, doubled);
    }

    public static Click local(Click click) {
        return new Click(localX(click.x()), localY(click.y()), click.buttonInfo());
    }

    public static double localX(double d) {
        return (d - offsetX()) / scale();
    }

    public static double localY(double d) {
        return (d - offsetY()) / scale();
    }
}
