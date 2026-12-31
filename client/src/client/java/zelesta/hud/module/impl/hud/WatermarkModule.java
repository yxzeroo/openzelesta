package zelesta.hud.module.impl.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.texture.AbstractTexture;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.Attachable;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.HudManager;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.render.ImageBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.CornerRadius;
import zelesta.hud.render.style.Corners;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.TextSetting;
import zelesta.hud.util.SystemStats;
import zelesta.topka.features.module.impl.utils.NameProtect;
import zelesta.topka.other.utils.logo.Logos;

@Environment(EnvType.CLIENT)
public final class WatermarkModule extends HudElement {
    static final float H = 22.0F;
    private static final float PLAIN_GAP = 7.0F;
    private static final float ICON_SIZE = 11.5F;
    private static final float LOGO_SLOT_WIDTH = 20.0F;
    private static final float LOGO_PADDING = 4.0F;
    private static final float LOGO_SCALE = 0.84F;
    private static final float FONT_SIZE = 15.0F;
    private static final float JOINED_PADDING = 9.0F;
    private static final float CHIP_PADDING = 8.0F;
    private static final float CORNER_RADIUS = 8.0F;
    private static final float LOGO_GAP = 4.0F;
    public static final List<String> BUILT_IN_KEYS = List.of("fps", "ping", "server", "tps", "user", "clock", "cpu", "ram", "gpu");
    private static final int GPU_INDEX = BUILT_IN_KEYS.indexOf("gpu");
    private final PieceLayout pieceLayout;
    private final BooleanSetting logoColor = this.add(new BooleanSetting("logo_color", false));
    private final BooleanSetting showFps = this.add(new BooleanSetting("show_fps", true)).onChange(() -> this.disableStandalone(0));
    private final BooleanSetting showPing = this.add(new BooleanSetting("show_ping", true)).onChange(() -> this.disableStandalone(1));
    private final BooleanSetting showServer = this.add(new BooleanSetting("show_server", true)).onChange(() -> this.disableStandalone(2));
    private final BooleanSetting showTps = this.add(new BooleanSetting("show_tps", true)).onChange(() -> this.disableStandalone(3));
    private final BooleanSetting showUser = this.add(new BooleanSetting("show_user", true)).onChange(() -> this.disableStandalone(4));
    private final BooleanSetting showClock = this.add(new BooleanSetting("show_clock", false)).onChange(() -> this.disableStandalone(5));
    private final BooleanSetting showCpu = this.add(new BooleanSetting("show_cpu", true)).onChange(() -> this.disableStandalone(6));
    private final BooleanSetting showRam = this.add(new BooleanSetting("show_ram", true)).onChange(() -> this.disableStandalone(7));
    private final BooleanSetting showGpu = this.add(new BooleanSetting("show_gpu", true)).onChange(() -> this.disableStandalone(8));
    private final TextSetting docked = this.add(new TextSetting("docked", "", 256)).visibleWhen(() -> false);
    private final Map<String, BooleanSetting> dockToggles = new LinkedHashMap<>();
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private List<Line> cachedLines;
    private String cachedDocked;
    private long cachedAtMillis;

    public WatermarkModule() {
        super("watermark", false, Anchor.TOP_LEFT, 8.0F, 8.0F);

        for (String text2 : List.of("coordinates", "fps", "ping", "cps", "clock", "session", "stopwatch", "lyrics")) {
            this.dockToggles.put(text2, this.add(new BooleanSetting("show_dock_" + text2, true)).visibleWhen(() -> this.dockedKeys().contains(text2)));
        }

        this.cachedLines = List.of();
        this.cachedDocked = "";
        this.cachedAtMillis = 0L;
        this.pieceLayout = this.pieces()
            .icon(PieceLayout.Side.LEFT)
            .merge(PieceLayout.Separator.LINE)
            .mergeRow()
            .mergeHeader()
            .reorder()
            .build();
    }

    @Override
    public int icon() {
        return 57793;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    public BooleanSetting dockToggle(String text2) {
        return this.dockedKeys().contains(text2) ? this.dockToggles.get(text2) : null;
    }

    private List<Line> collectLines(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.cachedAtMillis < 250L && !this.cachedLines.isEmpty() && this.isCacheCurrent() && this.cachedDocked.equals(this.docked.get())) {
            return this.cachedLines;
        } else {
            this.cachedAtMillis = currentTimeMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            int currentFps = client.getCurrentFps();
            int ping = 0;
            if (client.getNetworkHandler() != null && client.player != null) {
                PlayerListEntry playerListEntry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (playerListEntry != null) {
                    ping = Math.max(0, playerListEntry.getLatency());
                } else {
                    for (PlayerListEntry playerListEntry2 : client.getNetworkHandler().getPlayerList()) {
                        if (playerListEntry2.getProfile() != null
                            && (
                                playerListEntry2.getProfile().id().equals(client.player.getUuid())
                                    || playerListEntry2.getProfile().name().equalsIgnoreCase(client.player.getName().getString())
                            )) {
                            ping = Math.max(0, playerListEntry2.getLatency());
                            break;
                        }
                    }
                }
            }

            if (ping <= 0 && client.getCurrentServerEntry() != null && client.getCurrentServerEntry().ping > 0L) {
                ping = (int)client.getCurrentServerEntry().ping;
            }

            if (ping <= 0) {
                ping = client.isInSingleplayer() ? 1 : 24;
            }

            String text2 = "singleplayer";
            if (client.getCurrentServerEntry() != null) {
                ServerInfo currentServerEntry = client.getCurrentServerEntry();
                text2 = currentServerEntry.address != null && !currentServerEntry.address.isEmpty() ? currentServerEntry.address.toLowerCase() : currentServerEntry.name;
            }

            String text3 = client.getSession() != null && client.getSession().getUsername() != null
                ? NameProtect.apply(client.getSession().getUsername())
                : "famous";
            List<Line> lines = new ArrayList<>();
            lines.add(new Line("fps", 57629, currentFps + " FPS", this.isPartShown(0)));
            lines.add(new Line("ping", 57774, ping + " ms", this.isPartShown(1)));
            lines.add(new Line("server", 57480, text2, this.isPartShown(2)));
            lines.add(new Line("tps", 57791, "20 TPS", this.isPartShown(3)));
            lines.add(new Line("user", 57759, text3, this.isPartShown(4)));
            lines.add(new Line("clock", 57479, LocalTime.now().format(CLOCK_FORMAT), this.isPartShown(5)));
            lines.add(new Line("cpu", 57400, SystemStats.cpuPercent() + "%", this.isPartShown(6)));
            lines.add(new Line("ram", 57581, SystemStats.usedMemoryMb() + " MB", this.isPartShown(7)));
            boolean flag = this.showGpu.isOn() || this.standaloneElement(GPU_INDEX) != null;
            lines.add(new Line("gpu", 57780, flag ? SystemStats.gpuPercent() + "%" : "0%", this.isPartShown(8)));

            for (HudElement hudElement : this.dockedElements()) {
                Attachable attachable = (Attachable)hudElement;
                BooleanSetting booleanOption = this.dockToggles.get(hudElement.id());
                lines.add(
                    new Line("dock:" + hudElement.id(), attachable.dockIcon(), attachable.dockText(hudContext), booleanOption == null || booleanOption.isOn())
                );
            }

            this.cachedLines = lines;
            this.cachedDocked = this.docked.get();
            return lines;
        }
    }

    private List<String> dockedKeys() {
        List<String> texts = new ArrayList<>();

        for (String text2 : this.docked.get().split(",")) {
            if (!text2.isBlank()) {
                texts.add(text2.trim());
            }
        }

        return texts;
    }

    private List<HudElement> dockedElements() {
        List<String> dockedKeys = this.dockedKeys();
        List<HudElement> hudElements = new ArrayList<>(dockedKeys.size());
        List<CharSequence> charSequences = new ArrayList<>(dockedKeys.size());

        for (String dockedKey : dockedKeys) {
            HudElement hudElement = elementById(dockedKey);
            if (hudElement instanceof Attachable) {
                hudElements.add(hudElement);
                charSequences.add(dockedKey);
            }
        }

        if (charSequences.size() != dockedKeys.size()) {
            this.docked.setter(String.join(",", charSequences));
        }

        return hudElements;
    }

    private static HudElement elementById(String text2) {
        for (HudElement element : HudManager.elements()) {
            if (element.id().equals(text2)) {
                return element;
            }
        }

        return null;
    }

    private BooleanSetting partToggle(int i) {
        return switch (i) {
            case 0 -> this.showFps;
            case 1 -> this.showPing;
            case 2 -> this.showServer;
            case 3 -> this.showTps;
            case 4 -> this.showUser;
            case 5 -> this.showClock;
            case 6 -> this.showCpu;
            case 7 -> this.showRam;
            default -> this.showGpu;
        };
    }

    private HudElement standaloneElement(int i) {
        HudElement hudElement = elementById(WatermarkPartModule.idFor(BUILT_IN_KEYS.get(i)));
        return hudElement != null && hudElement.isEnabled() ? hudElement : null;
    }

    private boolean isPartShown(int i) {
        return this.partToggle(i).isOn() && this.standaloneElement(i) == null;
    }

    private void disableStandalone(int stateInternal) {
        HudElement hudElement = this.standaloneElement(stateInternal);
        if (hudElement != null && !this.partToggle(stateInternal).isOn()) {
            hudElement.setState(false);
        }
    }

    public boolean canDock(HudElement hudElement) {
        return hudElement != this && hudElement instanceof Attachable && this.isEnabled() && !this.dockedKeys().contains(hudElement.id());
    }

    public void dock(HudElement hudElement) {
        hudElement.setState(false);
        if (hudElement instanceof WatermarkPartModule itemCounterHud) {
            this.partToggle(BUILT_IN_KEYS.indexOf(itemCounterHud.itemKey())).setter(true);
        } else {
            List<String> dockedKeys = this.dockedKeys();
            dockedKeys.add(hudElement.id());
            this.docked.setter(String.join(",", dockedKeys));
            BooleanSetting booleanOption = this.dockToggles.get(hudElement.id());
            if (booleanOption != null) {
                booleanOption.setter(true);
            }
        }
    }

    public HudElement undock(String text2) {
        if (!text2.startsWith("item")) {
            return null;
        } else {
            int intValue = Integer.parseInt(text2.substring(4));
            if (intValue < BUILT_IN_KEYS.size()) {
                HudElement hudElement = elementById(WatermarkPartModule.idFor(BUILT_IN_KEYS.get(intValue)));
                if (hudElement == null) {
                    return null;
                } else {
                    hudElement.setState(true);
                    return hudElement;
                }
            } else {
                List<String> dockedKeys = this.dockedKeys();
                int i = intValue - BUILT_IN_KEYS.size();
                if (i >= dockedKeys.size()) {
                    return null;
                } else {
                    HudElement hudElement2 = elementById(dockedKeys.remove(i));
                    this.docked.setter(String.join(",", dockedKeys));
                    if (hudElement2 != null) {
                        hudElement2.setState(true);
                    }

                    return hudElement2;
                }
            }
        }
    }

    static int builtInIcon(String text2) {
        switch (text2) {
            case "server":
                return 57480;
            case "cpu":
                return 57400;
            case "fps":
                return 57629;
            case "gpu":
                return 57780;
            case "ram":
                return 57581;
            case "tps":
                return 57791;
            case "ping":
                return 57774;
            case "user":
                return 57759;
        }

        return 57479;
    }

    private Line lineFor(HudContext hudContext, String text2) {
        for (Line line : this.collectLines(hudContext)) {
            if (line.key.equals(text2)) {
                return line;
            }
        }

        return null;
    }

    String itemText(HudContext hudContext, String text2) {
        Line line = this.lineFor(hudContext, text2);
        return line == null ? "" : line.text;
    }

    float chipWidth(HudContext hudContext, String text2) {
        Line line = this.lineFor(hudContext, text2);
        return line == null ? 22.0F : this.itemWidth(hudContext, line) + 16.0F;
    }

    void drawChip(HudContext hudContext, String text2, float f) {
        Line line = this.lineFor(hudContext, text2);
        if (line != null) {
            this.drawChipBackground(hudContext, 0.0F, f);
            hudContext.icon(line.codepoint, 13.75F, 11.0F, ICON_SIZE, ZelestaHud.A());
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, line.text, 25.5F, 11.0F, 15.0F, ZelestaHud.txtColor(), true, 0);
        }
    }

    private boolean isCacheCurrent() {
        for (int i = 0; i < BUILT_IN_KEYS.size(); i++) {
            if (this.cachedLines.get(i).shown() != this.isPartShown(i)) {
                return false;
            }
        }

        for (int j = BUILT_IN_KEYS.size(); j < this.cachedLines.size(); j++) {
            BooleanSetting booleanOption = this.dockToggles.get(this.cachedLines.get(j).key().substring(5));
            if (booleanOption != null && this.cachedLines.get(j).shown() != booleanOption.isOn()) {
                return false;
            }
        }

        return true;
    }

    private int[] visibleOrder(List<Line> lines) {
        this.pieceLayout.items(lines.size());
        boolean[] flags = new boolean[lines.size()];

        for (int i = 0; i < flags.length; i++) {
            flags[i] = lines.get(i).shown();
        }

        return PieceLayout.visible(this.pieceLayout.order(lines.size()), flags);
    }

    private float itemWidth(HudContext hudContext, Line line) {
        return 17.5F + ZelestaHud.measureText(hudContext, line.text, 15.0F, true);
    }

    private float separatorWidth() {
        return this.pieceLayout.separator() == PieceLayout.Separator.NONE ? PLAIN_GAP : 15.0F;
    }

    private Layout layOut(HudContext hudContext, List<Line> lines) {
        int[] visibleOrder = this.visibleOrder(lines);
        this.pieceLayout.gaps(Math.max(1, visibleOrder.length - 1));
        List<Slot> slots = new ArrayList<>(visibleOrder.length + 1);

        for (int index : visibleOrder) {
            slots.add(
                new Slot(
                    lines.get(index).key, index, this.itemWidth(hudContext, lines.get(index))
                )
            );
        }

        boolean iconRight = this.pieceLayout.iconRight();
        Slot data = new Slot("logo", -1, 20.0F);
        slots.add(iconRight ? slots.size() : 0, data);
        int i = slots.size();
        boolean[] joined = new boolean[Math.max(0, i - 1)];
        int i2 = 0;

        for (int j = 0; j < joined.length; j++) {
            if (!slots.get(j).logo() && !slots.get(j + 1).logo()) {
                joined[j] = this.pieceLayout.gapJoined(i2++);
            } else {
                joined[j] = this.pieceLayout.headerFused();
            }
        }

        float[] xs = new float[i];
        float[] padL = new float[i];
        float[] padR = new float[i];
        float f = 1.0F;
        float width = 0.0F;

        for (int k = 0; k < i; k++) {
            Slot data22 = slots.get(k);
            boolean flag = k == 0 || !joined[k - 1];
            boolean flag2 = k == i - 1 || !joined[k];
            boolean flag3 = flag && flag2;
            float f2 = data22.logo() ? (flag3 ? f : 4.0F) : (flag3 ? 8.0F : JOINED_PADDING);
            padL[k] = flag ? f2 : this.separatorWidth() / 2.0F;
            padR[k] = flag2 ? f2 : this.separatorWidth() / 2.0F;
            if (k > 0) {
                width += flag ? (!data22.logo() && !slots.get(k - 1).logo() ? 6.0F : 4.0F) : 0.0F;
            }

            width += padL[k];
            xs[k] = width;
            width += data22.w() + padR[k];
        }

        return new Layout(slots, joined, xs, padL, padR, width);
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return new PieceSize(this.layOut(hudContext, this.collectLines(hudContext)).width(), 22.0F);
    }

    private void drawChipBackground(HudContext hudContext, float f, float f2) {
        ZelestaHud.drawHudGlass(hudContext, f, 0.0F, f2, 22.0F, 8.0F);
        ZelestaHud.rr(hudContext.penalizedPathLength, f, 0.0F, f2, 22.0F, 8.0F, ZelestaHud.tileFill());
    }

    private void drawLogo(HudContext hudContext, float f, float f2, float f3, float f4) {
        MinecraftClient client = MinecraftClient.getInstance();
        float f5 = f3 * 0.84F;
        int i = Math.max(1, Math.round(f5 * this.scaleFactor() * client.getWindow().getScaleFactor()));
        AbstractTexture texture = client.getTextureManager().getTexture(Logos.hudLogo(i));
        int i2 = this.logoColor.isOn() ? ZelestaHud.A() : -1;
        int i3 = Theme.gradient(i2) ? Theme.gradientEnd() : i2;
        ImageBatch.tinted(
            hudContext.penalizedPathLength,
            texture,
            0.0F,
            0.0F,
            1.0F,
            1.0F,
            f + (f3 - f5) / 2.0F,
            f2 - f5 / 2.0F,
            f5,
            f5,
            Corners.round(f4 * 0.84F),
            hudContext.getAlpha,
            i2,
            i3
        );
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        List<Line> lines = this.collectLines(hudContext);
        Layout data = this.layOut(hudContext, lines);
        List<Slot> slots = data.slots();
        int i = slots.size();
        float f3 = 11.0F;
        float f4 = 1.0F;
        PieceLayout.Separator separator = this.pieceLayout.separator();
        float[] floats = new float[i];
        float[] floats2 = new float[i];
        float[] floats3 = new float[i];
        float[] floats4 = new float[Math.max(0, i - 1)];

        for (int j = 0; j < i; j++) {
            String key = slots.get(j).key();
            floats[j] = hudContext.animate("wm:x" + key, data.xs()[j], 0.34, 0.9);
            floats2[j] = hudContext.animate("wm:pl" + key, data.padL()[j], 0.34, 0.9);
            floats3[j] = hudContext.animate("wm:pr" + key, data.padR()[j], 0.34, 0.9);
            if (j < i - 1) {
                floats4[j] = Math.clamp(hudContext.animate("wm:link" + key, data.joined()[j] ? 1.0F : 0.0F, 0.34, 0.9), 0.0F, 1.0F);
            }
        }

        if (ZelestaHud.isLiquidGlass()) {
            float f5 = ZelestaHud.glassRadius(22.0F, 22.0F);

            for (int k = 0; k < i; k++) {
                float f6 = floats[k] - floats2[k];
                float f7 = floats[k] + slots.get(k).w() + floats3[k];
                float f8 = k > 0 ? floats4[k - 1] : 0.0F;
                float f9 = k < i - 1 ? floats4[k] : 0.0F;
                if (k > 0) {
                    float f10 = floats[k - 1] + slots.get(k - 1).w() + floats3[k - 1];
                    f6 += ((f10 + f6) / 2.0F - f6) * f8;
                }

                if (k < i - 1) {
                    float f11 = floats[k + 1] - floats2[k + 1];
                    f7 += ((f7 + f11) / 2.0F - f7) * f9;
                }

                CornerRadius topLeft = CornerRadius.round(f5 * (1.0F - f8));
                CornerRadius topRight = CornerRadius.round(f5 * (1.0F - f9));
                ZelestaHud.drawHudGlass(hudContext, f6, 0.0F, f7 - f6, 22.0F, new Corners(topLeft, topRight, topRight, topLeft));
            }
        } else {
            int i2 = 0;

            for (int l = 0; l < i; l++) {
                if (data.ends(l)) {
                    float f12 = floats[i2] - floats2[i2];
                    float f13 = floats[l] + slots.get(l).w() + floats3[l];
                    this.drawChipBackground(hudContext, f12, f13 - f12);
                    i2 = l + 1;
                }
            }
        }

        int i3 = 0;

        for (int m = 0; m < i; m++) {
            Slot data2 = slots.get(m);
            float f14 = data.xs()[m] - data.padL()[m];
            float f15 = data.padL()[m] + data2.w() + data.padR()[m];
            if (data2.logo()) {
                this.drawLogo(hudContext, floats[m], f3, 20.0F, 8.0F - f4);
                this.pieceLayout.piece(hudContext, "icon", f14, 0.0F, f15, 22.0F);
            } else {
                Line line = lines.get(data2.index());
                float f16 = Math.clamp(hudContext.spring("wm:in" + line.key, 0.0, 0.28, 1.0).setOwner(1.0).getFloat(), 0.0F, 1.0F);
                float getAlpha = hudContext.getAlpha;
                hudContext.getAlpha = getAlpha * f16;
                hudContext.icon(line.codepoint, floats[m] + 5.75F, f3, ICON_SIZE, ZelestaHud.A());
                ZelestaHud.txt(
                    hudContext.penalizedPathLength, hudContext, line.text, floats[m] + ICON_SIZE + 6.0F, f3, 15.0F, ZelestaHud.txtColor(), true, 0
                );
                hudContext.getAlpha = getAlpha;
                this.pieceLayout.piece(hudContext, "item" + data2.index(), f14, 0.0F, f15, 22.0F);
            }

            if (m != i - 1) {
                Slot data22 = slots.get(m + 1);
                float f17 = data.xs()[m] + data2.w() + data.padR()[m];
                float f18 = (f17 + data.xs()[m + 1] - data.padL()[m + 1]) / 2.0F;
                if (floats4[m] > 0.01F) {
                    float f19 = (floats[m] + data2.w() + floats[m + 1]) / 2.0F;
                    float getAlpha2 = hudContext.getAlpha;
                    hudContext.getAlpha = getAlpha2 * floats4[m];
                    ZelestaHud.separator(hudContext.penalizedPathLength, hudContext, separator, f19, f3);
                    hudContext.getAlpha = getAlpha2;
                }

                boolean flag = data2.logo() || data22.logo();
                this.pieceLayout.piece(hudContext, flag ? "sep:block" : "sep:row" + i3, f18 - 4.0F, 0.0F, 8.0F, 22.0F);
                if (!flag) {
                    i3++;
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Layout(List<Slot> slots, boolean[] joined, float[] xs, float[] padL, float[] padR, float width) {
        boolean starts(int i) {
            return i == 0 || !this.joined[i - 1];
        }

        boolean ends(int i) {
            return i == this.slots.size() - 1 || !this.joined[i];
        }
    }

    @Environment(EnvType.CLIENT)
    private record Slot(String key, int index, float w) {
        boolean logo() {
            return this.index < 0;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Line(String key, int codepoint, String text, boolean shown) {
    }
}
