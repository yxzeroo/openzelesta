package zelesta.topka.features.module.impl.utils.cave;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.utils.CaveAnalyzer;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class CaveHighlights implements IMinecraft {
    private static final float TITLE_SIZE = 8.0F;
    private static final float INFO_SIZE = 6.5F;
    private static final float LABEL_HEIGHT = 22.0F;
    private static final float FOCUS_FADE_START = 0.15F;
    private static final float FOCUS_RADIUS = 0.27F;
    private static final int BIG_CAVE_RATING = 5;
    private static final int[] RATING_COLORS = new int[]{-7097124, -7097124, -7097124, -7097124, -5651998, -4204801, -2968321, -1791745};
    private static final List<Label> LABELS = new ArrayList<>();
    private static final List<float[]> PLACED_BOXES = new ArrayList<>();
    private static long lastFrameNanos;

    private CaveHighlights() {
    }

    static void forget() {
        LABELS.clear();
    }

    public static void render(CaveAnalyzer caveAnalyzer) {
        if (mc.world != null && mc.player != null && !mc.options.hudHidden && !caveAnalyzer.labels.is("Off")) {
            collectLabels(caveAnalyzer, mc.player.getEntityPos());
            if (!LABELS.isEmpty()) {
                long nanoTime = System.nanoTime();
                float f = lastFrameNanos == 0L ? 0.0F : Math.min(0.1F, (float)(nanoTime - lastFrameNanos) / 1.0E9F);
                lastFrameNanos = nanoTime;
                draw(caveAnalyzer, f);
            }
        }
    }

    private static void collectLabels(CaveAnalyzer caveAnalyzer, Vec3d vec) {
        for (Label helper : LABELS) {
            helper.seen = false;
            helper.leads = false;
        }

        double d = caveAnalyzer.range.getValue().floatValue() * 16.0 + 8.0;
        Label helper2 = null;
        double maxValue = Double.MAX_VALUE;
        int intValue = caveAnalyzer.smallest.getValue().intValue();
        int below = caveAnalyzer.below.getValue().intValue();
        int above = caveAnalyzer.above.getValue().intValue();

        for (Caverns.Spot cave : CaveRuntime.caves()) {
            boolean flag = cave.rating() >= 5 && caveAnalyzer.nearest.getValue();
            if ((cave.rating() >= intValue || flag) && !(cave.y() > below + 8) && !(cave.y() < above - 8)) {
                double d2 = Math.hypot(cave.x() - vec.x, cave.z() - vec.z);
                if (!(d2 > d)) {
                    Label helper3 = claimLabel(0, cave.x(), cave.y(), cave.z(), 20.0);
                    helper3.title = caveName(cave.rating());
                    helper3.badge = Integer.toString(cave.rating());
                    helper3.color = RATING_COLORS[Math.min(cave.rating(), RATING_COLORS.length - 1)];
                    helper3.info = String.format(Locale.ROOT, "%d x %d, %d high", cave.width(), cave.depth(), cave.height());
                    double d3 = Math.sqrt(d2 * d2 + (cave.y() - vec.y) * (cave.y() - vec.y));
                    if (flag && d3 < maxValue && d3 > 12.0) {
                        maxValue = d3;
                        helper2 = helper3;
                    }
                }
            }
        }

        if (helper2 != null) {
            helper2.leads = true;
        }

        int color = 0xFF000000 | caveAnalyzer.dug.getValue();

        for (TunnelFinder.Spot tunnel : CaveRuntime.tunnels()) {
            double[] doubles = CaveRuntime.near(tunnel, vec);
            if (doubles != null && !(Math.hypot(doubles[0] - vec.x, doubles[2] - vec.z) > d)) {
                Label helper4 = claimLabel(1, tunnel.middle(tunnel.x()), tunnel.middle(tunnel.y()), tunnel.middle(tunnel.z()), 10.0);
                helper4.x = doubles[0];
                helper4.y = doubles[1];
                helper4.z = doubles[2];
                helper4.title = tunnel.drill() ? "Drill tunnel" : "Narrow tunnel";
                helper4.badge = "";
                helper4.color = color;
                helper4.info = String.format(
                    Locale.ROOT, "%d blocks, %s", Math.round(tunnel.length()), CaveRuntime.kind(tunnel).toLowerCase(Locale.ROOT)
                );
            }
        }

        for (RoomTracker.Spot room : CaveRuntime.rooms()) {
            if (!(Math.hypot(room.x() - vec.x, room.z() - vec.z) > d)) {
                Label helper5 = claimLabel(2, room.x(), room.y(), room.z(), 8.0);
                helper5.title = "Dug room";
                helper5.badge = "";
                helper5.color = color;
                helper5.info = String.format(Locale.ROOT, "%d x %d, %d high", room.width(), room.depth(), room.height());
            }
        }
    }

    private static Label claimLabel(int kind, double x, double y, double z, double d) {
        Label helper = null;
        double d2 = d * d;

        for (Label helper2 : LABELS) {
            if (helper2.kind == kind && !helper2.seen) {
                double d3 = helper2.x - x;
                double d4 = helper2.y - y;
                double d5 = helper2.z - z;
                double d6 = d3 * d3 + d4 * d4 + d5 * d5;
                if (d6 < d2) {
                    d2 = d6;
                    helper = helper2;
                }
            }
        }

        if (helper == null) {
            helper = new Label();
            helper.kind = kind;
            LABELS.add(helper);
        }

        helper.seen = true;
        helper.x = x;
        helper.y = y;
        helper.z = z;
        return helper;
    }

    private static String caveName(int i) {
        return switch (i) {
            case 3 -> "Cave";
            case 4 -> "Roomy cave";
            case 5 -> "Big cave";
            case 6 -> "Huge cave";
            case 7 -> "Giant cave";
            default -> "Small cave";
        };
    }

    private static void draw(CaveAnalyzer caveAnalyzer, float f) {
        float f2 = mc.getWindow().getFramebufferWidth() / 2.0F;
        float f3 = mc.getWindow().getFramebufferHeight() / 2.0F;
        boolean flag = caveAnalyzer.labels.is("Always");
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Iterator<Label> iterator = LABELS.iterator();

        while (iterator.hasNext()) {
            Label helper = iterator.next();
            helper.away = (float)cameraPos.distanceTo(new Vec3d(helper.x, helper.y, helper.z));
            Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(new Vec3d(helper.x, helper.y, helper.z));
            boolean flag2 = worldSpaceToScreenSpace.z > 0.0 && worldSpaceToScreenSpace.z < 1.0;
            helper.screenX = flag2 ? (float)worldSpaceToScreenSpace.x : -1000.0F;
            helper.screenY = flag2 ? (float)worldSpaceToScreenSpace.y : -1000.0F;
            helper.off = flag2 ? (float)Math.hypot(helper.screenX - f2 / 2.0F, helper.screenY - f3 / 2.0F) / f3 : 9.0F;
            boolean flag3 = helper.screenX > -40.0F && helper.screenX < f2 + 40.0F && helper.screenY > -10.0F && helper.screenY < f3 + 30.0F;
            float f4 = Math.clamp((helper.away - 5.0F) / 6.0F, 0.0F, 1.0F);
            float f5 = 1.0F - smoothStep(FOCUS_FADE_START, 0.27F, helper.off);
            helper.want = helper.seen && flag3 ? f4 * (flag ? 1.0F : (helper.leads ? Math.max(0.72F, f5) : f5)) : 0.0F;
            if (!helper.seen && helper.alpha <= 0.01F) {
                iterator.remove();
            }
        }

        LABELS.sort((helper2, helper3) -> Float.compare(labelPriority(helper2, flag), labelPriority(helper3, flag)));
        PLACED_BOXES.clear();
        int intValue = caveAnalyzer.most.getValue().intValue();
        ClientFont sf_medium = Fonts.sf_medium;

        for (Label helper4 : LABELS) {
            boolean flag4 = helper4.want > 0.01F && intValue > 0;
            boolean flag5 = false;
            if (flag4 || helper4.alpha > 0.01F) {
                float f6 = labelWidth(sf_medium, helper4);
                float[] floats = new float[]{
                    helper4.screenX - f6 / 2.0F - 3.0F, helper4.screenY - 22.0F - 12.0F, helper4.screenX + f6 / 2.0F + 3.0F, helper4.screenY + 3.0F
                };

                for (float[] floats2 : PLACED_BOXES) {
                    flag5 |= floats[0] <= floats2[2] && floats[2] >= floats2[0] && floats[1] <= floats2[3] && floats[3] >= floats2[1];
                }

                flag4 &= !flag5;
                if (flag4) {
                    PLACED_BOXES.add(floats);
                    intValue--;
                }
            }

            float f7 = flag4 ? helper4.want : 0.0F;
            helper4.alpha = helper4.alpha
                + (f7 - helper4.alpha) * (1.0F - (float)Math.exp(-f * (f7 > helper4.alpha ? 9.0F : (flag5 ? 22.0F : 7.0F))));
            if (!(helper4.screenX < -900.0F)) {
                float f8 = helper4.seen && helper4.off < 2.0F && helper4.away > 6.0F ? 1.0F - helper4.alpha : 0.0F;
                if (f8 > 0.02F) {
                    RenderUtil.Shapes.rect(
                        helper4.screenX - 1.5F, helper4.screenY - 1.5F, 3.0F, 3.0F, ColorUtil.replAlpha(helper4.color, 0.6F * f8), 1.5F
                    );
                }

                if (helper4.alpha > 0.02F) {
                    drawLabel(sf_medium, helper4);
                }
            }
        }
    }

    private static float labelPriority(Label helper, boolean flag) {
        return helper.want <= 0.01F
            ? 1000000.0F
            : (flag ? helper.away + helper.off * 120.0F : (helper.off < 0.27F ? helper.off : (helper.leads ? 1.0F : 2.0F + helper.off)));
    }

    private static float smoothStep(float f, float f2, float f3) {
        float f4 = Math.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }

    private static String distanceText(Label helper) {
        return Math.round(helper.away) + " m";
    }

    private static float labelWidth(ClientFont clientFont, Label helper) {
        float width = clientFont.getWidth(helper.title + " " + distanceText(helper), 8.0F);
        return Math.max(width, clientFont.getWidth(helper.info, 6.5F)) + 24.0F;
    }

    private static void drawLabel(ClientFont clientFont, Label helper) {
        float alpha = helper.alpha;
        float f = labelWidth(clientFont, helper);
        float f2 = helper.screenX - f / 2.0F;
        float f3 = helper.screenY - 22.0F - 8.0F;
        RenderUtil.Shapes.rect(helper.screenX - 0.5F, f3 + 22.0F, 1.0F, 5.0F, ColorUtil.replAlpha(helper.color, 0.5F * alpha), 0.5F);
        RenderUtil.Shapes.rect(f2, f3, f, 22.0F, ColorUtil.getRectColor(0.82F * alpha), 4.0F);
        RenderUtil.Shapes.outline(f2, f3, f, 22.0F, 0.5F, ColorUtil.replAlpha(helper.color, 0.45F * alpha), 4.0F);
        RenderUtil.Shapes.rect(f2 + 5.0F, f3 + 5.0F, 11.0F, 11.0F, ColorUtil.replAlpha(helper.color, 0.22F * alpha), 5.5F);
        if (helper.badge.isEmpty()) {
            RenderUtil.Shapes.rect(f2 + 8.5F, f3 + 8.5F, 4.0F, 4.0F, ColorUtil.replAlpha(helper.color, alpha), 2.0F);
        } else {
            clientFont.drawCentered(helper.badge, f2 + 10.5F, f3 + 6.6F, 8.0F, ColorUtil.replAlpha(helper.color, alpha));
        }

        float f4 = f2 + 20.0F;
        clientFont.draw(helper.title, f4, f3 + 3.0F, 8.0F, ColorUtil.replAlpha(ThemeProvider.getTextColor(1.0F), alpha));
                clientFont.draw(
            distanceText(helper), f4 + clientFont.getWidth(helper.title + " ", 8.0F), f3 + 3.0F, 8.0F, ColorUtil.replAlpha(helper.color, 0.95F * alpha)
        );
        clientFont.draw(helper.info, f4, f3 + 12.5F, 6.5F, ColorUtil.replAlpha(ThemeProvider.getDarkTextColor(1.0F), alpha));
    }

    @Environment(EnvType.CLIENT)
    private static final class Label {
        int kind;
        double x;
        double y;
        double z;
        String title = "";
        String info = "";
        String badge = "";
        int color;
        float alpha;
        boolean seen;
        boolean leads;
        float screenX;
        float screenY;
        float away;
        float off;
        float want;
    }
}
