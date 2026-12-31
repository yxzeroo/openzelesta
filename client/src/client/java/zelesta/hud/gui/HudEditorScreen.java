package zelesta.hud.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import zelesta.engine.Client;
import zelesta.hud.config.HudConfig;
import zelesta.hud.hud.CollisionSolver;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.HudManager;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.hud.LyricsModule;
import zelesta.hud.module.impl.hud.MusicModule;
import zelesta.hud.module.impl.hud.WatermarkModule;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.Shadow;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.NumberSetting;
import zelesta.hud.setting.Setting;
import zelesta.hud.setting.TextSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.impl.render.hats.HitImages;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.inject.GameRendererInvoker;
import zelesta.topka.other.utils.animation.Easings;

@Environment(EnvType.CLIENT)
public final class HudEditorScreen extends Screen {
    private static final float LIST_MIN_WIDTH = 126.0F;
    private static final float SETTINGS_MIN_WIDTH = 150.0F;
    private static final float SETTINGS_MAX_WIDTH = 240.0F;
    private static final float ROW_HEIGHT = 20.0F;
    private static final float SLIDER_WIDTH = 52.0F;
    private static final float MIN_SCALE = 0.5F;
    private static final String[][] ELEMENT_ENTRIES = new String[][]{
        {"Watermark", "watermark"},
        {"Coordinates", "coordinates"},
        {"Keybinds", "keybinds"},
        {"Inventory", "inventory"},
        {"Media Player", "music"},
        {"Notifications", "notifications"},
        {"Staff", "staff"},
        {"Potions", "potions"},
        {"Cooldowns", "cooldowns"},
        {"Speed", "speed"},
        {"Target HUD", "target_hud"},
        {"Hotbar", "hotbar"},
        {"Armor", "armor"},
        {"Scoreboard", "scoreboard"},
        {"Lyrics", "lyrics"}
    };
    private float listX = 24.0F;
    private float listY = 24.0F;
    private boolean listOpen = false;
    private boolean draggingList;
    private float listGrabX;
    private float listGrabY;
    private HudElement hudElement;
    private float dragX;
    private float dragY;
    private float grabOffsetX;
    private float grabOffsetY;
    private HudElement hoveredElement;
    private HudElement resizingElement;
    private float[] resizeStartBounds;
    private float resizeStartX;
    private float resizeStartScale;
    private boolean snappedToCenterX;
    private boolean snappedToCenterY;
    private final Map<HudElement, float[]> gripHighlights = new HashMap<>();
    private float pieceGrabX;
    private float pieceGrabY;
    private String draggedRowKey;
    private Boolean booleanValue;
    private HudElement pieceElement;
    private String draggedPieceKey;
    private PieceLayout.Area area;
    private static final long PIECE_SOUND_COOLDOWN_MILLIS = 220L;
    private long lastPieceSoundMillis;
    private static final float SNAP_DISTANCE = 4.0F;
    private static final float CENTER_SNAP_DISTANCE = 8.0F;
    private float snapLineX = Float.NaN;
    private float snapLineY = Float.NaN;
    private float snapLineXAlpha;
    private float snapLineYAlpha;
    private float drawnSnapLineX;
    private float drawnSnapLineY;
    private float dockHintAlpha;
    private static final float UNDOCK_DISTANCE = 14.0F;
    private HudElement pressedElement;
    private NumberSetting numberSetting;
    private TextSetting textSetting;
    private ChoiceSetting<?> choiceSetting;
    private static final float SETTINGS_FONT_SIZE = 12.0F;
    private static final float TITLE_FONT_SIZE = 13.0F;
    private static final float ROW_TEXT_MARGIN = 33.0F;
    private static final float TOGGLE_WIDTH = 16.0F;
    private static final float LIST_FONT_SIZE = 12.0F;
    private static final float TEXT_CONTROL_WIDTH = 70.0F;
    private static final float SCREEN_MARGIN = 6.0F;
    private TextInput textInput;
    private HudElement settingsElement;
    private HudElement panelElement;
    private HudElement queuedSettingsElement;
    private float panelX;
    private float panelY;
    private float panelAnchorY;
    private float panelClickX;
    private float panelClickY;
    private float panelWidth = 150.0F;
    private float panelPivotX;
    private float panelPivotY;
    private float panelSlideX;
    private float panelSlideY;
    private float panelProgress;
    private float panelAlpha;
    private ChoiceSetting<?> shownDropdown;
    private float dropdownProgress;
    private float dropdownReveal;
    private float listWidth = LIST_MIN_WIDTH;
    private HitImages.Hovered hovered;
    private float hatDragX;
    private float hatDragY;
    private float listPivotX;
    private float listPivotY;
    private final Map<String, Float> rowHoverAnimations = new HashMap<>();
    private final Map<String, Float> toggleAnimations = new HashMap<>();
    private final Map<String, Float> listHoverAnimations = new HashMap<>();
    private final Map<HudElement, float[]> frameAnimations = new HashMap<>();
    private long lastFrameNanos = System.nanoTime();
    private float listAlpha = 0.0F;
    private float listScaleProgress = 0.0F;
    private float listProgress = 0.0F;
    private boolean detached;
    private float lastResizeSoundScale = -1.0F;
    private float guidesAlpha = 0.0F;
    private float guideXHighlight = 0.0F;
    private float guideYHighlight = 0.0F;
    private static HudEditorScreen chat;

    public static HudEditorScreen chat() {
        return chat;
    }

    public static void attachChat(int width, int height) {
        if (chat == null) {
            if (Panic.isPanicActive()) {
                return;
            }

            chat = new HudEditorScreen();
        }

        chat.init(width, height);
    }

    public static void detachChat() {
        if (chat != null) {
            chat.detach();
            chat = null;
        }
    }

    private HudEditorScreen() {
        super(Text.literal("HUD Editor"));
        HudManager.setEditing(true);
    }

    public void detach() {
        if (!this.detached) {
            this.detached = true;
            this.listOpen = false;
            if (this.hovered != null) {
                HitImages.save();
            }

            this.hovered = null;
            HitImages.hover(null);
            this.settingsElement = null;
            this.queuedSettingsElement = null;
            if (this.pieceElement != null) {
                this.pieceElement.pieceLayout().clearLift();
            }

            this.pieceElement = null;
            this.draggedPieceKey = null;
            this.draggedRowKey = null;
            this.pressedElement = null;
            this.hudElement = null;
            this.resizingElement = null;
            this.draggingList = false;
            HudManager.endDrag();
            HudManager.setResizing(null);
            HudManager.setEditing(false);
            HudConfig.markDirty();
            HudConfig.save();
            if (Client.get() != null && Client.get().configManager() != null) {
                Client.get().configManager().autoSave();
            }
        }
    }

    public boolean captures(double d, double d2) {
        return !this.detached
            && (
                this.settingsElement != null
                    || this.listOpen
                    || this.hudElement != null
                    || this.resizingElement != null
                    || this.pieceElement != null
                    || this.hoveredElementAt(d, d2) != null
                    || this.hovered != null
                    || this.hatAt(d, d2) != null
            );
    }

    private static float approach(float f, float f2, float f3, float f4) {
        return f + (f2 - f) * (1.0F - (float)Math.exp(-f4 * f3));
    }

    private static float moveTowards(float f, float f2, float f3, float f4) {
        float f5 = f3 / Math.max(f4, 0.01F);
        return f2 > f ? Math.min(f2, f + f5) : Math.max(f2, f - f5);
    }

    private static float ease(float f) {
        return (float)Easings.IOS.ease(Math.clamp(f, 0.0F, 1.0F));
    }

    private static float easeToggle(float f) {
        return (float)Easings.IOS.ease(Math.clamp(f, 0.0F, 1.0F));
    }

    private static float easeSpring(float f) {
        return (float)Easings.IOS_SPRING.ease(Math.clamp(f, 0.0F, 1.0F));
    }

    private float nextFrameSeconds() {
        long nanoTime = System.nanoTime();
        float f = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.5F);
        this.lastFrameNanos = nanoTime;
        return f;
    }

    private void drawCenterGuides(DrawContext context, float f) {
        boolean flag6 = this.hudElement != null;
        this.guidesAlpha = approach(this.guidesAlpha, flag6 ? 1.0F : 0.0F, f, 14.0F);
        this.guideXHighlight = approach(this.guideXHighlight, flag6 && this.snappedToCenterX ? 1.0F : 0.0F, f, 18.0F);
        this.guideYHighlight = approach(this.guideYHighlight, flag6 && this.snappedToCenterY ? 1.0F : 0.0F, f, 18.0F);
        if (!(this.guidesAlpha <= 0.01F)) {
            float f2 = this.width / 2.0F;
            float f3 = this.height / 2.0F;
            float f4 = this.height * (0.18F + 0.82F * this.guideXHighlight);
            float f5 = this.width * (0.18F + 0.82F * this.guideYHighlight);
            int i = ArgbUtil.lerp(872415231, ZelestaHud.A(), this.guideXHighlight);
            int i2 = ArgbUtil.lerp(872415231, ZelestaHud.A(), this.guideYHighlight);
            float f6 = 1.0F + 0.5F * this.guideXHighlight;
            float f7 = 1.0F + 0.5F * this.guideYHighlight;
            ShapeBatch.fill(
                context,
                f2 - f6 / 2.0F,
                f3 - f4 / 2.0F,
                f6,
                f4,
                Corners.round(f6 / 2.0F),
                i,
                i,
                i,
                i,
                this.guidesAlpha
            );
            ShapeBatch.fill(
                context,
                f2 - f5 / 2.0F,
                f3 - f7 / 2.0F,
                f5,
                f7,
                Corners.round(f7 / 2.0F),
                i2,
                i2,
                i2,
                i2,
                this.guidesAlpha
            );
        }
    }

    private void drawDisplacedOutlines(DrawContext context) {
        if (this.hudElement != null || this.resizingElement != null) {
            for (HudElement hudElement : HudManager.elements()) {
                float[] floats = isShown(hudElement) ? HudManager.displacedFrom(hudElement) : null;
                if (floats != null) {
                    ShapeBatch.border(context, floats[0], floats[1], floats[2], floats[3], Corners.round(8.0F * hudElement.scaleFactor()), 1.0F, -1, 0.22F);
                }
            }
        }
    }

    private static boolean isOutside(float[] floats, double d, double d2, float f) {
        return d < floats[0] - f || d > floats[0] + floats[2] + f || d2 < floats[1] - f || d2 > floats[1] + floats[3] + f;
    }

    private static WatermarkModule watermarkElement() {
        for (HudElement element : HudManager.elements()) {
            if (element instanceof WatermarkModule watermarkHud) {
                return watermarkHud;
            }
        }

        return null;
    }

    private static BooleanSetting dockToggle(String text3) {
        WatermarkModule watermarkHud = watermarkElement();
        return watermarkHud == null ? null : watermarkHud.dockToggle(text3);
    }

    private WatermarkModule dockTargetAt(double d, double d2) {
        return this.hudElement != null
                && elementAt(d, d2, false, this.hudElement) instanceof WatermarkModule watermarkHud
                && watermarkHud.canDock(this.hudElement)
            ? watermarkHud
            : null;
    }

    private boolean isShiftDown() {
        long handle = this.client.getWindow().getHandle();
        return GLFW.glfwGetKey(handle, 340) == 1 || GLFW.glfwGetKey(handle, 344) == 1;
    }

    private void beginUndockedDrag(HudElement hudElement) {
        PieceLayout.Area area = this.area;
        if (this.pieceElement != null) {
            this.pieceElement.pieceLayout().clearLift();
            this.pieceElement.kick(-10.0);
        }

        this.pieceElement = null;
        this.draggedPieceKey = null;
        this.draggedRowKey = null;
        this.area = null;
        this.pressedElement = null;
        float[] bounds = hudElement.bounds();
        bounds[0] = area.x();
        bounds[1] = area.y();
        bounds[2] = area.w();
        bounds[3] = area.h();
        HudManager.placeAt(hudElement, area.x(), area.y(), area.w(), area.h(), this.width, this.height);
        hudElement.snapPosition(area.x(), area.y());
        this.grabOffsetX = area.w() / 2.0F;
        this.grabOffsetY = area.h() / 2.0F;
        this.hudElement = hudElement;
        hudElement.kick(14.0);
        UiSounds.play(UiSounds.Sound.TOGGLE_ON);
    }

    private void drawDockHint(DrawContext context, int i, int i2, float f) {
        WatermarkModule watermarkHud = this.dockTargetAt(i, i2);
        boolean flag6 = watermarkHud != null && this.isShiftDown();
        if (this.hudElement != null) {
            HudManager.setDockPull(this.hudElement, flag6 ? watermarkHud : null);
        }

        float f2 = watermarkHud == null ? 0.0F : (flag6 ? 1.0F : 0.45F);
        this.dockHintAlpha = approach(this.dockHintAlpha, f2, f, 14.0F);
        WatermarkModule watermarkHud2 = watermarkElement();
        if (!(this.dockHintAlpha <= 0.01F) && watermarkHud2 != null) {
            float[] bounds = watermarkHud2.bounds();
            float f3 = 0.5F + 0.5F * (float)Math.sin(System.nanoTime() / 1.0E9 * 5.0);
            float f4 = 2.0F + 3.0F * this.dockHintAlpha + 1.2F * f3 * this.dockHintAlpha * this.dockHintAlpha;
            int color = ZelestaHud.A();
            Corners corners = Corners.round(8.0F + f4);
            ShapeBatch.fill(
                context,
                bounds[0] - f4,
                bounds[1] - f4,
                bounds[2] + f4 * 2.0F,
                bounds[3] + f4 * 2.0F,
                corners,
                ArgbUtil.withAlpha(color, 34),
                ArgbUtil.withAlpha(color, 34),
                ArgbUtil.withAlpha(color, 34),
                ArgbUtil.withAlpha(color, 34),
                this.dockHintAlpha
            );
            ShapeBatch.border(
                context, bounds[0] - f4, bounds[1] - f4, bounds[2] + f4 * 2.0F, bounds[3] + f4 * 2.0F, corners, 1.5F, color, this.dockHintAlpha
            );
            if (watermarkHud != null && !flag6) {
                HudContext hudContext = HudManager.context();
                ZelestaHud.txt(
                    context, hudContext, "Hold Shift to dock", bounds[0] + bounds[2] / 2.0F, bounds[1] + bounds[3] + f4 + 8.0F, 10.0F, color, true, 2
                );
            }
        }
    }

    private void drawElementFrames(DrawContext context, int i, int i2, float f) {
        context.createNewRootLayer();

        for (HudElement hudElement2 : HudManager.elements()) {
            float[] ifAbsent = this.frameAnimations.computeIfAbsent(hudElement2, hudElement -> new float[2]);
            boolean flag6 = hudElement2 == this.hoveredElement || hudElement2 == this.hudElement || hudElement2 == this.resizingElement;
            boolean flag7 = hudElement2 == this.resizingElement || hudElement2 == this.hoveredElement && isOnCorner(hudElement2, i, i2);
            ifAbsent[0] = approach(ifAbsent[0], flag6 ? 1.0F : 0.0F, f, 11.0F);
            ifAbsent[1] = approach(ifAbsent[1], flag7 ? 1.0F : 0.0F, f, 12.0F);
            float f2 = Math.clamp(hudElement2.presence.getFloat(), 0.0F, 1.0F) * ifAbsent[0];
            if (!(f2 <= 0.001F) && isShown(hudElement2)) {
                float[] bounds = hudElement2.bounds();
                float f3 = bounds[0] + bounds[2];
                float f4 = bounds[1] + bounds[3];
                float f5 = 8.0F;
                float f6 = 2.0F;
                float f7 = 1.0F;
                int i3 = ArgbUtil.lerp(ArgbUtil.lerp(1946157055, -637534209, ifAbsent[0]), ZelestaHud.A(), ifAbsent[1]);
                ShapeBatch.fill(
                    context,
                    f3 + f7 - f5,
                    f4 + f7 - f6,
                    f5,
                    f6,
                    Corners.round(1.0F),
                    i3,
                    i3,
                    i3,
                    i3,
                    f2
                );
                ShapeBatch.fill(
                    context,
                    f3 + f7 - f6,
                    f4 + f7 - f5,
                    f6,
                    f5,
                    Corners.round(1.0F),
                    i3,
                    i3,
                    i3,
                    i3,
                    f2
                );
                boolean flag8 = hudElement2 == this.hudElement || hudElement2 == this.hoveredElement && GripHandle.onGrip(i, i2, bounds);
                float f8 = approach(this.gripHighlights.computeIfAbsent(hudElement2, hudElement10 -> new float[1])[0], flag8 ? 1.0F : 0.0F, f, 12.0F);
                this.gripHighlights.get(hudElement2)[0] = f8;
                int i4 = ArgbUtil.lerp(ArgbUtil.lerp(1509949439, -637534209, ifAbsent[0]), ZelestaHud.A(), f8);
                float f9 = 1.6F + f8 * 0.5F;
                float f10 = GripHandle.gripY(bounds) + (6.0F - f9) / 2.0F;
                float f11 = f2 * Math.max(ifAbsent[0], f8);

                for (int j = 0; j < 3; j++) {
                    for (int k = 0; k < 2; k++) {
                        ShapeBatch.fill(
                            context,
                            bounds[0] + 2.0F + j * 4.0F,
                            f10 + k * 4.0F,
                            f9,
                            f9,
                            Corners.round(f9 / 2.0F),
                            i4,
                            i4,
                            i4,
                            i4,
                            f11
                        );
                    }
                }
            }
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float frameSeconds = this.nextFrameSeconds();
        if (!this.detached) {
            HudManager.render(context, deltaTicks, true, false);
            this.hoveredElement = this.hudElement == null && this.resizingElement == null ? this.hoveredElementAt(mouseX, mouseY) : null;
            HitImages.hover(
                this.hovered != null ? this.hovered : (this.hoveredElement == null && !this.listOpen ? this.hatAt(mouseX, mouseY) : null)
            );
            context.createNewRootLayer();
            this.drawCenterGuides(context, frameSeconds);
            this.drawSnapLines(context, frameSeconds);
            this.drawDisplacedOutlines(context);
            this.drawElementFrames(context, mouseX, mouseY, frameSeconds);
            this.drawDockHint(context, mouseX, mouseY, frameSeconds);
            boolean flag6 = this.settingsElement != null;
            this.panelProgress = moveTowards(this.panelProgress, flag6 ? 1.0F : 0.0F, frameSeconds, flag6 ? 0.34F : (this.queuedSettingsElement != null ? 0.11F : 0.17F));
            this.panelAlpha = flag6 ? ease(this.panelProgress) : easeOutCubic(this.panelProgress);
            if (flag6) {
                this.animateDropdown(frameSeconds);
                this.updateSettingsPosition(frameSeconds);
            }

            boolean flag7 = this.panelAlpha > 0.001F && this.panelElement != null || this.listOpen || this.listProgress > 0.001F;
            if (flag7) {
                this.renderPendingGui();
            }

            if (this.panelAlpha > 0.001F && this.panelElement != null) {
                this.drawSettingsPanel(context, mouseX, mouseY, frameSeconds);
            } else if (!flag6) {
                this.panelElement = null;
                this.choiceSetting = null;
                this.shownDropdown = null;
                this.dropdownReveal = 0.0F;
                if (this.queuedSettingsElement != null) {
                    HudElement queuedSettingsElement = this.queuedSettingsElement;
                    this.queuedSettingsElement = null;
                    this.openSettings(queuedSettingsElement);
                }
            }

            this.listProgress = moveTowards(this.listProgress, this.listOpen ? 1.0F : 0.0F, frameSeconds, this.listOpen ? 0.36F : 0.17F);
            this.listAlpha = this.listOpen ? ease(this.listProgress) : easeOutCubic(this.listProgress);
            this.listScaleProgress = this.listOpen ? easeSpring(this.listProgress) : this.listAlpha;
            if (this.listAlpha > 0.001F) {
                context.createNewRootLayer();
                this.drawElementList(context, mouseX, mouseY, frameSeconds, this.listAlpha);
            }
        }
    }

    private void renderPendingGui() {
        GameRendererInvoker gameRenderer = (GameRendererInvoker)this.client.gameRenderer;
        gameRenderer.zelesta$guiRenderer().render(gameRenderer.zelesta$fogRenderer().getFogBuffer(FogType.NONE));
    }

    private static float easeOutCubic(float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F);
        return 1.0F - (1.0F - f2) * (1.0F - f2) * (1.0F - f2);
    }

    private static void drawPanelShadow(DrawContext context, float f, float f2, float f3, float f4, float f5) {
        if (!ZelestaHud.isGlass() && !(f5 <= 0.01F)) {
            ShapeBatch.shadow(context, f, f2, f3, f4, Corners.round(8.0F), Shadow.soft(1493172224, 16.0F, 5.0F), f5);
        }
    }

    private static void pushScaled(DrawContext context, float f, float f2, float f3, float f4, float f5) {
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(f + f4, f2 + f5);
        context.getMatrices().scale(f3, f3);
        context.getMatrices().translate(-f, -f2);
    }

    private static String truncateEnd(HudContext hudContext, String text3, float f, boolean flag6, float f2) {
        if (ZelestaHud.measureText(hudContext, text3, f, flag6) <= f2) {
            return text3;
        } else {
            String text4 = text3;

            while (text4.length() > 1 && ZelestaHud.measureText(hudContext, text4 + "...", f, flag6) > f2) {
                text4 = text4.substring(0, text4.length() - 1);
            }

            return text4.stripTrailing() + "...";
        }
    }

    private static boolean isEditable(Setting<?> option) {
        return option.visible()
            && (option instanceof BooleanSetting || option instanceof ChoiceSetting || option instanceof NumberSetting || option instanceof TextSetting);
    }

    private static boolean hasEditableSettings(HudElement hudElement) {
        return hudElement != null && hudElement.ownSettings().stream().anyMatch(HudEditorScreen::isEditable);
    }

    private List<SettingsLine> settingsLines() {
        List<SettingsLine> rows = new ArrayList<>();
        if (this.panelElement == null) {
            return rows;
        } else {
            float y = 4.0F;

            for (Setting ownSetting : this.panelElement.ownSettings()) {
                if (isEditable(ownSetting)) {
                    rows.add(new SettingsLine(ownSetting, null, y, 1.0F));
                    y += 20.0F;
                    if (ownSetting == this.shownDropdown && this.dropdownReveal > 0.001F) {
                        for (Enum friendlyFlag : this.shownDropdown.friendlyFlags()) {
                            rows.add(new SettingsLine(ownSetting, friendlyFlag, y, this.dropdownReveal));
                            y += 20.0F * this.dropdownReveal;
                        }
                    }
                }
            }

            return rows;
        }
    }

    private static float linesHeight(List<SettingsLine> rows) {
        if (rows.isEmpty()) {
            return 8.0F;
        } else {
            SettingsLine last = rows.getLast();
            return last.y() + 20.0F * last.reveal() + 4.0F;
        }
    }

    private float settingsPanelHeight() {
        return 22.0F + linesHeight(this.settingsLines());
    }

    private float expandedPanelHeight(HudElement hudElement) {
        int i = 0;

        for (Setting ownSetting : hudElement.ownSettings()) {
            if (isEditable(ownSetting)) {
                i++;
                if (ownSetting == this.choiceSetting) {
                    i += this.choiceSetting.friendlyFlags().length;
                }
            }
        }

        return 22.0F + i * 20.0F + 8.0F;
    }

    private void animateDropdown(float f) {
        if (this.shownDropdown != this.choiceSetting) {
            this.dropdownProgress = moveTowards(this.dropdownProgress, 0.0F, f, 0.14F);
            if (this.dropdownProgress <= 0.0F) {
                this.shownDropdown = this.choiceSetting;
            }
        } else if (this.shownDropdown != null) {
            this.dropdownProgress = moveTowards(this.dropdownProgress, 1.0F, f, 0.24F);
        }

        this.dropdownReveal = ease(this.dropdownProgress);
    }

    private boolean isOverSettingsPanel(double d, double d2) {
        return this.settingsElement != null
            && d >= this.panelX
            && d <= this.panelX + this.panelWidth
            && d2 >= this.panelY
            && d2 <= this.panelY + this.settingsPanelHeight();
    }

    private static String selectedName(ChoiceSetting choiceOption) {
        return choiceOption.getName((Enum)choiceOption.get());
    }

    private static String optionName(ChoiceSetting choiceOption, Enum enumValue) {
        return choiceOption.getName(enumValue);
    }

    private static void selectOption(ChoiceSetting choiceOption, Enum enumValue) {
        choiceOption.setter(enumValue);
    }

    private static float controlWidth(HudContext hudContext, Setting<?> option) {
        if (!(option instanceof ChoiceSetting choiceOption)) {
            if (option instanceof NumberSetting numberOption) {
                return 58.0F + Math.max(26.0F, ZelestaHud.measureText(hudContext, numberOption.format(), 12.0F, false));
            } else {
                return option instanceof TextSetting ? TEXT_CONTROL_WIDTH : 16.0F;
            }
        } else {
            float f = 0.0F;

            for (Enum friendlyFlag : choiceOption.friendlyFlags()) {
                f = Math.max(f, ZelestaHud.measureText(hudContext, optionName(choiceOption, friendlyFlag), 12.0F, false));
            }

            return f + 12.0F;
        }
    }

    private float settingsPanelWidth(HudElement hudElement) {
        HudContext context = HudManager.context();
        float f = 38.0F + ZelestaHud.measureText(context, hudElement.name(), 13.0F, true);

        for (Setting ownSetting : hudElement.ownSettings()) {
            if (isEditable(ownSetting)) {
                f = Math.max(f, 33.0F + ZelestaHud.measureText(context, ownSetting.name(), 12.0F, false) + controlWidth(context, ownSetting));
            }
        }

        return Math.clamp(f, 150.0F, SETTINGS_MAX_WIDTH);
    }

    private void drawSettingsPanel(DrawContext context, int i, int i2, float f) {
        HudContext hudContext = HudManager.context();
        List<SettingsLine> rows = this.settingsLines();
        float x = this.panelX;
        float y = this.panelY;
        float panelWidth = this.panelWidth;
        float linesHeight2 = linesHeight(rows);
        float getAlpha = this.panelAlpha;
        boolean flag6 = this.settingsElement != null;
        float f4 = flag6 ? easeSpring(this.panelProgress) : getAlpha;
        float f5 = flag6 ? 0.9F + 0.1F * f4 : 0.95F + 0.05F * getAlpha;
        float f6 = (1.0F - f4) * 8.0F;
        float getAlpha2 = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha;
        pushScaled(context, x + this.panelPivotX, y + this.panelPivotY, f5, this.panelSlideX * f6, this.panelSlideY * f6);
        float w = panelWidth - 20.0F - 2.0F;
        float x2 = x + panelWidth - 20.0F;
        float f7 = y + 20.0F + 2.0F;
        drawPanelShadow(context, x2, y, 20.0F, 20.0F, getAlpha);
        drawPanelShadow(context, x, y, w, 20.0F, getAlpha);
        drawPanelShadow(context, x, f7, panelWidth, linesHeight2, getAlpha);
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.x = x;
        helper.y = y;
        helper.width = w;
        helper.height = 20.0F;
        helper.text = truncateEnd(hudContext, this.panelElement.name(), 13.0F, true, w - 14.0F);
        helper.fontSize = 13.0F;
        helper.bold = true;
        helper.fill = ZelestaHud.editorFill();
        helper.padL = 8.0F;
        ZelestaHud.editorPanel(context, hudContext, x, y, w, 20.0F, 8.0F, getAlpha);
        ZelestaHud.el(context, hudContext, helper);
        ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
        helper52.x = x2;
        helper52.y = y;
        helper52.width = 20.0F;
        helper52.height = 20.0F;
        helper52.align = 2;
        helper52.fill = ZelestaHud.editorFill();
        helper52.pad = 0.0F;
        helper52.icon = ZelestaHud.Icon.lucide(this.panelElement.icon(), 12.0F, ZelestaHud.A());
        helper52.iconWidth = 12.0F;
        ZelestaHud.editorPanel(context, hudContext, x2, y, 20.0F, 20.0F, 8.0F, getAlpha);
        ZelestaHud.el(context, hudContext, helper52);
        ZelestaHud.editorPanel(context, hudContext, x, f7, panelWidth, linesHeight2, 8.0F, getAlpha);
        ZelestaHud.rr(context, x, f7, panelWidth, linesHeight2, 8.0F, ZelestaHud.editorFill(), getAlpha);
        float f8 = x + panelWidth - 10.0F;

        for (int j = 0; j < rows.size(); j++) {
            SettingsLine row = rows.get(j);
            Setting<?> setting = row.setting();
            Enum<?> option = row.option();
            float f9 = ease(this.panelProgress * 1.6F - Math.min(j, 12) * 0.05F);
            float y2 = f7 + row.y() + (1.0F - f9) * 5.0F;
            float alpha = getAlpha * f9 * row.reveal() * row.reveal();
            if (!(alpha <= 0.004F)) {
                hudContext.getAlpha = alpha;
                float f10 = y2 + 10.0F;
                boolean flag7 = flag6
                    && row.reveal() > 0.9F
                    && i >= x + 3.0F
                    && i <= x + panelWidth - 3.0F
                    && i2 >= y2
                    && i2 <= y2 + 20.0F;
                String text3 = this.panelElement.id() + ":" + setting.id() + (option == null ? "" : ":" + option.name());
                float f11 = approach(this.rowHoverAnimations.getOrDefault(text3, 0.0F), flag7 ? 1.0F : 0.0F, f, 14.0F);
                this.rowHoverAnimations.put(text3, f11);
                if (option != null && setting instanceof ChoiceSetting choiceOption) {
                    boolean flag8 = choiceOption.get() == option;
                    ZelestaHud.Cell helper53 = new ZelestaHud.Cell();
                    helper53.x = x + 3.0F;
                    helper53.y = y2;
                    helper53.width = panelWidth - 6.0F;
                    helper53.height = 20.0F;
                    helper53.radius = 5.0F;
                    helper53.text = truncateEnd(hudContext, optionName(choiceOption, option), 12.0F, false, panelWidth - 40.0F);
                    helper53.color = flag8 ? ZelestaHud.A() : ArgbUtil.lerp(ZelestaHud.offColor(), ZelestaHud.txtColor(), f11);
                    helper53.fontSize = 12.0F;
                    helper53.padL = 18.0F + f11;
                    helper53.fill = ArgbUtil.fade(352321535, Math.max(f11, 0.35F));
                    ZelestaHud.el(context, hudContext, helper53);
                    if (flag8) {
                        ZelestaHud.rr(context, x + 10.0F, f10 - 1.75F, 3.5F, 3.5F, 1.75F, ZelestaHud.A(), alpha);
                    }
                } else {
                    float f12 = controlWidth(hudContext, setting);
                    float f13 = setting instanceof TextSetting ? panelWidth - 33.0F - 40.0F : panelWidth - 33.0F - f12;
                    String text4 = truncateEnd(hudContext, setting.name(), 12.0F, false, f13);
                    ZelestaHud.Cell helper54 = new ZelestaHud.Cell();
                    helper54.x = x + 3.0F;
                    helper54.y = y2;
                    helper54.width = panelWidth - 6.0F;
                    helper54.height = 20.0F;
                    helper54.radius = 5.0F;
                    helper54.text = text4;
                    helper54.color = ZelestaHud.txtColor();
                    helper54.fontSize = 12.0F;
                    helper54.padL = 8.0F + f11;
                    if (f11 > 0.01F) {
                        helper54.fill = ArgbUtil.fade(352321535, f11);
                    }

                    ZelestaHud.el(context, hudContext, helper54);
                    if (setting instanceof BooleanSetting booleanOption) {
                        float f14 = 9.0F;
                        float f15 = f8 - 16.0F;
                        float f16 = f10 - f14 / 2.0F;
                        float f17 = moveTowards(
                            this.toggleAnimations.getOrDefault(text3, booleanOption.isOn() ? 1.0F : 0.0F), booleanOption.isOn() ? 1.0F : 0.0F, f, 0.26F
                        );
                        this.toggleAnimations.put(text3, f17);
                        float f18 = easeToggle(f17);
                        ZelestaHud.rr(context, f15, f16, 16.0F, f14, f14 / 2.0F, -14012868, alpha);
                        ZelestaHud.rr(context, f15, f16, 16.0F, f14, f14 / 2.0F, ZelestaHud.A(), alpha * Math.clamp(f18, 0.0F, 1.0F));
                        float f19 = 3.0F;
                        float f20 = (float)Math.sin(f17 * Math.PI) * 1.8F;
                        float f21 = f15 + 1.2F + (16.0F - f19 * 2.0F - 2.4F) * f18 - f20 * (booleanOption.isOn() ? 0.3F : 0.7F);
                        ZelestaHud.rr(
                            context, f21, f10 - f19, f19 * 2.0F + f20, f19 * 2.0F, f19, ZelestaHud.knobColor(f18), alpha
                        );
                    } else if (setting instanceof ChoiceSetting choiceOption4) {
                        boolean flag9 = choiceOption4 == this.choiceSetting;
                        ZelestaHud.txt(context, hudContext, selectedName(choiceOption4), f8 - 12.0F, f10, 12.0F, ZelestaHud.A(), false, 1);
                        hudContext.icon(
                            flag9 ? '\ue070' : '\ue06d',
                            f8 - 4.5F,
                            f10,
                            9.0F,
                            ArgbUtil.lerp(ZelestaHud.offColor(), ZelestaHud.txtColor(), Math.max(f11, flag9 ? 1.0F : 0.0F))
                        );
                    } else if (setting instanceof NumberSetting numberOption) {
                        float f22 = f8 - 52.0F;
                        float f23 = f10 - 1.0F;
                        float f24 = 52.0F * (float)numberOption.normalized();
                        ZelestaHud.rr(context, f22, f23, 52.0F, 2.0F, 1.0F, -14012868, alpha);
                        ZelestaHud.rr(context, f22, f23, f24, 2.0F, 1.0F, ZelestaHud.A(), alpha);
                        float f25 = 3.0F + (numberOption == this.numberSetting ? 0.6F : f11 * 0.4F);
                        ZelestaHud.rr(context, f22 + f24 - f25, f10 - f25, f25 * 2.0F, f25 * 2.0F, f25, -1, alpha);
                        ZelestaHud.txt(context, hudContext, numberOption.format(), f22 - 7.0F, f10, 12.0F, ZelestaHud.A(), false, 1);
                    } else if (setting instanceof TextSetting textOption) {
                        boolean flag10 = textOption == this.textSetting;
                        String text5 = flag10
                            ? this.textInput.text() + (System.currentTimeMillis() / 500L % 2L == 0L ? "|" : " ")
                            : textOption.get();
                        boolean isEmpty = text5.isEmpty();
                        if (isEmpty) {
                            text5 = "Click, Ctrl+V";
                        }

                        float f26 = panelWidth - 33.0F - ZelestaHud.measureText(hudContext, text4, 12.0F, false);
                        int color = flag10 ? ZelestaHud.A() : (isEmpty ? ZelestaHud.offColor() : ZelestaHud.txtColor());
                        ZelestaHud.txt(context, hudContext, truncateStart(hudContext, text5, f26), f8, f10, 12.0F, color, false, 1);
                    }
                }
            }
        }

        context.getMatrices().popMatrix();
        hudContext.getAlpha = getAlpha2;
    }

    private boolean clickSettingsPanel(double d, double d2) {
        float f = this.panelY + 20.0F + 2.0F;

        for (SettingsLine row : this.settingsLines()) {
            float f2 = f + row.y();
            if (!(row.reveal() < 0.9F)
                && !(d < this.panelX + 3.0F)
                && !(d > this.panelX + this.panelWidth - 3.0F)
                && !(d2 < f2)
                && !(d2 > f2 + 20.0F)) {
                Setting<?> setting = row.setting();
                Enum<?> option = row.option();
                this.textSetting = null;
                if (option != null && setting instanceof ChoiceSetting choiceOption) {
                    selectOption(choiceOption, option);
                    if (this.panelElement != null && this.panelElement.pieceLayout() != null) {
                        this.panelElement.pieceLayout().onSettingChanged(choiceOption);
                    }

                    this.choiceSetting = null;
                    UiSounds.play(UiSounds.Sound.CLICK);
                } else if (setting instanceof TextSetting textSetting) {
                    this.textSetting = textSetting;
                    this.textInput = new TextInput(textSetting.maxLength());
                    this.textInput.setter(textSetting.get());
                    UiSounds.play(UiSounds.Sound.CLICK);
                } else if (setting instanceof BooleanSetting booleanOption) {
                    booleanOption.toggle();
                    if (this.panelElement != null && this.panelElement.pieceLayout() != null) {
                        this.panelElement.pieceLayout().onSettingChanged(booleanOption);
                    }

                    UiSounds.play(booleanOption.isOn() ? UiSounds.Sound.TOGGLE_ON : UiSounds.Sound.TOGGLE_OFF);
                } else if (setting instanceof ChoiceSetting choiceOption4) {
                    this.choiceSetting = this.choiceSetting == choiceOption4 ? null : choiceOption4;
                    UiSounds.play(this.choiceSetting == null ? UiSounds.Sound.CLOSE : UiSounds.Sound.OPEN);
                } else if (setting instanceof NumberSetting numberSetting) {
                    this.numberSetting = numberSetting;
                    this.dragSlider(d);
                }

                return true;
            }
        }

        return this.isOverSettingsPanel(d, d2);
    }

    private float sliderX() {
        return this.panelX + this.panelWidth - 10.0F - 52.0F;
    }

    private void dragSlider(double normalizedInternal) {
        double numberSetting = this.numberSetting.get();
        this.numberSetting.setNormalized(Math.clamp((normalizedInternal - this.sliderX()) / 52.0, 0.0, 1.0));
        if (this.numberSetting.get() != numberSetting) {
            UiSounds.play(UiSounds.Sound.SLIDER, 0.85F + 0.35F * (float)this.numberSetting.normalized());
        }
    }

    private void openSettings(HudElement settingsElement) {
        this.settingsElement = settingsElement;
        this.panelElement = settingsElement;
        this.queuedSettingsElement = null;
        this.choiceSetting = null;
        this.shownDropdown = null;
        this.dropdownProgress = 0.0F;
        this.dropdownReveal = 0.0F;
        this.textSetting = null;
        this.panelWidth = this.settingsPanelWidth(settingsElement);
        float panelWidth = this.panelWidth;
        float expandedPanelHeight = this.expandedPanelHeight(settingsElement);
        float panelClickX = this.panelClickX;
        float panelClickY = this.panelClickY;
        boolean flag6 = panelClickX + panelWidth > this.width - 6.0F;
        boolean flag7 = panelClickY + expandedPanelHeight > this.height - 6.0F;
        float f5 = flag6 ? panelClickX - panelWidth : panelClickX;
        float panelAnchorY = flag7 ? panelClickY - expandedPanelHeight : panelClickY;
        this.panelSlideX = 0.0F;
        this.panelSlideY = flag7 ? 1.0F : -1.0F;
        this.panelX = Math.clamp(f5, 6.0F, Math.max(6.0F, this.width - panelWidth - 6.0F));
        this.panelAnchorY = panelAnchorY;
        this.panelY = Math.clamp(panelAnchorY, 6.0F, Math.max(6.0F, this.height - expandedPanelHeight - 6.0F));
        this.panelPivotX = Math.clamp(panelClickX - this.panelX, 0.0F, panelWidth);
        this.panelPivotY = Math.clamp(panelClickY - this.panelY, 0.0F, expandedPanelHeight);
        UiSounds.play(UiSounds.Sound.OPEN);
    }

    private void updateSettingsPosition(float f) {
        float expandedPanelHeight = this.expandedPanelHeight(this.settingsElement);
        float f3 = Math.clamp(this.panelAnchorY, 6.0F, Math.max(6.0F, this.height - expandedPanelHeight - 6.0F));
        this.panelY = approach(this.panelY, f3, f, 18.0F);
    }

    private static String truncateStart(HudContext hudContext, String text3, float f) {
        if (ZelestaHud.measureText(hudContext, text3, 12.0F, false) <= f) {
            return text3;
        } else {
            String text4 = text3;

            while (text4.length() > 1 && ZelestaHud.measureText(hudContext, "..." + text4, 12.0F, false) > f) {
                text4 = text4.substring(1);
            }

            return "..." + text4;
        }
    }

    private boolean handleTextKey(KeyInput keyInput) {
        int key = keyInput.key();
        if (key != 257 && key != 335 && key != 256) {
            boolean flag6 = switch (key) {
                case 86 -> keyInput.hasCtrlOrCmd() && this.textInput.insert(MinecraftClient.getInstance().keyboard.getClipboard());
                case 259 -> this.textInput.backspace(keyInput.hasCtrlOrCmd());
                default -> false;
            };
            if (flag6) {
                this.textSetting.setter(this.textInput.text());
            }

            return true;
        } else {
            this.textSetting = null;
            UiSounds.play(UiSounds.Sound.CLICK);
            return true;
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (this.textSetting != null && input.isValidChar()) {
            if (this.textInput.insert(input.asString())) {
                this.textSetting.setter(this.textInput.text());
            }

            return true;
        } else {
            return super.charTyped(input);
        }
    }

    private void closeSettings() {
        this.textSetting = null;
        if (this.settingsElement != null) {
            this.settingsElement = null;
            UiSounds.play(UiSounds.Sound.CLOSE);
        }
    }

    private static boolean isOnCorner(HudElement hudElement, double d, double d2) {
        float[] bounds = hudElement.bounds();
        float f = bounds[0] + bounds[2];
        float f2 = bounds[1] + bounds[3];
        return d >= f - 6.0F && d <= f + 6.0F && d2 >= f2 - 6.0F && d2 <= f2 + 6.0F;
    }

    private static boolean isShown(HudElement hudElement) {
        float[] bounds = hudElement.bounds();
        return hudElement.isEnabled() && bounds[2] > 0.0F && bounds[3] > 0.0F;
    }

    private static HudElement elementAt(double d, double d2, boolean flag6, HudElement hudElement) {
        for (HudElement hudElement10 : HudManager.elements().reversed()) {
            if (hudElement10 != hudElement && isShown(hudElement10) && GripHandle.inside(d, d2, hudElement10.bounds())) {
                return hudElement10;
            }
        }

        if (flag6) {
            for (HudElement hudElement11 : HudManager.elements().reversed()) {
                if (hudElement11 != hudElement
                    && isShown(hudElement11)
                    && (isOnCorner(hudElement11, d, d2) || GripHandle.onGrip(d, d2, hudElement11.bounds()))) {
                    return hudElement11;
                }
            }
        }

        return null;
    }

    private HudElement hoveredElementAt(double d, double d2) {
        return !this.isOverElementList(d, d2) && !this.isOverSettingsPanel(d, d2) ? elementAt(d, d2, true, null) : null;
    }

    private static float toHatSpace(double d) {
        return (float)(d * MinecraftClient.getInstance().getWindow().getScaleFactor() / 2.0);
    }

    private HitImages.Hovered hatAt(double d, double d2) {
        return HitImages.at(
            toHatSpace(this.width),
            toHatSpace(this.height),
            toHatSpace(d),
            toHatSpace(d2)
        );
    }

    private static float measureElementListWidth() {
        HudContext context = HudManager.context();
        float f = Math.max(LIST_MIN_WIDTH, 38.0F + ZelestaHud.measureText(context, "HUD Elements", 13.0F, true));

        for (String[] strings : ELEMENT_ENTRIES) {
            f = Math.max(f, 33.0F + ZelestaHud.measureText(context, strings[0], 12.0F, false) + 16.0F);
        }

        return f;
    }

    private boolean isOverElementList(double d, double d2) {
        if (!this.listOpen) {
            return false;
        } else {
            float f = 22.0F + (ELEMENT_ENTRIES.length * 20.0F + 8.0F);
            return d >= this.listX && d <= this.listX + this.listWidth && d2 >= this.listY && d2 <= this.listY + f;
        }
    }

    private void drawElementList(DrawContext context, int i, int i2, float f, float getAlpha) {
        HudContext hudContext = HudManager.context();
        float x = this.listX;
        float y = this.listY;
        float f2 = 22.0F + (ELEMENT_ENTRIES.length * 20.0F + 8.0F);
        float f3 = this.listOpen ? 0.9F + 0.1F * this.listScaleProgress : 0.95F + 0.05F * getAlpha;
        float getAlpha3 = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha;
        pushScaled(context, x + this.listPivotX, y + this.listPivotY, f3, 0.0F, 0.0F);
        float f4 = ELEMENT_ENTRIES.length * 20.0F + 8.0F;
        float f5 = y + 20.0F + 2.0F;
        drawPanelShadow(context, x + this.listWidth - 20.0F, y, 20.0F, 20.0F, getAlpha);
        drawPanelShadow(context, x, y, this.listWidth - 20.0F - 2.0F, 20.0F, getAlpha);
        drawPanelShadow(context, x, f5, this.listWidth, f4, getAlpha);
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.x = x + this.listWidth - 20.0F;
        helper.y = y;
        helper.width = 20.0F;
        helper.height = 20.0F;
        helper.align = 2;
        helper.fill = ZelestaHud.editorFill();
        helper.pad = 0.0F;
        helper.icon = ZelestaHud.Icon.lucide(57793, 12.0F, ZelestaHud.A());
        helper.iconWidth = 12.0F;
        ZelestaHud.editorPanel(context, hudContext, helper.x, y, 20.0F, 20.0F, 8.0F, getAlpha);
        ZelestaHud.el(context, hudContext, helper);
        ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
        helper52.x = x;
        helper52.y = y;
        helper52.width = this.listWidth - 20.0F - 2.0F;
        helper52.height = 20.0F;
        helper52.text = "HUD Elements";
        helper52.fontSize = 13.0F;
        helper52.bold = true;
        helper52.fill = ZelestaHud.editorFill();
        helper52.padL = 8.0F;
        ZelestaHud.editorPanel(context, hudContext, helper52.x, y, helper52.width, 20.0F, 8.0F, getAlpha);
        ZelestaHud.el(context, hudContext, helper52);
        ZelestaHud.editorPanel(context, hudContext, x, f5, this.listWidth, f4, 8.0F, getAlpha);
        ZelestaHud.rr(context, x, f5, this.listWidth, f4, 8.0F, ZelestaHud.editorFill(), getAlpha);

        for (int j = 0; j < ELEMENT_ENTRIES.length; j++) {
            String text3 = ELEMENT_ENTRIES[j][0];
            String text4 = ELEMENT_ENTRIES[j][1];
            HudModule hudModule = HudModules.byId(text4);
            BooleanSetting booleanOption = dockToggle(text4);
            boolean flag6 = hudModule != null && hudModule.isEnabled() || booleanOption != null && booleanOption.isOn();
            float f6 = flag6 ? 1.0F : 0.0F;
            float f7 = moveTowards(this.toggleAnimations.getOrDefault(text4, f6), f6, f, 0.24F);
            this.toggleAnimations.put(text4, f7);
            float f8 = easeToggle(f7);
            float f9 = ease(this.listProgress * 1.6F - Math.min(j, 13) * 0.045F);
            float alpha = getAlpha * f9;
            float y2 = f5 + 4.0F + j * 20.0F + (1.0F - f9) * 6.0F;
            hudContext.getAlpha = alpha;
            boolean flag7 = this.listOpen
                && i >= this.listX + 3.0F
                && i <= this.listX + this.listWidth - 3.0F
                && i2 >= y2
                && i2 <= y2 + 20.0F;
            float f10 = approach(this.listHoverAnimations.getOrDefault(text4, 0.0F), flag7 ? 1.0F : 0.0F, f, 12.0F);
            this.listHoverAnimations.put(text4, f10);
            ZelestaHud.Cell helper53 = new ZelestaHud.Cell();
            helper53.x = x + 3.0F;
            helper53.y = y2;
            helper53.width = this.listWidth - 6.0F;
            helper53.height = 20.0F;
            helper53.radius = 5.0F;
            helper53.text = text3;
            helper53.color = ArgbUtil.lerp(ZelestaHud.offColor(), ZelestaHud.txtColor(), f8);
            helper53.fontSize = 12.0F;
            helper53.padL = 8.0F + f10;
            if (f10 > 0.01F) {
                helper53.fill = ArgbUtil.fade(352321535, f10);
            }

            ZelestaHud.el(context, hudContext, helper53);
            float f11 = 16.0F;
            float f12 = 9.0F;
            float f13 = x + this.listWidth - 6.0F - f11 - 4.0F;
            float f14 = y2 + (20.0F - f12) / 2.0F;
            ZelestaHud.rr(context, f13, f14, f11, f12, f12 / 2.0F, -14012868, alpha);
            ZelestaHud.rr(context, f13, f14, f11, f12, f12 / 2.0F, ZelestaHud.A(), alpha * Math.clamp(f8, 0.0F, 1.0F));
            if (f8 > 0.05F) {
                ShapeBatch.border(
                    context,
                    f13 - 0.5F,
                    f14 - 0.5F,
                    f11 + 1.0F,
                    f12 + 1.0F,
                    Corners.round(f12 / 2.0F),
                    1.0F,
                    ZelestaHud.A(),
                    0.3F * f8 * alpha
                );
            }

            float f15 = 3.0F;
            float f16 = f11 - f15 * 2.0F - 2.4F;
            float f17 = (float)Math.sin(f7 * Math.PI) * 1.8F;
            float f18 = f15 * 2.0F + f17;
            float f19 = f15 * 2.0F;
            float f20 = f13 + 1.2F + f16 * f8 - f17 * (f6 > 0.5F ? 0.3F : 0.7F);
            float f21 = f14 + (f12 - f19) / 2.0F;
            ZelestaHud.rr(context, f20, f21, f18, f19, f15, ZelestaHud.knobColor(f8), alpha);
            hudContext.getAlpha = getAlpha;
        }

        context.getMatrices().popMatrix();
        hudContext.getAlpha = getAlpha3;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!this.detached && this.hudElement == null && this.resizingElement == null && this.pieceElement == null) {
            HudManager.commitNow();
            double panelClickX = click.x();
            double panelClickY = click.y();
            int button = click.button();
            float f = 22.0F + (ELEMENT_ENTRIES.length * 20.0F + 8.0F);
            if (this.settingsElement != null) {
                if (this.isOverSettingsPanel(panelClickX, panelClickY)) {
                    if (button == 0 && this.panelAlpha > 0.3F) {
                        this.clickSettingsPanel(panelClickX, panelClickY);
                    }

                    return true;
                } else {
                    HudElement queuedSettingsElement = button == 1 ? elementAt(panelClickX, panelClickY, true, null) : null;
                    if (queuedSettingsElement != null && queuedSettingsElement != this.settingsElement && hasEditableSettings(queuedSettingsElement)) {
                        this.queuedSettingsElement = queuedSettingsElement;
                        this.panelClickX = (float)panelClickX;
                        this.panelClickY = (float)panelClickY;
                        this.settingsElement = null;
                        this.textSetting = null;
                        return true;
                    } else {
                        this.closeSettings();
                        return true;
                    }
                }
            } else if (this.listOpen) {
                if (panelClickX >= this.listX && panelClickX <= this.listX + this.listWidth && panelClickY >= this.listY && panelClickY <= this.listY + 20.0F) {
                    if (button == 0) {
                        this.draggingList = true;
                        this.listGrabX = (float)panelClickX - this.listX;
                        this.listGrabY = (float)panelClickY - this.listY;
                    }

                    return true;
                } else {
                    float f2 = this.listY + 20.0F + 2.0F;

                    for (int i = 0; i < ELEMENT_ENTRIES.length; i++) {
                        float f3 = f2 + 4.0F + i * 20.0F;
                        if (panelClickX >= this.listX + 3.0F
                            && panelClickX <= this.listX + this.listWidth - 3.0F
                            && panelClickY >= f3
                            && panelClickY <= f3 + 20.0F) {
                            if (button == 0) {
                                String text3 = ELEMENT_ENTRIES[i][1];
                                HudModule hudModule = HudModules.byId(text3);
                                BooleanSetting booleanOption = dockToggle(text3);
                                if (booleanOption != null) {
                                    booleanOption.toggle();
                                    UiSounds.play(booleanOption.isOn() ? UiSounds.Sound.TOGGLE_ON : UiSounds.Sound.TOGGLE_OFF);
                                } else if (hudModule != null) {
                                    hudModule.setState(!hudModule.isEnabled());
                                    UiSounds.play(hudModule.isEnabled() ? UiSounds.Sound.TOGGLE_ON : UiSounds.Sound.TOGGLE_OFF);
                                }
                            }

                            return true;
                        }
                    }

                    if (this.isOverElementList(panelClickX, panelClickY)) {
                        return true;
                    } else {
                        this.listOpen = false;
                        this.draggingList = false;
                        UiSounds.play(UiSounds.Sound.CLOSE);
                        return true;
                    }
                }
            } else {
                if (button == 0) {
                    HudElement hudElement = elementAt(panelClickX, panelClickY, true, null);
                    if (hudElement != null) {
                        return this.pressElement(hudElement, panelClickX, panelClickY);
                    }

                    HitImages.Hovered hovered = this.hatAt(panelClickX, panelClickY);
                    if (hovered != null) {
                        this.hovered = hovered;
                        this.hatDragX = toHatSpace(panelClickX);
                        this.hatDragY = toHatSpace(panelClickY);
                        UiSounds.play(UiSounds.Sound.CLICK);
                        return true;
                    }
                }

                if (button == 1 && !this.listOpen && elementAt(panelClickX, panelClickY, true, null) == null) {
                    HitImages.Hovered hovered3 = this.hatAt(panelClickX, panelClickY);
                    if (hovered3 != null) {
                        HitImages.toggle(hovered3);
                        HitImages.hover(null);
                        UiSounds.play(UiSounds.Sound.TOGGLE_OFF);
                        return true;
                    }
                }

                if (button == 1 && !this.listOpen) {
                    HudElement settingsElement = elementAt(panelClickX, panelClickY, true, null);
                    if (settingsElement != null) {
                        if (hasEditableSettings(settingsElement)) {
                            this.panelClickX = (float)panelClickX;
                            this.panelClickY = (float)panelClickY;
                            this.openSettings(settingsElement);
                        }

                        return true;
                    } else {
                        this.listWidth = measureElementListWidth();
                        this.listX = Math.clamp((float)panelClickX, 6.0F, Math.max(6.0F, this.width - this.listWidth - 6.0F));
                        this.listY = Math.clamp((float)panelClickY, 6.0F, Math.max(6.0F, this.height - f - 6.0F));
                        this.listPivotX = Math.clamp((float)panelClickX - this.listX, 0.0F, this.listWidth);
                        this.listPivotY = Math.clamp((float)panelClickY - this.listY, 0.0F, f);
                        this.listOpen = true;
                        UiSounds.play(UiSounds.Sound.OPEN);
                        return true;
                    }
                } else {
                    return super.mouseClicked(click, doubled);
                }
            }
        } else {
            return true;
        }
    }

    private boolean pressElement(HudElement pieceElement, double pieceGrabX, double pieceGrabY) {
        float[] bounds = pieceElement.bounds();
        if (GripHandle.inside(pieceGrabX, pieceGrabY, bounds) && !isOnCorner(pieceElement, pieceGrabX, pieceGrabY)) {
            if (pieceElement instanceof MusicModule && MusicModule.handleClick(pieceGrabX, pieceGrabY, 0)) {
                return true;
            }

            PieceLayout pieceLayout = pieceElement.pieceLayout();
            if (pieceLayout != null) {
                PieceLayout.Area area = pieceLayout.pieceAt(pieceGrabX, pieceGrabY, true);
                if (area != null) {
                    String key = area.key();
                    boolean flag6;
                    if (key.startsWith("sep:row") && key.length() > 7) {
                        flag6 = pieceLayout.toggleGap(Integer.parseInt(key.substring(7)));
                    } else {
                        flag6 = switch (key) {
                            case "sep:block" -> pieceLayout.toggleHeaderFused();
                            case "sep:text" -> pieceLayout.toggleTextSeparated();
                            case "sep:header" -> pieceLayout.toggleHeaderMerged();
                            case "sep:all" -> pieceLayout.splitAll();
                            case "sep:row" -> pieceLayout.toggleRowMerged();
                            default -> pieceLayout.toggleMerged();
                        };
                    }

                    if (flag6) {
                        UiSounds.play(UiSounds.Sound.CLICK);
                        return true;
                    }
                }

                PieceLayout.Area area3 = pieceLayout.pieceAt(pieceGrabX, pieceGrabY, false);
                if (area3 != null && pieceLayout.draggable(area3.key())) {
                    this.pieceElement = pieceElement;
                    this.draggedPieceKey = area3.key();
                    this.area = area3;
                    PieceLayout.Area area4 = pieceLayout.reordersRows() ? pieceLayout.rowAt(pieceGrabX, pieceGrabY) : null;
                    this.draggedRowKey = area4 == null ? null : area4.key();
                    this.pieceGrabX = (float)pieceGrabX;
                    this.pieceGrabY = (float)pieceGrabY;
                    this.booleanValue = null;
                }
            }
        } else if (isOnCorner(pieceElement, pieceGrabX, pieceGrabY)) {
            this.resizingElement = pieceElement;
            this.resizeStartBounds = bounds.clone();
            this.resizeStartX = (float)pieceGrabX;
            this.resizeStartScale = pieceElement.scaleFactor();
            this.lastResizeSoundScale = this.resizeStartScale;
            HudManager.setResizing(pieceElement);
            UiSounds.play(UiSounds.Sound.CLICK);
            return true;
        }

        this.pressedElement = pieceElement;
        this.grabOffsetX = (float)pieceGrabX - bounds[0];
        this.grabOffsetY = (float)pieceGrabY - bounds[1];
        UiSounds.play(UiSounds.Sound.CLICK);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (click.button() != 0) {
            return super.mouseDragged(click, offsetX, offsetY);
        } else {
            double d = click.x();
            double d2 = click.y();
            if (this.hovered != null) {
                float hatSpace = toHatSpace(d);
                float hatDragY = toHatSpace(d2);
                HitImages.move(
                    this.hovered,
                    hatSpace - this.hatDragX,
                    hatDragY - this.hatDragY,
                    toHatSpace(this.width),
                    toHatSpace(this.height)
                );
                this.hatDragX = hatSpace;
                this.hatDragY = hatDragY;
                return true;
            } else if (this.numberSetting != null) {
                this.dragSlider(d);
                return true;
            } else if (this.draggedPieceKey != null && this.pieceElement != null) {
                float[] bounds = this.pieceElement.bounds();
                if (this.pieceElement instanceof WatermarkModule watermarkHud && this.area != null && isOutside(bounds, d, d2, 14.0F)) {
                    HudElement undock = watermarkHud.undock(this.draggedPieceKey);
                    if (undock != null) {
                        this.beginUndockedDrag(undock);
                        this.updateDrag(d, d2);
                        return true;
                    }
                }

                PieceLayout pieceLayout = this.pieceElement.pieceLayout();
                if (this.booleanValue == null) {
                    float f3 = Math.abs((float)d - this.pieceGrabX);
                    float f4 = Math.abs((float)d2 - this.pieceGrabY);
                    if (Math.max(f3, f4) > 3.0F) {
                        this.booleanValue = GripHandle.movesRow(d, d2, this.pieceGrabX, this.pieceGrabY);
                    }
                }

                boolean flag6 = this.booleanValue != null && this.booleanValue;
                PieceLayout.Area area = flag6 && this.draggedRowKey != null ? pieceLayout.nearestRow(d2) : pieceLayout.pieceAt(d, d2, false);
                String text3 = flag6 && this.draggedRowKey != null ? this.draggedRowKey : this.draggedPieceKey;
                if (flag6 && this.draggedRowKey != null) {
                    pieceLayout.liftRow(this.draggedRowKey);
                } else {
                    pieceLayout.clearLift();
                }

                if (pieceLayout.place(text3, (float)d, (float)d2, bounds, area, this.booleanValue)) {
                    long currentTimeMillis = System.currentTimeMillis();
                    if (currentTimeMillis - this.lastPieceSoundMillis > PIECE_SOUND_COOLDOWN_MILLIS) {
                        this.lastPieceSoundMillis = currentTimeMillis;
                        UiSounds.play(UiSounds.Sound.CLICK);
                    }
                }

                return true;
            } else {
                if (this.pressedElement != null) {
                    this.hudElement = this.pressedElement;
                    this.pressedElement = null;
                }

                if (this.draggingList) {
                    float f5 = 22.0F + (ELEMENT_ENTRIES.length * 20.0F + 8.0F);
                    this.listX = Math.clamp((float)d - this.listGrabX, 6.0F, Math.max(6.0F, this.width - this.listWidth - 6.0F));
                    this.listY = Math.clamp((float)d2 - this.listGrabY, 6.0F, Math.max(6.0F, this.height - f5 - 6.0F));
                    return true;
                } else if (this.resizingElement != null) {
                    float f6 = (float)d - this.resizeStartX;
                    float scaleFactor = this.resizeStartScale * (1.0F + f6 / Math.max(30.0F, this.resizeStartBounds[2]));
                    this.resizingElement.setScale(Math.clamp(scaleFactor, 0.5F, 2.5F));
                    scaleFactor = this.resizingElement.scaleFactor();
                    float f8 = scaleFactor / this.resizeStartScale;
                    float f9 = this.resizeStartBounds[2] * f8;
                    float f10 = this.resizeStartBounds[3] * f8;
                    HudManager.placeAt(this.resizingElement, this.resizeStartBounds[0], this.resizeStartBounds[1], f9, f10, this.width, this.height);
                    if (Math.abs(scaleFactor - this.lastResizeSoundScale) >= 0.03F) {
                        UiSounds.play(UiSounds.Sound.SLIDER, 0.85F + 0.35F * (scaleFactor - 0.5F) / 2.0F);
                        this.lastResizeSoundScale = scaleFactor;
                    }

                    return true;
                } else if (this.hudElement != null) {
                    this.updateDrag(d, d2);
                    return true;
                } else {
                    return super.mouseDragged(click, offsetX, offsetY);
                }
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        HudElement hudElement = this.hudElement == null && this.resizingElement == null ? this.hoveredElementAt(mouseX, mouseY) : null;
        if (hudElement != null && verticalAmount != 0.0) {
            float scale = Math.clamp(hudElement.scaleFactor() + (float)verticalAmount * 0.05F, 0.5F, 3.0F);
            hudElement.setScale(scale);
            HudManager.commitLater(hudElement);
            UiSounds.play(UiSounds.Sound.SLIDER, 0.85F + 0.35F * (scale - 0.5F) / 2.0F);
            return true;
        } else {
            HitImages.Hovered hovered = hudElement == null && verticalAmount != 0.0 && !this.listOpen ? this.hatAt(mouseX, mouseY) : null;
            if (hovered != null) {
                HitImages.resize(hovered, verticalAmount);
                HitImages.save();
                return true;
            } else {
                return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
            }
        }
    }

    private void updateDrag(double d, double d2) {
        float[] bounds = this.hudElement.bounds();
        float f = bounds[2];
        float f2 = bounds[3];
        float f3 = Math.max(0.0F, this.width - f);
        float f4 = Math.max(0.0F, this.height - f2);
        float f5 = Math.clamp((float)d - this.grabOffsetX, 0.0F, f3);
        float f6 = Math.clamp((float)d2 - this.grabOffsetY, 0.0F, f4);
        float f7 = (this.width - f) / 2.0F;
        float f8 = (this.height - f2) / 2.0F;
        boolean flag6 = this.snappedToCenterX || this.snappedToCenterY || !Float.isNaN(this.snapLineX) || !Float.isNaN(this.snapLineY);
        this.snappedToCenterX = f7 >= 0.0F && Math.abs(f7 - f5) < 8.0F;
        this.snappedToCenterY = f8 >= 0.0F && Math.abs(f8 - f6) < 8.0F;
        this.snapLineX = Float.NaN;
        this.snapLineY = Float.NaN;
        this.dragX = this.snappedToCenterX ? f7 : this.snapAxis(f5, this.snappedToCenterY ? f8 : f6, f, f2, f3, true);
        this.dragY = this.snappedToCenterY ? f8 : this.snapAxis(f6, this.dragX, f2, f, f4, false);
        this.resolveCollisions(f, f2, f3, f4);
        if (!flag6 && (this.snappedToCenterX || this.snappedToCenterY || !Float.isNaN(this.snapLineX) || !Float.isNaN(this.snapLineY))) {
            UiSounds.play(UiSounds.Sound.SLIDER, 1.2F);
        }

        HudManager.previewDrag(this.hudElement, this.dragX, this.dragY);
    }

    private boolean isSnapCandidate(HudElement hudElement) {
        return hudElement != this.hudElement && isShown(hudElement) && HudManager.displacedFrom(hudElement) == null;
    }

    private void resolveCollisions(float f, float f2, float f3, float f4) {
        float f5 = 6.0F;

        for (HudElement hudElement : HudManager.elements()) {
            if (this.isSnapCandidate(hudElement)) {
                float[] bounds = hudElement.bounds();
                int i = CollisionSolver.entrySide(this.dragX, this.dragY, f, f2, bounds, 8.0F);
                if (i == 1 && bounds[0] - f5 - f >= 0.0F) {
                    this.dragX = bounds[0] - f5 - f;
                    this.snapLineX = bounds[0] - f5 / 2.0F;
                    this.snappedToCenterX = false;
                } else if (i == 2 && bounds[0] + bounds[2] + f5 <= f3) {
                    this.dragX = bounds[0] + bounds[2] + f5;
                    this.snapLineX = bounds[0] + bounds[2] + f5 / 2.0F;
                    this.snappedToCenterX = false;
                } else if (i == 3 && bounds[1] - f5 - f2 >= 0.0F) {
                    this.dragY = bounds[1] - f5 - f2;
                    this.snapLineY = bounds[1] - f5 / 2.0F;
                    this.snappedToCenterY = false;
                } else if (i == 4 && bounds[1] + bounds[3] + f5 <= f4) {
                    this.dragY = bounds[1] + bounds[3] + f5;
                    this.snapLineY = bounds[1] + bounds[3] + f5 / 2.0F;
                    this.snappedToCenterY = false;
                }
            }
        }
    }

    private float snapAxis(float f, float f2, float f3, float f4, float f5, boolean flag6) {
        float f6 = 4.0F;
        float f7 = f;
        float naN = Float.NaN;
        float f8 = 6.0F;
        int i = flag6 ? 0 : 1;
        int i2 = 1 - i;

        for (HudElement hudElement : HudManager.elements()) {
            if (this.isSnapCandidate(hudElement)) {
                float[] bounds = hudElement.bounds();
                float f9 = bounds[i];
                float f10 = f9 + bounds[i + 2];
                float f11 = bounds[i2];
                float f12 = f11 + bounds[i2 + 2];
                boolean flag7 = f2 < f12 && f2 + f4 > f11;
                if (!flag7 || !(f < f10) || !(f + f3 > f9)) {
                    boolean flag8 = f2 < f12 + 2.0F * f8 && f2 + f4 > f11 - 2.0F * f8;
                    float[][] floats = flag7
                        ? new float[][]{{f10 + f8, f10 + f8 / 2.0F}, {f9 - f8 - f3, f9 - f8 / 2.0F}}
                        : (
                            flag8
                                ? new float[][]{
                                    {f9, f9},
                                    {f10 - f3, f10},
                                    {f10 + f8, f10 + f8 / 2.0F},
                                    {f9 - f8 - f3, f9 - f8 / 2.0F}
                                }
                                : new float[][]{{f9, f9}, {f10 - f3, f10}}
                        );

                    for (float[] floats2 : floats) {
                        float f13 = Math.abs(floats2[0] - f);
                        if (f13 < f6 && floats2[0] >= 0.0F && floats2[0] <= f5) {
                            f6 = f13;
                            f7 = floats2[0];
                            naN = floats2[1];
                        }
                    }
                }
            }
        }

        if (flag6) {
            this.snapLineX = naN;
        } else {
            this.snapLineY = naN;
        }

        return f7;
    }

    private void drawSnapLines(DrawContext context, float f) {
        boolean flag6 = this.hudElement != null;
        if (!Float.isNaN(this.snapLineX)) {
            this.drawnSnapLineX = this.snapLineXAlpha < 0.05F
                ? this.snapLineX
                : this.drawnSnapLineX + (this.snapLineX - this.drawnSnapLineX) * Math.min(1.0F, f * 30.0F);
        }

        if (!Float.isNaN(this.snapLineY)) {
            this.drawnSnapLineY = this.snapLineYAlpha < 0.05F
                ? this.snapLineY
                : this.drawnSnapLineY + (this.snapLineY - this.drawnSnapLineY) * Math.min(1.0F, f * 30.0F);
        }

        this.snapLineXAlpha = approach(this.snapLineXAlpha, flag6 && !Float.isNaN(this.snapLineX) ? 1.0F : 0.0F, f, 18.0F);
        this.snapLineYAlpha = approach(this.snapLineYAlpha, flag6 && !Float.isNaN(this.snapLineY) ? 1.0F : 0.0F, f, 18.0F);
        int i = ZelestaHud.A();
        if (this.snapLineXAlpha > 0.01F) {
            ShapeBatch.fill(
                context, this.drawnSnapLineX - 0.5F, 0.0F, 1.0F, this.height, Corners.round(0.5F), i, i, i, i, 0.7F * this.snapLineXAlpha
            );
        }

        if (this.snapLineYAlpha > 0.01F) {
            ShapeBatch.fill(
                context, 0.0F, this.drawnSnapLineY - 0.5F, this.width, 1.0F, Corners.round(0.5F), i, i, i, i, 0.7F * this.snapLineYAlpha
            );
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() != 0) {
            return super.mouseReleased(click);
        } else if (this.hovered != null) {
            this.hovered = null;
            HitImages.save();
            UiSounds.play(UiSounds.Sound.CLICK);
            return true;
        } else {
            boolean flag6 = this.hudElement != null || this.resizingElement != null || this.numberSetting != null;
            if (this.hudElement != null) {
                this.finishDrag(click);
            }

            if (this.resizingElement != null) {
                HudManager.commitLater(this.resizingElement);
            }

            if (this.pieceElement != null && this.pieceElement.pieceLayout() != null) {
                this.pieceElement.pieceLayout().clearLift();
            }

            this.numberSetting = null;
            this.pieceElement = null;
            this.draggedPieceKey = null;
            this.area = null;
            this.draggedRowKey = null;
            this.pressedElement = null;
            this.draggingList = false;
            this.snappedToCenterX = false;
            this.snappedToCenterY = false;
            this.resizingElement = null;
            HudManager.setResizing(null);
            this.resizeStartBounds = null;
            if (flag6) {
                HudConfig.markDirty();
                if (Client.get() != null && Client.get().configManager() != null) {
                    Client.get().configManager().autoSave();
                }
            }

            return flag6 || super.mouseReleased(click);
        }
    }

    private void finishDrag(Click click) {
        HudElement hudElement = this.hudElement;
        boolean flag6 = (click.buttonInfo().modifiers() & 1) != 0;
        WatermarkModule watermarkHud = flag6 ? this.dockTargetAt(click.x(), click.y()) : null;
        if (watermarkHud != null) {
            watermarkHud.dock(hudElement);
            watermarkHud.kick(12.0);
            UiSounds.play(UiSounds.Sound.TOGGLE_OFF);
        } else if (isShown(hudElement)) {
            if (hudElement instanceof LyricsModule lyricsHud) {
                lyricsHud.underWatermark.setter(false);
            }

            float[] bounds = hudElement.bounds();
            float f = Math.clamp(this.dragX, 0.0F, Math.max(0.0F, this.width - bounds[2]));
            float f2 = Math.clamp(this.dragY, 0.0F, Math.max(0.0F, this.height - bounds[3]));
            float[] floats = CollisionSolver.nearestFree(
                f, f2, bounds[2], bounds[3], this.collectObstacles(hudElement), 6.0F, this.width, this.height, CollisionSolver.MoveCost.EVEN, 0
            );
            HudManager.placeAt(hudElement, floats[0], floats[1], bounds[2], bounds[3], this.width, this.height);
            hudElement.snapPosition(f, f2);
            HudManager.commitLater(hudElement);
        }

        this.snapLineX = Float.NaN;
        this.snapLineY = Float.NaN;
        HudManager.endDrag();
        this.hudElement = null;
    }

    private List<float[]> collectObstacles(HudElement hudElement) {
        List<float[]> floats = new ArrayList<>();
        WatermarkModule watermarkHud = watermarkElement();
        if (watermarkHud != null && watermarkHud != hudElement && isShown(watermarkHud) && watermarkHud.canDock(hudElement)) {
            floats.add(watermarkHud.bounds());
        }

        for (HudElement hudElement2 : HudManager.elements()) {
            if (hudElement2 != hudElement
                && isShown(hudElement2)
                && HudManager.underWatermark(hudElement2, hudElement2.bounds()[2], hudElement2.bounds()[3], this.width) != null) {
                floats.add(hudElement2.bounds());
            }
        }

        return floats;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (this.textSetting != null) {
            return this.handleTextKey(input);
        } else {
            int key = input.key();
            if (key == 82) {
                HudElement settingsElement = this.settingsElement;
                PieceLayout pieceLayout = settingsElement == null ? null : settingsElement.pieceLayout();
                if (pieceLayout != null) {
                    for (Setting setting : pieceLayout.settings()) {
                        setting.clearCurrent();
                    }

                    UiSounds.play(UiSounds.Sound.TOGGLE_OFF);
                    return true;
                }
            }

            if (key == 256) {
                if (this.settingsElement != null) {
                    this.closeSettings();
                    return true;
                }

                if (this.listOpen) {
                    this.listOpen = false;
                    this.draggingList = false;
                    UiSounds.play(UiSounds.Sound.CLOSE);
                    return true;
                }
            }

            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    private record SettingsLine(Setting<?> setting, Enum<?> option, float y, float reveal) {
    }
}
