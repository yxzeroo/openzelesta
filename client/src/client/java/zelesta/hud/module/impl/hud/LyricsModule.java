package zelesta.hud.module.impl.hud;

import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.Attachable;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.music.NowPlaying;
import zelesta.hud.render.font.SdfFont;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.setting.ColorSetting;
import zelesta.hud.setting.NumberSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class LyricsModule extends HudElement implements Attachable {
    private static final float PREVIEW_WIDTH = 230.0F;
    private static final float MAX_WIDTH = 340.0F;
    private static final float PANEL_HEIGHT = 24.0F;
    private static final float FALLBACK_FONT_SIZE = 14.5F;
    private static final float LINE_FONT_SIZE = 13.7025F;
    private static final float CUE_FONT_SIZE = 13.0F;
    private static final float MIN_SPACE_WIDTH = 5.0F;
    private static final float INDICATOR_SIDE_WIDTH = 35.0F;
    private static final float SIDE_PADDING = 8.0F;
    private static final float UNSUNG_REVEAL_OPACITY = 0.34F;
    private static final float UNSUNG_OPACITY = 0.5F;
    private static final float BACKING_VOCAL_OPACITY = 0.6F;
    private static final float CUE_OPACITY = 0.62F;
    private static final float CUE_GAP = 3.0F;
    private static final float DOT_SPACING = 5.0F;
    private static final float DOT_SIZE = 3.0F;
    private static final float DOTS_WIDTH = 14.0F;
    private static final float OUTRO_OPACITY = 0.6F;
    private static final float MARQUEE_SPEED = 22.0F;
    private static final float MARQUEE_GAP = 30.0F;
    private static final long TRANSITION_MILLIS = 220L;
    private static final long MIN_SILENT_BREAK_MILLIS = 6000L;
    private static final long MIN_CUE_BREAK_MILLIS = 1500L;
    private static final long NEXT_LINE_LOOKAHEAD_MILLIS = 700L;
    private static final String MUSIC = "music";
    private static final String SAMPLE_LYRICS_LINE = "Sample Lyrics Line";
    private final ChoiceSetting<Type> animation = this.add(
        new ChoiceSetting<>("animation", Type.REVEAL).alias("LIFT", "POP")
    );
    private final ChoiceSetting<RevealFill> revealFill = this.add(new ChoiceSetting<>("reveal_fill", RevealFill.THEME));
    private final ChoiceSetting<ColorMode> colorMode = this.add(new ChoiceSetting<>("color_mode", ColorMode.THEME));
    private final ColorSetting customColor = this.add(new ColorSetting("custom_color", -1, false));
    private final NumberSetting rainbowSpeed = this.add(new NumberSetting("rainbow_speed", 1.0, 0.1, 4.0, 0.1, ""));
    private final NumberSetting syncOffset = this.add(new NumberSetting("sync_offset", 0.0, -1500.0, 1500.0, 10.0, "zelesta.unit.ms"));
    private final BooleanSetting indicator = this.add(new BooleanSetting("indicator", true));
    private final BooleanSetting cues = this.add(new BooleanSetting("cues", true));
    public final BooleanSetting underWatermark = this.add(new BooleanSetting("under_watermark", false));
    private final PieceLayout pieceLayout;
    private final WordAnimator wordAnimator = new WordAnimator();
    private final Map<NowPlaying.LyricLine, LineLayout> layouts = new IdentityHashMap<>();
    private List<NowPlaying.LyricLine> sourceLines;
    private List<Particle> particles = List.of();
    private Particle particle;
    private int shownPage;
    private Particle previousParticle;
    private int previousPage;
    private long transitionStartMillis;
    private long transitionMillis = 220L;
    private float textX = 35.0F;
    private float textAreaWidth = 187.0F;

    public LyricsModule() {
        super("lyrics", false, Anchor.TOP, 0.0F, 106.0F);
        this.pieceLayout = this.pieces().icon(PieceLayout.Side.LEFT).build();
        this.revealFill.visibleWhen(() -> this.animation.get() == Type.REVEAL);
        this.customColor.visibleWhen(() -> this.colorMode.get() == ColorMode.CUSTOM);
        this.rainbowSpeed.visibleWhen(() -> this.colorMode.get() == ColorMode.RAINBOW);
    }

    @Override
    public int icon() {
        return 57634;
    }

    @Override
    public int dockIcon() {
        return 57634;
    }

    @Override
    public String name() {
        return "Lyrics";
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return hudContext != null && hudContext.preview || !this.particlesFor(NowPlaying.selection(NowPlaying.Source.ANY)).isEmpty();
    }

    @Override
    public String dockText(HudContext hudContext) {
        NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
        List<Particle> particles = this.particlesFor(nowPlaying);
        if (!particles.isEmpty()) {
            Particle particle = particles.get(indexAt(particles, this.syncedPositionMillis(nowPlaying)));

            return switch (particle.kind()) {
                case LINE -> particle.line().text().length() > 40 ? particle.line().text().substring(0, 37) + "..." : particle.line().text();
                case BREAK -> this.cueText(particle).isEmpty() ? "♪" : this.cueText(particle) + "...";
                case OUTRO -> "♪";
            };
        } else {
            return hudContext != null && hudContext.preview ? SAMPLE_LYRICS_LINE : "♪";
        }
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
        List<Particle> particles = this.particlesFor(nowPlaying);
        if (particles.isEmpty()) {
            return hudContext != null && hudContext.preview ? new PieceSize(PREVIEW_WIDTH, 24.0F) : new PieceSize(0.0F, 0.0F);
        } else {
            long syncedPositionMillis = this.syncedPositionMillis(nowPlaying);
            int i = indexAt(particles, syncedPositionMillis);
            Particle particle = particles.get(i);
            float f = this.contentWidth(hudContext, nowPlaying, particle, syncedPositionMillis);
            if (particle.kind() == Kind.BREAK && particle.end() - syncedPositionMillis <= NEXT_LINE_LOOKAHEAD_MILLIS && i + 1 < particles.size()) {
                f = Math.max(f, this.contentWidth(hudContext, nowPlaying, particles.get(i + 1), particle.end()));
            } else if (particle.kind() == Kind.LINE) {
                long l2 = Math.min(particle.end(), syncedPositionMillis + 220L);
                Particle particle4 = l2 == particle.end() ? particles.get(i + 1) : particle;
                if (particle4.kind() == Kind.LINE) {
                    f = Math.max(f, this.contentWidth(hudContext, nowPlaying, particle4, l2));
                }
            }

            float sidesWidth = this.sidesWidth();
            return new PieceSize(Math.clamp(f + sidesWidth, sidesWidth + 14.0F + 4.0F, 340.0F), 24.0F);
        }
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
        List<Particle> particles = this.particlesFor(nowPlaying);
        boolean flag = hudContext != null && hudContext.preview;
        if (!particles.isEmpty() || flag) {
            int indicatorColor = this.indicatorColor();
            long currentTimeMillis = System.currentTimeMillis();
            float f3 = f2 / 2.0F;
            drawPanel(hudContext, f, f2);
            this.animateSides(hudContext, f);
            if (particles.isEmpty()) {
                this.drawIndicator(hudContext, f, f3, indicatorColor, true, currentTimeMillis, 0.6F);
                ZelestaHud.txt(
                    hudContext.penalizedPathLength, hudContext, SAMPLE_LYRICS_LINE, this.textX, f3, FALLBACK_FONT_SIZE, ZelestaHud.txtColor(), false, 0
                );
            } else {
                long syncedPositionMillis = this.syncedPositionMillis(nowPlaying);
                boolean playing = nowPlaying.isPlaying();
                Particle particle = particles.get(indexAt(particles, syncedPositionMillis));
                LineLayout helper = particle.kind() == Kind.LINE ? this.layoutFor(particle.line(), hudContext) : null;
                int shownPage = helper != null ? helper.pageAt(syncedPositionMillis) : 0;
                if (particle != this.particle || shownPage != this.shownPage) {
                    this.previousParticle = this.particle;
                    this.previousPage = this.shownPage;
                    this.particle = particle;
                    this.shownPage = shownPage;
                    long l2 = shownPage == 0 ? particle.start() : (long)Math.ceil(helper.wordStart(shownPage));
                    long l3 = helper == null ? particle.end() : helper.pageEnd(shownPage, particle.end());
                    this.transitionMillis = Math.clamp((l3 - l2) / 2L, 1L, 220L);
                    this.transitionStartMillis = currentTimeMillis - Math.clamp(syncedPositionMillis - l2, 0L, this.transitionMillis);
                }

                this.drawIndicator(hudContext, f, f3, indicatorColor, playing, currentTimeMillis, equalizerLevel(helper, syncedPositionMillis));
                float f4 = Math.clamp((float)(currentTimeMillis - this.transitionStartMillis) / (float)this.transitionMillis, 0.0F, 1.0F);
                float f5 = easeOutCubic(f4);
                hudContext.clip(this.textX, 0.0F, this.textAreaWidth, f2);
                if (f4 < 1.0F && this.previousParticle != null) {
                    this.drawParticle(hudContext, nowPlaying, this.previousParticle, this.previousPage, syncedPositionMillis, f3 - 5.0F * f5, 1.0F - f5, indicatorColor, playing, currentTimeMillis);
                }

                this.drawParticle(hudContext, nowPlaying, particle, shownPage, syncedPositionMillis, f3 + 6.0F * (1.0F - f5), f5, indicatorColor, playing, currentTimeMillis);
                hudContext.unclip();
            }
        }
    }

    private List<Particle> particlesFor(NowPlaying.Track nowPlaying) {
        List<NowPlaying.LyricLine> line2s = NowPlaying.lyrics(nowPlaying);
        if (line2s != this.sourceLines) {
            this.sourceLines = line2s;
            this.particles = line2s == null ? List.of() : buildTimeline(line2s);
            this.layouts.clear();
            this.particle = null;
            this.previousParticle = null;
        }

        return this.particles;
    }

    private static List<Particle> buildTimeline(List<NowPlaying.LyricLine> line2s) {
        List<NowPlaying.LyricLine> line2s2 = new ArrayList<>();
        List<NowPlaying.LyricLine> line2s3 = new ArrayList<>();

        for (NowPlaying.LyricLine line2 : line2s) {
            if (isSungLine(line2)) {
                line2s2.add(line2);
            } else if (line2 != null && line2.text() != null && !line2.text().isBlank()) {
                line2s3.add(line2);
            }
        }

        List<Particle> particles = new ArrayList<>();
        if (line2s2.isEmpty()) {
            return particles;
        } else {
            NowPlaying.LyricLine line = null;
            long start = 0L;

            for (NowPlaying.LyricLine line22 : line2s2) {
                long l = line == null ? 0L : line.startMs();
                NowPlaying.LyricLine line23 = cueBetween(line2s3, l, line22.startMs(), line == null);
                long start2 = line == null ? 0L : (line23 != null ? line23.startMs() : NowPlaying.displayEndMs(line));
                start2 = Math.clamp(start2, l, line22.startMs());
                long l2 = line == null ? 1L : (line23 != null ? MIN_CUE_BREAK_MILLIS : MIN_SILENT_BREAK_MILLIS);
                boolean flag = line22.startMs() - start2 >= l2;
                if (line != null) {
                    addIfNonEmpty(particles, new Particle(Kind.LINE, start, flag ? start2 : line22.startMs(), line, null));
                }

                if (flag) {
                    addIfNonEmpty(
                        particles,
                        new Particle(Kind.BREAK, start2, line22.startMs(), null, line23 != null ? line23.text() : MUSIC)
                    );
                }

                start = line22.startMs();
                line = line22;
            }

            long end = Math.max(start + 1L, NowPlaying.displayEndMs(line));
            particles.add(new Particle(Kind.LINE, start, end, line, null));
            particles.add(new Particle(Kind.OUTRO, end, Long.MAX_VALUE, null, null));
            return particles;
        }
    }

    private static void addIfNonEmpty(List<Particle> particles, Particle particle) {
        if (particle.end() > particle.start()) {
            particles.add(particle);
        }
    }

    private static NowPlaying.LyricLine cueBetween(List<NowPlaying.LyricLine> line2s, long l, long l2, boolean flag) {
        for (NowPlaying.LyricLine line : line2s) {
            if ((line.startMs() > l || flag) && line.startMs() < l2) {
                return line;
            }
        }

        return null;
    }

    private static int indexAt(List<Particle> particles, long l) {
        for (int i = 0; i < particles.size(); i++) {
            if (l < particles.get(i).end()) {
                return i;
            }
        }

        return particles.size() - 1;
    }

    private static boolean isSungLine(NowPlaying.LyricLine line) {
        return line != null
            && !line.isInstrumental()
            && line.text() != null
            && !line.text().isBlank()
            && line.words() != null
            && line.words().length > 0;
    }

    private String cueText(Particle particle) {
        return this.cues.isOn() && particle.cue() != null ? particle.cue() : "";
    }

    private long syncedPositionMillis(NowPlaying.Track nowPlaying) {
        return Math.max(0L, NowPlaying.getSessionPositionMs(nowPlaying)) + (long)this.syncOffset.floatValue();
    }

    private int indicatorColor() {
        return switch (this.colorMode.get()) {
            case THEME -> ZelestaHud.A();
            case CUSTOM -> this.customColor.getColor();
            case RAINBOW -> {
                float f = (float)(System.currentTimeMillis() % 20000L) / 20000.0F * 4.0F * this.rainbowSpeed.floatValue() % 1.0F;
                yield Color.HSBtoRGB(f, 0.75F, 1.0F);
            }
        };
    }

    private float sideWidth(boolean flag) {
        return flag && this.indicator.isOn() ? 35.0F : 8.0F;
    }

    private float sidesWidth() {
        return this.sideWidth(true) + this.sideWidth(false);
    }

    private void animateSides(HudContext hudContext, float f) {
        boolean iconRight = this.pieceLayout.iconRight();
        this.textX = hudContext.animate("lyrics:lead", this.sideWidth(!iconRight), 0.34, 0.9);
        this.textAreaWidth = Math.max(10.0F, f - this.textX - hudContext.animate("lyrics:trail", this.sideWidth(iconRight), 0.34, 0.9));
    }

    private float contentWidth(HudContext hudContext, NowPlaying.Track nowPlaying, Particle particle, long l) {
        return switch (particle.kind()) {
            case LINE -> {
                LineLayout helper = this.layoutFor(particle.line(), hudContext);
                yield helper.pageWidth(helper.pageAt(l));
            }
            case BREAK -> breakWidth(hudContext, this.cueText(particle));
            case OUTRO -> ZelestaHud.measureText(hudContext, outroText(nowPlaying), 13.0F, false) + 4.0F;
        };
    }

    private static float breakWidth(HudContext hudContext, String text) {
        return (text.isEmpty() ? 0.0F : ZelestaHud.measureText(hudContext, text, 13.0F, false) + 3.0F) + 14.0F;
    }

    private static String outroText(NowPlaying.Track nowPlaying) {
        String text = nowPlaying.message() != null ? nowPlaying.message() : "";
        String text2 = nowPlaying.artist() != null ? nowPlaying.artist().trim() : "";
        return text2.isEmpty() ? text : text + "  ·  " + text2;
    }

    private static float equalizerLevel(LineLayout helper, long l) {
        if (helper == null) {
            return 0.3F;
        } else {
            float progressAt = helper.progressAt(l);
            if (progressAt >= 1.0F) {
                return 0.45F;
            } else {
                double d = Math.max(0.0, l - helper.wordStart(helper.wordAt(progressAt)));
                return 0.45F + 0.55F * (float)Math.exp(-d / 240.0);
            }
        }
    }

    private LineLayout layoutFor(NowPlaying.LyricLine line, HudContext hudContext) {
        LineLayout ifAbsent = this.layouts.computeIfAbsent(line, line22 -> new LineLayout(line22, hudContext));
        ifAbsent.paginate(340.0F - this.sidesWidth());
        return ifAbsent;
    }

    private void drawParticle(
        HudContext hudContext,
        NowPlaying.Track nowPlaying,
        Particle particle,
        int i,
        long l,
        float f,
        float f2,
        int i2,
        boolean flag,
        long l2
    ) {
        if (!(f2 <= 0.01F)) {
            switch (particle.kind()) {
                case LINE:
                    this.drawLine(hudContext, this.layoutFor(particle.line(), hudContext), i, l, f, f2, i2);
                    break;
                case BREAK:
                    this.drawBreak(hudContext, particle, l, f, f2, i2, flag, l2);
                    break;
                case OUTRO:
                    this.drawOutro(hudContext, outroText(nowPlaying), f, f2, l2);
            }
        }
    }

    private void drawLine(HudContext hudContext, LineLayout helper, int i, long l, float f, float f2, int i2) {
        if (i < helper.wordCount) {
            Type type = this.animation.get();
            int i3 = type == Type.REVEAL && this.revealFill.get() == RevealFill.WHITE ? -1 : i2;
            float f3 = l < helper.line.startMs() ? -1.0F : helper.progressAt(l);
            SdfFont textRenderer = lyricFont(hudContext);
            float f4 = textRenderer != null ? textRenderer.centeredBaseline(f, LINE_FONT_SIZE) : f;
            int txtColor = ZelestaHud.txtColor();

            for (int j = i; j < helper.wordCount && helper.pages[j] == i; j++) {
                String text = helper.words[j];
                float f5 = this.textX + helper.wordOffsets[j] - helper.wordOffsets[i];
                float f6 = hudContext.getAlpha * f2 * (helper.backing[j] ? 0.6F : 1.0F);
                int baseColor = ArgbUtil.fade(txtColor, f6);
                int highlightColor = ArgbUtil.fade(i3, f6);
                int dimColor = ArgbUtil.fade(baseColor, type == Type.REVEAL ? UNSUNG_REVEAL_OPACITY : 0.5F);
                boolean flag = f3 >= helper.ends[j];
                boolean flag2 = !flag && f3 >= helper.starts[j];
                int color = flag ? (type == Type.REVEAL ? highlightColor : baseColor) : dimColor;
                if (flag2) {
                    float f7 = f3 - helper.starts[j];
                    float progress = Math.clamp(f7 / Math.max(1.0E-4F, helper.ends[j] - helper.starts[j]), 0.0F, 1.0F);
                    if (textRenderer != null) {
                        this.wordAnimator.configure(type, progress, f7 * (float)helper.vocalMs, baseColor, dimColor, highlightColor);
                        textRenderer.drawAnimated(
                            hudContext.penalizedPathLength, text, f5, f4 - textRenderer.getAscent(LINE_FONT_SIZE), LINE_FONT_SIZE, 0.0F, baseColor, this.wordAnimator
                        );
                        continue;
                    }

                    color = type == Type.REVEAL ? ArgbUtil.lerp(dimColor, highlightColor, progress) : baseColor;
                }

                if (textRenderer != null) {
                    textRenderer.drawAtBaseline(hudContext.penalizedPathLength, text, f5, f4, LINE_FONT_SIZE, color);
                } else {
                    ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f5, f, FALLBACK_FONT_SIZE, color, true, 0);
                }
            }
        }
    }

    private void drawBreak(HudContext hudContext, Particle particle, long l, float f, float f2, int i, boolean flag, long l2) {
        float f3 = hudContext.getAlpha * f2;
        int txtColor = ZelestaHud.txtColor();
        float f4 = Math.clamp((float)(l - particle.start()) / (float)Math.max(1L, particle.end() - particle.start()), 0.0F, 1.0F);
        String cueText = this.cueText(particle);
        float textX = this.textX;
        if (!cueText.isEmpty()) {
            float f6 = flag ? 0.85F + 0.15F * (float)Math.sin(l2 / 1000.0 * Math.PI * 2.0 / 2.4) : 0.85F;
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, cueText, textX, f, 13.0F, ArgbUtil.fade(txtColor, f3 * CUE_OPACITY * f6), false, 0);
            textX += ZelestaHud.measureText(hudContext, cueText, 13.0F, false) + 3.0F;
        }

        for (int j = 0; j < 3; j++) {
            float f7 = smoothstep(f4 * 3.0F - j);
            float f8 = 3.0F + 0.6F * f7;
            float f9 = textX + j * 5.0F + (3.0F - f8) * 0.5F;
            ZelestaHud.rr(
                hudContext.penalizedPathLength,
                f9,
                f - f8 * 0.5F,
                f8,
                f8,
                f8 * 0.5F,
                ArgbUtil.lerp(txtColor, i, f7),
                f3 * (0.3F + 0.7F * f7)
            );
        }
    }

    private void drawOutro(HudContext hudContext, String text, float f, float f2, long l) {
        if (!text.isEmpty()) {
            int color = ArgbUtil.fade(ZelestaHud.txtColor(), hudContext.getAlpha * f2 * 0.6F);
            float f3 = ZelestaHud.measureText(hudContext, text, 13.0F, false);
            if (f3 <= this.textAreaWidth) {
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, this.textX, f, 13.0F, color, false, 0);
            } else {
                float f4 = f3 + MARQUEE_GAP;
                float f5 = (float)l / 1000.0F * MARQUEE_SPEED % f4;
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, this.textX - f5, f, 13.0F, color, false, 0);
                ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, this.textX - f5 + f4, f, 13.0F, color, false, 0);
            }
        }
    }

    private void drawIndicator(HudContext hudContext, float f, float f2, int i, boolean flag, long l, float f3) {
        if (this.indicator.isOn()) {
            boolean iconRight = this.pieceLayout.iconRight();
            float f4 = hudContext.animate("lyrics:ex", iconRight ? f - 24.0F : 12.0F, 0.34, 0.9);
            float f5 = hudContext.animate("lyrics:divider", iconRight ? f - 29.0F : 27.0F, 0.34, 0.9);
            float f6 = flag ? f3 : 0.0F;
            float f7 = 2.5F + f6 * (float)Math.abs(Math.sin(l / 180.0)) * 7.0F;
            float f8 = 3.0F + f6 * (float)Math.abs(Math.cos(l / 150.0)) * 9.0F;
            float f9 = 2.5F + f6 * (float)Math.abs(Math.sin(l / 210.0)) * 8.0F;
            ZelestaHud.rr(hudContext.penalizedPathLength, f4, f2 + 4.0F - f7, 2.0F, f7, 1.0F, i);
            ZelestaHud.rr(hudContext.penalizedPathLength, f4 + 4.0F, f2 + 4.0F - f8, 2.0F, f8, 1.0F, i);
            ZelestaHud.rr(hudContext.penalizedPathLength, f4 + 8.0F, f2 + 4.0F - f9, 2.0F, f9, 1.0F, i);
            ZelestaHud.rr(hudContext.penalizedPathLength, f5, f2 - 6.0F, 1.0F, 12.0F, 0.5F, 704643071);
            this.pieceLayout.piece(hudContext, "icon", f4 - 3.0F, f2 - 8.0F, 19.0F, 16.0F);
        }
    }

    private static void drawPanel(HudContext hudContext, float f, float f2) {
        boolean glass = ZelestaHud.isGlass();
        if (glass) {
            ZelestaHud.drawHudGlass(hudContext, 0.0F, 0.0F, f, f2, 8.0F);
        }

        ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, 0.0F, f, f2, 8.0F, ZelestaHud.tileFill());
    }

    private static SdfFont lyricFont(HudContext hudContext) {
        return hudContext.bold != null ? hudContext.bold : (hudContext.semibold != null ? hudContext.semibold : hudContext.medium);
    }

    private static float smoothstep(float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F);
        return f2 * f2 * (3.0F - 2.0F * f2);
    }

    private static float easeOutCubic(float f) {
        float f2 = 1.0F - Math.clamp(f, 0.0F, 1.0F);
        return 1.0F - f2 * f2 * f2;
    }

    @Environment(EnvType.CLIENT)
    private static final class LineLayout {
        final NowPlaying.LyricLine line;
        final String[] words;
        final int wordCount;
        final float[] widths;
        final float[] wordOffsets;
        final float[] starts;
        final float[] ends;
        final boolean[] backing;
        final int[] pages;
        final float total;
        final long vocalMs;
        float pagedFor = -1.0F;

        LineLayout(NowPlaying.LyricLine line, HudContext hudContext) {
            this.line = line;
            this.words = line.words();
            this.wordCount = this.words.length;
            this.widths = new float[this.wordCount];
            this.wordOffsets = new float[this.wordCount];
            this.starts = new float[this.wordCount];
            this.ends = new float[this.wordCount];
            this.backing = new boolean[this.wordCount];
            this.pages = new int[this.wordCount];
            this.vocalMs = Math.max(1L, NowPlaying.vocalEndMs(line) - line.startMs());
            SdfFont textRenderer = LyricsModule.lyricFont(hudContext);
            float f = textRenderer != null ? Math.max(5.0F, textRenderer.getWidth(" ", LINE_FONT_SIZE) * 1.15F) : 5.0F;
            float f2 = 0.0F;
            int i = 0;

            for (int j = 0; j < this.wordCount; j++) {
                String text = this.words[j];
                this.widths[j] = textRenderer != null ? textRenderer.getWidth(text, LINE_FONT_SIZE) : ZelestaHud.measureText(hudContext, text, FALLBACK_FONT_SIZE, true);
                this.wordOffsets[j] = f2;
                f2 += this.widths[j] + f;
                int i2 = countChar(text, '(');
                this.backing[j] = i > 0 || i2 > 0;
                i = Math.max(0, i + i2 - countChar(text, ')'));
            }

            this.total = Math.max(0.0F, f2 - f);
            if (line.hasWordTimings()) {
                for (int k = 0; k < this.wordCount; k++) {
                    this.starts[k] = Math.clamp((float)(line.wordStartMs()[k] - line.startMs()) / (float)this.vocalMs, 0.0F, 1.0F);
                    this.ends[k] = Math.clamp(
                        (float)(line.wordEndMs()[k] - line.startMs()) / (float)this.vocalMs, this.starts[k], 1.0F
                    );
                }
            } else {
                float f3 = 0.0F;

                for (int l = 0; l < this.wordCount; l++) {
                    f3 += this.pauseWeight(l) + Math.max(1, NowPlaying.syllables(this.words[l]));
                }

                float f4 = 0.0F;

                for (int m = 0; m < this.wordCount; m++) {
                    float f5 = f4 + this.pauseWeight(m);
                    this.starts[m] = f5 / f3;
                    f4 = f5 + Math.max(1, NowPlaying.syllables(this.words[m]));
                    this.ends[m] = f4 / f3;
                }
            }
        }

        private static int countChar(String text, char c) {
            int i = 0;

            for (int j = 0; j < text.length(); j++) {
                if (text.charAt(j) == c) {
                    i++;
                }
            }

            return i;
        }

        private float pauseWeight(int i) {
            if (i == 0) {
                return 0.0F;
            } else {
                String text = this.words[i - 1];
                if (!text.endsWith(",") && !text.endsWith(";") && !text.endsWith(":") && !text.endsWith("—")) {
                    return !text.endsWith(".") && !text.endsWith("!") && !text.endsWith("?") ? 0.0F : 1.2F;
                } else {
                    return 0.6F;
                }
            }
        }

        void paginate(float pagedFor) {
            if (pagedFor != this.pagedFor) {
                this.pagedFor = pagedFor;
                float f = this.total / Math.max(1.0F, (float)Math.ceil(this.total / pagedFor));
                int i = 0;

                for (int j = 0; j < this.wordCount; j++) {
                    float f2 = this.wordOffsets[j] - this.wordOffsets[i];
                    boolean flag = f2 + this.widths[j] > pagedFor || this.total > pagedFor && f2 + this.widths[j] * 0.5F > f;
                    if (j > i && flag) {
                        i = j;
                    }

                    this.pages[j] = i;
                }
            }
        }

        float progressAt(long l) {
            return Math.clamp((float)(l - this.line.startMs()) / (float)this.vocalMs, 0.0F, 1.0F);
        }

        int wordAt(float f) {
            int i = 0;
            int i2 = 0;

            while (i2 < this.wordCount && f >= this.starts[i2]) {
                i = i2++;
            }

            return i;
        }

        double wordStart(int i) {
            return this.line.startMs() + (double)this.starts[i] * this.vocalMs;
        }

        int pageAt(long l) {
            return this.wordCount == 0 ? 0 : this.pages[this.wordAt(this.progressAt(l))];
        }

        long pageEnd(int i, long l) {
            int i2 = i + 1;

            while (i2 < this.wordCount && this.pages[i2] == i) {
                i2++;
            }

            return i2 < this.wordCount ? Math.min(l, (long)Math.ceil(this.wordStart(i2))) : l;
        }

        float pageWidth(int i) {
            float f = 0.0F;

            for (int j = i; j < this.wordCount && this.pages[j] == i; j++) {
                f = this.wordOffsets[j] + this.widths[j] - this.wordOffsets[i];
            }

            return f;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class WordAnimator implements SdfFont.ApplyFunction {
        private static final float FADE_WIDTH = 1.6F;
        private static final float POP_ATTACK_MILLIS = 70.0F;
        private static final float POP_DECAY_MILLIS = 280.0F;
        private Type type;
        private float progress;
        private float elapsedMillis;
        private int baseColor;
        private int dimColor;
        private int highlightColor;

        void configure(Type type, float progress, float elapsedMillis, int baseColor, int dimColor, int highlightColor) {
            this.type = type;
            this.progress = progress;
            this.elapsedMillis = elapsedMillis;
            this.baseColor = baseColor;
            this.dimColor = dimColor;
            this.highlightColor = highlightColor;
        }

        @Override
        public void apply(int i, int i2, SdfFont.GlyphRun helper) {
            helper.x = 0.0F;
            helper.y = 0.0F;
            helper.scaleFactor = 1.0F;
            helper.angle = 0.0F;
            switch (this.type) {
                case REVEAL:
                    float f = Math.clamp((this.progress * (i2 + 1.6F) - i) / 1.6F, 0.0F, 1.0F);
                    helper.getColor = ArgbUtil.lerp(this.dimColor, this.highlightColor, LyricsModule.smoothstep(f));
                    break;
                case POP:
                    float f2 = LyricsModule.smoothstep(this.elapsedMillis / 70.0F);
                    float f3 = f2 * (float)Math.exp(-Math.max(0.0F, this.elapsedMillis - 70.0F) / POP_DECAY_MILLIS);
                    helper.scaleFactor = 1.0F + 0.07F * f3;
                    helper.y = -0.8F * f3;
                    helper.getColor = ArgbUtil.lerp(this.baseColor, this.highlightColor, 0.35F + 0.65F * f3);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Kind {
        LINE,
        BREAK,
        OUTRO;
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Kind kind, long start, long end, NowPlaying.LyricLine line, String cue) {
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        REVEAL,
        POP;
    }

    @Environment(EnvType.CLIENT)
    public static enum ColorMode {
        THEME,
        CUSTOM,
        RAINBOW;
    }

    @Environment(EnvType.CLIENT)
    public static enum RevealFill {
        THEME,
        WHITE;
    }
}
