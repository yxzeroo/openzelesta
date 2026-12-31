package zelesta.hud.module.impl.hud;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudModules;
import zelesta.hud.music.NowPlaying;
import zelesta.hud.render.ImageBatch;
import zelesta.hud.render.style.Corners;

@Environment(EnvType.CLIENT)
public final class MusicModule extends HudElement {
    private static final float PADDING = 6.0F;
    private static final int ROW_TITLE = 0;
    private static final int ROW_CONTROLS = 1;
    private static final int ROW_PROGRESS = 2;
    private static final float[] ROW_HEIGHTS = new float[]{30.0F, 24.0F, 16.0F};
    private static final float CONTENT_HEIGHT = ROW_HEIGHTS[0] + ROW_HEIGHTS[1] + ROW_HEIGHTS[2];
    private static final float COVER_SIZE = CONTENT_HEIGHT;
    private static final float CONTENT_WIDTH = 120.0F;
    private static final float PANEL_WIDTH = 6.0F + COVER_SIZE + 6.0F + 120.0F + 6.0F;
    private static final float PANEL_HEIGHT = 6.0F + CONTENT_HEIGHT + 6.0F;
    private static final float BUTTON_SPACING = 24.0F;
    private static final float TIME_FONT_SIZE = 11.0F;
    private static final float COVER_RADIUS = 8.5F;
    private String trackKey = "";
    private long positionMillis = 0L;
    private long lastFrameMillis = System.currentTimeMillis();
    private float playButtonX = 6.0F + COVER_SIZE + 6.0F + 60.0F;
    private float playButtonY = 6.0F + ROW_HEIGHTS[0] + ROW_HEIGHTS[1] / 2.0F;
    private final PieceLayout pieceLayout = this.pieces().icon(PieceLayout.Side.LEFT).reorder().build();
    private static long lastClickMillis = 0L;

    public MusicModule() {
        super("music", false, Anchor.TOP, 0.0F, 54.0F);
    }

    @Override
    public int icon() {
        return 57634;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return new PieceSize(PANEL_WIDTH, PANEL_HEIGHT);
    }

    public NowPlaying.Track track() {
        return NowPlaying.selection(NowPlaying.Source.ANY);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
        boolean flag = nowPlaying != null
            && nowPlaying.present()
            && !nowPlaying.message().isEmpty()
            && !nowPlaying.message().equalsIgnoreCase("None")
            && !nowPlaying.message().equalsIgnoreCase("Spotify");
        String text2 = flag ? nowPlaying.message() : "None";
        String text3 = flag && nowPlaying.artist() != null ? nowPlaying.artist() : "";
        boolean flag2 = flag && nowPlaying.isPlaying();
        long currentTimeMillis = System.currentTimeMillis();
        long l = Math.clamp(currentTimeMillis - this.lastFrameMillis, 0L, 500L);
        this.lastFrameMillis = currentTimeMillis;
        if (!flag) {
            this.positionMillis = 0L;
            this.trackKey = "";
        } else {
            String trackKey = (text3 + ":::" + text2).toLowerCase(Locale.ROOT);
            if (!trackKey.equals(this.trackKey)) {
                this.trackKey = trackKey;
                this.positionMillis = 0L;
            } else {
                long sessionPositionMs = NowPlaying.getSessionPositionMs();
                if (sessionPositionMs >= 0L) {
                    this.positionMillis = sessionPositionMs;
                } else if (flag2) {
                    this.positionMillis += l;
                }
            }
        }

        int i = flag ? NowPlaying.durationSec(nowPlaying) : 0;
        long l2 = i * 1000L;
        if (this.positionMillis >= l2 && l2 > 0L) {
            this.positionMillis %= l2;
        }

        ZelestaHud.drawHudGlass(hudContext, 0.0F, 0.0F, f, f2, 11.0F);
        ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, 0.0F, f, f2, 11.0F, ZelestaHud.tileFill());
        boolean iconRight = this.pieceLayout.iconRight();
        float f3 = iconRight ? 132.0F : 6.0F;
        float f4 = iconRight ? 6.0F : 6.0F + COVER_SIZE + 6.0F;
        float f5 = hudContext.animate("music:cover", f3, 0.34, 0.9);
        float f6 = hudContext.animate("music:content", f4, 0.34, 0.9);
        this.drawCover(hudContext, flag ? NowPlaying.albumCover(nowPlaying) : null, f5);
        this.pieceLayout.piece(hudContext, "icon", f3, 6.0F, COVER_SIZE, COVER_SIZE);
        this.pieceLayout.items(ROW_HEIGHTS.length);
        float f7 = 6.0F;

        for (int i2 : this.pieceLayout.order(ROW_HEIGHTS.length)) {
            float f8 = hudContext.animate("music:row" + i2, f7, 0.34, 0.9);
            switch (i2) {
                case 0:
                    this.drawTrackInfo(hudContext, text2, text3, f6, f8, currentTimeMillis);
                    break;
                case 1:
                    this.drawControls(hudContext, flag2, f6, f8);
                    break;
                default:
                    this.drawProgress(hudContext, l2, f6, f8);
            }

            this.pieceLayout.piece(hudContext, "item" + i2, f4, f7, 120.0F, ROW_HEIGHTS[i2]);
            f7 += ROW_HEIGHTS[i2];
        }
    }

    private void drawCover(HudContext hudContext, Identifier id, float f) {
        AbstractTexture abstractTexture = id != null ? MinecraftClient.getInstance().getTextureManager().getTexture(id) : null;
        if (abstractTexture != null) {
            ImageBatch.renderPreparedDraws(
                hudContext.penalizedPathLength, abstractTexture, 0.0F, 0.0F, 1.0F, 1.0F, f, 6.0F, COVER_SIZE, COVER_SIZE, Corners.round(8.5F), hudContext.getAlpha
            );
        } else {
            ZelestaHud.rr(hudContext.penalizedPathLength, f, 6.0F, COVER_SIZE, COVER_SIZE, 8.5F, ZelestaHud.chipFill());
            hudContext.icon(57634, f + COVER_SIZE / 2.0F, 6.0F + COVER_SIZE / 2.0F, 22.0F, ZelestaHud.offColor());
        }
    }

    private void drawTrackInfo(HudContext hudContext, String text2, String text3, float f, float f2, long l) {
        float f3 = ZelestaHud.measureText(hudContext, text2, 14.5F, true);
        hudContext.clip(f, f2, 120.0F, ROW_HEIGHTS[0]);
        ZelestaHud.txt(
            hudContext.penalizedPathLength, hudContext, text2, f - marqueeOffset(f3, 120.0F, l), f2 + 10.0F, 14.5F, ZelestaHud.txtColor(), true, 0
        );
        if (!text3.isEmpty()) {
            ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text3, f, f2 + 23.0F, 12.0F, ZelestaHud.offColor(), false, 0);
        }

        hudContext.unclip();
    }

    private static float marqueeOffset(float f, float f2, long l) {
        if (f <= f2) {
            return 0.0F;
        } else {
            float f3 = f - f2 + 14.0F;
            float f4 = (float)(l % 7000L) / 7000.0F;
            if (f4 < 0.25F) {
                return 0.0F;
            } else if (f4 < 0.65F) {
                return (f4 - 0.25F) / 0.4F * f3;
            } else {
                return f4 < 0.85F ? f3 : f3 * (1.0F - (f4 - 0.85F) / 0.15F);
            }
        }
    }

    private void drawControls(HudContext hudContext, boolean flag, float f, float f2) {
        int i = ZelestaHud.A();
        float playButtonX = f + 60.0F;
        float playButtonY = f2 + ROW_HEIGHTS[1] / 2.0F;
        this.playButtonX = playButtonX;
        this.playButtonY = playButtonY;
        hudContext.icon(57454, playButtonX - 24.0F, playButtonY, 13.0F, ZelestaHud.offColor());
        ZelestaHud.rr(hudContext.penalizedPathLength, playButtonX - 11.0F, playButtonY - 11.0F, 22.0F, 22.0F, 7.0F, i & 16777215 | 1073741824);
        hudContext.icon(flag ? '\ue12e' : '\ue13c', playButtonX, playButtonY, 11.5F, i);
        hudContext.icon(57455, playButtonX + 24.0F, playButtonY, 13.0F, ZelestaHud.offColor());
    }

    private void drawProgress(HudContext hudContext, long l, float f, float f2) {
        float f3 = f2 + ROW_HEIGHTS[2] / 2.0F;
        float f4 = ZelestaHud.txt(
            hudContext.penalizedPathLength, hudContext, formatTime(this.positionMillis), f, f3, 11.0F, ZelestaHud.offColor(), false, 0
        );
        float f5 = ZelestaHud.txt(
            hudContext.penalizedPathLength, hudContext, formatTime(l), f + 120.0F, f3, 11.0F, ZelestaHud.offColor(), false, 1
        );
        float f6 = f + f4 + 6.0F;
        float f7 = 120.0F - f4 - f5 - 12.0F;
        float f8 = l > 0L ? Math.clamp((float)this.positionMillis / (float)l, 0.0F, 1.0F) : 0.0F;
        ZelestaHud.rr(hudContext.penalizedPathLength, f6, f3 - 1.75F, f7, 3.5F, 1.75F, ZelestaHud.trackFill());
        if (f8 > 0.01F) {
            ZelestaHud.rr(hudContext.penalizedPathLength, f6, f3 - 1.75F, f7 * f8, 3.5F, 1.75F, ZelestaHud.A());
        }
    }

    private static String formatTime(long l) {
        long l2 = l / 1000L;
        return String.format(Locale.ROOT, "%d:%02d", l2 / 60L, l2 % 60L);
    }

    public static boolean handleClick(double d, double d2, int i) {
        if (i != 0) {
            return false;
        } else {
            MusicModule musicHud = (MusicModule)HudModules.byId("music");
            if (musicHud != null && musicHud.isEnabled()) {
                float[] bounds = musicHud.bounds();
                if (bounds != null && !(bounds[2] <= 0.0F)) {
                    float f = (float)d;
                    float f2 = (float)d2;
                    if (!(f < bounds[0]) && !(f > bounds[0] + bounds[2]) && !(f2 < bounds[1]) && !(f2 > bounds[1] + bounds[3])) {
                        float scaleFactor = musicHud.scaleFactor();
                        if (scaleFactor <= 0.01F) {
                            scaleFactor = 1.0F;
                        }

                        float f3 = (f - bounds[0]) / scaleFactor - musicHud.playButtonX;
                        float f4 = (f2 - bounds[1]) / scaleFactor;
                        if (Math.abs(f4 - musicHud.playButtonY) > 12.0F) {
                            return false;
                        } else if (f3 >= -34.0F && f3 < -12.0F) {
                            long currentTimeMillis = System.currentTimeMillis();
                            if (currentTimeMillis - lastClickMillis < 450L) {
                                NowPlaying.getPrevious();
                                NowPlaying.getPrevious();
                                lastClickMillis = 0L;
                            } else {
                                lastClickMillis = currentTimeMillis;
                                NowPlaying.getPrevious();
                            }

                            return true;
                        } else if (f3 >= -12.0F && f3 <= 12.0F) {
                            NowPlaying.playPause();
                            return true;
                        } else if (f3 > 12.0F && f3 <= 34.0F) {
                            NowPlaying.next();
                            return true;
                        } else {
                            return false;
                        }
                    } else {
                        return false;
                    }
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }
    }
}
