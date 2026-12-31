package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.option.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.TelemetryInfoScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen.WorldEntryReason;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import zelesta.hud.animation.Spring;
import zelesta.topka.inject.ConfirmScreenAccessor;
import zelesta.topka.inject.ConnectScreenAccessor;
import zelesta.topka.inject.DisconnectionInfoAccessor;
import zelesta.topka.inject.LevelLoadingScreenAccessor;
import zelesta.topka.inject.ProgressScreenAccessor;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class MenuOverlay {
    private static final ClientFont TITLE_FONT = Fonts.sf_bold;
    private static final ClientFont BODY_FONT = Fonts.sf_regular;
    private static final float CARD_PADDING = 18.0F;
    private static final float TITLE_SIZE = 14.0F;
    private static final float TITLE_LINE_HEIGHT = 18.0F;
    private static final float MESSAGE_SIZE = 10.5F;
    private static final float MESSAGE_LINE_HEIGHT = 14.0F;
    private static final float BUTTON_HEIGHT = 20.0F;
    private static final float BUTTON_GAP = 6.0F;
    private static final float MAX_BUTTON_WIDTH = 150.0F;
    private static final float CARD_CORNER_RADIUS = 16.0F;
    private static final float MIN_DIALOG_WIDTH = 280.0F;
    private static final float STATUS_CARD_WIDTH = 260.0F;
    private static final float FLOAT_NEG_1_0 = -1.0F;
    private static final float PROGRESS_SMOOTHING_RATE = 5.0F;
    private static final long LOADING_CYCLE_MS = 2200L;
    private static final long REAPPEAR_GAP_MS = 250L;
    private static final float APPEAR_START_SCALE = 0.93F;
    private static final Spring APPEAR_SPRING = new Spring(0.0, 0.44, 0.8);
    private static final Spring X_SPRING = new Spring(0.0, 0.46, 0.84);
    private static final Spring Y_SPRING = new Spring(0.0, 0.46, 0.84);
    private static final Spring WIDTH_SPRING = new Spring(0.0, 0.46, 0.84);
    private static final Spring HEIGHT_SPRING = new Spring(0.0, 0.46, 0.84);
    private static long lastCardFrameTime;
    private static Screen lastScreen;
    private static float shownProgress;
    private static long lastProgressTime;
    private static final List<ErrorHint> ERROR_HINTS = List.of(
        new ErrorHint(
            "Server not found", "That address doesn't exist. Check the IP for typos.", "unknownhost", "unknown host", "unresolved"
        ),
        new ErrorHint("Connection throttled", "You reconnected too fast. Wait a few seconds and try again.", "throttl"),
        new ErrorHint(
            "Connection timed out", "The server didn't answer. It may be offline or blocking you.", "timed out", "timeout"
        ),
        new ErrorHint(
            "Connection refused", "Nothing answers on that address. The server is offline or the port is wrong.", "connection refused"
        ),
        new ErrorHint(
            "No network",
            "The server can't be reached from your network. Check your internet connection.",
            "network is unreachable",
            "no route to host"
        ),
        new ErrorHint("Banned", "This account is banned from the server.", "banned"),
        new ErrorHint("Not whitelisted", "This server only lets in whitelisted players.", "whitelist", "white-list"),
        new ErrorHint("Server is full", "No free slots right now. Try again later.", "server_full", "server is full"),
        new ErrorHint("Version mismatch", "The server runs a different Minecraft version.", "outdated", "incompatible"),
        new ErrorHint(
            "Authentication failed",
            "This game session is offline, so online servers refuse it. Open Accounts in the main menu and sign in with your Microsoft account.",
            "invalidsession",
            "invalid session",
            "failed to verify",
            "authservers",
            "unverified_username"
        ),
        new ErrorHint(
            "Logged in elsewhere", "This account just joined from another location.", "duplicate_login", "another location"
        ),
        new ErrorHint("Kicked", "The server removed you.", "kicked"),
        new ErrorHint(
            "Connection lost", "The connection dropped unexpectedly.", "connection reset", "endofstream", "end of stream"
        )
    );

    private MenuOverlay() {
    }

    public static boolean menuContext() {
        return MinecraftClient.getInstance().world == null && BackdropButtons.enabled();
    }

    public static boolean styled() {
        if (!BackdropButtons.enabled()) {
            return false;
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            return client.world == null || settings(client.currentScreen);
        }
    }

    public static boolean settings(Screen screen) {
        return screen instanceof GameOptionsScreen
            || screen instanceof OptionsScreen
            || screen instanceof PackScreen
            || screen instanceof TelemetryInfoScreen
            || screen instanceof CreditsAndAttributionScreen
            || screen instanceof ConfirmScreen;
    }

    public static boolean handles(Screen screen) {
        if (!BackdropButtons.enabled()) {
            return false;
        } else if (screen instanceof LevelLoadingScreen levelLoadingScreen) {
            return ((LevelLoadingScreenAccessor)levelLoadingScreen).zelesta$getReason() == WorldEntryReason.OTHER;
        } else if (screen instanceof MenuOptionHolder menuLayoutHolder && menuLayoutHolder.zelesta$menuLayout() != null) {
            return true;
        } else if (screen instanceof MessageScreen || screen instanceof AccessibilityOnboardingScreen) {
            return true;
        } else {
            return screen instanceof ConfirmScreen ? true : menuContext() && dialog(screen);
        }
    }

    static boolean dialog(Screen screen) {
        return screen instanceof ConfirmScreen
            || screen instanceof ProgressScreen
            || screen instanceof ConnectScreen
            || screen instanceof MessageScreen
            || screen instanceof LevelLoadingScreen
            || screen instanceof DisconnectedScreen;
    }

    public static boolean render(Screen screen, DrawContext context, int i, int i2, float f) {
        if (!handles(screen)) {
            return false;
        } else {
            float enterWindowScale = ViewportScale.enterWindowScale();

            boolean flag;
            try {
                flag = renderVanillaScreen(screen, context, i, i2, f);
            } finally {
                ViewportScale.restore(enterWindowScale);
            }

            return flag;
        }
    }

    private static boolean renderVanillaScreen(Screen screen, DrawContext context, int i, int i2, float f) {
        if (screen instanceof LevelLoadingScreen levelLoadingScreen) {
            drawStatusScreen(screen, "Loading world", null, ((LevelLoadingScreenAccessor)levelLoadingScreen).zelesta$getLoadProgress(), context, i, i2, f);
            return true;
        } else if (screen instanceof AccessibilityOnboardingScreen) {
            context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), -15724524);
            MainMenuScreen.Area area = widgetBounds(screen);
            if (area != null) {
                context.createNewRootLayer();
                BackdropButtons.panel(context, area.x(), area.y(), area.w(), area.h(), 0.0F, true);
            }

            context.createNewRootLayer();
            return false;
        } else if (screen instanceof MenuOptionHolder menuLayoutHolder) {
            menuLayoutHolder.zelesta$menuLayout().render(screen, context, i, i2, f);
            return true;
        } else if (screen instanceof ConfirmScreen confirmScreen) {
            drawDialog(
                confirmScreen,
                layoutDialog(confirmScreen, confirmScreen.getTitle().getString(), textToString(((ConfirmScreenAccessor)confirmScreen).zelesta$getMessage())),
                context,
                i,
                i2,
                f
            );
            return true;
        } else if (screen instanceof DisconnectedScreen disconnectedScreen) {
            return disconnectDialog(disconnectedScreen, context, i, i2, f);
        } else if (screen instanceof ProgressScreen progressScreen) {
            ProgressScreenAccessor progressScreenAccessor = (ProgressScreenAccessor)progressScreen;
            drawStatusScreen(
                screen,
                textToString(progressScreenAccessor.zelesta$getProgressTitle()),
                textToString(progressScreenAccessor.zelesta$getTask()),
                progressScreenAccessor.zelesta$getProgress() > 0 ? progressScreenAccessor.zelesta$getProgress() / 100.0F : -1.0F,
                context,
                i,
                i2,
                f
            );
            return true;
        } else if (screen instanceof ConnectScreen connectScreen) {
            drawStatusScreen(
                screen,
                textToString(screen.getTitle()),
                textToString(((ConnectScreenAccessor)connectScreen).zelesta$getStatus()),
                -1.0F,
                context,
                i,
                i2,
                f
            );
            return true;
        } else {
            drawStatusScreen(screen, textToString(screen.getTitle()), null, -1.0F, context, i, i2, f);
            return true;
        }
    }

    private static float smoothedProgress(Screen screen, float f) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        if (screen != lastScreen) {
            lastScreen = screen;
            shownProgress = 0.0F;
        } else {
            float f2 = MathHelper.clamp((float)(measuringTimeMs - lastProgressTime) / 1000.0F, 0.0F, 0.1F);
            shownProgress = MainMenuScreen.approach(shownProgress, f, f2, PROGRESS_SMOOTHING_RATE);
        }

        lastProgressTime = measuringTimeMs;
        return shownProgress;
    }

    private static String textToString(Text text) {
        return text == null ? null : text.getString();
    }

    static void backdrop(Screen screen) {
        if (MinecraftClient.getInstance().world != null) {
            Draw2D.rect(0.0F, 0.0F, screen.width, screen.height, -1609954802);
        } else if (!MainMenuScreen.renderSharedBackground()) {
            Draw2D.rect(0.0F, 0.0F, screen.width, screen.height, -267382764);
        }
    }

    public static void settingsCard(Screen screen) {
        MainMenuScreen.Area area = widgetBounds(screen);
        float enterWindowScale = ViewportScale.enterWindowScale();
        Render2D.beginOverlay();
        backdrop(screen);
        if (area != null) {
            glassCard(area, 0.58F);
        }

        Render2D.endOverlay();
        ViewportScale.restore(enterWindowScale);
    }

    private static MainMenuScreen.Area widgetBounds(Screen screen) {
        float maxValue = Float.MAX_VALUE;
        float maxValue2 = Float.MAX_VALUE;
        float f = -Float.MAX_VALUE;
        float f2 = -Float.MAX_VALUE;

        for (Element element : screen.children()) {
            if (element instanceof ClickableWidget clickableWidget && clickableWidget.visible) {
                maxValue = Math.min(maxValue, (float)clickableWidget.getX());
                maxValue2 = Math.min(maxValue2, (float)clickableWidget.getY());
                f = Math.max(f, (float)clickableWidget.getRight());
                f2 = Math.max(f2, (float)clickableWidget.getBottom());
            }
        }

        if (f <= maxValue) {
            return null;
        } else {
            float x = Math.max(8.0F, maxValue - 18.0F);
            float y = Math.max(8.0F, maxValue2 - 18.0F);
            return new MainMenuScreen.Area(
                x, y, Math.min(screen.width - 8.0F, f + 18.0F) - x, Math.min(screen.height - 2.0F, f2 + 18.0F) - y
            );
        }
    }

    static void glassCard(MainMenuScreen.Area area, float f) {
        drawCard(area, f, 1.0F);
    }

    private static void drawCard(MainMenuScreen.Area area, float f, float alpha) {
        Render2D.glass(area.x(), area.y(), area.w(), area.h(), 16.0F, 32.0F, alpha, 26.0F, 0.06F, 0.07F, 0.11F, f * alpha);
        TintGlassPipeline.flush();
        Draw2D.glassOutline(area.x(), area.y(), area.w(), area.h(), 1.0F, 16.0F, 0.5F * alpha, 0.0F);
    }

    private static MainMenuScreen.Area animateCard(MainMenuScreen.Area area) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        if (measuringTimeMs - lastCardFrameTime > REAPPEAR_GAP_MS) {
            X_SPRING.snap(area.x());
            Y_SPRING.snap(area.y());
            WIDTH_SPRING.snap(area.w());
            HEIGHT_SPRING.snap(area.h());
            APPEAR_SPRING.snap(0.0);
        }

        lastCardFrameTime = measuringTimeMs;
        float f = APPEAR_START_SCALE + 0.06999999F * APPEAR_SPRING.setOwner(1.0).getFloat();
        float floatValue = WIDTH_SPRING.setOwner(area.w()).getFloat();
        float floatValue2 = HEIGHT_SPRING.setOwner(area.h()).getFloat();
        float x = X_SPRING.setOwner(area.x()).getFloat() + floatValue * (1.0F - f) / 2.0F;
        float y = Y_SPRING.setOwner(area.y()).getFloat() + floatValue2 * (1.0F - f) / 2.0F;
        return new MainMenuScreen.Area(x, y, floatValue * f, floatValue2 * f);
    }

    private static float appearAlpha() {
        return MathHelper.clamp(APPEAR_SPRING.getFloat(), 0.0F, 1.0F);
    }

    private static List<PressableWidget> pressableChildren(Screen screen) {
        List<PressableWidget> pressableWidgets = new ArrayList<>();

        for (Element element : screen.children()) {
            if (element instanceof PressableWidget pressableWidget) {
                pressableWidgets.add(pressableWidget);
            }
        }

        return pressableWidgets;
    }

    private static void renderButtons(Screen screen, DrawContext context, int i, int i2, float f) {
        for (PressableWidget pressableWidget : pressableChildren(screen)) {
            pressableWidget.render(context, i, i2, f);
        }
    }

    private static List<String> wrapText(ClientFont clientFont, String text, float f, float f2) {
        List<String> texts = new ArrayList<>();

        for (String text2 : text.split("\n")) {
            StringBuilder builder = new StringBuilder();

            for (String text3 : text2.split(" ")) {
                String text4 = builder.isEmpty() ? text3 : builder + " " + text3;

                if (!builder.isEmpty() && clientFont.getWidth(text4, f) > f2) {
                    texts.add(builder.toString());
                    builder = new StringBuilder(text3);
                } else {
                    builder = new StringBuilder(text4);
                }
            }

            texts.add(builder.toString());
        }

        return texts;
    }

    private static ErrorHint findErrorHint(Text text) {
        String text3 = ((text.getContent() instanceof TranslatableTextContent translatableTextContent ? translatableTextContent.getKey() : "") + " " + text.getString()).toLowerCase(Locale.ROOT);

        for (ErrorHint line : ERROR_HINTS) {
            for (String key : line.keys()) {
                if (text3.contains(key)) {
                    return line;
                }
            }
        }

        return null;
    }

    private static Line layoutDialog(Screen screen, String text, String text2) {
        List<PressableWidget> pressableWidgets = pressableChildren(screen);
        float f = pressableWidgets.size() * 150.0F + Math.max(0, pressableWidgets.size() - 1) * 6.0F;
        float w = MathHelper.clamp(f + 36.0F, MIN_DIALOG_WIDTH, screen.width - 24.0F);
        float f2 = w - 36.0F;
        List<String> title = wrapText(TITLE_FONT, text, 14.0F, f2);
        float f3 = 18.0F + title.size() * 18.0F + 6.0F + 16.0F + 20.0F + 18.0F;
        List<String> message = truncateLines(
            text2 == null ? List.of() : wrapText(BODY_FONT, text2, MESSAGE_SIZE, f2), (int)((screen.height - 16.0F - f3) / 14.0F)
        );
        float h = f3 + message.size() * 14.0F;
        return new Line(new MainMenuScreen.Area((screen.width - w) / 2.0F, (screen.height - h) / 2.0F, w, h), title, message);
    }

    private static List<String> truncateLines(List<String> texts, int i) {
        if (texts.size() <= Math.max(0, i)) {
            return texts;
        } else {
            List<String> texts2 = new ArrayList<>(texts.subList(0, Math.max(0, i)));
            if (!texts2.isEmpty()) {
                texts2.set(texts2.size() - 1, "…");
            }

            return texts2;
        }
    }

    public static void layoutDialogButtons(ConfirmScreen confirmScreen) {
        if (menuContext() || styled()) {
            arrangeButtons(
                layoutDialog(confirmScreen, confirmScreen.getTitle().getString(), textToString(((ConfirmScreenAccessor)confirmScreen).zelesta$getMessage()))
                    .card(),
                pressableChildren(confirmScreen)
            );
        }
    }

    private static void arrangeButtons(MainMenuScreen.Area area, List<PressableWidget> pressableWidgets) {
        if (!pressableWidgets.isEmpty()) {
            float f = area.w() - 36.0F;
            int width = (int)Math.min(150.0F, (f - (pressableWidgets.size() - 1) * 6.0F) / pressableWidgets.size());
            float f2 = pressableWidgets.size() * width + (pressableWidgets.size() - 1) * 6.0F;
            float f3 = area.x() + (area.w() - f2) / 2.0F;
            int y = Math.round(area.y() + area.h() - 18.0F - 20.0F);

            for (PressableWidget pressableWidget : pressableWidgets) {
                pressableWidget.setWidth(width);
                pressableWidget.setPosition(Math.round(f3), y);
                f3 += width + 6.0F;
            }
        }
    }

    private static void drawDialog(Screen screen, Line line, DrawContext context, int i, int i2, float f) {
        MainMenuScreen.Area area = animateCard(line.card());
        float appearAlpha2 = appearAlpha();
        Render2D.beginOverlay();
        backdrop(screen);
        drawCard(area, 0.62F, appearAlpha2);
        float f3 = area.x() + area.w() / 2.0F;
        float f4 = area.y() + 18.0F;

        for (String text : line.title()) {
            TITLE_FONT.drawCentered(text, f3, f4, 14.0F, ColorUtil.multAlpha(-1, appearAlpha2));
            f4 += 18.0F;
        }

        f4 += 6.0F;

        for (String text2 : line.message()) {
            BODY_FONT.drawCentered(text2, f3, f4, MESSAGE_SIZE, ColorUtil.multAlpha(-1275068417, appearAlpha2));
            f4 += 14.0F;
        }

        Render2D.endOverlay();
        renderButtons(screen, context, i, i2, f);
    }

    private static boolean disconnectDialog(DisconnectedScreen disconnectedScreen, DrawContext context, int i, int i2, float f) {
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        Text reason = ((DisconnectionInfoAccessor)disconnectedScreen).zelesta$getInfo().reason();
        ErrorHint errorHint = findErrorHint(reason);
        MutableText formatted = (errorHint == null ? disconnectedScreen.getTitle().copy() : Text.literal(errorHint.title())).formatted(Formatting.BOLD);
        Object object = errorHint == null ? reason : Text.literal(errorHint.hint() + "\n\n").append(reason);
        float w = Math.min(360.0F, disconnectedScreen.width - 24.0F);
        float f2 = Math.max(1.0F, w - 36.0F);
        float f3 = 1.4F;
        List<OrderedText> orderedTexts = textRenderer.wrapLines(formatted, Math.max(1, (int)(f2 / f3)));
        List<OrderedText> orderedTexts2 = textRenderer.wrapLines((StringVisitable)object, (int)f2);
        float h = 36.0F + orderedTexts.size() * 18.0F + 9.0F + orderedTexts2.size() * 14.0F + 16.0F + 20.0F;
        Render2D.beginOverlay();
        backdrop(disconnectedScreen);
        if (!(h > disconnectedScreen.height - 16.0F) && !(w < 68.0F)) {
            MainMenuScreen.Area area = new MainMenuScreen.Area((disconnectedScreen.width - w) / 2.0F, (disconnectedScreen.height - h) / 2.0F, w, h);
            drawCard(area, 0.62F, 1.0F);
            Render2D.endOverlay();
            context.createNewRootLayer();
            float f4 = area.x() + area.w() / 2.0F;
            float f5 = area.y() + 18.0F;
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(f4, f5);
            matrices.scale(f3, f3);

            for (int j = 0; j < orderedTexts.size(); j++) {
                OrderedText text2 = orderedTexts.get(j);
                context.drawText(textRenderer, text2, -textRenderer.getWidth(text2) / 2, Math.round(j * 18.0F / f3), -1, true);
            }

            matrices.popMatrix();
            f5 += orderedTexts.size() * 18.0F + 9.0F;

            for (OrderedText orderedText : orderedTexts2) {
                OrderedText text3 = characterVisitor -> orderedText.accept(
                    (index, style, codePoint) -> characterVisitor.accept(index, style.isObfuscated() ? style.withObfuscated(false) : style, codePoint)
                );
                context.drawText(textRenderer, text3, Math.round(f4 - textRenderer.getWidth(text3) / 2.0F), Math.round(f5), -1906962, true);
                f5 += 14.0F;
            }

            arrangeButtons(area, pressableChildren(disconnectedScreen));
            renderButtons(disconnectedScreen, context, i, i2, f);
            return true;
        } else {
            Render2D.endOverlay();
            return false;
        }
    }

    private static void drawStatusScreen(Screen screen, String text, String text2, float value, DrawContext context, int i, int i2, float f) {
        List<PressableWidget> pressableWidgets = pressableChildren(screen);
        boolean flag = text2 != null && !text2.isBlank();
        float h = 36.0F + (flag ? 18.0F : 0.0F) + 14.0F + 4.0F + 18.0F + (pressableWidgets.isEmpty() ? 0.0F : 32.0F);
        float w = Math.min(STATUS_CARD_WIDTH, screen.width - 24.0F);
        MainMenuScreen.Area area = new MainMenuScreen.Area((screen.width - w) / 2.0F, (screen.height - h) / 2.0F, w, h);
        MainMenuScreen.Area area2 = animateCard(area);
        float appearAlpha2 = appearAlpha();
        float f3 = area2.x() + area2.w() / 2.0F;
        float f4 = area2.w() - 36.0F;
        Render2D.beginOverlay();
        backdrop(screen);
        drawCard(area2, 0.62F, appearAlpha2);
        float f5 = area2.y() + 18.0F;
        TITLE_FONT.drawCentered(
            MainMenuScreen.ellipsize(TITLE_FONT, text == null ? "" : text, 14.0F, f4), f3, f5, 14.0F, ColorUtil.multAlpha(-1, appearAlpha2)
        );
        f5 += 18.0F;
        if (flag) {
            f5 += 4.0F;
            BODY_FONT.drawCentered(
                MainMenuScreen.ellipsize(BODY_FONT, text2, MESSAGE_SIZE, f4), f3, f5, MESSAGE_SIZE, ColorUtil.multAlpha(-1275068417, appearAlpha2)
            );
            f5 += 14.0F;
        }

        f5 += 14.0F;
        int i3 = ColorUtil.multAlpha(ColorUtil.client(), appearAlpha2);
        float f6 = area2.x() + 18.0F;
        Draw2D.rect(f6, f5, f4, 4.0F, ColorUtil.multAlpha(654311423, appearAlpha2), 2.0F);
        if (value >= 0.0F) {
            float f7 = f4 * smoothedProgress(screen, MathHelper.clamp(value, 0.0F, 1.0F));
            Draw2D.glow(f6, f5, f7, 4.0F, ColorUtil.replAlpha(i3, 0.45F * appearAlpha2), 2.0F, 6.0F, 0.8F);
            Draw2D.rect(f6, f5, f7, 4.0F, i3, 2.0F);
        } else {
            float f8 = (float)(Util.getMeasuringTimeMs() % LOADING_CYCLE_MS) / 2200.0F;
            float f9 = f8 * f8 * (3.0F - 2.0F * f8);
            float f10 = f4 * 0.32F;
            float f11 = (f4 + f10) * f9 - f10;
            float f12 = Math.max(0.0F, f11);
            float f13 = Math.min(f4, f11 + f10);
            if (f13 > f12) {
                Draw2D.rect(f6 + f12, f5, f13 - f12, 4.0F, i3, 2.0F);
            }
        }

        Render2D.endOverlay();
        if (!pressableWidgets.isEmpty()) {
            float f14 = area.y() + area.h() - 18.0F - 20.0F;
            int width = (int)Math.min(150.0F, area.w() - 36.0F);

            for (PressableWidget pressableWidget : pressableWidgets) {
                pressableWidget.setWidth(width);
                pressableWidget.setPosition(Math.round(area.x() + (area.w() - width) / 2.0F), Math.round(f14));
            }

            renderButtons(screen, context, i, i2, f);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Line(MainMenuScreen.Area card, List<String> title, List<String> message) {
    }

    @Environment(EnvType.CLIENT)
    private record ErrorHint(String title, String hint, String... keys) {
    }
}
