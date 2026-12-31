package zelesta.hud.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.HudSettingsModule;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.font.FontWeight;
import zelesta.hud.render.font.Fonts;
import zelesta.hud.render.font.RichText;
import zelesta.hud.render.font.SdfFont;
import zelesta.hud.render.style.CornerRadius;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.Paint;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.inject.DrawContextAccessor;
import zelesta.topka.other.screen.clickgui.GuiGlass;
import zelesta.topka.other.utils.render.MirageGlassPipeline;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;

@Environment(EnvType.CLIENT)
public final class ZelestaHud {
    public static final int M = 8;
    public static final int G = 6;
    public static final int GAP = 2;
    public static final int PAD = 6;
    public static final int SPACING = 6;
    public static final int SPACING_TIGHT = 4;
    public static final int ROW = 20;
    public static final float R = 8.0F;
    public static final float RI = 6.0F;
    private static final float FULL_ROUNDNESS_SIZE = 22.0F;
    public static final float ICON = 12.0F;
    private static final float VANILLA_FONT_SCALE = 0.82215F;
    private static final Pattern TRAILING_NUMBER_PATTERN = Pattern.compile("(?U)(\\d+)\\s*$");
    public static final int TILE = -16777216;
    public static final int CHIP = -16711423;
    public static final int OFF = -7631975;
    public static final int TXT = -1250062;
    public static final int BG = -8026227;
    private static final float GLINT_CORE_WIDTH = 14.0F;
    private static final float GLINT_WIDTH = 52.0F;
    private static final float GLINT_SPEED = 320.0F;
    private static final float GLINT_PAUSE_DISTANCE = 520.0F;
    private static final float DIAGONAL_COMPONENT = 0.70710677F;
    private static final List<Area> QUEUED_GLINTS = new ArrayList<>();
    private static HudContext beginGlintScope;
    private static final Map<String, String[]> SPRITES = new HashMap<>();

    static {
        SPRITES.put("helmet", new String[]{"................", "................", "...dddddddddd...", "..dlllllxxxxxd..", "..dlxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxd....dxxd..", "..dxxd....dxxd..", "..dddd....dddd.."});
        SPRITES.put("chest", new String[]{"................", ".dddd......dddd.", ".dllxd....dxxxd.", ".dlxxddddddxxxd.", ".dxxxxlllxxxxxd.", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dddddddddddd.."});
        SPRITES.put("legs", new String[]{"................", "..dddddddddddd..", "..dlxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "..dxxxd..dxxxd..", "..dxxxd..dxxxd..", "..dxxxd..dxxxd..", "..dxxxd..dxxxd..", "..ddddd..ddddd.."});
        SPRITES.put("boots", new String[]{"................", "................", "..dddd....dddd..", "..dlxd....dxxd..", "..dxxd....dxxd..", "..dxxd....dxxd..", ".ddxxd....dxxdd.", ".dxxxd....dxxxd.", ".dddddd..dddddd."});
        SPRITES.put("sword", new String[]{"............ddd.", "...........dlxd.", "..........dlxxd.", ".........dlxxd..", "........dlxxd...", ".......dlxxd....", "..d...dlxxd.....", "..dd.dlxxd......", "...ddlxxd.......", "....ddxd........", "...hhddd........", "..hhd...........", ".hhd............", "hh.............."});
        SPRITES.put("pickaxe", new String[]{"...dddddddd.....", "..dlxxxxxxxdd...", ".dlxxdddddxxxd..", ".dxd....hkdxxd..", "..d....hk..dxd..", ".......hk...dd..", "......hk........", ".....hk.........", "....hk..........", "...hk...........", "..hk............", "..k............."});
        SPRITES.put("shield", new String[]{"..ssssssssssss..", "..sxxxxxxxxxxs..", "..sxlxxxxxxxds..", "..sxxxxxxxxxds..", "..sxxxxxxxxxds..", "..sxxxxxxxxxds..", "...sxxxxxxxxs...", "....sxxxxxxs....", ".....sxxxxs.....", "......ssss......"});
        SPRITES.put("steak", new String[]{"....kkkkkkk.....", "..kkkrrrrrrkk...", ".kkrreerrrrrrk..", ".krrrerrrrrrrrk.", ".krrrrrrrwwrrk.", ".kkrrrrrrwwrrk..", "..kkrrrrrrrrk...", "...kkkrrrrkkk...", ".....kkkkkk....."});
        SPRITES.put("potion", new String[]{"......oooo......", "......oqqo......", "......oqqo......", ".....oqqqqo.....", "....oqxxxxqo....", "...oqxxlxxxxo...", "...oxxxxxxxxo...", "...oxxxxxxxdo...", "....oxxxxxxdo...", ".....odddddo....", "......oooo......"});
        SPRITES.put("obsidian", new String[]{"..dddddddddddd..", "..dxxxxlxxxxxd..", "..dxlxxxxxxlxd..", "..dxxxxxxxxxxd..", "..dxxxlxxxxxxd..", "..dxxxxxxxlxxd..", "..dxlxxxxxxxxd..", "..dxxxxxlxxxxd..", "..dxxlxxxxxxxd..", "..dxxxxxxxxxxd..", "..dddddddddddd.."});
        SPRITES.put("totem", new String[]{"................", "....dddddddd....", "...dxxxxxxxxd...", "...dxgxxxxgxd...", "...dxxxxxxxxd...", "....dxxddxxd....", ".....dxxxxd.....", "...ddxxxxxxdd...", "..dxxxxxxxxxxd..", "...ddxxxxxxdd...", ".....dxxxxd.....", ".....dxddxd.....", ".....dddddd....."});
        SPRITES.put("apple", new String[]{"........hg......", ".....dddhddd....", "...dlxxxxxxxxd..", "..dlxxxxxxxxxxd.", "..dlxxxxxxxxxxd.", "..dxxxxxxxxxxxd.", "..dxxxxxxxxxxxd.", "...dxxxxxxxxxd..", "....dxxxxxxxd...", ".....dddddddd..."});
        SPRITES.put("pearl", new String[]{"................", "....dddddddd....", "...dxxxxxxxxd...", "..dxxlllxxxxxd..", "..dxllxxxxxxxd..", "..dxlxxxxddxxd..", "..dxxxxxxxxxxd..", "..dxxxxxxxxxxd..", "...dxxxxxxxxd...", "....dddddddd...."});
        SPRITES.put("bolt12", new String[]{".......ddd..", "......dlxxd.", ".....dlxxd..", "....dlxxd...", "...dxxxxxxd.", "..dxxxxxxd..", ".....dxxd...", "....dxxd....", "...dxxd.....", "...dxd......", "...dd......."});
        SPRITES.put("blade12", new String[]{".........ddd", "........dlxd", ".......dlxd.", "......dlxd..", ".....dlxd...", "..d.dxxd....", "..ddxxd.....", "...dxd......", "..hdd.......", ".hhd........", "hhd.........", "hd.........."});
        SPRITES.put("heart12", new String[]{"..ddd..ddd..", ".dxxxdddxxxd", "dxllxxxxxxxd", "dxlxxxxxxxxd", "dxxxxxxxxxxd", ".dxxxxxxxxd.", "..dxxxxxxd..", "...dxxxxd...", "....dxxd....", ".....dd....."});
        SPRITES.put("flame12", new String[]{"......dd....", ".....dxxd.d.", "....dxxxddxd", "...dxxxxxxxd", "...dxxllxxxd", "..dxxxlllxxd", "..dxxlllllxd", "..dxxlllllxd", "..dxxxlllxxd", "...dxxxxxxd.", "....dddddd.."});
        SPRITES.put("shield12", new String[]{".dddddddddd.", ".dllxxxxxxxd", ".dlxxxxxxxxd", ".dxxxxxxxxxd", ".dxxxxxxxxxd", ".dxxxxxxxxxd", "..dxxxxxxxd.", "..dxxxxxxxd.", "...dxxxxxd..", "....dxxxd...", ".....ddd...."});
        SPRITES.put("up12", new String[]{".....dd.....", "....dxxd....", "...dxxxxd...", "..dxxlxxxd..", ".dxxxlxxxxd.", "dddxxlxxxddd", "...dxlxxd...", "...dxlxxd...", "...dxxxxd...", "...dxxxxd...", "...dxxxxd...", "....dddd...."});
        SPRITES.put("pick12", new String[]{"..dddddddd..", ".dxxxxxxxxd.", "dxxlxxxxxxxd", "dxd.dhhd.dxd", "dd..dhhd..dd", "....dhhd....", "....dhhd....", "....dhhd....", "....dhhd....", "....dhhd....", "....dkkd....", "....dddd...."});
        SPRITES.put("eye12", new String[]{"...dddddd...", ".ddxxxxxxdd.", "dxwwwwwwwwxd", "dxwwxxxxwwxd", "dxwwxddxwwxd", "dxwwxxxxwwxd", "dxwwwwwwwwxd", ".ddxxxxxxdd.", "...dddddd..."});
        SPRITES.put("ghost12", new String[]{"...dddddd...", "..dxxxxxxd..", ".dxxxxxxxxd.", ".dxxdxxdxxd.", ".dxxdxxdxxd.", ".dxxxxxxxxd.", ".dxxxxxxxxd.", ".dxxxxxxxxd.", ".dxxxxxxxxd.", ".dxdxxxxdxd.", ".dd.dxxd.dd."});
        SPRITES.put("bubble12", new String[]{"...dddddd...", "..dxxxxxxd..", ".dxllxxxxxxd", "dxlxxxxxxxxd", "dxlxxxxxxxxd", "dxxxxxxxxxxd", "dxxxxxxxxxxd", "dxxxxxxxxxxd", ".dxxxxxxxxd.", "..dxxxxxxd..", "...dddddd..."});
        SPRITES.put("down12", new String[]{"....dddd....", "...dxxxxd...", "...dxxxxd...", "...dxxlxd...", "...dxxlxd...", "...dxxxxd...", "dddxxxxxxddd", ".dxxxxxxxxd.", "..dxxxxxxd..", "...dxxxxd...", "....dxxd....", ".....dd....."});
        SPRITES.put("face", new String[]{"hhhhhhhh", "hhhhhhhh", "hssssssh", "swessews", "ssssssss", "sssmmsss", "ssssssss", "ssssssss"});
    }

    private static final double SPRING_RESPONSE = 0.34;
    private static final double SPRING_DAMPING = 0.9;
    private static final float ICON_ENTER_SCALE = 0.6F;
    private static final float ICON_EXIT_SCALE = 0.6F;
    private static final Map<String, IconSwap> ICON_SWAPS = new HashMap<>();
    public static final int SPLIT = 4;
    public static final float MERGED_TEXT_PAD = 1.0F;
    private static final float ROW_SLIDE_DISTANCE = 8.0F;
    private static final PanelFlow.Metrics PANEL_METRICS = new PanelFlow.Metrics(20.0F, 6.0F, 6.0F, 4.0F);
    private static final float POP_SCALE = 0.05F;
    private static final float HEADER_MIN_GAP = 8.0F;
    private static final float STAGGER_STEP = 0.12F;
    private static final int MAX_STAGGERED_ROWS = 6;
    private static final Map<String, PanelGhosts> PANEL_GHOSTS = new HashMap<>();
    private static float graphCeiling = 10.0F;
    private static float[] meshVertices = new float[64];
    private static final int GRAPH_SEGMENTS = 256;
    private static final float[][] VERTEX_BUFFERS = new float[3][8192];
    private static final int[][] COLOR_BUFFERS = new int[3][4096];
    private static final float[] CURVE_X = new float[257];
    private static final float[] CURVE_Y = new float[257];
    private static final float[] FILL_EDGE_Y = new float[257];
    private static final float[] NORMAL_X = new float[257];
    private static final float[] NORMAL_Y = new float[257];
    private static int bufferIndex = 0;
    private static final float LINE_HALF_WIDTH = 0.55F;
    private static final float LINE_FEATHER_WIDTH = 1.3F;

    public static float glassRadius(float f, float f2) {
        return 8.0F * Math.clamp(Math.min(f, f2) / FULL_ROUNDNESS_SIZE, 0.0F, 1.0F);
    }

    public static int A() {
        return Theme.accent();
    }

    public static int knobColor(float f) {
        return knobColor(f, A());
    }

    public static int knobColor(float f, int i) {
        float f2 = Math.min(i >> 16 & 0xFF, Math.min(i >> 8 & 0xFF, i & 0xFF)) / 255.0F;
        float f3 = Math.clamp((f2 - 0.7F) / 0.15F, 0.0F, 1.0F) * Math.clamp(f, 0.0F, 1.0F);
        return ArgbUtil.lerp(-1, -15395042, f3);
    }

    public static boolean isGlass() {
        return GuiGlass.isGlass();
    }

    public static boolean isMirageGlass() {
        return GuiGlass.isMirageGlass();
    }

    public static boolean isLiquidGlass() {
        HudSettingsModule hud = HudModules.hud();
        return GuiGlass.isTintGlass() || hud != null && hud.style() == HudSettingsModule.Style.LIQUID_GLASS;
    }

    public static boolean isSmokeGlass() {
        return GuiGlass.isSmokeGlass() && !isLiquidGlass();
    }

    public static void requestLiquidGlass(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10
    ) {
        HudGlass.request(f, f2, f3, f4, f5, f6, f7, f8, f9, f10);
    }

    public static void smokeSheen(HudContext hudContext, float f, float f2, float f3, float f4, Corners corners) {
        Paint paint = Paint.linear(90.0F, ArgbUtil.withAlpha(-1, 13), ArgbUtil.withAlpha(-1, 0), 503316480);
        ShapeBatch.fill(hudContext.penalizedPathLength, f, f2, f3, f4, corners, paint, hudContext.getAlpha);
    }

    public static void drawHudGlass(HudContext hudContext, float f, float f2, float f3, float f4, Corners corners) {
        if (hudContext != null && isGlass()) {
            float screenX = hudContext.toScreenX(f);
            float screenY = hudContext.toScreenY(f2);
            float screenW = hudContext.toScreenW(f3);
            float screenH = hudContext.toScreenH(f4);
            float screenH2 = hudContext.toScreenH(1.0F);
            float f5 = corners.topLeft().radius() * screenH2;
            float f6 = corners.topRight().radius() * screenH2;
            float f7 = corners.bottomRight().radius() * screenH2;
            float f8 = corners.bottomLeft().radius() * screenH2;
            if (isLiquidGlass()) {
                requestLiquidGlass(screenX, screenY, screenW, screenH, f5, f6, f7, f8, hudContext.getAlpha, 0.0F);
            } else if (isSmokeGlass()) {
                GuiGlass.requestSmokeGlass(
                    ViewportScale.fromGui(screenX),
                    ViewportScale.fromGui(screenY),
                    ViewportScale.fromGui(screenW),
                    ViewportScale.fromGui(screenH),
                    ViewportScale.fromGui(f5),
                    ViewportScale.fromGui(f6),
                    ViewportScale.fromGui(f7),
                    ViewportScale.fromGui(f8),
                    hudContext.getAlpha
                );
                smokeSheen(hudContext, f, f2, f3, f4, corners);
            } else if (isMirageGlass()) {
                float f9 = Math.max(Math.max(f5, f6), Math.max(f7, f8));
                MirageGlassPipeline.requestPanel(
                    ViewportScale.fromGui(screenX),
                    ViewportScale.fromGui(screenY),
                    ViewportScale.fromGui(screenW),
                    ViewportScale.fromGui(screenH),
                    ViewportScale.fromGui(f9),
                    hudContext.getAlpha
                );
            }
        }
    }

    public static void drawHudGlass(HudContext hudContext, float f, float f2, float f3, float f4, float f5) {
        drawHudGlass(hudContext, f, f2, f3, f4, f5, 0.0F);
    }

    public static void drawHudGlass(HudContext hudContext, float f, float f2, float f3, float f4, float f5, float smoothing) {
        if (hudContext != null && isGlass()) {
            float screenX = hudContext.toScreenX(f);
            float screenY = hudContext.toScreenY(f2);
            float screenW = hudContext.toScreenW(f3);
            float screenH = hudContext.toScreenH(f4);
            float f7 = f5 * (screenH / Math.max(1.0F, f4));
            if (isLiquidGlass()) {
                float screenH2 = hudContext.toScreenH(glassRadius(f3, f4));
                requestLiquidGlass(screenX, screenY, screenW, screenH, screenH2, screenH2, screenH2, screenH2, hudContext.getAlpha, smoothing);
            } else if (isSmokeGlass()) {
                GuiGlass.requestSmokeGlass(
                    ViewportScale.fromGui(screenX),
                    ViewportScale.fromGui(screenY),
                    ViewportScale.fromGui(screenW),
                    ViewportScale.fromGui(screenH),
                    ViewportScale.fromGui(f7),
                    hudContext.getAlpha,
                    smoothing
                );
                smokeSheen(hudContext, f, f2, f3, f4, Corners.round(Math.min(f5, Math.min(f3, f4) / 2.0F)));
            } else if (isMirageGlass()) {
                MirageGlassPipeline.requestPanel(
                    ViewportScale.fromGui(screenX),
                    ViewportScale.fromGui(screenY),
                    ViewportScale.fromGui(screenW),
                    ViewportScale.fromGui(screenH),
                    ViewportScale.fromGui(f7),
                    hudContext.getAlpha
                );
            }
        }
    }

    public static void beginGlintScope(HudContext hudContext) {
        beginGlintScope = hudContext;
        QUEUED_GLINTS.clear();
    }

    public static void endGlintScope(DrawContext context) {
        HudContext hudContext = beginGlintScope;
        beginGlintScope = null;
        if (!QUEUED_GLINTS.isEmpty()) {
            context.createNewRootLayer();
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();

            for (Area area : QUEUED_GLINTS) {
                matrices.set(area.matrix());
                glint(context, hudContext, area.x(), area.y(), area.w(), area.h(), area.corners(), area.alpha());
            }

            matrices.popMatrix();
            QUEUED_GLINTS.clear();
        }
    }

    public static void queueGlint(DrawContext context, HudContext hudContext, float f, float f2, float f3, float f4, Corners corners) {
        queueGlint(context, hudContext, f, f2, f3, f4, corners, hudContext == null ? 1.0F : hudContext.getAlpha);
    }

    public static void queueGlint(
        DrawContext context, HudContext hudContext, float x, float y, float w, float h, Corners corners, float alpha
    ) {
        if (beginGlintScope == null) {
            glint(context, hudContext, x, y, w, h, corners, alpha);
        } else {
            QUEUED_GLINTS.add(new Area(new Matrix3x2f(context.getMatrices()), x, y, w, h, corners, alpha));
        }
    }

    public static void glint(DrawContext context, HudContext hudContext, float f, float f2, float f3, float f4, Corners corners, float f5) {
        if (hudContext != null && !(f3 <= 0.0F) && !(f4 <= 0.0F) && HudModules.hud() != null && HudModules.hud().glint()) {
            Vector2f vector2f = context.getMatrices().transformPosition(f, f2, new Vector2f());
            Vector2f vector2f2 = context.getMatrices().transformPosition(f + f3, f2 + f4, new Vector2f());
            float f6 = Math.min(vector2f.x, vector2f2.x);
            float f7 = Math.min(vector2f.y, vector2f2.y);
            float f8 = Math.abs(vector2f2.x - vector2f.x);
            float f9 = Math.abs(vector2f2.y - vector2f.y);
            float f10 = -context.getScaledWindowHeight() * DIAGONAL_COMPONENT - 52.0F;
            float f11 = (context.getScaledWindowWidth() + context.getScaledWindowHeight()) * DIAGONAL_COMPONENT + 104.0F + GLINT_PAUSE_DISTANCE;
            float f12 = f10 + (float)(Util.getMeasuringTimeMs() * 320.0 / 1000.0 % f11);
            float f13 = (f6 + f8 / 2.0F - f7 - f9 / 2.0F) * DIAGONAL_COMPONENT;
            float f14 = Math.max(1.0F, (f8 + f9) * DIAGONAL_COMPONENT);
            if (!(Math.abs(f12 - f13) > f14 / 2.0F + 52.0F)) {
                int i = ArgbUtil.lerp(-1, A(), 0.3F);
                Paint paint = glintPaint(ArgbUtil.withAlpha(i, 46), f12, f13, f14, 52.0F);
                Paint paint2 = glintPaint(ArgbUtil.withAlpha(-1, 110), f12, f13, f14, 14.0F);
                ShapeBatch.fill(context, f, f2, f3, f4, corners, paint, f5);
                ShapeBatch.fill(context, f, f2, f3, f4, corners, paint2, f5);
                ShapeBatch.border(context, f, f2, f3, f4, corners, 1.0F, paint2, f5);
            }
        }
    }

    private static Paint glintPaint(int i, float f, float f2, float f3, float f4) {
        int i2 = i & 16777215;
        return Paint.linear(-45.0F, i2, i, i2)
            .withStops((f - f4 - f2) / f3 + 0.5F, (f - f2) / f3 + 0.5F, (f + f4 - f2) / f3 + 0.5F);
    }

    private static boolean isTileFill(int i) {
        return i == -16777216 || i == CHIP || i == tileFill() || i == chipFill();
    }

    public static int txtColor() {
        return TXT;
    }

    public static int offColor() {
        return isLiquidGlass() ? -3551269 : OFF;
    }

    public static int tileFill() {
        if (isLiquidGlass()) {
            return 67043070;
        } else if (isSmokeGlass()) {
            return 83820286;
        } else if (isMirageGlass()) {
            return 0;
        } else {
            return isGlass() ? 570951690 : -16777216;
        }
    }

    public static int editorFill() {
        return isGlass() ? 0 : tileFill();
    }

    public static void editorPanel(
        DrawContext context, HudContext hudContext, float f, float f2, float f3, float f4, float f5, float getAlpha
    ) {
        if (isGlass() && !(f3 <= 0.0F) && !(f4 <= 0.0F) && !(getAlpha <= 0.001F)) {
            Vector2f vector2f = context.getMatrices().transformPosition(f, f2, new Vector2f());
            Vector2f vector2f2 = context.getMatrices().transformPosition(f + f3, f2 + f4, new Vector2f());
            float f6 = Math.min(vector2f.x, vector2f2.x);
            float f7 = Math.min(vector2f.y, vector2f2.y);
            float f8 = Math.abs(vector2f2.x - vector2f.x);
            float f9 = Math.abs(vector2f2.y - vector2f.y);
            float f10 = f5 * f9 / f4;
            Corners corners = Corners.round(Math.min(f5, Math.min(f3, f4) / 2.0F));
            float getAlpha2 = hudContext.getAlpha;
            hudContext.getAlpha = getAlpha;
            if (isLiquidGlass()) {
                requestLiquidGlass(f6, f7, f8, f9, f10, f10, f10, f10, getAlpha, 0.0F);
                HudGlass.flush();
                TintGlassPipeline.flush();
            } else if (isSmokeGlass()) {
                GuiGlass.requestSmokeGlass(
                    ViewportScale.fromGui(f6),
                    ViewportScale.fromGui(f7),
                    ViewportScale.fromGui(f8),
                    ViewportScale.fromGui(f9),
                    ViewportScale.fromGui(f10),
                    getAlpha,
                    0.0F
                );
                TintGlassPipeline.flush();
                smokeSheen(hudContext, f, f2, f3, f4, corners);
            } else {
                MirageGlassPipeline.requestPanel(
                    ViewportScale.fromGui(f6),
                    ViewportScale.fromGui(f7),
                    ViewportScale.fromGui(f8),
                    ViewportScale.fromGui(f9),
                    ViewportScale.fromGui(f10),
                    getAlpha
                );
                MirageGlassPipeline.flush();
            }

            hudContext.getAlpha = getAlpha2;
        }
    }

    public static int chipFill() {
        if (isLiquidGlass()) {
            return 67043070;
        } else if (isSmokeGlass()) {
            return 83820286;
        } else {
            return isGlass() ? 672141330 : CHIP;
        }
    }

    public static int slotFill() {
        if (isLiquidGlass()) {
            return 0;
        } else if (isMirageGlass()) {
            return 452984831;
        } else {
            return isGlass() ? 705564176 : 234881023;
        }
    }

    public static int trackFill() {
        return 452984831;
    }

    private ZelestaHud() {
    }

    public static int shade(int i, float f) {
        int i2 = i >> 16 & 0xFF;
        int i3 = i >> 8 & 0xFF;
        int i4 = i & 0xFF;
        int i5 = f < 0.0F ? 0 : 255;
        float f2 = Math.abs(f);
        int i6 = Math.round((i5 - i2) * f2 + i2);
        int i7 = Math.round((i5 - i3) * f2 + i3);
        int i8 = Math.round((i5 - i4) * f2 + i4);
        return 0xFF000000 | Math.clamp((long)i6, 0, 255) << 16 | Math.clamp((long)i7, 0, 255) << 8 | Math.clamp((long)i8, 0, 255);
    }

    private static Map<Character, Integer> spritePalette(String text, int i, int i2) {
        Map<Character, Integer> map = new HashMap<>();
        if ("face".equals(text)) {
            map.put('h', i2);
            map.put('s', i);
            map.put('w', -1);
            map.put('e', -13425894);
            map.put('m', shade(i, -0.25F));
            return map;
        } else {
            map.put('x', i);
            map.put('d', shade(i, -0.5F));
            map.put('l', shade(i, 0.45F));
            map.put('g', i2 != 0 ? i2 : -11542390);
            map.put('h', -7710154);
            map.put('k', -11916774);
            map.put('r', -4700369);
            map.put('e', -2068390);
            map.put('w', -1117962);
            map.put('s', -3552044);
            map.put('o', -13948109);
            map.put('q', -3152914);
            return map;
        }
    }

    public static void spr(DrawContext context, String text, float f, float f2, float f3, float f4, int i, int i2) {
        String[] strings = SPRITES.get(text);
        if (strings != null && strings.length != 0) {
            Map<Character, Integer> map = spritePalette(text, i, i2);
            int maxValue = Integer.MAX_VALUE;
            int i3 = -1;
            int maxValue2 = Integer.MAX_VALUE;
            int i4 = -1;

            for (int j = 0; j < strings.length; j++) {
                String text2 = strings[j];

                for (int k = 0; k < text2.length(); k++) {
                    char c = text2.charAt(k);
                    if (map.containsKey(c)) {
                        if (k < maxValue) {
                            maxValue = k;
                        }

                        if (k > i3) {
                            i3 = k;
                        }

                        if (j < maxValue2) {
                            maxValue2 = j;
                        }

                        if (j > i4) {
                            i4 = j;
                        }
                    }
                }
            }

            if (i3 >= maxValue && i4 >= maxValue2) {
                int i5 = Math.max(1, Math.round(f4));
                int i6 = (i3 - maxValue + 1) * i5;
                int i7 = (i4 - maxValue2 + 1) * i5;
                int i8 = Math.round(f + (f3 - i6) / 2.0F);
                int i9 = Math.round(f2 + (f3 - i7) / 2.0F);

                for (int l = maxValue2; l <= i4; l++) {
                    String text3 = strings[l];
                    int y1 = i9 + (l - maxValue2) * i5;
                    int i10 = -1;
                    int color = 0;

                    for (int m = 0; m < text3.length(); m++) {
                        char c2 = text3.charAt(m);
                        Integer i11 = map.get(c2);
                        if (i11 != null) {
                            if (i10 == -1) {
                                i10 = m;
                                color = i11;
                            } else if (i11 != color) {
                                int x1 = i8 + (i10 - maxValue) * i5;
                                int x2 = i8 + (m - maxValue) * i5;
                                context.fill(x1, y1, x2, y1 + i5, color);
                                i10 = m;
                                color = i11;
                            }
                        } else if (i10 != -1) {
                            int x12 = i8 + (i10 - maxValue) * i5;
                            int x22 = i8 + (m - maxValue) * i5;
                            context.fill(x12, y1, x22, y1 + i5, color);
                            i10 = -1;
                        }
                    }

                    if (i10 != -1) {
                        int x13 = i8 + (i10 - maxValue) * i5;
                        int x23 = i8 + (text3.length() - maxValue) * i5;
                        context.fill(x13, y1, x23, y1 + i5, color);
                    }
                }
            }
        }
    }

    public static void spr(DrawContext context, String text, float f, float f2, float f3, int i, int i2) {
        spr(context, text, f, f2, 16.0F, f3, i, i2);
    }

    public static void rr(DrawContext context, float f, float f2, float f3, float f4, float f5, int i) {
        rr(context, f, f2, f3, f4, f5, i, 1.0F);
    }

    public static void rr(DrawContext context, float f, float f2, float f3, float f4, float f5, int i, float alpha) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && i != 0) {
            boolean isTileFill2 = isTileFill(i);
            boolean flag2 = isLiquidGlass() && isTileFill2;
            if (!flag2) {
                int i2 = Theme.gradient(i) ? Theme.gradientEnd() : i;
                ShapeBatch.fill(context, f, f2, f3, f4, Corners.round(f5), i, i2, i2, i, alpha);
            }

            if (beginGlintScope != null && isTileFill2) {
                queueGlint(context, beginGlintScope, f, f2, f3, f4, Corners.round(flag2 ? glassRadius(f3, f4) : f5), alpha);
            }
        }
    }

    public static void border(DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int i) {
        border(context, f, f2, f3, f4, f5, f6, i, 1.0F);
    }

    public static void border(
        DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int i, float f7
    ) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && i != 0) {
            ShapeBatch.border(context, f, f2, f3, f4, Corners.round(f5), f6, i, f7);
        }
    }

    public static float measureText(HudContext hudContext, String text, float f, boolean flag) {
        if (text != null && !text.isEmpty()) {
            f *= VANILLA_FONT_SCALE;
            if (hudContext == null) {
                hudContext = HudManager.context();
            }

            if (hudContext != null) {
                SdfFont textRenderer = flag
                    ? (hudContext.bold != null ? hudContext.bold : hudContext.semibold)
                    : (hudContext.medium != null ? hudContext.medium : hudContext.regular);
                if (textRenderer != null) {
                    return textRenderer.getWidth(text, f);
                }
            }

            MinecraftClient client = MinecraftClient.getInstance();
            return client.textRenderer != null ? client.textRenderer.getWidth(text) * (f / 9.0F) : text.length() * f * 0.55F;
        } else {
            return 0.0F;
        }
    }

    public static float txt(
        DrawContext context, HudContext hudContext, String text, float f, float f2, float f3, int color, boolean flag, int i
    ) {
        if (text != null && !text.isEmpty()) {
            float f4 = measureText(hudContext, text, f3, flag);
            f3 *= VANILLA_FONT_SCALE;
            float f5 = i == 1 ? f - f4 : (i == 2 ? f - f4 / 2.0F : f);
            if (hudContext == null) {
                hudContext = HudManager.context();
            }

            if (hudContext != null) {
                SdfFont textRenderer = flag
                    ? (hudContext.bold != null ? hudContext.bold : hudContext.semibold)
                    : (hudContext.medium != null ? hudContext.medium : hudContext.regular);
                if (textRenderer != null) {
                    if (i == 2) {
                        f5 = f - textRenderer.visibleCenterX(text, f3);
                    }

                    int textColor = resolveTextColor(color, hudContext.getAlpha);
                    float f6 = textRenderer.centeredBaseline(f2, f3);
                    if (Theme.gradient(color)) {
                        textRenderer.drawGradientAtBaseline(
                            context, text, f5, f6, f3, textColor, ArgbUtil.fade(Theme.gradientEnd(), hudContext.getAlpha)
                        );
                    } else {
                        textRenderer.drawAtBaseline(context, text, f5, f6, f3, textColor);
                    }

                    return f4;
                }
            }

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.textRenderer != null) {
                context.getMatrices().pushMatrix();
                float f7 = f3 / 9.0F;
                float f8 = f2 - client.textRenderer.fontHeight * f7 / 2.0F;
                context.getMatrices().translate(f5, f8);
                context.getMatrices().scale(f7, f7);
                context.drawText(client.textRenderer, text, 0, 0, color, false);
                context.getMatrices().popMatrix();
            }

            return f4;
        } else {
            return 0.0F;
        }
    }

    private static int resolveTextColor(int i, float f) {
        return ArgbUtil.fade(isLiquidGlass() && i == OFF ? offColor() : i, f);
    }

    public static float styledText(DrawContext context, Text text, float f, float f2, float f3, int i) {
        return styled(context, text, f, f2, f3, i, false);
    }

    public static float styledTitle(DrawContext context, Text text, float f, float f2, float f3, int i) {
        return styled(context, text, f, f2, f3, i, true);
    }

    private static float styled(DrawContext context, Text text, float f, float f2, float f3, int i, boolean flag) {
        SdfFont textRenderer = Fonts.get(FontWeight.MEDIUM);
        if (textRenderer == null) {
            return 0.0F;
        } else {
            float f4 = f3 * 0.945F;
            float f5 = textRenderer.centeredBaseline(f2, f4);
            return RichText.draw(
                context,
                textRenderer,
                text,
                f,
                f5,
                f4,
                i,
                1.0F,
                IntUnaryOperator.identity(),
                flag,
                (text2, f6, i2) -> textRenderer.drawAtBaseline(context, text2, f6, f5, f4, i2)
            );
        }
    }

    public static void ring(DrawContext context, HudContext hudContext, float f, float f2, float f3, float f4, float f5, int i) {
        if (hudContext != null) {
            hudContext.ring(f, f2, f3, f4, f5, i, ArgbUtil.withAlpha(i, 55));
        } else {
            float f6 = f3 * 2.0F;
            ShapeBatch.border(context, f - f3, f2 - f3, f6, f6, Corners.round(f3), f4, 536870911, 1.0F);
            if (f5 > 0.01F) {
                ShapeBatch.border(context, f - f3, f2 - f3, f6, f6, Corners.round(f3), f4, i, 1.0F);
            }
        }
    }

    public static void ico(DrawContext context, HudContext hudContext, Icon helper, float f, float f2, float f3) {
        if (helper != null) {
            if (hudContext == null) {
                hudContext = HudManager.context();
            }

            int i = helper.color != 0 ? helper.color : A();
            float f4 = f2 - f3 / 2.0F;
            float alpha = hudContext != null ? hudContext.getAlpha : 1.0F;
            if (helper.background != 0) {
                rr(context, f, f4, f3, f3, helper.boxR > 0.0F ? helper.boxR : 5.0F, helper.background, alpha);
            }

            if (helper.skinTexture != null && hudContext != null) {
                hudContext.face(helper.skinTexture, f, f4, f3, helper.boxR > 0.0F ? helper.boxR : 4.0F);
            } else if (helper.itemStack != null && hudContext != null) {
                hudContext.item(helper.itemStack, f + helper.xOff, f4 + helper.yOff, f3);
            } else if (helper.effect != null && hudContext != null) {
                hudContext.getAction(helper.effect, f, f4, f3);
            } else if ("ring".equals(helper.name)) {
                ring(context, hudContext, f + f3 / 2.0F, f2, Math.round(f3 * 0.4F), f3 * 0.14F, helper.progress, i);
            } else if ("face".equals(helper.name)) {
                spr(context, "face", f, f4, f3 / 8.0F, helper.skin != 0 ? helper.skin : -7710150, helper.hair != 0 ? helper.hair : -14017776);
            } else if (SPRITES.containsKey(helper.name)) {
                spr(context, helper.name, f, f4, f3, 1.0F, i, helper.color2);
            } else if (helper.codepoint != 0 && hudContext != null) {
                float f6 = helper.spriteSize > 0.0F ? helper.spriteSize : f3;
                hudContext.icon(helper.codepoint, f + f3 / 2.0F + helper.xOff, f2 + helper.yOff, f6, i);
            }
        }
    }

    static void forget(String text) {
        String text2 = text + ":";
        ICON_SWAPS.keySet().removeIf(text3 -> text3.startsWith(text2));
        PANEL_GHOSTS.remove(text);
    }

    private static Object iconKeyOf(Icon helper) {
        if (helper.skinTexture != null) {
            return helper.skinTexture;
        } else if (helper.itemStack != null) {
            return helper.itemStack.getItem();
        } else if (helper.effect != null) {
            return helper.effect;
        } else {
            return helper.name != null ? helper.name : helper.codepoint;
        }
    }

    public static void swapIcon(DrawContext context, HudContext hudContext, String text, Icon icon, float f, float f2, float f3) {
        if (text != null && hudContext != null && hudContext.element() != null) {
            String text2 = "icon:" + text;
            IconSwap ifAbsent = ICON_SWAPS.computeIfAbsent(hudContext.element().id() + ":" + text, text3 -> new IconSwap());
            Object iconKeyOf2 = iconKeyOf(icon);
            if (ifAbsent.key != null && !ifAbsent.key.equals(iconKeyOf2)) {
                ifAbsent.icon2 = ifAbsent.icon;
                hudContext.spring(text2, 0.0, 0.34, 0.9).snap(0.0);
            }

            ifAbsent.key = iconKeyOf2;
            ifAbsent.icon = icon;
            float f4 = hudContext.animate(text2, 1.0F, 1.0F, 0.34, 0.9);
            float f5 = Math.clamp(f4 * 1.8F, 0.0F, 1.0F);
            if (ifAbsent.icon2 != null) {
                if (f5 >= 0.999F) {
                    ifAbsent.icon2 = null;
                } else {
                    drawScaledIcon(context, hudContext, ifAbsent.icon2, f, f2, f3, 1.0F - 0.39999998F * f5, (1.0F - f5) * (1.0F - f5));
                }
            }

            float f6 = Math.clamp(f4 * 1.5F, 0.0F, 1.0F);
            drawScaledIcon(context, hudContext, icon, f, f2, f3, 0.6F + 0.39999998F * Math.clamp(f4, 0.0F, 1.0F), f6);
        } else {
            ico(context, hudContext, icon, f, f2, f3);
        }
    }

    private static void drawScaledIcon(
        DrawContext context, HudContext hudContext, Icon helper, float f, float f2, float f3, float f4, float f5
    ) {
        if (Math.abs(f4 - 1.0F) < 0.001F && f5 >= 0.999F) {
            ico(context, hudContext, helper, f, f2, f3);
        } else if (!(f5 <= 0.004F) && !(f4 <= 0.01F)) {
            float getAlpha = hudContext.getAlpha;
            float f6 = f + f3 / 2.0F;
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();

            try {
                hudContext.getAlpha = getAlpha * f5;
                matrices.translate(f6, f2);
                matrices.scale(f4, f4);
                matrices.translate(-f6, -f2);
                ico(context, hudContext, helper, f, f2, f3);
            } finally {
                hudContext.getAlpha = getAlpha;
                matrices.popMatrix();
            }
        }
    }

    public static PieceSize el(DrawContext context, HudContext hudContext, Cell helper) {
        float getHeight = helper.height > 0.0F ? helper.height : 20.0F;
        float f = helper.pad >= 0.0F ? helper.pad : 6.0F;
        float f2 = helper.padL >= 0.0F ? helper.padL : f;
        float f3 = helper.padR >= 0.0F ? helper.padR : f;
        float f4 = helper.fontSize > 0.0F ? helper.fontSize : 15.0F;
        float f5 = helper.secondarySize > 0.0F ? helper.secondarySize : f4;
        float f6 = helper.text != null ? measureText(hudContext, helper.text, f4, helper.bold) : 0.0F;
        float f7 = helper.secondaryText != null ? measureText(hudContext, helper.secondaryText, f5, helper.bold) : 0.0F;
        float f8 = helper.icon != null ? (helper.iconWidth > 0.0F ? helper.iconWidth : 12.0F) : 0.0F;
        float f9 = helper.icon != null && helper.text != null ? (helper.spacing >= 0.0F ? helper.spacing : 6.0F) : 0.0F;
        float f10 = f8 + f9 + f6 + f7;
        float f11 = helper.iconR != null ? (helper.iwR > 0.0F ? helper.iwR : 12.0F) : 0.0F;
        float getWidth = helper.width > 0.0F ? helper.width : f2 + f10 + (f11 > 0.0F ? (helper.gapR > 0.0F ? helper.gapR : 10.0F) + f11 : 0.0F) + f3;
        if (helper.minW > 0.0F) {
            getWidth = Math.max(getWidth, helper.minW);
        }

        if (context == null) {
            return new PieceSize(getWidth, getHeight);
        } else {
            float f12 = helper.y + getHeight / 2.0F;
            float getAlpha = hudContext != null ? hudContext.getAlpha : 1.0F;
            float alpha = getAlpha * helper.fillAlpha;
            if (helper.fill != 0 && alpha > 0.004F) {
                float f13 = helper.radius > 0.0F ? helper.radius : 8.0F;
                boolean flag = isGlass()
                    && (helper.fill == -16777216 || helper.fill == CHIP || helper.fill == tileFill() || helper.fill == chipFill());
                int fill = helper.fill;
                if (flag) {
                    if (hudContext != null) {
                        hudContext.getAlpha = alpha;
                        drawHudGlass(hudContext, helper.x, helper.y, getWidth, getHeight, f13);
                        hudContext.getAlpha = getAlpha;
                    }

                    if (fill == -16777216) {
                        fill = tileFill();
                    } else if (fill == CHIP) {
                        fill = chipFill();
                    }
                }

                rr(context, helper.x, helper.y, getWidth, getHeight, f13, fill, alpha);
            }

            if (helper.progress >= 0.0F) {
                float f14 = 4.0F;
                float f15 = helper.x + f2;
                float f16 = Math.max(2.0F, getWidth - f2 - f3);
                float f17 = f12 - f14 / 2.0F;
                rr(context, f15, f17, f16, f14, f14 / 2.0F, trackFill(), getAlpha);
                float f18 = f16 * Math.clamp(helper.progress, 0.0F, 1.0F);
                if (f18 > 0.5F) {
                    rr(
                        context,
                        f15,
                        f17,
                        Math.max(f18, f14),
                        f14,
                        f14 / 2.0F,
                        helper.progressColor != 0 ? helper.progressColor : A(),
                        getAlpha
                    );
                }
            }

            float snapTextX = helper.align == 2
                ? helper.x + getWidth / 2.0F - f10 / 2.0F
                : (helper.align == 1 ? helper.x + getWidth - f3 - f10 : helper.x + f2);
            if (helper.icon != null) {
                swapIcon(context, hudContext, helper.iconKey, helper.icon, snapTextX, f12, f8);
                snapTextX += f8 + f9;
            }

            if (helper.text != null) {
                if (helper.snapTextX && hudContext != null) {
                    snapTextX = hudContext.snapTextX(snapTextX);
                }

                int color = helper.color != 0 ? helper.color : txtColor();
                int color2 = helper.color2 != 0 ? helper.color2 : offColor();
                SdfFont textRenderer = hudContext == null ? null : (helper.bold ? hudContext.bold : hudContext.medium);
                if (helper.secondaryText != null && !helper.secondaryText.isEmpty() && textRenderer != null) {
                    float f20 = f4 * VANILLA_FONT_SCALE;
                    float f21 = f5 * VANILLA_FONT_SCALE;
                    float f22 = textRenderer.centeredBaseline(f12, Math.max(f20, f21));
                    textRenderer.drawAtBaseline(context, helper.text, snapTextX, f22, f20, resolveTextColor(color, getAlpha));
                    textRenderer.drawAtBaseline(context, helper.secondaryText, snapTextX + f6, f22, f21, resolveTextColor(color2, getAlpha));
                } else if (helper.align == 2 && helper.icon == null && helper.iconR == null && helper.secondaryText == null) {
                    txt(context, hudContext, helper.text, helper.x + getWidth / 2.0F, f12, f4, color, helper.bold, 2);
                } else {
                    txt(context, hudContext, helper.text, snapTextX, f12, f4, color, helper.bold, 0);
                    if (helper.secondaryText != null) {
                        txt(context, hudContext, helper.secondaryText, snapTextX + f6, f12, f5, color2, helper.bold, 0);
                    }
                }
            }

            if (helper.iconR != null) {
                swapIcon(
                    context, hudContext, helper.iconKey == null ? null : helper.iconKey + ">", helper.iconR, helper.x + getWidth - f3 - f11, f12, f11
                );
            }

            return new PieceSize(getWidth, getHeight);
        }
    }

    public static void missing(HudContext hudContext, PieceLayout pieceLayout, float f, float f2, float f3, float f4) {
        PieceLayout.Missing missing = pieceLayout == null ? PieceLayout.Missing.BAR : pieceLayout.missing();
        DrawContext penalizedPathLength = hudContext.penalizedPathLength;
        float f5 = f + f3 / 2.0F;
        float f6 = f2 + f4 / 2.0F;
        int offColor2 = offColor();
        float getAlpha = hudContext.getAlpha;
        switch (missing) {
            case BAR:
                rr(penalizedPathLength, f5 - 5.0F, f6 - 1.0F, 10.0F, 2.0F, 1.0F, offColor2, getAlpha);
                break;
            case DASH:
                rr(penalizedPathLength, f5 - 2.5F, f6 - 1.0F, 5.0F, 2.0F, 1.0F, offColor2, getAlpha);
                break;
            case CROSS:
                drawRotatedBar(penalizedPathLength, f5, f6, 45.0F, 2.0F, 10.0F, offColor2, getAlpha);
                drawRotatedBar(penalizedPathLength, f5, f6, -45.0F, 2.0F, 10.0F, offColor2, getAlpha);
                break;
            case DOT:
                rr(penalizedPathLength, f5 - 2.0F, f6 - 2.0F, 4.0F, 4.0F, 2.0F, offColor2, getAlpha);
        }
    }

    public static void separator(DrawContext context, HudContext hudContext, PieceLayout.Separator separator, float f, float f2) {
        int offColor2 = offColor();
        float getAlpha = hudContext.getAlpha;
        switch (separator) {
            case LINE:
                rr(context, f - 0.25F, f2 - 5.5F, 0.5F, 11.0F, 0.0F, 587202559, getAlpha);
                break;
            case DOT:
                rr(context, f - 1.25F, f2 - 1.25F, 2.5F, 2.5F, 1.25F, offColor2, getAlpha);
                break;
            case BULLET:
                rr(context, f - 2.25F, f2 - 2.25F, 4.5F, 4.5F, 2.25F, offColor2, getAlpha);
                break;
            case PIPE:
                rr(context, f - 0.75F, f2 - 5.5F, 1.5F, 11.0F, 0.75F, offColor2, getAlpha);
                break;
            case SLASH:
                drawRotatedBar(context, f, f2, 18.0F, 1.5F, 12.0F, offColor2, getAlpha);
                break;
            case DASH:
                rr(context, f - 3.0F, f2 - 0.75F, 6.0F, 1.5F, 0.75F, offColor2, getAlpha);
        }
    }

    private static void drawRotatedBar(DrawContext context, float f, float f2, float f3, float f4, float f5, int i, float alpha) {
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(f, f2);
        context.getMatrices().rotate((float)Math.toRadians(f3));
        rr(context, -f4 / 2.0F, -f5 / 2.0F, f4, f5, Math.min(f4, f5) / 2.0F, i, alpha);
        context.getMatrices().popMatrix();
    }

    private static float animateValue(HudContext hudContext, String text, float f) {
        return hudContext == null ? f : hudContext.animate(text, f, 0.34, 0.9);
    }

    private static float animateToggle(HudContext hudContext, String text, boolean flag) {
        float f = flag ? 1.0F : 0.0F;
        return hudContext == null ? f : Math.clamp(hudContext.animate(text, f, 0.34, 0.9), 0.0F, 1.0F);
    }

    public static PieceSize panel(
        DrawContext context, HudContext hudContext, float f, float f2, String text, int i, List<List<Cell>> helper5s, float f3
    ) {
        return panel(context, hudContext, f, f2, text, i, helper5s, null, f3, null);
    }

    public static PieceSize panel(
        DrawContext context,
        HudContext hudContext,
        float f,
        float f2,
        String text,
        int i,
        List<List<Cell>> helper5s,
        float f3,
        PieceLayout pieceLayout
    ) {
        return panel(context, hudContext, f, f2, text, i, helper5s, null, f3, pieceLayout);
    }

    public static PieceSize panel(
        DrawContext context,
        HudContext hudContext,
        float f,
        float f2,
        String text,
        int codepoint,
        List<List<Cell>> helper5s,
        List<String> rows,
        float f3,
        PieceLayout pieceLayout
    ) {
        float fontSize = 16.0F;
        boolean flag = pieceLayout != null && pieceLayout.merged();
        boolean flag2 = pieceLayout != null && pieceLayout.rowMerged();
        boolean flag3 = flag || pieceLayout != null && pieceLayout.headerMerged();
        boolean flag4 = pieceLayout != null && pieceLayout.headerHidden();
        boolean flag5 = pieceLayout != null && pieceLayout.headerBottom();
        boolean flag6 = pieceLayout != null && pieceLayout.iconRight();
        boolean flag7 = flag && flag2;
        PieceLayout.Separator separator2 = pieceLayout != null ? pieceLayout.separator() : PieceLayout.Separator.NONE;
        float f4 = separator2 == PieceLayout.Separator.NONE ? 0.0F : 6.0F;
        float f5 = f4 > 0.0F ? f4 + 6.0F : 2.0F;
        int i2 = helper5s.size();
        int i3 = 0;

        for (List<Cell> helper5s2 : helper5s) {
            i3 = Math.max(i3, helper5s2.size() - 1);
        }

        if (pieceLayout != null) {
            pieceLayout.gaps(i3);
        }

        boolean[] flags = new boolean[i3];
        float[] floats = new float[i3];

        for (int j = 0; j < i3; j++) {
            flags[j] = pieceLayout != null && pieceLayout.gapJoined(j);
            floats[j] = flags[j] ? f5 : 4.0F;
        }

        float[][] floats2 = new float[i2][];
        float[] floats3 = new float[i2];

        for (int k = 0; k < i2; k++) {
            List<Cell> helper5s3 = (List)helper5s.get(k);
            floats2[k] = new float[helper5s3.size()];

            for (int l = 0; l < helper5s3.size(); l++) {
                floats2[k][l] = el(null, hudContext, helper5s3.get(l)).getWidth();
                floats3[k] += floats2[k][l];
            }

            for (int m = 0; m < helper5s3.size() - 1 && m < i3; m++) {
                floats3[k] += floats[m];
            }
        }

        if (pieceLayout != null && rows != null) {
            pieceLayout.rows(rows);
        }

        PanelFlow pieceFlow = PanelFlow.of(
            PANEL_METRICS, f, f2, floats3, measureText(hudContext, text, fontSize, true), f3, flag2, flag7, flag3, flag4, flag5, flag6, f4
        );
        if (!flag2) {
            for (int n = 0; n < i2; n++) {
                float f6 = pieceFlow.totalW - floats3[n];
                List<Cell> helper5s4 = (List)helper5s.get(n);

                for (int j2 = 0; j2 < helper5s4.size() && f6 > 0.01F && !helper5s4.get(j2).fit; j2++) {
                    if (helper5s4.get(j2).text != null) {
                        floats2[n][j2] += f6;
                        helper5s4.get(j2).width = floats2[n][j2];
                        floats3[n] += f6;
                        break;
                    }
                }
            }
        }

        if (context == null) {
            return new PieceSize(pieceFlow.totalW, pieceFlow.totalH);
        } else {
            boolean liquidGlass = isLiquidGlass();
            int lastMergeState = (flag ? 1 : 0) | (flag2 ? 2 : 0) | (flag3 ? 4 : 0);
            if (pieceLayout != null && pieceLayout.lastMergeState != lastMergeState) {
                if (pieceLayout.lastMergeState != -1 && hudContext != null && hudContext.element() != null) {
                    hudContext.element().kick(Integer.bitCount(lastMergeState) > Integer.bitCount(pieceLayout.lastMergeState) ? -9.0 : 9.0);
                }

                pieceLayout.lastMergeState = lastMergeState;
            }

            float[] floats4 = new float[i3];
            float[] floats5 = new float[i3];

            for (int i4 = 0; i4 < i3; i4++) {
                floats4[i4] = animateValue(hudContext, "pc:join" + i4, floats[i4]);
                floats5[i4] = animateToggle(hudContext, "pc:gap" + i4, flags[i4]);
            }

            float w = animateValue(hudContext, "pc:w", pieceFlow.totalW);
            float getAlpha = hudContext != null ? hudContext.getAlpha : 1.0F;
            float y = animateValue(hudContext, "pc:headerY", pieceFlow.headerY);
            float f7 = animateValue(hudContext, "pc:rowsY", pieceFlow.rowsY);
            float f8 = animateToggle(hudContext, "pc:block", flag7);
            float f9 = animateToggle(hudContext, "pc:headerBlock", flag3);
            float f10 = animateToggle(hudContext, "pc:cells", flag2);
            float f11 = animateValue(hudContext, "pc:h", pieceFlow.totalH);
            float f12 = 20.0F + animateValue(hudContext, "pc:rowGap", pieceFlow.rowGap);
            float f13 = i2 > 0 ? (i2 - 1) * f12 + 20.0F : 0.0F;
            float gapProximity2 = gapProximity(f12 - 20.0F);
            float f15 = !flag4 && i2 != 0 ? gapProximity(flag5 ? y - (f7 + f13) : f7 - (y + 20.0F)) : 0.0F;
            if (!liquidGlass) {
                if (f8 > 0.01F) {
                    drawTileBackdrop(context, hudContext, f, flag4 ? f7 : Math.min(y, f7), w, f11, getAlpha * f8);
                }

                if (!flag4 && f9 * (1.0F - f8) > 0.01F) {
                    drawTileBackdrop(context, hudContext, f, y, w, 20.0F, getAlpha * f9 * (1.0F - f8));
                }
            }

            if (f8 > 0.01F && !flag4 && i2 > 0 && (isSmokeGlass() || isLiquidGlass())) {
                float f16 = flag5 ? f7 + f13 : y + 20.0F;
                rr(context, f + 6.0F, f16, w - 12.0F, 0.5F, 0.0F, isLiquidGlass() ? 1157627903 : 419430399, getAlpha * f8);
            }

            if (!flag4) {
                float x = animateValue(hudContext, "pc:iconX", pieceFlow.iconX);
                float x2 = animateValue(hudContext, "pc:titleX", pieceFlow.titleX);
                float fillAlpha = liquidGlass ? 0.0F : 1.0F - f9;
                float width = animateValue(hudContext, "pc:titleW", pieceFlow.titleW);
                if (liquidGlass && hudContext != null) {
                    float gapProximity3 = gapProximity(flag6 ? x - (x2 + width) : x2 - (x + 20.0F));
                    float f18 = flag5 ? f15 : 0.0F;
                    float f19 = flag5 ? 0.0F : f15;
                    float f20 = glassRadius(20.0F, 20.0F);
                    float f21 = flag6 ? gapProximity3 : 0.0F;
                    float f22 = flag6 ? 0.0F : gapProximity3;
                    drawHudGlass(hudContext, x, y, 20.0F, 20.0F, fusedCorners(f20, f21, f22, f18, f19));
                    drawHudGlass(hudContext, x2, y, width, 20.0F, fusedCorners(f20, f22, f21, f18, f19));
                }

                Cell helper5 = new Cell();
                helper5.x = x;
                helper5.y = y;
                helper5.width = 20.0F;
                helper5.height = 20.0F;
                helper5.align = 2;
                helper5.fill = -16777216;
                helper5.fillAlpha = fillAlpha;
                helper5.pad = 0.0F;
                helper5.icon = Icon.lucide(codepoint, 12.0F, A());
                helper5.iconWidth = 12.0F;
                helper5.iconKey = "pc:hi";
                el(context, hudContext, helper5);
                Cell helper52 = new Cell();
                helper52.x = x2;
                helper52.y = y;
                helper52.width = width;
                helper52.height = 20.0F;
                helper52.text = text;
                helper52.fontSize = fontSize;
                helper52.bold = true;
                helper52.fill = -16777216;
                helper52.fillAlpha = fillAlpha;
                helper52.padL = animateValue(hudContext, "pc:titleSide", flag3 ? (flag6 ? 5.0F : 3.0F) : 6.0F);
                helper52.padR = flag3 ? 6.0F : 6.0F;
                el(context, hudContext, helper52);
                if (pieceLayout != null) {
                    pieceLayout.piece(hudContext, "icon", x, y, 20.0F, 20.0F);
                    pieceLayout.piece(hudContext, "title", x2, y, pieceFlow.titleW, 20.0F);
                    if (pieceLayout.hasHeaderMerge()) {
                        float f23 = flag6 ? x2 + pieceFlow.titleW : x + 20.0F;
                        float f24 = Math.max(pieceFlow.headerGap, 8.0F);
                        pieceLayout.piece(hudContext, "sep:header", f23 + pieceFlow.headerGap / 2.0F - f24 / 2.0F, y, f24, 20.0F);
                    }
                }
            }

            if (pieceLayout != null && pieceLayout.hasHeaderMerge() && flag2 && !flag4 && i2 > 0) {
                float f25 = flag5 ? f7 + f13 : y + 20.0F;
                float f26 = flag5 ? y - f25 : f7 - f25;
                float f27 = Math.max(f26, 8.0F);
                pieceLayout.piece(hudContext, "sep:block", f + w / 4.0F, f25 + f26 / 2.0F - f27 / 2.0F, w / 2.0F, f27);
            }

            String text2 = pieceLayout != null && HudManager.editing() ? pieceLayout.liftedRow : null;
            PanelGhosts helper = rows != null && hudContext != null && hudContext.element() != null
                ? PANEL_GHOSTS.computeIfAbsent(hudContext.element().id(), text3 -> new PanelGhosts())
                : null;
            List<Cell> helper5s5 = new ArrayList<>();
            boolean flag8 = hudContext != null && hudContext.element() != null && hudContext.element().presence.getFloat() < 0.98F;

            for (int i5 = 0; i5 < 2; i5++) {
                for (int j3 = 0; j3 < i2; j3++) {
                    List<Cell> helper5s6 = (List)helper5s.get(j3);
                    int i6 = helper5s6.size();
                    String text4 = rows != null && j3 < rows.size() ? rows.get(j3) : String.valueOf(j3);
                    float f28 = animateToggle(hudContext, "pc:lift" + text4, ("row" + text4).equals(text2));
                    if (i5 == 1 == f28 > 0.02F) {
                        float f29 = f7 + j3 * f12;
                        float f30 = liquidGlass
                            ? f7 + animateValue(hudContext, "pc:rowIndex" + text4, j3) * f12
                            : animateValue(hudContext, "pc:rowY" + text4, f29);
                        float f31 = flag8 ? -0.12F * Math.min(j3, 6) : 0.0F;
                        float f32 = hudContext == null ? 1.0F : hudContext.animate("pc:in" + text4, f31, 1.0F, 0.34, 0.9);
                        float f33 = Math.clamp(f32, 0.0F, 1.0F);
                        f33 *= 2.0F - f33;
                        if (hudContext != null) {
                            hudContext.getAlpha = getAlpha * f33;
                        }

                        float f34 = hudContext != null && hudContext.element() != null
                            ? slideDirection(hudContext) * 8.0F * (1.0F - f33) * (1.0F - gapProximity2)
                            : 0.0F;
                        boolean flag9 = Math.abs(f34) > 0.01F;
                        if (flag9) {
                            context.getMatrices().pushMatrix();
                            context.getMatrices().translate(f34, 0.0F);
                        }

                        boolean flag10 = liquidGlass && f28 > 0.02F;
                        if (flag10) {
                            float f35 = 1.0F + 0.05F * Math.clamp(f28, 0.0F, 1.0F);
                            context.getMatrices().pushMatrix();
                            context.getMatrices().translate(f + w / 2.0F, f30 + 10.0F);
                            context.getMatrices().scale(f35, f35);
                            context.getMatrices().translate(-(f + w / 2.0F), -(f30 + 10.0F));
                        }

                        float f36 = j3 > 0 ? gapProximity2 : (flag5 ? 0.0F : f15);
                        float f37 = j3 < i2 - 1 ? gapProximity2 : (flag5 ? f15 : 0.0F);
                        ArrayList<Pane> data3s = helper != null && liquidGlass ? new ArrayList() : null;
                        float block = liquidGlass ? 0.0F : Math.max(f10 * (1.0F - f8), f28 * f10);
                        if (block > 0.01F) {
                            drawTileBackdrop(context, hudContext, f, f30, w, 20.0F, getAlpha * f33 * block);
                        }

                        int[] ints = columnOrder(pieceLayout, i6);
                        float[] floats6 = new float[i6];
                        float[] floats7 = new float[i6];
                        float f38 = f;

                        for (int k2 = 0; k2 < i6; k2++) {
                            int i7 = ints[k2];
                            boolean flag11 = helper5s6.get(i7).pinRight && flag2 && i6 > 1 && k2 == i6 - 1;
                            floats6[k2] = flag11 ? f + pieceFlow.totalW - floats2[j3][i7] : f38;
                            floats7[k2] = animateValue(hudContext, "pc:r" + text4 + "c" + i7, floats6[k2]);
                            if (k2 < i6 - 1) {
                                int i8 = Math.min(k2, i3 - 1);
                                f38 += floats2[j3][i7] + floats[i8];
                            } else {
                                f38 += floats2[j3][i7];
                            }
                        }

                        float f39 = liquidGlass ? 1.0F : 1.0F - f10;
                        float getAlpha2 = getAlpha * f33 * f39;
                        if (!liquidGlass && getAlpha2 > 0.01F && i6 > 1) {
                            int i9 = 0;
                            float f40 = 0.0F;

                            for (int k3 = 0; k3 < i6; k3++) {
                                float f41 = k3 < i6 - 1 ? floats5[Math.min(k3, i3 - 1)] : 0.0F;
                                if (f41 > 0.01F) {
                                    f40 = Math.max(f40, f41);
                                } else {
                                    if (k3 > i9) {
                                        int i10 = ints[k3];
                                        drawTileBackdrop(
                                            context,
                                            hudContext,
                                            floats7[i9],
                                            f30,
                                            floats7[k3] + floats2[j3][i10] - floats7[i9],
                                            20.0F,
                                            getAlpha2 * f40
                                        );
                                    }

                                    i9 = k3 + 1;
                                    f40 = 0.0F;
                                }
                            }
                        }

                        for (int k4 = 0; k4 < i6; k4++) {
                            int i11 = ints[k4];
                            Cell helper53 = helper5s6.get(i11);
                            float f42 = k4 > 0 ? floats5[Math.min(k4 - 1, i3 - 1)] : 0.0F;
                            float f43 = k4 < i6 - 1 ? floats5[Math.min(k4, i3 - 1)] : 0.0F;
                            if (liquidGlass) {
                                f42 = k4 > 0 ? Math.max(f42, f10) : 0.0F;
                                f43 = k4 < i6 - 1 ? Math.max(f43, f10) : 0.0F;
                            }

                            helper53.x = floats7[k4];
                            helper53.y = f30;
                            helper53.height = 20.0F;
                            if (helper53.iconKey == null) {
                                helper53.iconKey = "pc:ic" + text4 + ":" + i11;
                            }

                            if (liquidGlass && hudContext != null && isTileFill(helper53.fill)) {
                                float f44 = k4 > 0
                                    ? Math.max(0.0F, floats7[k4] - floats7[k4 - 1] - floats2[j3][ints[k4 - 1]] + 3.0F)
                                        * 0.5F
                                        * f42
                                    : Math.max(0.0F, floats7[k4] - f) * f10;
                                float f45 = k4 + 1 < i6
                                    ? Math.max(0.0F, floats7[k4 + 1] - floats7[k4] - floats2[j3][i11] + 3.0F) * 0.5F * f43
                                    : Math.max(0.0F, f + w - floats7[k4] - floats2[j3][i11]) * f10;
                                Corners corners = fusedCorners(glassRadius(floats2[j3][i11], 20.0F), f42, f43, f36, f37);
                                float x3 = helper53.x - f44;
                                float w3 = floats2[j3][i11] + f44 + f45;
                                float getAlpha3 = hudContext.getAlpha;
                                hudContext.getAlpha = getAlpha2;
                                drawHudGlass(hudContext, x3, helper53.y, w3, 20.0F, corners);
                                if (getAlpha2 > 0.004F) {
                                    queueGlint(context, hudContext, x3, helper53.y, w3, 20.0F, corners);
                                }

                                hudContext.getAlpha = getAlpha3;
                                helper53.fillAlpha = 0.0F;
                                if (data3s != null) {
                                    data3s.add(new Pane(x3, w3, corners));
                                }
                            } else {
                                helper53.fillAlpha = f39 * (1.0F - Math.max(f42, f43));
                            }

                            el(context, hudContext, helper53);
                            if (helper != null) {
                                Cell helper54 = helper53.copy();
                                helper54.width = floats2[j3][i11];
                                helper54.iconKey = null;
                                helper5s5.add(helper54);
                            }

                            if (pieceLayout != null) {
                                pieceLayout.piece(hudContext, "col" + i11, floats6[k4], f29, floats2[j3][i11], 20.0F);
                            }

                            if (k4 < i6 - 1) {
                                int i12 = Math.min(k4, i3 - 1);
                                int i13 = ints[k4 + 1];
                                boolean flag12 = helper5s6.get(i13).pinRight && flag2 && k4 == i6 - 2;
                                float f46 = flag12
                                    ? floats6[k4 + 1] - floats[i12] / 2.0F
                                    : floats6[k4] + floats2[j3][i11] + floats[i12] / 2.0F;
                                float f47 = flag12
                                    ? floats7[k4 + 1] - floats4[i12] / 2.0F
                                    : floats7[k4] + floats2[j3][i11] + floats4[i12] / 2.0F;
                                if (floats5[i12] > 0.01F && hudContext != null) {
                                    float getAlpha4 = hudContext.getAlpha;
                                    hudContext.getAlpha = getAlpha4 * floats5[i12];
                                    separator(context, hudContext, separator2, f47, f30 + 10.0F);
                                    hudContext.getAlpha = getAlpha4;
                                }

                                if (pieceLayout != null && pieceLayout.hasMerge()) {
                                    pieceLayout.piece(hudContext, "sep:row" + i12, f46 - 4.0F, f29, 8.0F, 20.0F);
                                }
                            }
                        }

                        if (pieceLayout != null && rows != null && j3 < rows.size()) {
                            pieceLayout.piece(hudContext, "row" + text4, f, f29, pieceFlow.totalW, 20.0F);
                        }

                        if (flag10) {
                            context.getMatrices().popMatrix();
                        }

                        if (flag9) {
                            context.getMatrices().popMatrix();
                        }

                        if (helper != null) {
                            helper.put(
                                text4,
                                new RowSnapshot(
                                    List.copyOf(helper5s5), (List<Pane>)(data3s == null ? List.of() : data3s), f30, w, block
                                )
                            );
                            helper5s5.clear();
                        }

                        if (hudContext != null) {
                            hudContext.getAlpha = getAlpha;
                        }
                    }
                }
            }

            if (helper != null) {
                drawFadingRows(context, hudContext, helper, f, getAlpha);
            }

            return new PieceSize(pieceFlow.totalW, pieceFlow.totalH);
        }
    }

    private static float gapProximity(float f) {
        return 1.0F - Math.clamp(f / 4.0F, 0.0F, 1.0F);
    }

    private static float slideDirection(HudContext hudContext) {
        return hudContext.alignRight() ? 1.0F : (hudContext.alignCenter() ? 0.0F : -1.0F);
    }

    private static Corners fusedCorners(float f, float f2, float f3, float f4, float f5) {
        return new Corners(
            CornerRadius.round(f * (1.0F - f2) * (1.0F - f4)),
            CornerRadius.round(f * (1.0F - f3) * (1.0F - f4)),
            CornerRadius.round(f * (1.0F - f3) * (1.0F - f5)),
            CornerRadius.round(f * (1.0F - f2) * (1.0F - f5))
        );
    }

    private static void drawFadingRows(DrawContext context, HudContext hudContext, PanelGhosts helper, float f, float getAlpha) {
        helper.advanceFrame();
        if (!helper.fadingRows.isEmpty()) {
            Matrix3x2fStack matrices = context.getMatrices();
            Iterator<Entry<String, RowSnapshot>> iterator = helper.fadingRows.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry<String, RowSnapshot> entry = (Entry)iterator.next();
                float f2 = Math.clamp(hudContext.animate("pc:out" + entry.getKey(), 1.0F, 0.0F, 0.28, 1.0), 0.0F, 1.0F);
                if (f2 <= 0.01F) {
                    iterator.remove();
                } else {
                    RowSnapshot data = entry.getValue();
                    float getAlpha2 = getAlpha * f2 * f2;
                    matrices.pushMatrix();

                    try {
                        matrices.translate(slideDirection(hudContext) * 8.0F * (1.0F - f2), 0.0F);
                        if (data.block() > 0.01F) {
                            drawTileBackdrop(context, hudContext, f, data.y(), data.w(), 20.0F, getAlpha2 * data.block());
                        }

                        hudContext.getAlpha = getAlpha2;

                        for (Pane pane : data.panes()) {
                            drawHudGlass(hudContext, pane.x(), data.y(), pane.w(), 20.0F, pane.corners());
                        }

                        for (Cell cell : data.cells()) {
                            el(context, hudContext, cell);
                        }
                    } finally {
                        hudContext.getAlpha = getAlpha;
                        matrices.popMatrix();
                    }
                }
            }
        }
    }

    private static int[] columnOrder(PieceLayout pieceLayout, int i) {
        if (pieceLayout != null) {
            return pieceLayout.columns(i);
        } else {
            int[] ints = new int[i];
            for (int i2 = 0; i2 < i; i2++) {
                ints[i2] = i2;
            }

            return ints;
        }
    }

    public static Cell iconCell(Icon icon) {
        Cell helper = new Cell();
        helper.fill = chipFill();
        helper.width = 20.0F;
        helper.align = 2;
        helper.pad = 0.0F;
        helper.icon = icon;
        helper.iconWidth = icon.effect != null ? 16.0F : (icon.itemStack != null ? 14.0F : 13.0F);
        if (icon.skinTexture != null) {
            helper.iconWidth = 12.0F;
            icon.boxR = 3.0F;
        }

        helper.pinRight = true;
        return helper;
    }

    public static String clip(String text, int i) {
        if (text.length() <= i) {
            return text;
        } else {
            String text2 = text.substring(0, i);
            int i2 = text2.lastIndexOf(32);
            return (i2 >= i / 2 ? text2.substring(0, i2) : text2.trim()) + "...";
        }
    }

    public static String clipRowName(String text) {
        int i = 0;
        int i2 = 0;
        int i3 = 0;

        while (i3 < text.length()) {
            int i4 = text.codePointAt(i3);
            i3 += Character.charCount(i4);
            if (!Character.isWhitespace(i4) && !Character.isSpaceChar(i4)) {
                if (!Character.isDigit(i4)) {
                    if (++i > 10) {
                        Matcher matcher = TRAILING_NUMBER_PATTERN.matcher(text).region(i3, text.length());
                        return text.substring(0, i2) + "..." + (matcher.find() ? " " + matcher.group(1) : "");
                    }
                }

                i2 = i3;
            }
        }

        return text;
    }

    private static void drawTileBackdrop(DrawContext context, HudContext hudContext, float f, float f2, float f3, float f4, float getAlpha) {
        float getAlpha2 = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha;
        drawHudGlass(hudContext, f, f2, f3, f4, 8.0F);
        hudContext.getAlpha = getAlpha2;
        rr(context, f, f2, f3, f4, 8.0F, tileFill(), getAlpha);
    }

    public static void addMesh(DrawContext context, float[] amountArray, int[] countArray, int quadCount, float f, float f2, float f3, float f4) {
        if (quadCount > 0) {
            Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
            ScreenRect screenRect = ((DrawContextAccessor)context).night$scissorStack().peekLast();
            ScreenRect other = new ScreenRect((int)f, (int)f2, (int)Math.max(1.0F, f3), (int)Math.max(1.0F, f4)).transform(matrix);
            ScreenRect bounds = screenRect != null ? screenRect.intersection(other) : other;
            if (bounds != null) {
                context.state.addSimpleElement(new GraphMesh(matrix, amountArray, countArray, quadCount, screenRect, bounds));
            }
        }
    }

    public static void addGraphQuad(
        DrawContext context,
        float ax,
        float ay,
        int ac,
        float bx,
        float by,
        int bc,
        float cx,
        float cy,
        int cc,
        float dx,
        float dy,
        int dc
    ) {
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ScreenRect scissorArea = ((DrawContextAccessor)context).night$scissorStack().peekLast();
        int sameAxis = (int)Math.floor(Math.min(Math.min(ax, bx), Math.min(cx, dx)));
        int i = (int)Math.ceil(Math.max(Math.max(ax, bx), Math.max(cx, dx)));
        int otherAxis = (int)Math.floor(Math.min(Math.min(ay, by), Math.min(cy, dy)));
        int i2 = (int)Math.ceil(Math.max(Math.max(ay, by), Math.max(cy, dy)));
        ScreenRect other = new ScreenRect(sameAxis, otherAxis, Math.max(1, i - sameAxis), Math.max(1, i2 - otherAxis)).transform(matrix);
        ScreenRect bounds = scissorArea != null ? scissorArea.intersection(other) : other;
        if (bounds != null) {
            context.state
                .addSimpleElement(
                    new GradientQuadState(matrix, ax, ay, ac, bx, by, bc, cx, cy, cc, dx, dy, dc, scissorArea, bounds)
                );
        }
    }

    private static int putGradientQuad(
        float[] floats,
        int[] ints,
        int i,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        int i2,
        int i3,
        float f11,
        float f12
    ) {
        int i4 = i * 8;
        int i5 = i * 4;
        floats[i4] = f + f3 * f9;
        floats[i4 + 1] = f2 + f4 * f9;
        ints[i5] = scaleAlpha(i2, f11);
        floats[i4 + 2] = f + f3 * f10;
        floats[i4 + 3] = f2 + f4 * f10;
        ints[i5 + 1] = scaleAlpha(i3, f11);
        floats[i4 + 4] = f5 + f7 * f10;
        floats[i4 + 5] = f6 + f8 * f10;
        ints[i5 + 2] = scaleAlpha(i3, f12);
        floats[i4 + 6] = f5 + f7 * f9;
        floats[i4 + 7] = f6 + f8 * f9;
        ints[i5 + 3] = scaleAlpha(i2, f12);
        return i + 1;
    }

    private static int scaleAlpha(int i, float f) {
        return f >= 1.0F ? i : (int)((i >>> 24) * f) << 24 | i & 16777215;
    }

    private static float cornerInset(float f, float f2, float f3) {
        float f4 = Math.min(f, f2 - f);
        if (f4 >= f3) {
            return 0.0F;
        } else {
            float f5 = f3 - f4;
            return f3 - (float)Math.sqrt(Math.max(0.0F, f3 * f3 - f5 * f5));
        }
    }

    private static float slopeAt(float[] floats, int i) {
        int length = floats.length;
        return (floats[Math.min(i + 1, length - 1)] - floats[Math.max(i - 1, 0)]) * 0.5F;
    }

    public static void graph(
        DrawContext context, float f, float f2, float f3, float f4, float min, float f5, float[] floats, float value
    ) {
        if (floats != null && floats.length >= 3) {
            float f6 = 10.0F;

            for (float f7 : floats) {
                if (f7 > f6) {
                    f6 = f7;
                }
            }

            graphCeiling = graphCeiling + (f6 - graphCeiling) * 0.05F;
            float f8 = Math.max(8.0F, graphCeiling);
            int length = floats.length;
            if (length > meshVertices.length) {
                meshVertices = new float[length];
            }

            float[] amountArray = meshVertices;

            for (int i = 0; i < length; i++) {
                amountArray[i] = slopeAt(floats, i);
            }

            int i2 = A();
            int i3 = Theme.gradient(i2) ? Theme.gradientEnd() : i2;
            Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
            ScreenRect screenRect = ((DrawContextAccessor)context).night$scissorStack().peekLast();
            int sameAxis = (int)Math.floor(f);
            int i4 = (int)Math.ceil(f + f3);
            int otherAxis = (int)Math.floor(f2);
            int i5 = (int)Math.ceil(f2 + f4);
            ScreenRect other = new ScreenRect(sameAxis, otherAxis, Math.max(1, i4 - sameAxis), Math.max(1, i5 - otherAxis)).transform(matrix);
            ScreenRect bounds = screenRect != null ? screenRect.intersection(other) : other;
            if (bounds != null) {
                float[] amountArray2 = VERTEX_BUFFERS[bufferIndex];
                int[] countArray = COLOR_BUFFERS[bufferIndex];
                bufferIndex = (bufferIndex + 1) % 3;
                float f9 = length - 2.0F;
                float f10 = MathHelper.clamp(value, 0.0F, 1.0F);
                float f11 = isLiquidGlass() ? glassRadius(f3, f5) : Math.min(8.0F, Math.min(f3, f5) / 2.0F);

                for (int j = 0; j <= 256; j++) {
                    float f12 = j / 256.0F;
                    float f13 = f10 + f12 * f9;
                    int i6 = Math.min((int)f13, length - 2);
                    float f14 = f13 - i6;
                    float f15 = f14 * f14;
                    float f16 = f15 * f14;
                    float f17 = (2.0F * f16 - 3.0F * f15 + 1.0F) * floats[i6]
                        + (f16 - 2.0F * f15 + f14) * amountArray[i6]
                        + (-2.0F * f16 + 3.0F * f15) * floats[i6 + 1]
                        + (f16 - f15) * amountArray[i6 + 1];
                    float f18 = MathHelper.clamp(f17 / f8, 0.0F, 1.0F);
                    float f19 = cornerInset(f12 * f3, f3, f11);
                    CURVE_X[j] = f + f12 * f3;
                    CURVE_Y[j] = f2 + f4 - (f18 * (f4 - 10.0F) + 5.0F);
                    FILL_EDGE_Y[j] = Math.max(CURVE_Y[j], Math.min(f2 + f4, min + f5 - f19));
                }

                for (int k = 0; k <= 256; k++) {
                    int i7 = Math.max(0, k - 1);
                    int i8 = Math.min(256, k + 1);
                    float f20 = CURVE_X[i8] - CURVE_X[i7];
                    float f21 = CURVE_Y[i8] - CURVE_Y[i7];
                    float f22 = Math.max((float)Math.sqrt(f20 * f20 + f21 * f21), 1.0E-4F);
                    NORMAL_X[k] = -f21 / f22;
                    NORMAL_Y[k] = f20 / f22;
                }

                int quadCount = 0;

                for (int l = 1; l <= 256; l++) {
                    float f23 = CURVE_X[l - 1];
                    float f24 = CURVE_Y[l - 1];
                    float f25 = CURVE_X[l];
                    float f26 = CURVE_Y[l];
                    float f27 = NORMAL_X[l - 1];
                    float f28 = NORMAL_Y[l - 1];
                    float f29 = NORMAL_X[l];
                    float f30 = NORMAL_Y[l];
                    float f31 = 1.0F;
                    float f32 = 1.0F;
                    float f33 = FILL_EDGE_Y[l - 1];
                    float f34 = FILL_EDGE_Y[l];
                    int i10 = i3 == i2 ? i2 : ArgbUtil.lerp(i2, i3, (l - 0.5F) / 256.0F);
                    int i11 = i10 & 16777215;
                    int i12 = i11 | 1207959552;
                    int i13 = quadCount * 8;
                    int i14 = quadCount * 4;
                    amountArray2[i13] = f23;
                    amountArray2[i13 + 1] = f24;
                    countArray[i14] = scaleAlpha(i12, f31);
                    amountArray2[i13 + 2] = f23;
                    amountArray2[i13 + 3] = f33;
                    countArray[i14 + 1] = i11;
                    amountArray2[i13 + 4] = f25;
                    amountArray2[i13 + 5] = f34;
                    countArray[i14 + 2] = i11;
                    amountArray2[i13 + 6] = f25;
                    amountArray2[i13 + 7] = f26;
                    countArray[i14 + 3] = scaleAlpha(i12, f32);
                    quadCount = putGradientQuad(
                        amountArray2,
                        countArray,
                        ++quadCount,
                        f23,
                        f24,
                        f27,
                        f28,
                        f25,
                        f26,
                        f29,
                        f30,
                        -0.55F,
                        0.55F,
                        i10,
                        i10,
                        f31,
                        f32
                    );
                    quadCount = putGradientQuad(
                        amountArray2,
                        countArray,
                        quadCount,
                        f23,
                        f24,
                        f27,
                        f28,
                        f25,
                        f26,
                        f29,
                        f30,
                        0.55F,
                        LINE_FEATHER_WIDTH,
                        i10,
                        i11,
                        f31,
                        f32
                    );
                    quadCount = putGradientQuad(
                        amountArray2,
                        countArray,
                        quadCount,
                        f23,
                        f24,
                        f27,
                        f28,
                        f25,
                        f26,
                        f29,
                        f30,
                        -1.3F,
                        -0.55F,
                        i11,
                        i10,
                        f31,
                        f32
                    );
                }

                for (int b = 0; b < quadCount * 8; b += 2) {
                    float f35 = MathHelper.clamp(amountArray2[b + 1], min, min + f5);
                    float f36 = cornerInset(f35 - min, f5, f11);
                    amountArray2[b] = MathHelper.clamp(amountArray2[b], f + f36, f + f3 - f36);
                    amountArray2[b + 1] = f35;
                }

                context.state.addSimpleElement(new GraphMesh(matrix, amountArray2, countArray, quadCount, screenRect, bounds));
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Area(Matrix3x2f matrix, float x, float y, float w, float h, Corners corners, float alpha) {
    }

    @Environment(EnvType.CLIENT)
    public record GradientQuadState(
        Matrix3x2f pose,
        float ax,
        float ay,
        int ac,
        float bx,
        float by,
        int bc,
        float cx,
        float cy,
        int cc,
        float dx,
        float dy,
        int dc,
        @Nullable ScreenRect scissorArea,
        @Nullable ScreenRect bounds
    ) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertices) {
            vertices.vertex(this.pose, this.ax, this.ay).color(this.ac);
            vertices.vertex(this.pose, this.bx, this.by).color(this.bc);
            vertices.vertex(this.pose, this.cx, this.cy).color(this.cc);
            vertices.vertex(this.pose, this.dx, this.dy).color(this.dc);
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }
    }

    @Environment(EnvType.CLIENT)
    private record RowSnapshot(List<Cell> cells, List<Pane> panes, float y, float w, float block) {
    }

    @Environment(EnvType.CLIENT)
    private record Pane(float x, float w, Corners corners) {
    }

    @Environment(EnvType.CLIENT)
    private static final class PanelGhosts {
        private Map<String, RowSnapshot> previousRows = new HashMap<>();
        private Map<String, RowSnapshot> currentRows = new HashMap<>();
        private final Map<String, RowSnapshot> fadingRows = new LinkedHashMap<>();

        private void put(String text, RowSnapshot data) {
            this.currentRows.put(text, data);
            this.fadingRows.remove(text);
        }

        private void advanceFrame() {
            for (Entry<String, RowSnapshot> entry : this.previousRows.entrySet()) {
                if (!this.currentRows.containsKey(entry.getKey())) {
                    this.fadingRows.put(entry.getKey(), entry.getValue());
                }
            }

            Map<String, RowSnapshot> previousRows = this.previousRows;
            this.previousRows = this.currentRows;
            this.currentRows = previousRows;
            this.currentRows.clear();
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class GraphMesh implements SimpleGuiElementRenderState {
        private final Matrix3x2f pose;
        private final float[] meshVertices;
        private final int[] vertexColors;
        private final int quadCount;
        private final ScreenRect scissorArea;
        private final ScreenRect bounds;

        public GraphMesh(Matrix3x2f matrix3x2f, float[] amountArray, int[] countArray, int quadCount, ScreenRect scissorArea, ScreenRect bounds) {
            this.pose = matrix3x2f;
            this.meshVertices = amountArray;
            this.vertexColors = countArray;
            this.quadCount = quadCount;
            this.scissorArea = scissorArea;
            this.bounds = bounds;
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            for (int i = 0; i < this.quadCount; i++) {
                int i2 = i * 8;
                int i3 = i * 4;
                vertices.vertex(this.pose, this.meshVertices[i2], this.meshVertices[i2 + 1]).color(this.vertexColors[i3]);
                vertices.vertex(this.pose, this.meshVertices[i2 + 2], this.meshVertices[i2 + 3]).color(this.vertexColors[i3 + 1]);
                vertices.vertex(this.pose, this.meshVertices[i2 + 4], this.meshVertices[i2 + 5]).color(this.vertexColors[i3 + 2]);
                vertices.vertex(this.pose, this.meshVertices[i2 + 6], this.meshVertices[i2 + 7]).color(this.vertexColors[i3 + 3]);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Nullable
        @Override
        public ScreenRect scissorArea() {
            return this.scissorArea;
        }

        @Nullable
        @Override
        public ScreenRect bounds() {
            return this.bounds;
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class Icon {
        public String name;
        public int codepoint;
        public int color;
        public int color2;
        public int background;
        public float boxR;
        public float spriteSize;
        public float pixelSize;
        public float progress;
        public float xOff;
        public float yOff;
        public int skin;
        public int hair;
        public Identifier skinTexture;
        public ItemStack itemStack;
        public RegistryEntry<StatusEffect> effect;

        public static Icon item(ItemStack itemStack) {
            Icon helper = new Icon();
            helper.itemStack = itemStack;
            return helper;
        }

        public static Icon effect(RegistryEntry<StatusEffect> effect) {
            Icon helper = new Icon();
            helper.effect = effect;
            return helper;
        }

        public static Icon playerSkin(Identifier skinTexture) {
            Icon helper = new Icon();
            helper.skinTexture = skinTexture;
            return helper;
        }

        public static Icon lucide(int codepoint, float spriteSize, int color) {
            Icon helper = new Icon();
            helper.codepoint = codepoint;
            helper.spriteSize = spriteSize;
            helper.color = color;
            return helper;
        }

        public static Icon sprite(String name, int color) {
            Icon helper = new Icon();
            helper.name = name;
            helper.color = color;
            return helper;
        }

        public static Icon ring(float progress, int color) {
            Icon helper = new Icon();
            helper.name = "ring";
            helper.progress = progress;
            helper.color = color;
            return helper;
        }

        public static Icon face(int skin, int hair) {
            Icon helper = new Icon();
            helper.name = "face";
            helper.skin = skin;
            helper.hair = hair;
            return helper;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class IconSwap {
        private Object key;
        private Icon icon;
        private Icon icon2;
    }

    @Environment(EnvType.CLIENT)
    public static final class Cell {
        public float x;
        public float y;
        public float width = -1.0F;
        public float height = -1.0F;
        public float radius = -1.0F;
        public int fill;
        public float fillAlpha = 1.0F;
        public String text;
        public String secondaryText;
        public int color;
        public int color2;
        public float fontSize = -1.0F;
        public float secondarySize = -1.0F;
        public boolean bold;
        public boolean snapTextX;
        public Icon icon;
        public float iconWidth = -1.0F;
        public float spacing = -1.0F;
        public Icon iconR;
        public float iwR = -1.0F;
        public float gapR = -1.0F;
        public float pad = -1.0F;
        public float padL = -1.0F;
        public float padR = -1.0F;
        public int align;
        public float minW;
        public boolean pinRight;
        public boolean fit;
        public float progress = -1.0F;
        public int progressColor;
        public String iconKey;

        public Cell copy() {
            Cell helper = new Cell();
            helper.x = this.x;
            helper.y = this.y;
            helper.width = this.width;
            helper.height = this.height;
            helper.radius = this.radius;
            helper.fill = this.fill;
            helper.fillAlpha = this.fillAlpha;
            helper.text = this.text;
            helper.secondaryText = this.secondaryText;
            helper.color = this.color;
            helper.color2 = this.color2;
            helper.fontSize = this.fontSize;
            helper.secondarySize = this.secondarySize;
            helper.bold = this.bold;
            helper.snapTextX = this.snapTextX;
            helper.icon = this.icon;
            helper.iconWidth = this.iconWidth;
            helper.spacing = this.spacing;
            helper.iconR = this.iconR;
            helper.iwR = this.iwR;
            helper.gapR = this.gapR;
            helper.pad = this.pad;
            helper.padL = this.padL;
            helper.padR = this.padR;
            helper.align = this.align;
            helper.minW = this.minW;
            helper.pinRight = this.pinRight;
            helper.fit = this.fit;
            helper.progress = this.progress;
            helper.progressColor = this.progressColor;
            helper.iconKey = this.iconKey;
            return helper;
        }
    }
}
