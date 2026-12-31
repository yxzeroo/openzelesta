package zelesta.hud.module.impl.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.module.HudModules;
import zelesta.hud.music.NowPlaying;
import zelesta.hud.notify.Notifications;
import zelesta.hud.render.Theme;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.setting.ChoiceSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class IslandModule extends HudElement {
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final float PADDING = 9.0F;
    private static final float TEXT_SIZE = 7.2F;
    private static final float TITLE_SIZE = 7.5F;
    private static final float SUBTITLE_SIZE = 6.5F;
    private static final float MAX_NOTICE_WIDTH = 190.0F;
    private static final float MAX_TRACK_WIDTH = 118.0F;
    private static final NowPlaying.Track PREVIEW_TRACK = new NowPlaying.Track("zelesta", "Tint Glass", true, "");
    private final ChoiceSetting<Type> idle = this.add(new ChoiceSetting<>("idle", Type.CLOCK_FPS));
    private final BooleanSetting notices = this.add(new BooleanSetting("notices", true));
    private final BooleanSetting music = this.add(new BooleanSetting("music", true));
    private final BooleanSetting timer = this.add(new BooleanSetting("timer", true));
    private final BooleanSetting victories = this.add(new BooleanSetting("victories", true));
    private String momentTitle = "";
    private String momentSubtitle = "";
    private int momentIcon;
    private int momentColor;
    private float momentEndTime = -1.0F;
    private State state = State.IDLE;
    private String sceneKey = "";
    private String sceneTitle = "";
    private String sceneSubtitle = "";
    private String shownIdleText = "";
    private String shownIdleDetail = "";
    private int sceneIcon;
    private int sceneColor;
    private float remainingFraction = -1.0F;
    private float sceneOpacity = 1.0F;
    private boolean fadingOut;
    private boolean sceneChanged;
    private static final float SLIDE_DISTANCE = 3.0F;
    private float lastUpdateTime;
    private String idleText = "";
    private String idleDetail = "";

    public IslandModule() {
        super("island", false, Anchor.TOP, 0.0F, 5.0F);
    }

    @Override
    public int icon() {
        return 58181;
    }

    public boolean showsNotices() {
        return this.isEnabled() && this.notices.isOn();
    }

    public void victory(Entity entity) {
        if (this.isEnabled() && this.victories.isOn() && entity != null) {
            this.moment(58036, Theme.positive, I18n.translate("zelesta.island.victory"), entity.getName().getString(), 3.2F);
        }
    }

    public void moment(int momentIcon, int momentColor, String momentTitle, String text11, float f) {
        this.momentIcon = momentIcon;
        this.momentColor = momentColor;
        this.momentTitle = momentTitle;
        this.momentSubtitle = text11 == null ? "" : text11;
        this.momentEndTime = Theme.startTime() + f;
    }

    public float reservedTop(float f) {
        if (!this.isEnabled()) {
            return 0.0F;
        } else {
            float[] bounds = this.bounds();
            if (!(bounds[2] <= 0.0F) && !(bounds[1] > 40.0F)) {
                float f2 = bounds[0] + bounds[2] / 2.0F;
                return Math.abs(f2 - f / 2.0F) < 110.0F ? bounds[1] + bounds[3] : 0.0F;
            } else {
                return 0.0F;
            }
        }
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        String idleText = LocalTime.now().format(CLOCK_FORMAT);
        String idleDetail = client.getCurrentFps() + " fps";
        switch (this.idle.get()) {
            case CLOCK_FPS:
                this.idleText = idleText;
                this.idleDetail = idleDetail;
                break;
            case CLOCK:
                this.idleText = idleText;
                this.idleDetail = "";
                break;
            case FPS_PING:
                this.idleText = idleDetail;
                this.idleDetail = "";
                if (client.getNetworkHandler() != null && client.player != null && !client.isIntegratedServerRunning()) {
                    PlayerListEntry playerListEntry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                    if (playerListEntry != null) {
                        this.idleDetail = playerListEntry.getLatency() + " " + I18n.translate("zelesta.unit.ms");
                    }
                }
                break;
            case HIDDEN:
                this.idleText = this.idleDetail = "";
        }
    }

    private void updateScene(HudContext hudContext) {
        float startTime = Theme.startTime();
        float f = Math.min(0.1F, startTime - this.lastUpdateTime);
        if (!(f < 4.0E-4F)) {
            this.lastUpdateTime = startTime;
            Notifications.Shown shown = this.notices.isOn() && !hudContext.preview ? Notifications.shown() : null;
            NowPlaying.Track nowPlaying = !this.music.isOn()
                ? NowPlaying.Track.NONE
                : (hudContext.preview ? PREVIEW_TRACK : (HudModules.music() != null ? HudModules.music().track() : NowPlaying.Track.NONE));
            StopwatchModule stopwatch = HudModules.stopwatch();
            State state;
            String sceneKey;
            if (shown != null) {
                state = State.NOTICE;
                sceneKey = "notice:" + shown.message() + "|" + shown.subtitle();
            } else if (startTime < this.momentEndTime) {
                state = State.MOMENT;
                sceneKey = "moment:" + this.momentTitle + "|" + this.momentSubtitle;
            } else if (this.timer.isOn() && stopwatch != null && stopwatch.isRunning()) {
                state = State.TIMER;
                sceneKey = "timer";
            } else if (nowPlaying.present() && nowPlaying.isPlaying()) {
                state = State.MUSIC;
                sceneKey = "music:" + nowPlaying.message();
            } else {
                state = State.IDLE;
                sceneKey = "idle";
            }

            boolean flag3 = sceneKey.equals(this.sceneKey);
            this.fadingOut = !flag3;
            this.sceneOpacity = MathHelper.clamp(this.sceneOpacity + (flag3 ? 1 : -1) * f / (flag3 ? 0.16F : 0.09F), 0.0F, 1.0F);
            if (!flag3 && this.sceneOpacity <= 0.001F) {
                this.state = state;
                this.sceneKey = sceneKey;
                this.sceneChanged = true;
            }

            switch (this.state) {
                case IDLE:
                    this.shownIdleText = this.idleText;
                    this.shownIdleDetail = this.idleDetail;
                    this.sceneColor = hudContext.accent();
                    break;
                case MUSIC:
                    if (nowPlaying.present()) {
                        this.sceneTitle = nowPlaying.message();
                        this.sceneSubtitle = nowPlaying.artist();
                    }

                    this.sceneColor = hudContext.accent();
                    break;
                case TIMER:
                    this.sceneTitle = stopwatch == null ? "" : stopwatch.delayMs();
                    this.sceneSubtitle = "";
                    this.sceneIcon = 57824;
                    this.sceneColor = hudContext.accent();
                    break;
                case MOMENT:
                    this.sceneTitle = this.momentTitle;
                    this.sceneSubtitle = this.momentSubtitle;
                    this.sceneColor = this.momentColor;
                    this.sceneIcon = this.momentIcon;
                    this.remainingFraction = -1.0F;
                    break;
                case NOTICE:
                    if (shown != null) {
                        this.sceneTitle = shown.message();
                        this.sceneSubtitle = shown.subtitle();
                        this.sceneColor = shown.kind();
                        this.remainingFraction = shown.remaining();
                    }

                    this.sceneIcon = 0;
            }
        }
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        this.updateScene(hudContext);
        return this.state != State.IDLE || this.idle.get() != Type.HIDDEN || hudContext.preview;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        this.updateScene(hudContext);

        return switch (this.state) {
            case IDLE -> {
                float f = hudContext.textWidth(hudContext.semibold, this.shownIdleText, 7.2F);
                float f2 = this.shownIdleDetail.isEmpty() ? 0.0F : 9.0F + hudContext.textWidth(hudContext.regular, this.shownIdleDetail, 7.2F);
                yield new PieceSize(19.0F + f + f2 + 9.0F, 16.0F);
            }
            case MUSIC -> new PieceSize(28.0F + Math.min(hudContext.textWidth(hudContext.medium, this.sceneTitle, 7.2F), MAX_TRACK_WIDTH) + 9.0F, 18.0F);
            case TIMER -> new PieceSize(23.0F + hudContext.textWidth(hudContext.semibold, this.sceneTitle, 7.5F) + 9.0F, 17.0F);
            case MOMENT, NOTICE -> {
                float f3 = Math.max(
                    hudContext.textWidth(hudContext.semibold, this.sceneTitle, 7.5F),
                    this.sceneSubtitle.isEmpty() ? 0.0F : hudContext.textWidth(hudContext.regular, this.sceneSubtitle, 6.5F)
                );
                yield new PieceSize(25.0F + Math.min(f3, MAX_NOTICE_WIDTH) + 9.0F + 3.0F, this.sceneSubtitle.isEmpty() ? 20.0F : 30.0F);
            }
        };
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        float getAlpha = hudContext.getAlpha;
        hudContext.getAlpha = getAlpha * this.sceneOpacity * this.sceneOpacity;
        hudContext.clip(0.0F, 0.0F, f, f2);
        if (this.sceneChanged) {
            this.sceneChanged = false;
            hudContext.spring("is:scene", 0.0, 0.34, 0.9).snap(0.0);
        }

        float f3 = hudContext.animate("is:scene", 1.0F, 1.0F, 0.34, 0.9);
        float f4 = this.fadingOut ? -3.0F * (1.0F - this.sceneOpacity) : 3.0F * (1.0F - f3);
        boolean flag3 = Math.abs(f4) > 0.01F;
        Matrix3x2fStack matrices = hudContext.penalizedPathLength.getMatrices();
        if (flag3) {
            matrices.pushMatrix();
            matrices.translate(0.0F, f4);
        }

        switch (this.state) {
            case IDLE:
                this.drawIdle(hudContext, f2);
                break;
            case MUSIC:
                this.drawMusic(hudContext, f, f2);
                break;
            case TIMER:
                this.drawTimer(hudContext, f2);
                break;
            case MOMENT:
            case NOTICE:
                this.drawMoment(hudContext, f, f2);
        }

        if (flag3) {
            matrices.popMatrix();
        }

        hudContext.unclip();
        hudContext.getAlpha = getAlpha;
    }

    private void drawIdle(HudContext hudContext, float f) {
        float f2 = 9.0F;
        float f3 = f / 2.0F;
        hudContext.fill(f2, (f - 5.0F) / 2.0F, 5.0F, 5.0F, 2.5F, this.sceneColor);
        f2 += 10.0F;
        if (this.shownIdleDetail.isEmpty()) {
            hudContext.centeredText(hudContext.semibold, this.shownIdleText, f2, f3, 7.2F, hudContext.getName);
        } else {
            float f4 = 6.804F;
            float f5 = hudContext.semibold.centeredBaseline(f3, f4);
            f2 += hudContext.textAtBaseline(hudContext.semibold, this.shownIdleText, f2, f5, 7.2F, hudContext.getName);
            hudContext.textAtBaseline(hudContext.regular, this.shownIdleDetail, f2 + 9.0F, f5, 7.2F, hudContext.secondary);
        }
    }

    private void drawMusic(HudContext hudContext, float f, float f2) {
        float startTime = Theme.startTime();
        float f3 = f2 / 2.0F + 5.0F;

        for (int i = 0; i < 4; i++) {
            float f4 = 0.5F + 0.5F * MathHelper.sin(startTime * (5.2F + i * 1.3F) + i * 1.9F);
            float f5 = 3.0F + 7.0F * f4 * f4;
            hudContext.fill(9.0F + i * 3.4F, f3 - f5, 2.0F, f5, 1.0F, this.sceneColor);
        }

        float f6 = 28.0F;
        float f7 = f - f6 - 9.0F;
        float f8 = hudContext.textWidth(hudContext.medium, this.sceneTitle, 7.2F);
        float f9 = 0.0F;
        if (f8 > f7) {
            float f10 = f8 - f7;
            float f11 = f10 * 2.0F + 56.0F;
            float f12 = startTime * 13.0F % f11;
            f9 = f12 < 28.0F ? 0.0F : (f12 < 28.0F + f10 ? f12 - 28.0F : (f12 < 56.0F + f10 ? f10 : f11 - f12));
        }

        hudContext.clip(f6, 0.0F, f7, f2);
        hudContext.centeredText(hudContext.medium, this.sceneTitle, f6 - f9, f2 / 2.0F, 7.2F, hudContext.getName);
        hudContext.unclip();
    }

    private void drawTimer(HudContext hudContext, float f) {
        hudContext.icon(this.sceneIcon, 13.5F, f / 2.0F, 9.0F, this.sceneColor);
        hudContext.centeredText(hudContext.semibold, this.sceneTitle, 23.0F, f / 2.0F, 7.5F, hudContext.getName);
    }

    private void drawMoment(HudContext hudContext, float f, float f2) {
        float f3 = f2 / 2.0F;
        float f4 = 9.0F;
        if (this.sceneIcon != 0) {
            hudContext.icon(this.sceneIcon, f4 + 4.5F, f3, 10.0F, this.sceneColor);
        } else {
            hudContext.fill(f4 + 1.0F, f3 - 3.5F, 7.0F, 7.0F, 3.5F, this.sceneColor);
        }

        f4 += 16.0F;
        if (this.sceneSubtitle.isEmpty()) {
            hudContext.centeredText(hudContext.semibold, this.sceneTitle, f4, f3, 7.5F, hudContext.getName);
        } else {
            float capHeight = hudContext.semibold.capHeight(7.0875F);
            float capHeight2 = hudContext.regular.capHeight(6.1425F);
            float f7 = 3.0F;
            hudContext.centeredText(hudContext.semibold, this.sceneTitle, f4, f3 - (capHeight2 + f7) / 2.0F, 7.5F, hudContext.getName);
            hudContext.centeredText(hudContext.regular, this.sceneSubtitle, f4, f3 + (capHeight + f7) / 2.0F, 6.5F, hudContext.secondary);
        }

        if (this.remainingFraction >= 0.0F) {
            hudContext.fill(f2 / 2.0F, f2 - 2.6F, (f - f2) * this.remainingFraction, 1.2F, 0.6F, ArgbUtil.withAlpha(this.sceneColor, 153));
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        MUSIC,
        TIMER,
        MOMENT,
        NOTICE;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        CLOCK_FPS,
        CLOCK,
        FPS_PING,
        HIDDEN;
    }
}
