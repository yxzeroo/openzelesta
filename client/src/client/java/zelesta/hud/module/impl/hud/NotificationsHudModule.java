package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.render.ImageBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.Corners;
import zelesta.hud.setting.BooleanSetting;
import zelesta.topka.other.screen.clickgui.ModuleIcons;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.logo.Logos;

@Environment(EnvType.CLIENT)
public final class NotificationsHudModule extends HudElement {
    private static final List<NotificationItem> NOTIFICATIONS = new ArrayList<>();
    private static final int MAX_VISIBLE = 5;
    private static final int MAX_QUEUED = 12;
    private static final long LIFETIME_MILLIS = 2800L;
    private static final long ENTER_MILLIS = 220L;
    private static final long EXIT_MILLIS = 420L;
    private static final float ROW_HEIGHT = 22.0F;
    private static final float ROW_SPACING = 26.0F;
    private static final float PROGRESS_MIN_WIDTH = 260.0F;
    private static volatile Progress progress;
    private static final float ICON_SIZE = 11.0F;
    private final BooleanSetting moduleIcons = this.add(new BooleanSetting("module_icons", true));
    private final PieceLayout pieceLayout = this.pieces().readout(PieceLayout.Readout.BAR).build();

    public static void setProgress(Progress progress2) {
        progress = progress2;
    }

    public static Progress progress() {
        return progress;
    }

    public static void push(String name, boolean enabled) {
        push(name, enabled, -1);
    }

    public static void push(String name, boolean enabled, int icon) {
        long currentTimeMillis = System.currentTimeMillis();
        synchronized (NOTIFICATIONS) {
            NOTIFICATIONS.add(new NotificationItem(name, enabled, icon, currentTimeMillis, currentTimeMillis + LIFETIME_MILLIS));
            int i = 0;

            for (int j = NOTIFICATIONS.size() - 1; j >= 0; j--) {
                NotificationItem entry = NOTIFICATIONS.get(j);
                if (!entry.fading(currentTimeMillis)) {
                    if (++i > MAX_VISIBLE) {
                        NOTIFICATIONS.set(j, new NotificationItem(entry.name(), entry.enabled(), entry.icon(), entry.timestamp(), currentTimeMillis));
                    }
                }
            }

            while (NOTIFICATIONS.size() > MAX_QUEUED) {
                NOTIFICATIONS.remove(0);
            }
        }
    }

    public NotificationsHudModule() {
        super("notifications", false, Anchor.TOP, 0.0F, 137.0F);
    }

    @Override
    public int icon() {
        return 57433;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected boolean popsIn() {
        return false;
    }

    @Override
    protected float minimumStackHeight() {
        return 26.0F;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        synchronized (NOTIFICATIONS) {
            return !NOTIFICATIONS.isEmpty() || progress != null || hudContext != null && hudContext.preview;
        }
    }

    private static float smoothstep(float f) {
        float f2 = Math.clamp(f, 0.0F, 1.0F);
        return f2 * f2 * (3.0F - 2.0F * f2);
    }

    private List<NotificationItem> activeNotifications(HudContext hudContext, long l) {
        List<NotificationItem> entries = new ArrayList<>();
        synchronized (NOTIFICATIONS) {
            Iterator<NotificationItem> iterator = NOTIFICATIONS.iterator();

            while (iterator.hasNext()) {
                NotificationItem entry = iterator.next();
                if (entry.expired(l)) {
                    iterator.remove();
                } else {
                    entries.add(entry);
                }
            }
        }

        if (entries.isEmpty() && hudContext != null && hudContext.preview) {
            entries.add(new NotificationItem("Attack Aura", true, ModuleIcons.cell("Attack Aura"), l - 1000L, l + 1000L));
            entries.add(new NotificationItem("No Slow", false, ModuleIcons.cell("No Slow"), l - 500L, l + 1000L));
        }

        return entries;
    }

    private ZelestaHud.Cell toggleCell(NotificationItem entry) {
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.height = 22.0F;
        helper.fill = -16777216;
        helper.radius = 8.0F;
        helper.text = entry.name() + " ";
        helper.color = -1250062;
        helper.secondaryText = entry.enabled() ? "enabled" : "disabled";
        helper.color2 = entry.enabled() ? ZelestaHud.A() : -1250062;
        helper.padR = 26.0F;
        helper.padL = this.showsIcon(entry) ? 25.0F : 9.0F;
        helper.fontSize = 14.5F;
        helper.width = helper.padL
            + ZelestaHud.measureText(null, helper.text, helper.fontSize, false)
            + Math.max(
                ZelestaHud.measureText(null, "enabled", helper.fontSize, false),
                ZelestaHud.measureText(null, "disabled", helper.fontSize, false)
            )
            + helper.padR;
        return helper;
    }

    private boolean showsIcon(NotificationItem entry) {
        return entry.icon() >= 0 && this.moduleIcons.isOn();
    }

    private void drawModuleIcon(HudContext hudContext, int i, float f, float f2) {
        AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(Logos.icons());
        Logos.IconCell data = Logos.iconCell(i);
        int i2 = ZelestaHud.A();
        int i3 = Theme.gradient(i2) ? Theme.gradientEnd() : i2;
        ImageBatch.tinted(
            hudContext.penalizedPathLength,
            texture,
            data.u0(),
            data.v0(),
            data.u1(),
            data.v1(),
            data.left(f, 11.0F),
            data.top(f2, 11.0F),
            11.0F,
            11.0F,
            Corners.NONE,
            hudContext.getAlpha,
            i2,
            i3
        );
    }

    private ZelestaHud.Cell progressCell(Progress progress) {
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.height = 22.0F;
        helper.fill = -16777216;
        helper.radius = 8.0F;
        helper.text = progress.fraction() < 0.0F
            ? progress.title() + " "
            : progress.title() + " " + Math.round(Math.clamp(progress.fraction(), 0.0F, 1.0F) * 100.0F) + "% ";
        helper.color = -1250062;
        helper.secondaryText = progress.detail();
        helper.color2 = -7631975;
        helper.padR = 9.0F;
        helper.padL = 9.0F;
        helper.fontSize = 14.5F;
        return helper;
    }

    private ZelestaHud.Cell progressExtraCell(Progress progress) {
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.height = 22.0F;
        helper.fill = -16777216;
        helper.radius = 8.0F;
        helper.text = progress.extra();
        helper.color = -7631975;
        helper.padR = 9.0F;
        helper.padL = 9.0F;
        helper.fontSize = 13.5F;
        return helper;
    }

    private float progressWidth(HudContext hudContext, Progress progress) {
        float f = Math.max(PROGRESS_MIN_WIDTH, ZelestaHud.el(null, hudContext, this.progressCell(progress)).getWidth());
        return progress.extra() == null ? f : Math.max(f, ZelestaHud.el(null, hudContext, this.progressExtraCell(progress)).getWidth());
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        List<NotificationItem> entries = this.activeNotifications(hudContext, currentTimeMillis);
        Progress progress2 = progress;
        float getWidth = progress2 == null ? 0.0F : this.progressWidth(hudContext, progress2);
        float f = progress2 == null ? 0.0F : 26.0F * progress2.rows();
        if (entries.isEmpty() && progress2 == null) {
            return new PieceSize(1.0F, 1.0F);
        } else {
            for (NotificationItem entry : entries) {
                getWidth = Math.max(getWidth, ZelestaHud.el(null, hudContext, this.toggleCell(entry)).getWidth());
                f += 26.0F * entry.presence(currentTimeMillis);
            }

            return new PieceSize(getWidth, Math.max(1.0F, f));
        }
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        long currentTimeMillis = System.currentTimeMillis();
        List<NotificationItem> entries = this.activeNotifications(hudContext, currentTimeMillis);
        Progress progress2 = progress;
        if (!entries.isEmpty() || progress2 != null) {
            float getAlpha = hudContext.getAlpha;
            float y = 0.0F;
            if (progress2 != null) {
                ZelestaHud.Cell progressCell = this.progressCell(progress2);
                float w = this.progressWidth(hudContext, progress2);
                progressCell.x = (f - w) / 2.0F;
                progressCell.y = y;
                progressCell.width = w;
                ZelestaHud.el(hudContext.penalizedPathLength, hudContext, progressCell);
                float f3 = w - 12.0F;
                int i = 872415231;
                if (progress2.fraction() >= 0.0F) {
                    ZelestaHud.rr(hudContext.penalizedPathLength, progressCell.x + 6.0F, progressCell.y + 19.0F, f3, 2.0F, 1.0F, i, hudContext.getAlpha);
                }

                float f4 = f3 * Math.clamp(progress2.fraction(), 0.0F, 1.0F);
                if (f4 > 1.0F) {
                    ZelestaHud.rr(
                        hudContext.penalizedPathLength, progressCell.x + 6.0F, progressCell.y + 19.0F, f4, 2.0F, 1.0F, ZelestaHud.A(), hudContext.getAlpha
                    );
                }

                y += 26.0F;
                if (progress2.extra() != null) {
                    ZelestaHud.Cell progressExtraCell = this.progressExtraCell(progress2);
                    progressExtraCell.x = progressCell.x;
                    progressExtraCell.y = y;
                    progressExtraCell.width = w;
                    ZelestaHud.el(hudContext.penalizedPathLength, hudContext, progressExtraCell);
                    y += 26.0F;
                }
            }

            for (NotificationItem entry : entries) {
                float intro = entry.intro(currentTimeMillis);
                float outro = entry.outro(currentTimeMillis);
                float f7 = intro * (1.0F - outro);
                float y2 = y + (1.0F - intro) * -12.0F + outro * -6.0F;
                y += 26.0F * f7;
                if (!(f7 <= 0.005F)) {
                    hudContext.getAlpha = getAlpha * f7;
                    ZelestaHud.Cell helper = this.toggleCell(entry);
                    float width = ZelestaHud.el(null, hudContext, helper).getWidth();
                    helper.x = (f - width) / 2.0F;
                    helper.y = y2;
                    ZelestaHud.el(hudContext.penalizedPathLength, hudContext, helper);
                    if (this.showsIcon(entry)) {
                        this.drawModuleIcon(hudContext, entry.icon(), helper.x + 9.0F + 5.5F, helper.y + 11.0F);
                    }

                    float f8 = 16.0F;
                    float f9 = 9.0F;
                    float f10 = helper.x + width - f8 - 6.0F;
                    float f11 = helper.y + (22.0F - f9) / 2.0F;
                    float f12 = entry.enabled() ? 0.2F + 0.8F * intro : 0.8F * (1.0F - intro);
                    int i2 = -14012868;
                    int i3 = ColorUtil.interpolateColor2(i2, -13707917, Math.clamp(f12, 0.0F, 1.0F));
                    float f13 = Math.clamp(1.0F - (float)(currentTimeMillis - entry.timestamp()) / 3220.0F, 0.0F, 1.0F);
                    PieceLayout.Readout readout = this.pieceLayout.readout(PieceLayout.Readout.BAR);
                    int i4 = entry.enabled() ? -13707917 : -1547697;
                    if (readout == PieceLayout.Readout.RING) {
                        float f14 = f10 + f8 / 2.0F;
                        float f15 = helper.y + 11.0F;
                        ZelestaHud.ring(hudContext.penalizedPathLength, hudContext, f14, f15, 6.0F, 1.6F, 1.0F, i2);
                        ZelestaHud.ring(hudContext.penalizedPathLength, hudContext, f14, f15, 6.0F, 1.6F, f13, i4);
                    } else if (readout == PieceLayout.Readout.TIMER) {
                        String text = String.format(Locale.ROOT, "%.1fs", f13 * 3220.0F / 1000.0F);
                        ZelestaHud.txt(
                            hudContext.penalizedPathLength, hudContext, text, f10 + f8, helper.y + 11.0F, 11.0F, ZelestaHud.A(), true, 1
                        );
                    } else {
                        ZelestaHud.rr(hudContext.penalizedPathLength, f10, f11, f8, f9, f9 / 2.0F, i3, hudContext.getAlpha);
                        float f16 = 3.0F;
                        float f17 = f8 - f16 * 2.0F - 2.4F;
                        float f18 = f10 + 1.2F + f17 * f12;
                        float f19 = f11 + (f9 - f16 * 2.0F) / 2.0F;
                        ZelestaHud.rr(hudContext.penalizedPathLength, f18, f19, f16 * 2.0F, f16 * 2.0F, f16, -1, hudContext.getAlpha);
                        float f20 = (width - 12.0F) * f13;
                        if (f20 > 1.0F) {
                            ZelestaHud.rr(
                                hudContext.penalizedPathLength, helper.x + 6.0F, helper.y + 21.5F, f20, 1.2F, 0.6F, ZelestaHud.A(), hudContext.getAlpha
                            );
                        }
                    }
                }
            }

            hudContext.getAlpha = getAlpha;
        }
    }

    @Environment(EnvType.CLIENT)
    public record NotificationItem(String name, boolean enabled, int icon, long timestamp, long fadeStart) {
        boolean fading(long l) {
            return l >= this.fadeStart;
        }

        boolean expired(long l) {
            return l >= this.fadeStart + EXIT_MILLIS;
        }

        float intro(long l) {
            return NotificationsHudModule.smoothstep((float)(l - this.timestamp) / 220.0F);
        }

        float outro(long l) {
            return NotificationsHudModule.smoothstep((float)(l - this.fadeStart) / 420.0F);
        }

        float presence(long l) {
            return this.intro(l) * (1.0F - this.outro(l));
        }
    }

    @Environment(EnvType.CLIENT)
    public record Progress(String title, String detail, float fraction, String extra) {
        int rows() {
            return this.extra == null ? 1 : 2;
        }
    }
}
