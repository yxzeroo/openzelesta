package zelesta.hud.hud;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import zelesta.hud.config.HudConfig;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.HudSettingsModule;
import zelesta.hud.module.impl.hud.CarDashModule;
import zelesta.hud.module.impl.hud.LyricsModule;
import zelesta.hud.module.impl.hud.WatermarkModule;
import zelesta.hud.render.Renderer2D;
import zelesta.topka.features.module.impl.render.cars.BoardPrompt;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.inject.GameRendererInvoker;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.render.MirageGlassPipeline;
import zelesta.topka.other.utils.render.SceneSnapshot;
import zelesta.topka.other.utils.render.TintGlassPipeline;

@Environment(EnvType.CLIENT)
public final class HudManager {
    private static final HudContext context = new HudContext();
    private static List<HudElement> cachedElements;
    private static boolean editing;
    private static boolean clientLayoutRequested;
    private static HudElement hudElement;
    private static HudElement draggedElement;
    private static float dragX;
    private static float dragY;
    private static HudElement resizing;
    private static HudElement dockTarget;
    private static HudElement commitLater;
    private static boolean commitPending;
    private static final List<HudElement> VISIBLE_ELEMENTS = new ArrayList<>(32);
    private static final List<Placement> PLACEMENTS = new ArrayList<>(32);
    private static final List<StackedPanel> STACKED_PANELS = new ArrayList<>(32);
    private static final List<Placement> MOVABLE_PLACEMENTS = new ArrayList<>(32);
    private static final List<float[]> OCCUPIED_AREAS = new ArrayList<>(32);
    private static final List<float[]> UNSTACKABLE_AREAS = new ArrayList<>(4);
    private static final float MIN_OBSTACLE_ALPHA = 0.3F;
    private static final float LIFT_SCALE = 0.04F;

    private HudManager() {
    }

    public static HudContext context() {
        return context;
    }

    public static void requestClientLayout() {
        clientLayoutRequested = true;
    }

    private static void applyClientLayout() {
        clientLayoutRequested = false;

        for (HudElement element : elements()) {
            String text = element.id();
            if ("keybinds".equals(text) || "potions".equals(text) || "cooldowns".equals(text) || "staff".equals(text)) {
                element.pieceLayout().merged.setter(false);
                element.pieceLayout().rowMerged.setter(false);
                if (element.pieceLayout().headerJoin != null) {
                    element.pieceLayout().headerJoin.setter(PieceLayout.HeaderJoin.CHIP);
                }
            } else if ("watermark".equals(text)) {
                element.pieceLayout().rowMerged.setter(true);
            }
        }
    }

    public static List<HudElement> elements() {
        if (cachedElements == null) {
            List<HudElement> hudElements = new ArrayList<>();

            for (HudModule hudModule : HudModules.all()) {
                if (hudModule instanceof HudElement hudElement) {
                    hudElements.add(hudElement);
                }
            }

            cachedElements = List.copyOf(hudElements);
        }

        return cachedElements;
    }

    public static boolean editing() {
        return editing;
    }

    public static void setEditing(boolean editing2) {
        if (!editing2) {
            commitNow();
        }

        editing = editing2;
        if (!editing2) {
            endDrag();
            resizing = null;
            commitLater = null;

            for (HudElement element : elements()) {
                element.lift.setOwner(0.0);
                if (element.pieceLayout() != null) {
                    element.pieceLayout().clearLift();
                }
            }
        }
    }

    public static void renderInGame(DrawContext context, RenderTickCounter renderTickCounter) {
        if (!editing) {
            if (Panic.isPanicActive()) {
                return;
            }

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen instanceof ClickGuiScreen) {
                return;
            }

            HudSettingsModule hud = HudModules.hud();
            boolean flag3 = client.options.hudHidden || hud.hideWithDebug() && client.getDebugHud().shouldShowDebugHud();
            render(context, renderTickCounter.getTickProgress(false), false, flag3);
        }
    }

    public static void render(DrawContext penalizedPathLength, float partialTick, boolean preview, boolean flag4) {
        if (!flag4) {
            if (clientLayoutRequested) {
                applyClientLayout();
            }

            HudContext hudContext = context;
            if (hudContext.beginPhase(penalizedPathLength, partialTick, preview)) {
                boolean animations = HudModules.hud().animations();
                float scaledWindowWidth = penalizedPathLength.getScaledWindowWidth();
                float scaledWindowHeight = penalizedPathLength.getScaledWindowHeight();
                VISIBLE_ELEMENTS.clear();

                for (HudElement hudElement2 : elements()) {
                    boolean flag5 = hudElement2.isEnabled() && !flag4 && (preview || hudElement2.hasEnoughInfo(hudContext));
                    hudElement2.presence.setOwner(flag5 ? 1.0 : 0.0);
                    if (!animations) {
                        hudElement2.presence.snap(flag5 ? 1.0 : 0.0);
                    }

                    float floatValue = hudElement2.presence.getFloat();
                    if (!(floatValue > 0.004F) && !flag5) {
                        if (hudElement2.measured || hudElement2.placed) {
                            hudContext.forget(hudElement2);
                        }

                        hudElement2.bounds[2] = 0.0F;
                        hudElement2.bounds[3] = 0.0F;
                        hudElement2.measured = false;
                        hudElement2.placed = false;
                        hudElement2.justEnabled = false;
                        hudElement2.clearPush();
                    } else {
                        VISIBLE_ELEMENTS.add(hudElement2);
                        hudElement2.rollMotion();
                    }
                }

                HudElement hudElement4 = draggedElement != null ? draggedElement : resizing;
                if (hudElement4 != null && VISIBLE_ELEMENTS.remove(hudElement4)) {
                    VISIBLE_ELEMENTS.add(hudElement4);
                }

                PLACEMENTS.clear();

                for (HudElement hudModule : VISIBLE_ELEMENTS) {
                    hudContext.element(hudModule, 1.0F);

                    try {
                        Placement data = layOutElement(hudContext, hudModule, hudModule.presence.getFloat(), scaledWindowWidth, scaledWindowHeight, animations);
                        if (data != null) {
                            PLACEMENTS.add(data);
                        }
                    } catch (RuntimeException exception) {
                        hudContext.resetClips();
                        HudModules.fail(hudModule, exception);
                    }
                }

                if (hudElement != null && hudContext.mc.player != null) {
                    commitRestingHeights(scaledWindowWidth, scaledWindowHeight);
                    hudElement = null;
                }

                if (!preview) {
                    spaceStackedPanels(scaledWindowWidth, scaledWindowHeight);
                }

                makeRoom(scaledWindowWidth, scaledWindowHeight, animations);
                if (commitPending && editing && draggedElement == null && resizing == null && (commitLater == null || !commitLater.reshaping())) {
                    commitNow();
                }

                if (!preview && !PLACEMENTS.isEmpty()) {
                    penalizedPathLength.createNewRootLayer();
                }

                if (!preview && BoardPrompt.active() && HudModules.byId("car_dash") instanceof CarDashModule carDashHud) {
                    hudContext.element(carDashHud, 1.0F);
                    BoardPrompt.render(hudContext);
                }

                boolean flag6 = false;

                for (Placement data22 : PLACEMENTS) {
                    if (data22.tracked()) {
                        renderElement(hudContext, data22, animations);
                        flag6 = true;
                    }
                }

                if (flag6) {
                    penalizedPathLength.createNewRootLayer();
                }

                for (Placement data23 : PLACEMENTS) {
                    if (!data23.tracked()) {
                        renderElement(hudContext, data23, animations);
                    }
                }

                HudGlass.flush();
                TintGlassPipeline.flush();
                MirageGlassPipeline.flush();
            }
        }
    }

    private static Placement layOutElement(HudContext hudContext, HudElement hudElement, float f, float f2, float f3, boolean flag3) {
        if (!hudContext.preview && !hudElement.hasEnoughInfo(hudContext) && f <= 0.005F) {
            return null;
        } else {
            PieceSize pieceSize = hudElement.measure(hudContext);
            if (pieceSize != null && (hudContext.preview || !(pieceSize.getWidth() <= 0.0F) || !(pieceSize.getHeight() <= 0.0F))) {
                if (!hudElement.measured || !flag3) {
                    hudElement.animatedWidth.snap(pieceSize.getWidth());
                    hudElement.animatedHeight.snap(pieceSize.getHeight());
                    hudElement.measured = true;
                }

                float innerWidth = Math.max(1.0F, hudElement.animatedWidth.setOwner(pieceSize.getWidth()).getFloat());
                float contentHeight = Math.max(1.0F, hudElement.animatedHeight.setOwner(pieceSize.getHeight()).getFloat());
                hudElement.innerWidth = innerWidth;
                hudElement.contentHeight = contentHeight;
                float f4 = Math.max(1.0F, pieceSize.getHeight());
                if (!hudContext.preview || hudContext.mc.player != null) {
                    float restingContentHeight = Math.max(f4, hudElement.minimumStackHeight());
                    if (hudElement.restingContentHeight <= 0.0F) {
                        hudElement.restingContentHeight = restingContentHeight;
                        hudElement.smallestContentHeight = restingContentHeight;
                    } else if (!hudContext.preview) {
                        hudElement.smallestContentHeight = Math.min(hudElement.smallestContentHeight, restingContentHeight);
                    }
                }

                float scaleFactor = hudElement.scaleFactor();
                boolean flag4 = hudElement == resizing;
                if (!hudElement.placed || !flag3 || flag4) {
                    hudElement.animatedScale.snap(scaleFactor);
                }

                float drawnScaleFactor = Math.max(0.1F, hudElement.animatedScale.setOwner(scaleFactor).getFloat());
                hudElement.drawnScaleFactor = drawnScaleFactor;
                boolean flag5 = hudElement == draggedElement;
                float f5 = innerWidth * drawnScaleFactor;
                float f6 = contentHeight * drawnScaleFactor;
                float[] floats = hudContext.preview ? null : hudElement.trackedPosition(hudContext, f5, f6, f2, f3);
                float[] floats2 = underWatermark(hudElement, f5, f6, f2);
                float[] floats3 = flag5
                    ? new float[]{
                        Math.clamp(dragX, 0.0F, Math.max(0.0F, f2 - f5)), Math.clamp(dragY, 0.0F, Math.max(0.0F, f3 - f6))
                    }
                    : (floats != null ? floats : (floats2 != null ? floats2 : resolvePosition(hudElement, f5, f6, f2, f3, false)));
                if (!hudElement.placed || !flag3 || floats != null || flag4 || flag5) {
                    if (!hudElement.placed) {
                        hudElement.justEnabled = true;
                    }

                    hudElement.animatedX.snap(floats3[0]);
                    hudElement.animatedY.snap(floats3[1]);
                    hudElement.placed = true;
                }

                float f7 = floats != null ? floats3[0] : hudElement.animatedX.setOwner(floats3[0]).getFloat();
                float f8 = floats != null ? floats3[1] : hudElement.animatedY.setOwner(floats3[1]).getFloat();
                float f9 = Math.clamp(f, 0.0F, 1.0F);
                float alpha = f9 * f9 * (3.0F - 2.0F * f9);
                if (hudElement.popsIn() && floats == null && !flag5 && !flag4) {
                    f8 += (1.0F - alpha) * 6.0F;
                }

                hudElement.bounds[0] = f7;
                hudElement.bounds[1] = f8;
                hudElement.bounds[2] = f5;
                hudElement.bounds[3] = f6;
                hudElement.drawnScale = hudElement.displayScale(alpha);
                return new Placement(hudElement, alpha, Math.max(f4, contentHeight) * drawnScaleFactor, floats == null && floats2 == null, floats != null);
            } else {
                return null;
            }
        }
    }

    private static void commitRestingHeights(float f, float f2) {
        float[] bounds = hudElement.bounds;
        float f3 = bounds[2];
        float f4 = bounds[3];
        float[] floats = position(hudElement, f3, f4, f, f2);
        float[] floats2 = new float[]{floats[0], floats[1], f3, f4};

        for (Placement data : PLACEMENTS) {
            HudElement element = data.element();
            float[] bounds2 = element.bounds;
            boolean flag3 = bounds2[1] < floats2[1] && overlapsHorizontally(bounds2, floats2) && floats2[1] - bounds2[1] - data.visualHeight() <= 20.0F;
            if (data.stackable() && (element == hudElement || flag3)) {
                float restingContentHeight = Math.max(data.visualHeight() / element.drawnScaleFactor, element.minimumStackHeight());
                element.restingContentHeight = restingContentHeight;
                element.smallestContentHeight = restingContentHeight;
            }
        }
    }

    private static boolean overlapsHorizontally(float[] floats, float[] floats2) {
        return floats[0] + floats[2] > floats2[0] && floats2[0] + floats2[2] > floats[0];
    }

    private static void spaceStackedPanels(float f, float f2) {
        STACKED_PANELS.clear();

        for (Placement data2 : PLACEMENTS) {
            HudElement hudElement = data2.element();
            if (data2.stackable() && (!(hudElement instanceof CarDashModule) || hudElement.isCustomPosition())) {
                float[] bounds = hudElement.bounds;
                float restingHeight = hudElement.restingContentHeight * hudElement.drawnScaleFactor;
                float smallestHeight = hudElement.smallestContentHeight * hudElement.drawnScaleFactor;
                float restingY = resolvePosition(hudElement, bounds[2], restingHeight, f, f2, true)[1];
                float f3 = resolvePosition(hudElement, bounds[2], smallestHeight, f, f2, true)[1];
                STACKED_PANELS.add(new StackedPanel(bounds, bounds[1], restingY, restingHeight, f3 + smallestHeight, smallestHeight, data2.visualHeight()));
            }
        }

        STACKED_PANELS.sort((data, data3) -> Float.compare(data.restingY(), data3.restingY()));

        for (int i = 0; i < STACKED_PANELS.size(); i++) {
            StackedPanel data4 = STACKED_PANELS.get(i);
            float originalY = data4.originalY();

            for (int j = 0; j < i; j++) {
                StackedPanel data5 = STACKED_PANELS.get(j);
                if (overlapsHorizontally(data5.bounds(), data4.bounds())) {
                    float restingHeight2 = data5.restingHeight();
                    float f4 = data4.restingY() - (data5.restingY() + restingHeight2);
                    if (f4 < -0.5F) {
                        f4 = data4.restingY() - data5.smallestBottom();
                        restingHeight2 = data5.smallestHeight();
                    }

                    boolean flag3 = data5.bounds()[1] > data5.originalY() + 0.5F;
                    if (f4 >= -0.5F && (flag3 || data5.visualHeight() > restingHeight2 + 0.5F)) {
                        float f5 = f4 > 20.0F ? 6.0F : Math.max(0.0F, f4);
                        originalY = Math.max(originalY, data5.bounds()[1] + data5.visualHeight() + f5);
                    }
                }
            }

            data4.bounds()[1] = Math.max(data4.originalY(), Math.min(originalY, f2 - data4.visualHeight()));
        }
    }

    private static boolean isDockCandidate(HudElement hudElement) {
        return draggedElement != null && hudElement instanceof WatermarkModule watermarkHud && watermarkHud.canDock(draggedElement);
    }

    private static int layoutPriority(Placement data) {
        HudElement hudElement = data.element();
        if (hudElement == draggedElement || hudElement == resizing) {
            return 0;
        } else if (!data.stackable() || hudElement == commitLater || isDockCandidate(hudElement)) {
            return 1;
        } else if (!editing && hudElement instanceof CarDashModule && !hudElement.isCustomPosition()) {
            return 4;
        } else {
            String text = hudElement.id();
            return !"notifications".equals(text) && !"island".equals(text) ? 3 : 2;
        }
    }

    private static float distanceToEdge(Placement data, float f) {
        float[] bounds = data.element().bounds;
        float f2 = bounds[1] + bounds[3] / 2.0F;
        return f2 < f / 2.0F ? bounds[1] : f - bounds[1] - bounds[3];
    }

    private static void makeRoom(float f, float f2, boolean flag3) {
        MOVABLE_PLACEMENTS.clear();
        OCCUPIED_AREAS.clear();
        UNSTACKABLE_AREAS.clear();

        for (Placement data2 : PLACEMENTS) {
            if (!data2.tracked()) {
                MOVABLE_PLACEMENTS.add(data2);
            }
        }

        MOVABLE_PLACEMENTS.sort((data22, data23) -> {
            int i = Integer.compare(layoutPriority(data22), layoutPriority(data23));
            return i != 0 ? i : Float.compare(distanceToEdge(data22, f2), distanceToEdge(data23, f2));
        });

        for (Placement data24 : MOVABLE_PLACEMENTS) {
            HudElement element = data24.element();
            float[] bounds = element.bounds;
            float homeX = bounds[0];
            float homeY = bounds[1];
            element.homeX = homeX;
            element.homeY = homeY;
            int layoutPriority2 = layoutPriority(data24);
            boolean flag4 = layoutPriority2 >= 2;
            boolean flag5 = data24.alpha() >= MIN_OBSTACLE_ALPHA && bounds[2] > 2.0F && bounds[3] > 2.0F;
            boolean flag6 = element.justEnabled && bounds[2] > 2.0F && bounds[3] > 2.0F;
            float f3 = homeX;
            float f4 = homeY;
            if (flag4 && (flag5 || flag6)) {
                CollisionSolver.MoveCost data = editing
                    ? CollisionSolver.MoveCost.EVEN
                    : (homeY + bounds[3] / 2.0F > f2 / 2.0F ? CollisionSolver.MoveCost.UPWARD : CollisionSolver.MoveCost.DOWNWARD);
                List<float[]> floats = "watermark".equals(element.id()) ? OCCUPIED_AREAS.stream().filter(floats2 -> !UNSTACKABLE_AREAS.contains(floats2)).toList() : OCCUPIED_AREAS;
                float[] floats3 = layoutPriority2 == 4
                    ? CarDashModule.freeCorner(bounds[2], bounds[3], floats, f, f2)
                    : CollisionSolver.nearestFree(homeX, homeY, bounds[2], bounds[3], floats, 6.0F, f, f2, data, element.pushSide);
                f3 = floats3[0];
                f4 = floats3[1];
                element.pushSide = CollisionSolver.side(f3 - homeX, f4 - homeY);
                if (flag6 || layoutPriority2 == 4) {
                    element.pushX.snap(f3 - homeX);
                    element.pushY.snap(f4 - homeY);
                    element.justEnabled = false;
                }
            } else if (flag4) {
                f3 = homeX + (float)element.pushX.owner();
                f4 = homeY + (float)element.pushY.owner();
            } else {
                element.pushSide = 0;
                element.justEnabled = false;
            }

            element.pushX.setOwner(f3 - homeX);
            element.pushY.setOwner(f4 - homeY);
            if (!flag3 || layoutPriority2 == 0) {
                element.pushX.snap(f3 - homeX);
                element.pushY.snap(f4 - homeY);
            }

            bounds[0] = homeX + element.pushX.getFloat();
            bounds[1] = homeY + element.pushY.getFloat();
            if (flag5 || flag6) {
                float[] floats4 = new float[]{f3, f4, bounds[2], bounds[3]};
                OCCUPIED_AREAS.add(floats4);
                if (!data24.stackable()) {
                    UNSTACKABLE_AREAS.add(floats4);
                }
            }
        }
    }

    public static float[] displacedFrom(HudElement hudElement) {
        return CollisionSolver.side((float)hudElement.pushX.owner(), (float)hudElement.pushY.owner()) == 0
            ? null
            : new float[]{hudElement.homeX, hudElement.homeY, hudElement.bounds[2], hudElement.bounds[3]};
    }

    public static void commitLater(HudElement hudElement) {
        commitLater = hudElement;
        commitPending = true;
    }

    public static void commitNow() {
        if (commitPending) {
            commitPending = false;
            MinecraftClient client = MinecraftClient.getInstance();
            float scaledWidth = client.getWindow().getScaledWidth();
            float scaledHeight = client.getWindow().getScaledHeight();

            for (HudElement hudElement : elements()) {
                float[] displacedFrom2 = displacedFrom(hudElement);
                if (displacedFrom2 != null) {
                    float f = hudElement.bounds[0];
                    float f2 = hudElement.bounds[1];
                    anchorAt(hudElement, displacedFrom2[0] + (float)hudElement.pushX.owner(), displacedFrom2[1] + (float)hudElement.pushY.owner(), displacedFrom2[2], displacedFrom2[3], scaledWidth, scaledHeight);
                    hudElement.snapPosition(f, f2);
                    hudElement.clearPush();
                    HudConfig.markDirty();
                }
            }
        }
    }

    private static void renderElement(HudContext hudContext, Placement data, boolean flag3) {
        HudElement hudModule = data.element();
        if (hudContext.preview && editing && ZelestaHud.isGlass() && (hudModule == draggedElement || hudModule == resizing)) {
            flushPendingDraws(hudContext);
        }

        if (hudModule == draggedElement) {
            hudContext.penalizedPathLength.createNewRootLayer();
        }

        try {
            drawElement(hudContext, hudModule, data.alpha(), flag3);
        } catch (RuntimeException exception) {
            hudContext.resetClips();
            HudModules.fail(hudModule, exception);
        }
    }

    private static void flushPendingDraws(HudContext hudContext) {
        HudGlass.flush();
        TintGlassPipeline.flush();
        MirageGlassPipeline.flush();
        GameRendererInvoker gameRenderer = (GameRendererInvoker)hudContext.mc.gameRenderer;
        gameRenderer.zelesta$guiRenderer().render(gameRenderer.zelesta$fogRenderer().getFogBuffer(FogType.NONE));
        SceneSnapshot.markNewFrame();
    }

    private static void drawElement(HudContext hudContext, HudElement hudElement, float f, boolean flag3) {
        float innerWidth = hudElement.innerWidth;
        float contentHeight = hudElement.contentHeight;
        float drawnScaleFactor = hudElement.drawnScaleFactor;
        boolean flag4 = draggedElement != null
            && draggedElement != hudElement
            && dockTarget != hudElement
            && CollisionSolver.overlaps(hudElement.bounds[0], hudElement.bounds[1], hudElement.bounds[2], hudElement.bounds[3], draggedElement.bounds);
        double owner = flag4 ? 1.0 : 0.0;
        hudElement.dim.setOwner(owner);
        if (!flag3) {
            hudElement.dim.snap(owner);
        }

        hudContext.element(hudElement, f * (1.0F - 0.65F * Math.clamp(hudElement.dim.getFloat(), 0.0F, 1.0F)));
        hudContext.penalizedPathLength.getMatrices().pushMatrix();

        try {
            hudContext.penalizedPathLength.getMatrices().translate(hudElement.bounds[0] + innerWidth * drawnScaleFactor / 2.0F, hudElement.bounds[1] + contentHeight * drawnScaleFactor / 2.0F);
            float f2 = Math.clamp(hudElement.lift.getFloat(), 0.0F, 1.0F);
            float f3 = drawnScaleFactor * hudElement.drawnScale * (ZelestaHud.isGlass() ? 1.0F + LIFT_SCALE * f2 : 1.0F);
            hudContext.penalizedPathLength.getMatrices().scale(f3, f3);
            hudContext.penalizedPathLength.getMatrices().translate(-innerWidth / 2.0F, -contentHeight / 2.0F);
            if (f2 > 0.02F && hudElement.background() != HudElement.Background.NONE && !ZelestaHud.isGlass()) {
                Renderer2D.shadow(
                    hudContext.penalizedPathLength,
                    0.0F,
                    3.0F * f2,
                    innerWidth,
                    contentHeight,
                    8.0F,
                    12.0F + 12.0F * f2,
                    (int)(120.0F * f2 * f) << 24
                );
            }

            ZelestaHud.beginGlintScope(hudContext);
            if (hudElement.drawsBackground()) {
                hudContext.background(0.0F, 0.0F, innerWidth, contentHeight, 0.0F);
            }

            if (hudElement.pieceLayout() != null) {
                hudElement.pieceLayout().begin();
            }

            hudElement.render(hudContext, innerWidth, contentHeight);
            if (hudElement.pieceLayout() != null) {
                hudElement.pieceLayout().commit();
            }
        } finally {
            ZelestaHud.endGlintScope(hudContext.penalizedPathLength);
            hudContext.resetClips();
            hudContext.penalizedPathLength.getMatrices().popMatrix();
        }
    }

    public static float[] position(HudElement hudElement, float f, float f2, float f3, float f4) {
        float[] floats = underWatermark(hudElement, f, f2, f3);
        return floats != null ? floats : resolvePosition(hudElement, f, f2, f3, f4, false);
    }

    private static float[] resolvePosition(HudElement hudElement, float f, float f2, float f3, float f4, boolean flag3) {
        if (hudElement.isCustomPosition()) {
            Anchor anchor = hudElement.anchor();
            float f5 = anchor.fx() * f3 + hudElement.x() - anchor.fx() * f;
            float f6 = anchor.fy() * f4 + hudElement.y() - anchor.fy() * f2;
            f5 = Math.clamp(f5, 0.0F, Math.max(0.0F, f3 - f));
            f6 = Math.clamp(f6, 0.0F, Math.max(0.0F, f4 - f2));
            return new float[]{f5, f6};
        } else {
            return defaultPosition(hudElement, f, f2, f3, f4, flag3);
        }
    }

    public static float[] underWatermark(HudElement hudElement, float f, float f2, float f3) {
        if (!(hudElement instanceof LyricsModule lyricsHud && lyricsHud.underWatermark.isOn())) {
            return null;
        } else if (HudModules.byId("watermark") instanceof HudElement hudElement5 && hudElement5.isEnabled() && !(hudElement5.bounds()[2] <= 0.0F)) {
            float[] bounds = hudElement5.bounds();
            float f4 = Math.min(bounds[0] + bounds[2] + 6.0F, Math.max(0.0F, f3 - f));
            return new float[]{f4, bounds[1] + (bounds[3] - f2) / 2.0F};
        } else {
            return null;
        }
    }

    public static float[] autoPosition(HudElement hudElement, float f, float f2, float f3, float f4) {
        return defaultPosition(hudElement, f, f2, f3, f4, false);
    }

    private static float[] defaultPosition(HudElement hudElement, float f, float f2, float f3, float f4, boolean flag3) {
        String text = hudElement.id();
        if (hudElement instanceof CarDashModule) {
            return new float[]{Math.max(0.0F, f3 - f - 8.0F), Math.max(0.0F, f4 - f2 - 8.0F)};
        } else if ("watermark".equals(text)) {
            return new float[]{8.0F, 8.0F};
        } else if ("coordinates".equals(text)) {
            float f5 = 8.0F + stackedHeight("watermark", 40.0F, flag3);
            return new float[]{8.0F, f5};
        } else if ("keybinds".equals(text)) {
            float f6 = 8.0F + stackedHeight("watermark", 40.0F, flag3) + stackedHeight("coordinates", 18.0F, flag3);
            return new float[]{8.0F, f6};
        } else if ("inventory".equals(text)) {
            float f7 = 8.0F
                + stackedHeight("watermark", 40.0F, flag3)
                + stackedHeight("coordinates", 18.0F, flag3)
                + stackedHeight("keybinds", 18.0F, flag3);
            return new float[]{8.0F, f7};
        } else if ("staff".equals(text)) {
            return new float[]{f3 - 8.0F - f, 8.0F};
        } else if ("potions".equals(text)) {
            float f8 = 8.0F + stackedHeight("staff", 18.0F, flag3);
            return new float[]{f3 - 8.0F - f, f8};
        } else if ("speed".equals(text)) {
            float f9 = 8.0F + stackedHeight("staff", 18.0F, flag3) + stackedHeight("potions", 18.0F, flag3);
            return new float[]{f3 - 8.0F - f, f9};
        } else if ("scoreboard".equals(text)) {
            float f10 = 8.0F + stackedHeight("staff", 18.0F, flag3) + stackedHeight("potions", 18.0F, flag3) + stackedHeight("speed", 18.0F, flag3);
            return new float[]{f3 - 8.0F - f, f10};
        } else if ("music".equals(text)) {
            float f11 = 54.0F;
            return new float[]{f3 / 2.0F - f / 2.0F, f11};
        } else if ("notifications".equals(text)) {
            float f12 = 54.0F + stackedHeight("music", 77.0F, flag3);
            return new float[]{f3 / 2.0F - f / 2.0F, f12};
        } else if ("lyrics".equals(text)) {
            float f13 = isModuleEnabled("notifications") ? 32.0F : 0.0F;
            float f14 = 54.0F + stackedHeight("music", 77.0F, flag3) + f13;
            return new float[]{f3 / 2.0F - f / 2.0F, f14};
        } else if ("target_hud".equals(text)) {
            return new float[]{f3 / 2.0F + 16.0F, f4 / 2.0F + 10.0F};
        } else if (!"hotbar".equals(text) && !"armor".equals(text)) {
            return new float[]{8.0F, 8.0F};
        } else {
            boolean isModuleEnabled2 = isModuleEnabled("hotbar");
            float f15 = 266.0F;
            if ("hotbar".equals(text)) {
                return new float[]{f3 / 2.0F - f15 / 2.0F, f4 - 8.0F - f2};
            } else {
                float f16 = isModuleEnabled2 ? f3 / 2.0F + f15 / 2.0F + 6.0F : f3 / 2.0F - 60.5F;
                return new float[]{f16, f4 - 8.0F - 34.0F};
            }
        }
    }

    private static float stackedHeight(String text, float f, boolean flag3) {
        if (HudModules.byId(text) instanceof HudElement hudElement) {
            float f2 = Math.clamp(hudElement.presence.getFloat(), 0.0F, 1.0F);
            if (f2 <= 0.004F) {
                return 0.0F;
            } else {
                float f3 = flag3 && hudElement.restingContentHeight > 0.0F
                    ? hudElement.restingContentHeight * hudElement.drawnScaleFactor
                    : (hudElement.bounds()[3] > 0.0F ? hudElement.bounds()[3] : (hudElement.contentHeight > 0.0F ? hudElement.contentHeight : f));
                return (f3 + 6.0F) * f2;
            }
        } else {
            return 0.0F;
        }
    }

    private static boolean isModuleEnabled(String text) {
        HudModule hudModule = HudModules.byId(text);
        return hudModule != null && hudModule.isEnabled();
    }

    public static void placeAt(HudElement hudElement4, float f, float f2, float f3, float f4, float f5, float f6) {
        anchorAt(hudElement4, f, f2, f3, f4, f5, f6);
        if (editing) {
            hudElement = hudElement4;
        }
    }

    private static void anchorAt(HudElement hudElement, float f, float f2, float f3, float f4, float f5, float f6) {
        Anchor anchor = Anchor.nearest(f + f3 / 2.0F, f2 + f4 / 2.0F, f5, f6);
        float f7 = f + anchor.fx() * f3 - anchor.fx() * f5;
        float f8 = f2 + anchor.fy() * f4 - anchor.fy() * f6;
        hudElement.place(anchor, Math.round(f7 * 2.0F) / 2.0F, Math.round(f8 * 2.0F) / 2.0F);
    }

    public static float[] contentSize(HudElement hudElement) {
        return new float[]{hudElement.innerWidth, hudElement.contentHeight};
    }

    public static void previewDrag(HudElement hudElement, float dragX2, float dragY2) {
        if (draggedElement != hudElement) {
            draggedElement = hudElement;
            hudElement.lift.setOwner(1.0);
        }

        dragX = dragX2;
        dragY = dragY2;
    }

    public static void endDrag() {
        if (draggedElement != null) {
            draggedElement.lift.setOwner(0.0);
            draggedElement = null;
        }

        dockTarget = null;
    }

    public static void setResizing(HudElement resizing2) {
        resizing = resizing2;
    }

    public static void setDockPull(HudElement hudElement, HudElement hudElement5) {
        hudElement.lift.setOwner(hudElement5 != null ? 0.25 : 1.0);
        dockTarget = hudElement5;
    }

    @Environment(EnvType.CLIENT)
    private record StackedPanel(
        float[] bounds,
        float originalY,
        float restingY,
        float restingHeight,
        float smallestBottom,
        float smallestHeight,
        float visualHeight
    ) {
    }

    @Environment(EnvType.CLIENT)
    private record Placement(HudElement element, float alpha, float visualHeight, boolean stackable, boolean tracked) {
    }
}
