package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.text.MutableText;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.hud.music.NowPlaying;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Text Lyrics",
    category = Category.RENDER,
    desc = "3D synced lyrics"
)
@Environment(EnvType.CLIENT)
public class TextLyrics extends Module {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/TextLyrics");
    private static final StyleSpriteSource ONEST_FONT = new Font(Identifier.of("zelesta", "lyrics_onest"));
    private static final StyleSpriteSource UNBOUNDED_FONT = new Font(Identifier.of("zelesta", "lyrics_unbounded"));
    private static final long LOCAL_RELOAD_INTERVAL_MS = 4000L;
    private static final String LOCAL = "local";
    private static final int FULL_BRIGHT_LIGHT = 15728880;
    private static final float LINE_HEIGHT = 10.0F;
    private static final float MAX_BASE_SCALE = 0.025F;
    private static final float BOB_AMPLITUDE = 0.06F;
    private static final long FADE_OUT_NANOS = 300000000L;
    private static final long LINE_LINGER_MS = 350L;
    private static final long REVEAL_LEAD_MS = 250L;
    private static final float MAX_EXIT_MS = 360.0F;
    private static final double POP_SECONDS = 0.28;
    private static final int MAX_SCATTERED_VERSES = 10;
    private static final float HISTORY_LIFT = 0.5F;
    private static final float GLOW_SPREAD = 1.1F;
    private static final int GLOW_RINGS = 3;
    private static final float OUTLINE_OFFSET = 0.6F;
    private static final float[][] SPOT_PRESETS = new float[][]{
        {0.28F, 0.36F}, {0.72F, 0.32F}, {0.38F, 0.64F}, {0.64F, 0.58F}, {0.24F, 0.52F}, {0.56F, 0.42F}
    };
    private static final Transform IDENTITY_TRANSFORM = new Transform(1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    public final ModeSetting display = new ModeSetting(this, "Display", "Scattered", "Full verse", "Word by word");
    public final ModeSetting fontMode = new ModeSetting(this, "Font", "Onest", "Unbounded", "Vanilla");
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Solid", "Gradient", "Rainbow");
    public final ColorSetting color = new ColorSetting(this, "Color", -1)
        .setVisible(() -> this.colorMode.is("Solid") || this.colorMode.is("Gradient"));
    public final ColorSetting color2 = new ColorSetting(this, "Color 2", -1276673)
        .setVisible(() -> this.colorMode.is("Gradient") || this.display.is("Scattered"));
    public final BooleanSetting gradientFlow = new BooleanSetting(this, "Gradient flow", false)
        .setVisible(() -> this.colorMode.is("Gradient"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow Speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ModeSetting entrance = new ModeSetting(this, "Entrance", "Fade", "Slide", "Pop", "Zoom", "Flip", "None");
    public final ModeSetting exit = new ModeSetting(this, "Exit", "Fade", "Float", "Shrink", "Disintegrate", "None");
    public final ModeSetting wordAnimation = new ModeSetting(this, "Word animation", "Pop", "Fade", "Slide", "Wave", "None")
        .setVisible(() -> !this.display.is("Full verse"));
    public final SliderSetting entranceMs = new SliderSetting(this, "Entrance ms", 700.0F, 100.0F, 1400.0F, 50.0F);
    public final SliderSetting exitMs = new SliderSetting(this, "Exit ms", 300.0F, 100.0F, 1400.0F, 50.0F);
    public final SliderSetting wordMs = new SliderSetting(this, "Word ms", 160.0F, 50.0F, 500.0F, 10.0F)
        .setVisible(() -> !this.display.is("Full verse"));
    public final SliderSetting strength = new SliderSetting(this, "Strength", 100.0F, 0.0F, 200.0F, 5.0F);
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", false);
    public final SliderSetting glowPower = new SliderSetting(this, "Glow power", 35.0F, 0.0F, 100.0F, 5.0F)
        .setVisible(() -> this.glow.getValue());
    public final BooleanSetting shadow = new BooleanSetting(this, "Shadow", false);
    public final BooleanSetting outline = new BooleanSetting(this, "Outline", false);
    public final ColorSetting outlineColor = new ColorSetting(this, "Outline Color", -15135702).setVisible(() -> this.outline.getValue());
    public final SliderSetting distance = new SliderSetting(this, "Distance", 6.0F, 2.0F, 40.0F, 0.5F);
    public final SliderSetting height = new SliderSetting(this, "Height", 0.6F, -2.0F, 4.0F, 0.1F);
    public final SliderSetting size = new SliderSetting(this, "Text size", 100.0F, 50.0F, 200.0F, 5.0F);
    public final SliderSetting opacity = new SliderSetting(this, "Text opacity", 100.0F, 10.0F, 100.0F, 5.0F);
    public final SliderSetting wrap = new SliderSetting(this, "Wrap width", 280.0F, 80.0F, 600.0F, 10.0F);
    public final BooleanSetting follow = new BooleanSetting(this, "Follow camera", false);
    public final SliderSetting smoothing = new SliderSetting(this, "Follow smoothing", 90.0F, 0.0F, 500.0F, 10.0F)
        .setVisible(() -> this.follow.getValue());
    public final BooleanSetting facePlayer = new BooleanSetting(this, "Face player", true);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", false);
    public final SliderSetting historyCount = new SliderSetting(this, "History lines", 0.0F, 0.0F, 3.0F, 1.0F)
        .setVisible(() -> !this.display.is("Scattered"));
    public final SliderSetting historyTime = new SliderSetting(this, "History time", 3.0F, 0.5F, 8.0F, 0.5F)
        .setVisible(() -> !this.display.is("Scattered") && this.historyCount.getValue() > 0.0F);
    public final SliderSetting historyAlpha = new SliderSetting(this, "History alpha", 45.0F, 10.0F, 100.0F, 5.0F)
        .setVisible(() -> !this.display.is("Scattered") && this.historyCount.getValue() > 0.0F);
    public final SliderSetting scatterWords = new SliderSetting(this, "Scatter words", 2.0F, 1.0F, 4.0F, 1.0F)
        .setVisible(() -> this.display.is("Scattered"));
    public final SliderSetting scatterSpread = new SliderSetting(this, "Scatter spread", 100.0F, 20.0F, 250.0F, 5.0F)
        .setVisible(() -> this.display.is("Scattered"));
    public final SliderSetting scatterTilt = new SliderSetting(this, "Scatter tilt", 18.0F, 0.0F, 45.0F, 1.0F)
        .setVisible(() -> this.display.is("Scattered"));
    public final BooleanSetting emphasis = new BooleanSetting(this, "Emphasis", true).setVisible(() -> this.display.is("Scattered"));
    public final SliderSetting syncOffset = new SliderSetting(this, "Sync offset ms", 0.0F, -1500.0F, 1500.0F, 10.0F);
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final Deque<Verse> verseHistory = new ArrayDeque<>();
    private final List<Verse> scatteredVerses = new ArrayList<>();
    private final ArrayDeque<Phrase> pendingPhrases = new ArrayDeque<>();
    private final Random random = new Random();
    private final Vector3f lineDirection = new Vector3f();
    private final Vector3f cameraRight = new Vector3f();
    private final Vector3f cameraUp = new Vector3f();
    private Verse verse;
    private Verse exitingVerse;
    private NowPlaying.LyricLine lyricLine;
    private NowPlaying.LyricLine lyricLine2;
    private String songKey = "";
    private long lastPollNanos;
    private long lastPositionMs;
    private long lyricsLostNanos;
    private float exitDurationMs;
    private int lastSpotIndex = -1;
    private float projectionScaleX = 1.0F;
    private float projectionScaleY = 1.0F;
    private long lastLocalCheckMs;
    private List<NowPlaying.LyricLine> localLyrics;

    public static TextLyrics get() {
        return Instance.get(TextLyrics.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetLyrics();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetLyrics();
        this.localLyrics = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetLyrics();
        this.localLyrics = null;
    }

    public void renderWorld(Matrix4f matrix4f, Matrix4f matrix4f2, float f) {
        if (this.isEnabled() && mc.player != null && mc.world != null) {
            LyricsSnapshot lyrics = this.currentLyrics();
            if (lyrics == null) {
                this.resetLyrics();
            } else {
                long nanoTime = System.nanoTime();
                double d = this.lastPollNanos == 0L ? 0.0 : (nanoTime - this.lastPollNanos) / 1.0E9;
                boolean flag = this.lastPollNanos != 0L
                    && (lyrics.position() < this.lastPositionMs - 500L || lyrics.position() - this.lastPositionMs > (nanoTime - this.lastPollNanos) / 1000000L + 1500L);
                if (!lyrics.key().equals(this.songKey) || flag) {
                    this.resetLyrics();
                    this.songKey = lyrics.key();
                }

                this.lastPositionMs = lyrics.position();
                this.lastPollNanos = nanoTime;
                Camera camera = mc.gameRenderer.getCamera();
                Vec3d cameraPos = camera.getCameraPos();
                this.updateCameraBasis(camera, matrix4f2);
                long l = lyrics.position() + this.syncOffset.getValue().longValue();
                NowPlaying.LyricLine line = lyrics.playing() ? activeLineAt(lyrics.lines(), l) : null;
                double d2 = nanoTime / 1.0E9;
                List<VerseDraw> datas = this.display.is("Scattered")
                    ? this.scatteredFrame(line, l, nanoTime, d2, cameraPos)
                    : this.verseFrame(line, l, nanoTime, d, cameraPos);
                if (!datas.isEmpty()) {
                    Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                    GpuBufferSlice shaderFog = RenderSystem.getShaderFog();
                    RenderSystem.setShaderFog(mc.gameRenderer.fogRenderer.getFogBuffer(FogType.NONE));

                    try {
                        for (int i = 0; i < 2; i++) {
                            for (VerseDraw data : datas) {
                                this.drawVersePass(matrix4f, data, cameraPos, i, d2, immediate);
                            }
                        }

                        immediate.draw();

                        for (int j = 2; j < 4; j++) {
                            for (VerseDraw data2 : datas) {
                                this.drawVersePass(matrix4f, data2, cameraPos, j, d2, immediate);
                            }

                            immediate.draw();
                        }
                    } finally {
                        RenderSystem.setShaderFog(shaderFog);
                    }
                }
            }
        }
    }

    private List<VerseDraw> verseFrame(NowPlaying.LyricLine lyricLine, long l, long retired, double d, Vec3d start) {
        if (!this.scatteredVerses.isEmpty() || !this.pendingPhrases.isEmpty()) {
            this.scatteredVerses.clear();
            this.pendingPhrases.clear();
            this.lyricLine2 = null;
        }

        if (lyricLine == null) {
            if (this.lyricsLostNanos == 0L) {
                this.lyricsLostNanos = retired;
            }

            if (retired - this.lyricsLostNanos >= 300000000L) {
                this.verse = null;
                this.exitingVerse = null;
                this.verseHistory.clear();
                this.lyricLine = null;
            }
        } else {
            this.lyricsLostNanos = 0L;
            if (this.lyricLine == null || !isSameLine(this.lyricLine, lyricLine)) {
                this.exitingVerse = null;
                this.exitDurationMs = 0.0F;
                if (this.verse != null) {
                    this.verse.retired = retired;
                    this.verse.retiredAlpha = this.entranceTransform(
                            (float)(retired - this.verse.born) / 1000000.0F, this.verse.entranceBudget
                        )
                        .alpha();
                    this.verse.visibleWord = Integer.MAX_VALUE;
                    this.verse.settledWord = Integer.MAX_VALUE;
                    this.verse.wordProgress = 1.0F;
                    if (this.historyCount.getValue() > 0.0F) {
                        this.verseHistory.addFirst(this.verse);
                    } else {
                        this.exitingVerse = this.verse;
                        this.exitDurationMs = Math.min(
                            this.exitMs.getValue(),
                            Math.min(this.entranceMs.getValue() * 0.32F, (float)(lyricLine.endMs() - lyricLine.startMs()) * 0.15F)
                        );
                    }
                }

                this.lyricLine = lyricLine;
                this.verse = this.createVerse(lyricLine, retired, start);
            }
        }

        while (this.verseHistory.size() > this.historyCount.getValue().intValue()) {
            this.verseHistory.removeLast();
        }

        this.verseHistory.removeIf(verse -> (retired - verse.retired) / 1.0E9 >= this.historyTime.getValue().floatValue());
        if (this.verse != null && this.lyricsLostNanos == 0L) {
            this.layoutVerse(this.verse);
            if (this.follow.getValue()) {
                float smoothing = this.smoothing.getValue();
                Vec3d vec3d = this.placeVerse(this.verse, start);
                this.verse
                    .position
                    .lerp(
                        new Vector3d(vec3d.x, vec3d.y, vec3d.z),
                        !(smoothing <= 0.0F) && !(d > 0.5) ? 1.0 - Math.exp(-d * 1000.0 / smoothing) : 1.0
                    );
            }

            this.faceVerse(this.verse, start);
            if (this.display.is("Word by word")) {
                this.updateWordProgress(this.verse, l);
            } else {
                this.verse.visibleWord = Integer.MAX_VALUE;
                this.verse.settledWord = Integer.MAX_VALUE;
                this.verse.wordProgress = 1.0F;
            }
        }

        List<VerseDraw> datas = new ArrayList<>(this.verseHistory.size() + 2);
        float alpha = this.lyricsLostNanos == 0L ? 1.0F : 1.0F - easeOutCubic((float)(retired - this.lyricsLostNanos) / 3.0E8F);
        int i = this.verseHistory.size();
        Iterator<Verse> descendingIterator = this.verseHistory.descendingIterator();

        while (descendingIterator.hasNext()) {
            Verse verse4 = descendingIterator.next();
            this.layoutVerse(verse4);
            this.faceVerse(verse4, start);
            float f2 = (float)(retired - verse4.retired) / 1000000.0F;
            float f3 = this.historyTime.getValue() * 1000.0F;
            float f4 = Math.min(this.exitMs.getValue(), f3);
            Transform transform = this.exitTransform(Math.max(0.0F, f2 - (f3 - f4)), f4);
            float alpha2 = alpha * verse4.retiredAlpha * this.historyAlpha.getValue() / 100.0F;
            datas.add(new VerseDraw(verse4, transform, alpha2, i-- * 0.5F * easeOutCubic(f2 / 400.0F)));
        }

        if (this.exitingVerse != null) {
            this.layoutVerse(this.exitingVerse);
            this.faceVerse(this.exitingVerse, start);
            float f5 = (float)(retired - this.exitingVerse.retired) / 1000000.0F;
            if (f5 >= this.exitDurationMs) {
                this.exitingVerse = null;
            } else {
                datas.add(
                    new VerseDraw(this.exitingVerse, this.exitTransform(f5, this.exitDurationMs), alpha * this.exitingVerse.retiredAlpha, 0.0F)
                );
            }
        }

        if (this.verse != null && this.exitingVerse == null) {
            datas.add(
                new VerseDraw(
                    this.verse,
                    this.entranceTransform((float)(retired - this.verse.born) / 1000000.0F - this.exitDurationMs, this.verse.entranceBudget),
                    alpha,
                    0.0F
                )
            );
        }

        return datas;
    }

    private List<VerseDraw> scatteredFrame(NowPlaying.LyricLine line, long l, long retired, double d, Vec3d start) {
        if (this.verse != null || this.exitingVerse != null || !this.verseHistory.isEmpty()) {
            this.verse = null;
            this.exitingVerse = null;
            this.verseHistory.clear();
            this.lyricLine = null;
        }

        float f = Math.max(100.0F, this.exitMs.getValue());
        if (line == null) {
            if (this.lyricsLostNanos == 0L) {
                this.lyricsLostNanos = retired;
            }

            if (retired - this.lyricsLostNanos >= 300000000L) {
                this.pendingPhrases.clear();
                this.lyricLine2 = null;
                this.retireScatteredVerses(retired);
            }
        } else {
            this.lyricsLostNanos = 0L;
            if (this.lyricLine2 == null || !isSameLine(this.lyricLine2, line)) {
                this.lyricLine2 = line;
                this.pendingPhrases.clear();
                this.pendingPhrases.addAll(this.splitIntoPhrases(line));
            }

            while (!this.pendingPhrases.isEmpty() && this.pendingPhrases.peekFirst().spawnMs() <= l) {
                this.spawnPhrase(this.pendingPhrases.pollFirst(), line, retired, start);
            }
        }

        for (Verse scatteredVerse : this.scatteredVerses) {
            if (scatteredVerse.retired == 0L && line != null && l > scatteredVerse.lineEndMs + LINE_LINGER_MS) {
                scatteredVerse.retired = retired;
            }

            if (this.lyricsLostNanos == 0L) {
                updatePhraseReveal(scatteredVerse, l);
            }
        }

        this.scatteredVerses.removeIf(verse -> verse.retired != 0L && (float)(retired - verse.retired) / 1000000.0F >= f);
        float alpha = this.lyricsLostNanos == 0L ? 1.0F : 1.0F - easeOutCubic((float)(retired - this.lyricsLostNanos) / 3.0E8F);
        List<VerseDraw> datas = new ArrayList<>(this.scatteredVerses.size());

        for (Verse verse5 : this.scatteredVerses) {
            this.layoutVerse(verse5);
            float scale = 1.0F + 0.35F * (1.0F - easeOutCubic((float)((d - verse5.born / 1.0E9) / POP_SECONDS)));
            Transform transform = verse5.retired == 0L
                ? new Transform(1.0F, scale, 0.0F, 0.0F, 0.0F, 0.0F)
                : this.exitTransform((float)(retired - verse5.retired) / 1000000.0F, f);
            datas.add(new VerseDraw(verse5, transform, alpha, (float)Math.sin(d / 0.9 + verse5.bobPhase) * 0.06F));
        }

        return datas;
    }

    private void drawVersePass(Matrix4f matrix4f, VerseDraw data, Vec3d vec, int i, double d, Immediate immediate) {
        if ((i != 0 || this.glow.getValue()) && (i != 1 || this.shadow.getValue()) && (i != 2 || this.outline.getValue())) {
            Verse verse = data.verse();
            Transform transform = data.transform();
            float f = data.alpha() * transform.alpha() * this.opacity.getValue() / 100.0F;
            if (!(f < 0.02F)) {
                float f2 = verse.baseScale * this.size.getValue() / 100.0F;
                Matrix4f matrix4f2 = new Matrix4f(matrix4f)
                    .translate(
                        (float)(verse.position.x - vec.x),
                        (float)(verse.position.y - vec.y + data.lift()),
                        (float)(verse.position.z - vec.z)
                    )
                    .rotate(verse.rotation)
                    .scale(f2, -f2, f2)
                    .translate(0.0F, transform.y(), 0.0F)
                    .rotateX(transform.flip())
                    .rotateZ(transform.roll())
                    .scale(transform.scale());
                Transform wordTransform = this.wordTransform(verse.wordProgress);

                for (Line glyph : verse.glyphs) {
                    if (glyph.word() <= verse.visibleWord) {
                        Matrix4f matrix = this.glyphTransform(matrix4f2, glyph, verse, wordTransform, transform.shatter());
                        float f3 = f
                            * (glyph.word() > verse.settledWord ? wordTransform.alpha() : 1.0F)
                            * glyphShatterAlpha(glyph, verse, transform.shatter());
                        if (!(f3 < 0.004F)) {
                            Text styledText = this.styledText(glyph.text());
                            switch (i) {
                                case 0:
                                    float f4 = this.glowPower.getValue() / 100.0F;
                                    float f5 = f4 > 0.0F ? f3 * (0.11F + 0.21F * f4) : 0.0F;

                                    for (int j = 1; j <= 3; j++) {
                                        int color = withScaledAlpha(this.glyphColor(verse, glyph, d), f5 / j);

                                        for (int k = 0; k < 8; k++) {
                                            double d2 = (k + j * 0.5) * Math.PI / 4.0;
                                            this.drawGlyph(
                                                styledText,
                                                glyph.x() + (float)Math.cos(d2) * 1.1F * j,
                                                glyph.y() + (float)Math.sin(d2) * 1.1F * j,
                                                color,
                                                matrix,
                                                immediate
                                            );
                                        }
                                    }
                                    break;
                                case 1:
                                    this.drawGlyph(
                                        styledText, glyph.x() + 1.0F, glyph.y() + 1.0F, withScaledAlpha(-16777216, f3 * 0.45F), matrix, immediate
                                    );
                                    break;
                                case 2:
                                    int color2 = withScaledAlpha(this.outlineColor.getValue(), f3);

                                    for (int l = 0; l < 8; l++) {
                                        double d3 = l * Math.PI / 4.0;
                                        this.drawGlyph(
                                            styledText,
                                            glyph.x() + (float)Math.cos(d3) * 0.6F,
                                            glyph.y() + (float)Math.sin(d3) * 0.6F,
                                            color2,
                                            matrix,
                                            immediate
                                        );
                                    }
                                    break;
                                default:
                                    this.drawGlyph(
                                        styledText, glyph.x(), glyph.y(), withScaledAlpha(this.glyphColor(verse, glyph, d), f3), matrix, immediate
                                    );
                            }
                        }
                    }
                }
            }
        }
    }

    private void drawGlyph(Text text2, float x, float y, int color, Matrix4f matrix, Immediate vertexConsumers) {
        if (color >>> 24 >= 26) {
            mc.textRenderer.draw(text2, x, y, color, false, matrix, vertexConsumers, TextLayerType.SEE_THROUGH, 0, FULL_BRIGHT_LIGHT);
        }
    }

    private Matrix4f glyphTransform(Matrix4f matrix4f, Line line, Verse verse, Transform transform, float f) {
        Matrix4f matrix4f2 = new Matrix4f(matrix4f);
        if (line.word() > verse.settledWord) {
            float f2 = (verse.wordStart[line.word()] + verse.wordEnd[line.word()]) * 0.5F;
            float f3 = line.y() + 5.0F;
            matrix4f2.translate(f2, f3 + transform.y(), 0.0F)
                .rotateZ(transform.roll())
                .scale(transform.scale(), transform.scale(), 1.0F)
                .translate(-f2, -f3, 0.0F);
        }

        if (f > 0.0F) {
            float f4 = easeOutCubic(glyphShatterProgress(line, verse, f));
            if (f4 > 0.0F) {
                double d = glyphRandom(verse, line, 1) * Math.PI * 2.0;
                float f5 = (14.0F + glyphRandom(verse, line, 2) * 22.0F) * f4;
                float f6 = (float)Math.cos(d) * f5;
                float f7 = (float)Math.sin(d) * f5 * 0.6F - (10.0F + glyphRandom(verse, line, 3) * 14.0F) * f4;
                float f8 = (glyphRandom(verse, line, 4) - 0.5F) * 30.0F * f4;
                float f9 = line.x() + line.advance() * 0.5F;
                float f10 = line.y() + 5.0F;
                matrix4f2.translate(f9 + f6, f10 + f7, f8)
                    .rotateZ((glyphRandom(verse, line, 5) - 0.5F) * 5.0F * f4)
                    .rotateX((glyphRandom(verse, line, 6) - 0.5F) * 3.0F * f4)
                    .scale(Math.max(0.05F, 1.0F - 0.6F * f4))
                    .translate(-f9, -f10, 0.0F);
            }
        }

        return matrix4f2;
    }

    private static float glyphShatterProgress(Line line, Verse verse, float f) {
        float f2 = (float)line.index() / Math.max(1, verse.glyphs.size());
        float f3 = 0.45F * (0.6F * f2 + 0.4F * glyphRandom(verse, line, 0));
        return MathHelper.clamp((f - f3) / 0.55F, 0.0F, 1.0F);
    }

    private static float glyphShatterAlpha(Line line, Verse verse, float f) {
        return f <= 0.0F ? 1.0F : (float)Math.pow(1.0F - glyphShatterProgress(line, verse, f), 1.4);
    }

    private static float glyphRandom(Verse verse, Line line, int i) {
        long l = verse.startMs * -7046029254386353131L + line.index() * -4658895280553007687L + i * -7723592293110705685L;
        l ^= l >>> 33;
        l *= -49064778989728563L;
        l ^= l >>> 33;
        l *= -4265267296055464877L;
        l ^= l >>> 33;
        return (float)(l >>> 40) / 1.6777216E7F;
    }

    private int glyphColor(Verse verse, Line line, double d) {
        if (verse.emphasisWord >= 0 && verse.emphasisWord == line.word()) {
            return this.color2.getValue();
        } else {
            float f = MathHelper.clamp(0.5F + (line.x() + line.advance() * 0.5F) / Math.max(1.0F, verse.width), 0.0F, 1.0F);
            int color = switch (this.colorMode.getValue()) {
                case "Rainbow" -> Color.HSBtoRGB(
                    (float)((d * 0.1 * this.rainbowSpeed.getValue().floatValue() + f * 0.35) % 1.0), 0.6F, 1.0F
                );
                case "Theme" -> 0xFF000000 | ColorUtil.getClientColor1(1);
                case "Gradient" -> {
                    float flow = this.gradientFlow.getValue()
                        ? 0.5F - 0.5F * (float)Math.cos((Math.PI * 2) * (f * 0.5 + d / 5.0))
                        : f;
                    yield ColorUtil.interpolateColor(this.color.getValue(), this.color2.getValue(), flow);
                }
                default -> this.color.getValue();
            };
            return color | 0xFF000000;
        }
    }

    private static int withScaledAlpha(int i, float value) {
        int i2 = Math.round((i >>> 24 & 0xFF) * MathHelper.clamp(value, 0.0F, 1.0F));
        return i2 << 24 | i & 16777215;
    }

    private Verse createVerse(NowPlaying.LyricLine line, long born, Vec3d start) {
        Verse verse = new Verse(line.text().trim(), line.startMs(), line.endMs(), wordTimings(line), born);
        verse.estimatedOnsets = estimateWordOnsets(line, verse.text.isEmpty() ? new String[0] : verse.text.split("\\s+"));
        this.layoutVerse(verse);
        Vec3d vec3d = this.placeVerse(verse, start);
        verse.position.set(vec3d.x, vec3d.y, vec3d.z);
        this.faceVerse(verse, start);
        float distance = this.distance.getValue();
        float f2 = (float)(vec3d.distanceTo(start) / Math.max(0.001, (double)distance));
        verse.baseScale = Math.min(0.025F, Math.min(1.2F * distance / (this.projectionScaleX * verse.width), 0.42F * distance / (this.projectionScaleY * verse.height)))
            * Math.min(1.0F, f2);
        verse.entranceBudget = Math.max(40.0F, (float)(NowPlaying.displayEndMs(line) - line.startMs()) * 0.45F);
        return verse;
    }

    private Vec3d placeVerse(Verse verse, Vec3d start) {
        float distance = this.distance.getValue();
        float max = distance / this.projectionScaleY * 0.55F;
        float f2 = MathHelper.clamp(this.height.getValue(), -max, max);
        Vector3f vector3f = new Vector3f(this.lineDirection)
            .mul(distance)
            .add(this.cameraUp.x * f2, this.cameraUp.y * f2, this.cameraUp.z * f2);
        float f3 = 1.0F;
        if (!this.throughWalls.getValue()) {
            float f4 = 0.025F * this.size.getValue() / 100.0F;
            float f5 = (verse.width * 0.5F + 2.0F) * f4;
            float f6 = (verse.height * 0.5F + 2.0F) * f4;

            for (int i = 0; i < 5; i++) {
                Vector3f vector3f5 = new Vector3f(vector3f);
                if (i < 4) {
                    float f7 = i % 2 == 0 ? -f5 : f5;
                    float f8 = i < 2 ? -f6 : f6;
                    vector3f5.add(
                        this.cameraRight.x * f7 + this.cameraUp.x * f8,
                        this.cameraRight.y * f7 + this.cameraUp.y * f8,
                        this.cameraRight.z * f7 + this.cameraUp.z * f8
                    );
                }

                Vec3d end = start.add(vector3f5.x, vector3f5.y, vector3f5.z);
                HitResult hitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
                if (hitResult.getType() != Type.MISS) {
                    f3 = Math.min(f3, (float)(start.distanceTo(hitResult.getPos()) / start.distanceTo(end)) * 0.8F);
                }
            }
        }

        vector3f.mul(Math.max(0.02F, f3));
        return start.add(vector3f.x, vector3f.y, vector3f.z);
    }

    private void faceVerse(Verse verse, Vec3d vec) {
        if (this.facePlayer.getValue() || !verse.faced) {
            double d = vec.x - verse.position.x;
            double d2 = vec.y - verse.position.y;
            double d3 = vec.z - verse.position.z;
            if (d * d + d2 * d2 + d3 * d3 > 1.0E-10) {
                verse.rotation.rotationY((float)Math.atan2(d, d3)).rotateX((float)(-Math.atan2(d2, Math.hypot(d, d3))));
                verse.rotation.mul(verse.tilt);
                verse.faced = true;
            }
        }
    }

    private void updateCameraBasis(Camera camera, Matrix4f matrix4f) {
        float value = camera.getYaw() * (float) (Math.PI / 180.0);
        float value2 = camera.getPitch() * (float) (Math.PI / 180.0);
        this.lineDirection.set(-MathHelper.sin(value) * MathHelper.cos(value2), -MathHelper.sin(value2), MathHelper.cos(value) * MathHelper.cos(value2));
        this.cameraRight.set(-MathHelper.cos(value), 0.0F, -MathHelper.sin(value));
        this.cameraRight.cross(this.lineDirection, this.cameraUp);
        this.projectionScaleX = Math.max(0.001F, Math.abs(matrix4f.m00()));
        this.projectionScaleY = Math.max(0.001F, Math.abs(matrix4f.m11()));
    }

    private List<Phrase> splitIntoPhrases(NowPlaying.LyricLine line) {
        String[] strings = line.text().trim().split("\\s+");
        long[] wordTimings2 = wordTimings(line);
        long[] longs2 = estimateWordOnsets(line, strings);
        int i = Math.max(1, this.scatterWords.getValue().intValue());
        List<Phrase> line2s = new ArrayList<>();

        for (int j = 0; j < strings.length; j += i) {
            int i2 = Math.min(strings.length, j + i);
            long[] reveal = new long[i2 - j];
            int emphasisWord = -1;
            int i3 = 3;

            for (int k = j; k < i2; k++) {
                reveal[k - j] = wordTimings2 != null ? wordTimings2[k] : longs2[k];
                if (this.emphasis.getValue() && strings[k].length() > i3) {
                    i3 = strings[k].length();
                    emphasisWord = k - j;
                }
            }

            line2s.add(new Phrase(String.join(" ", Arrays.copyOfRange(strings, j, i2)), reveal, emphasisWord, reveal[0] - 250L));
        }

        return line2s;
    }

    private void spawnPhrase(Phrase line, NowPlaying.LyricLine line24, long retired, Vec3d start) {
        Verse verse = new Verse(line.text(), line.reveal()[0], line24.endMs(), null, retired);
        verse.revealMs = line.reveal();
        verse.lineEndMs = NowPlaying.displayEndMs(line24);
        verse.emphasisWord = line.emphasisWord();
        verse.bobPhase = this.random.nextFloat() * (float) (Math.PI * 2);
        verse.visibleWord = -1;
        verse.settledWord = -1;
        this.layoutVerse(verse);
        float f = MathHelper.clamp(this.scatterSpread.getValue() / 100.0F * 0.7F, 0.0F, 1.75F);
        int lastSpotIndex = this.random.nextInt(SPOT_PRESETS.length);
        if (lastSpotIndex == this.lastSpotIndex) {
            lastSpotIndex = (lastSpotIndex + 1 + this.random.nextInt(SPOT_PRESETS.length - 1)) % SPOT_PRESETS.length;
        }

        this.lastSpotIndex = lastSpotIndex;
        float f2 = 0.5F + (SPOT_PRESETS[lastSpotIndex][0] - 0.5F) * f + (this.random.nextFloat() * 2.0F - 1.0F) * 0.04F;
        float f3 = 0.5F + (SPOT_PRESETS[lastSpotIndex][1] - 0.5F) * f + (this.random.nextFloat() * 2.0F - 1.0F) * 0.04F;
        float f4 = (f2 * 2.0F - 1.0F) / this.projectionScaleX;
        float f5 = (1.0F - f3 * 2.0F) / this.projectionScaleY;
        Vector3f vector3f = new Vector3f(this.lineDirection)
            .add(
                this.cameraRight.x * f4 + this.cameraUp.x * f5,
                this.cameraRight.y * f4 + this.cameraUp.y * f5,
                this.cameraRight.z * f4 + this.cameraUp.z * f5
            )
            .normalize();
        float f6 = Math.max(1.8F, this.distance.getValue() + (this.random.nextFloat() * 2.0F - 1.0F) * 0.8F);
        if (!this.throughWalls.getValue()) {
            Vec3d end = start.add(vector3f.x * (f6 + 0.6), vector3f.y * (f6 + 0.6), vector3f.z * (f6 + 0.6));
            HitResult hitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, mc.player));
            if (hitResult.getType() != Type.MISS) {
                f6 = (float)Math.max(1.8, start.distanceTo(hitResult.getPos()) - 0.6);
            }
        }

        verse.position.set(start.x + vector3f.x * f6, start.y + vector3f.y * f6, start.z + vector3f.z * f6);
        float radians = (float)Math.toRadians(this.scatterTilt.getValue().floatValue());
        verse.tilt
            .rotationY((this.random.nextFloat() * 2.0F - 1.0F) * radians)
            .rotateX((this.random.nextFloat() * 2.0F - 1.0F) * radians * 0.43F)
            .rotateZ((this.random.nextFloat() * 2.0F - 1.0F) * radians * 0.25F);
        this.faceVerse(verse, start);
        verse.baseScale = 0.06F;
        Vector3d vector3d = new Vector3d(start.x + this.lineDirection.x * f6, start.y + this.lineDirection.y * f6, start.z + this.lineDirection.z * f6);

        for (int j = 0; j < 8 && !this.isFullyOnScreen(verse, start); j++) {
            if (j < 5) {
                verse.position.lerp(vector3d, 0.3);
                this.faceVerse(verse, start);
            } else {
                verse.baseScale *= 0.82F;
            }
        }

        int i2 = 0;

        for (int k = this.scatteredVerses.size() - 1; k >= 0; k--) {
            Verse scatteredVerse = this.scatteredVerses.get(k);
            if (scatteredVerse.retired == 0L) {
                if (++i2 >= 2) {
                    scatteredVerse.retired = retired;
                }
            }
        }

        this.scatteredVerses.add(verse);

        while (this.scatteredVerses.size() > MAX_SCATTERED_VERSES) {
            this.scatteredVerses.removeFirst();
        }
    }

    private boolean isFullyOnScreen(Verse verse, Vec3d vec) {
        float f = verse.baseScale * this.size.getValue() / 100.0F;
        float f2 = verse.width * 0.5F * f;
        float f3 = verse.height * 0.5F * f;
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 4; i++) {
            vector3f.set(i % 2 == 0 ? -f2 : f2, i < 2 ? -f3 : f3, 0.0F).rotate(verse.rotation);
            float f4 = (float)(verse.position.x - vec.x) + vector3f.x;
            float f5 = (float)(verse.position.y - vec.y) + vector3f.y;
            float f6 = (float)(verse.position.z - vec.z) + vector3f.z;
            float f7 = f4 * this.lineDirection.x + f5 * this.lineDirection.y + f6 * this.lineDirection.z;
            if (f7 < 0.05F) {
                return false;
            }

            float f8 = (f4 * this.cameraRight.x + f5 * this.cameraRight.y + f6 * this.cameraRight.z) * this.projectionScaleX / f7;
            float f9 = (f4 * this.cameraUp.x + f5 * this.cameraUp.y + f6 * this.cameraUp.z) * this.projectionScaleY / f7;
            if (Math.abs(f8) > 0.84F || Math.abs(f9) > 0.8F) {
                return false;
            }
        }

        return true;
    }

    private void retireScatteredVerses(long retired) {
        for (Verse scatteredVerse : this.scatteredVerses) {
            if (scatteredVerse.retired == 0L) {
                scatteredVerse.retired = retired;
            }
        }
    }

    private static void updatePhraseReveal(Verse verse, long l) {
        int visibleWord = -1;

        for (int i = 0; i < verse.revealMs.length; i++) {
            if (l + 250L >= verse.revealMs[i]) {
                visibleWord = i;
            }
        }

        if (visibleWord < 0) {
            verse.visibleWord = -1;
            verse.settledWord = -1;
            verse.wordProgress = 0.0F;
        } else {
            float wordProgress = MathHelper.clamp((float)(l + 250L - verse.revealMs[visibleWord]) / MAX_EXIT_MS, 0.0F, 1.0F);
            verse.visibleWord = visibleWord;
            verse.settledWord = wordProgress >= 1.0F ? visibleWord : visibleWord - 1;
            verse.wordProgress = wordProgress;
        }
    }

    private void updateWordProgress(Verse verse, long l) {
        int length = verse.wordStart.length;
        if (length != 0 && l >= verse.startMs) {
            double d = Math.max(1.0, (double)this.wordMs.getValue().floatValue());
            int visibleWord;
            double d2;
            double d3;
            if (verse.wordTimes != null && verse.wordTimes.length == length) {
                if (l < verse.wordTimes[0]) {
                    verse.visibleWord = -1;
                    verse.settledWord = -1;
                    return;
                }

                visibleWord = 0;

                while (visibleWord + 1 < length && l >= verse.wordTimes[visibleWord + 1]) {
                    visibleWord++;
                }

                d2 = l - verse.wordTimes[visibleWord];
                d3 = visibleWord + 1 < length ? verse.wordTimes[visibleWord + 1] - verse.wordTimes[visibleWord] : Double.MAX_VALUE;
            } else {
                long[] estimatedOnsets = verse.estimatedOnsets;
                visibleWord = 0;

                while (visibleWord + 1 < length && l >= estimatedOnsets[visibleWord + 1]) {
                    visibleWord++;
                }

                d2 = l - estimatedOnsets[visibleWord];
                d3 = visibleWord + 1 < length ? estimatedOnsets[visibleWord + 1] - estimatedOnsets[visibleWord] : Double.MAX_VALUE;
            }

            float f = (float)MathHelper.clamp(d2 / Math.max(1.0, Math.min(d, d3 * 0.8)), 0.0, 1.0);
            verse.visibleWord = visibleWord;
            verse.settledWord = f >= 1.0F ? visibleWord : visibleWord - 1;
            verse.wordProgress = 1.0F - (float)Math.cbrt(1.0F - easeOutCubic(f));
        } else {
            verse.visibleWord = -1;
            verse.settledWord = -1;
            verse.wordProgress = 1.0F;
        }
    }

    private Transform entranceTransform(float f, float f2) {
        float entranceMs = this.entranceMs.getValue();
        float f4 = Math.min(1.0F, Math.max(1.0F, f2) / entranceMs);
        return this.animationTransform(animationKey(this.entrance), MathHelper.clamp(f / Math.max(1.0F, entranceMs * f4), 0.0F, 1.0F));
    }

    private Transform exitTransform(float f, float f2) {
        float exitMs = this.exitMs.getValue();
        float f4 = Math.min(1.0F, Math.max(1.0F, f2) / exitMs);
        float shatter = MathHelper.clamp(f / Math.max(1.0F, exitMs * f4), 0.0F, 1.0F);
        float f5 = easeOutCubic(shatter);
        float animationStrength = this.animationStrength();
        return switch (animationKey(this.exit)) {
            case "shrink" -> new Transform(1.0F - f5, Math.max(0.1F, 1.0F - 0.6F * f5 * animationStrength), 0.0F, 0.0F, 0.0F, 0.0F);
            case "disintegrate" -> new Transform(1.0F, 1.0F, 0.0F, 0.0F, 0.0F, shatter);
            case "none" -> new Transform(shatter >= 1.0F ? 0.0F : 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            case "float" -> new Transform(1.0F - f5, 1.0F, -12.0F * f5 * animationStrength, 0.0F, 0.0F, 0.0F);
            default -> new Transform(1.0F - f5, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        };
    }

    private Transform wordTransform(float f) {
        if (this.display.is("Full verse")) {
            return IDENTITY_TRANSFORM;
        } else {
            String animationKey2 = animationKey(this.wordAnimation);
            if (!animationKey2.equals("pop")) {
                return this.animationTransform(animationKey2, f);
            } else {
                float f2 = easeOutCubic(f);
                float animationStrength = this.animationStrength();
                return new Transform(
                    0.35F + 0.65F * f2, 1.0F + 0.08F * (1.0F - f2) * animationStrength, 2.5F * (1.0F - f2) * animationStrength, 0.0F, 0.0F, 0.0F
                );
            }
        }
    }

    private Transform animationTransform(String text2, float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        float alpha = easeOutCubic(f);
        float animationStrength = this.animationStrength();
        switch (text2) {
            case "pop" -> {
                float f3 = f - 1.0F;
                float f4 = 1.0F + 2.70158F * f3 * f3 * f3 + 1.70158F * f3 * f3;
                return new Transform(
                    alpha, Math.max(0.1F, 1.0F + 0.25F * (f4 - 1.0F) * animationStrength), 2.5F * (1.0F - alpha) * animationStrength, 0.0F, 0.0F, 0.0F
                );
            }
            case "flip" -> {
                return new Transform(alpha, 1.0F, 0.0F, (float)Math.toRadians(75.0) * (1.0F - alpha) * animationStrength, 0.0F, 0.0F);
            }
            case "none" -> {
                return IDENTITY_TRANSFORM;
            }
            case "wave" -> {
                return new Transform(
                    alpha,
                    1.0F,
                    (float)Math.sin(f * Math.PI * 2.0) * 3.0F * (1.0F - f) * animationStrength,
                    0.0F,
                    (float)Math.sin(f * Math.PI) * 0.12F * animationStrength,
                    0.0F
                );
            }
            case "zoom" -> {
                return new Transform(alpha, Math.max(0.1F, 1.0F - 0.6F * (1.0F - alpha) * animationStrength), 0.0F, 0.0F, 0.0F, 0.0F);
            }
            case "slide" -> {
                return new Transform(alpha, 1.0F, 8.0F * (1.0F - alpha) * animationStrength, 0.0F, 0.0F, 0.0F);
            }
        }

        return new Transform(alpha, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    private float animationStrength() {
        return MathHelper.clamp(this.strength.getValue() / 100.0F, 0.0F, 2.0F);
    }

    private static String animationKey(ModeSetting modeSetting) {
        return modeSetting.getValue().toLowerCase(Locale.ROOT);
    }

    private static float easeOutCubic(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return 1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f);
    }

    private void layoutVerse(Verse verse) {
        String layoutKey = this.fontMode.getValue() + ":" + this.wrap.getValue();
        if (!layoutKey.equals(verse.layoutKey)) {
            verse.layoutKey = layoutKey;
            verse.glyphs.clear();
            String[] strings = verse.text.isEmpty() ? new String[0] : verse.text.split("\\s+");
            float textWidth = this.textWidth(" ");
            float wrap = this.wrap.getValue();
            List list3 = new ArrayList();
            List<Float> list4 = new ArrayList<>();
            float[] floats = new float[strings.length];
            float f3 = 0.0F;

            for (int i = 0; i < strings.length; i++) {
                floats[i] = this.textWidth(strings[i]);
                if (list3.isEmpty() || f3 > 0.0F && f3 + textWidth + floats[i] > wrap) {
                    if (!list3.isEmpty()) {
                        list4.add(f3);
                    }

                    list3.add(new ArrayList());
                    f3 = 0.0F;
                }

                f3 += (f3 > 0.0F ? textWidth : 0.0F) + floats[i];
                ((List)list3.getLast()).add(i);
            }

            if (!list3.isEmpty()) {
                list4.add(f3);
            }

            verse.wordStart = new float[strings.length];
            verse.wordEnd = new float[strings.length];
            verse.width = 1.0F;
            verse.height = Math.max(1, list3.size()) * 10.0F;
            int i2 = 0;

            for (int j = 0; j < list3.size(); j++) {
                float x = -list4.get(j) * 0.5F;
                float y = j * 10.0F - verse.height * 0.5F;
                verse.width = Math.max(verse.width, list4.get(j));

                for (int word : (List<Integer>)list3.get(j)) {
                    verse.wordStart[word] = x;
                    String text2 = strings[word];
                    int i3 = 0;

                    while (i3 < text2.length()) {
                        int i4 = text2.codePointAt(i3);
                        String text3 = new String(Character.toChars(i4));
                        float advance = this.textWidth(text3);
                        verse.glyphs.add(new Line(text3, x, y, advance, word, i2++));
                        x += advance;
                        i3 += Character.charCount(i4);
                    }

                    verse.wordEnd[word] = x;
                    x += textWidth;
                }
            }
        }
    }

    private float textWidth(String text2) {
        return mc.textRenderer.getTextHandler().getWidth(this.styledText(text2));
    }

    private Text styledText(String string) {
        MutableText mutableText = Text.literal(string);
        return switch (this.fontMode.getValue()) {
            case "Unbounded" -> mutableText.styled(style -> style.withFont(UNBOUNDED_FONT));
            case "Onest" -> mutableText.styled(style2 -> style2.withFont(ONEST_FONT));
            default -> mutableText;
        };
    }

    private static long[] wordTimings(NowPlaying.LyricLine line) {
        if (!line.hasWordTimings()) {
            return null;
        } else {
            String[] strings = line.text().trim().split("\\s+");
            return strings.length == line.wordStartMs().length ? line.wordStartMs() : null;
        }
    }

    private static long[] estimateWordOnsets(NowPlaying.LyricLine line, String[] strings) {
        long[] longs = new long[strings.length];
        float[] floats = new float[strings.length];
        float f = 0.0F;

        for (int i = 0; i < strings.length; i++) {
            floats[i] = Math.max(1, NowPlaying.syllables(strings[i])) + (i > 0 && endsWithPunctuation(strings[i - 1]) ? 1.0F : 0.0F);
            f += floats[i];
        }

        long l = Math.max(1L, NowPlaying.vocalEndMs(line) - line.startMs());
        float f2 = 0.0F;

        for (int j = 0; j < strings.length; j++) {
            longs[j] = line.startMs() + (long)((float)l * f2 / Math.max(1.0F, f));
            f2 += floats[j];
        }

        return longs;
    }

    private static boolean endsWithPunctuation(String text2) {
        return text2.endsWith(",")
            || text2.endsWith(".")
            || text2.endsWith("!")
            || text2.endsWith("?")
            || text2.endsWith(";")
            || text2.endsWith(":");
    }

    private static boolean isSameLine(NowPlaying.LyricLine line, NowPlaying.LyricLine line24) {
        return line.startMs() == line24.startMs() && line.text().equals(line24.text());
    }

    private static NowPlaying.LyricLine activeLineAt(List<NowPlaying.LyricLine> line2s, long l) {
        return NowPlaying.activeLine(line2s, l);
    }

    private LyricsSnapshot currentLyrics() {
        NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
        boolean flag = nowPlaying != null && nowPlaying.present();
        List<NowPlaying.LyricLine> lines = flag ? NowPlaying.lyrics(nowPlaying) : null;
        String key = flag ? nowPlaying.artist() + "|" + nowPlaying.message() : LOCAL;
        boolean playing = flag && nowPlaying.isPlaying();
        if (lines == null || lines.isEmpty()) {
            lines = this.loadLocalLyrics();
            key = LOCAL;
            playing = true;
        }

        if (lines != null && !lines.isEmpty()) {
            long sessionPositionMs = NowPlaying.getSessionPositionMs();
            if (sessionPositionMs < 0L) {
                sessionPositionMs = System.currentTimeMillis() % 180000L;
            }

            return new LyricsSnapshot(lines, key, sessionPositionMs, playing);
        } else {
            return null;
        }
    }

    private void resetLyrics() {
        this.verse = null;
        this.exitingVerse = null;
        this.verseHistory.clear();
        this.scatteredVerses.clear();
        this.pendingPhrases.clear();
        this.lyricLine = null;
        this.lyricLine2 = null;
        this.songKey = "";
        this.lastPollNanos = 0L;
        this.lastPositionMs = 0L;
        this.lyricsLostNanos = 0L;
        this.exitDurationMs = 0.0F;
    }

    private List<NowPlaying.LyricLine> loadLocalLyrics() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastLocalCheckMs < LOCAL_RELOAD_INTERVAL_MS) {
            return this.localLyrics;
        } else {
            this.lastLocalCheckMs = currentTimeMillis;
            this.localLyrics = null;
            File file = new File(mc.runDirectory, "zelesta");
            File file2 = new File(file, "lyrics.lrc");
            if (!file2.exists()) {
                file2 = new File(file, "lyrics.txt");
            }

            if (!file2.exists()) {
                return null;
            } else {
                try {
                    this.localLyrics = NowPlaying.parseRawLrcString(Files.readString(file2.toPath()));
                } catch (IOException exception) {
                    LOGGER.warn("Failed to read local lyrics file {}", file2, exception);
                }

                return this.localLyrics;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record VerseDraw(Verse verse, Transform transform, float alpha, float lift) {
    }

    @Environment(EnvType.CLIENT)
    private record LyricsSnapshot(List<NowPlaying.LyricLine> lines, String key, long position, boolean playing) {
    }

    @Environment(EnvType.CLIENT)
    private record Line(String text, float x, float y, float advance, int word, int index) {
    }

    @Environment(EnvType.CLIENT)
    private record Phrase(String text, long[] reveal, int emphasisWord, long spawnMs) {
    }

    @Environment(EnvType.CLIENT)
    private record Transform(float alpha, float scale, float y, float flip, float roll, float shatter) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Verse {
        final String text;
        final long startMs;
        final long endMs;
        final long[] wordTimes;
        final long born;
        final List<Line> glyphs = new ArrayList<>();
        final Vector3d position = new Vector3d();
        final Quaternionf rotation = new Quaternionf();
        final Quaternionf tilt = new Quaternionf();
        String layoutKey;
        float[] wordStart = new float[0];
        float[] wordEnd = new float[0];
        float width = 1.0F;
        float height = 10.0F;
        float baseScale = 0.025F;
        float entranceBudget = 40.0F;
        long retired;
        float retiredAlpha = 1.0F;
        int visibleWord = Integer.MAX_VALUE;
        int settledWord = Integer.MAX_VALUE;
        float wordProgress = 1.0F;
        boolean faced;
        long[] revealMs = new long[0];
        long[] estimatedOnsets = new long[0];
        long lineEndMs;
        float bobPhase;
        int emphasisWord = -1;

        Verse(String text2, long startMs, long endMs, long[] wordTimes, long born) {
            this.text = text2;
            this.startMs = startMs;
            this.endMs = endMs;
            this.wordTimes = wordTimes;
            this.born = born;
        }
    }
}
