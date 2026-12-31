package zelesta.topka.inject;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.DirectConnectScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.network.ServerInfo.ServerType;
import net.minecraft.client.network.ServerInfo.Status;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.joml.Matrix3x2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.ViewportScale;

@Environment(EnvType.CLIENT)
@Mixin({DirectConnectScreen.class})
public abstract class DirectConnectScreenMixin extends Screen {
    @Unique
    private static final Logger ZELESTA$LOGGER = LoggerFactory.getLogger("client/DirectConnect");
    @Unique
    private static final long PING_DELAY_MS = 450L;
    @Unique
    private static final int CARD_W = 200;
    @Unique
    private static final int CARD_H = 46;
    @Unique
    private static final int CARD_Y = 144;
    @Unique
    private static final int ICON = 32;
    @Shadow
    private TextFieldWidget addressField;
    @Unique
    private MultiplayerServerListPinger zelesta$pinger;
    @Unique
    private ServerInfo zelesta$preview;
    @Unique
    private String zelesta$typed = "";
    @Unique
    private long zelesta$typedAt;
    @Unique
    private WorldIcon zelesta$icon;
    @Unique
    private byte[] zelesta$iconBytes;
    @Unique
    private float zelesta$shown;
    @Unique
    private long zelesta$frameAt;

    protected DirectConnectScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"), require = 1)
    private void zelesta$initPreview(CallbackInfo ci) {
        if (this.zelesta$pinger == null) {
            this.zelesta$pinger = new MultiplayerServerListPinger();
        }

        this.zelesta$layoutButtons();
    }

    @Unique
    private int zelesta$cardY() {
        return this.addressField == null ? CARD_Y : this.addressField.getY() + this.addressField.getHeight() + 8;
    }

    @Unique
    private void zelesta$layoutButtons() {
        if (this.addressField != null) {
            int i = this.zelesta$cardY() + CARD_H + 6;
            int maxValue = Integer.MAX_VALUE;
            int minValue = Integer.MIN_VALUE;

            for (Element element : this.children()) {
                if (element instanceof ButtonWidget buttonWidget && this.zelesta$inColumn(buttonWidget)) {
                    maxValue = Math.min(maxValue, buttonWidget.getY());
                    minValue = Math.max(minValue, buttonWidget.getY() + buttonWidget.getHeight());
                }
            }

            if (maxValue != Integer.MAX_VALUE && maxValue < i) {
                int i2 = Math.max(0, this.height - 6 - minValue);
                int i3 = Math.min(i - maxValue, i2);
                if (i3 > 0) {
                    for (Element element2 : this.children()) {
                        if (element2 instanceof ButtonWidget buttonWidget2 && this.zelesta$inColumn(buttonWidget2)) {
                            buttonWidget2.setY(buttonWidget2.getY() + i3);
                        }
                    }
                }
            }
        }
    }

    @Unique
    private boolean zelesta$inColumn(ButtonWidget buttonWidget) {
        int getX = this.addressField.getX();
        int i2 = getX + this.addressField.getWidth();
        return buttonWidget.getX() < i2 && buttonWidget.getX() + buttonWidget.getWidth() > getX;
    }

    @Inject(method = "removed()V", at = @At("HEAD"), require = 1)
    private void zelesta$stopPreview(CallbackInfo ci) {
        if (this.zelesta$pinger != null) {
            this.zelesta$pinger.cancel();
            this.zelesta$pinger = null;
        }

        if (this.zelesta$icon != null) {
            this.zelesta$icon.destroy();
            this.zelesta$icon = null;
            this.zelesta$iconBytes = null;
        }

        this.zelesta$preview = null;
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"), require = 1)
    private void zelesta$renderPreview(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (this.zelesta$pinger != null && this.addressField != null) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            String zelestatyped = this.addressField.getText().strip();
            if (!zelestatyped.equals(this.zelesta$typed)) {
                this.zelesta$typed = zelestatyped;
                this.zelesta$typedAt = measuringTimeMs;
                if (this.zelesta$preview != null && !this.zelesta$preview.address.equals(zelestatyped)) {
                    this.zelesta$pinger.cancel();
                    this.zelesta$preview = null;
                }
            }

            if (this.zelesta$preview == null && !zelestatyped.isEmpty() && measuringTimeMs - this.zelesta$typedAt >= PING_DELAY_MS && ServerAddress.isValid(zelestatyped)) {
                this.zelesta$ping(zelestatyped);
            }

            this.zelesta$pinger.tick();
            float f2 = Math.clamp((float)(measuringTimeMs - this.zelesta$frameAt) / 1000.0F, 0.0F, 0.1F);
            this.zelesta$frameAt = measuringTimeMs;
            float f3 = this.zelesta$preview != null ? 1.0F : 0.0F;
            this.zelesta$shown = this.zelesta$shown + (f3 - this.zelesta$shown) * (1.0F - (float)Math.exp(-f2 * 12.0F));
            if (!(this.zelesta$shown < 0.01F) && this.zelesta$preview != null) {
                this.zelesta$drawCard(context, this.zelesta$preview, this.zelesta$shown);
            }
        }
    }

    @Unique
    private void zelesta$ping(String address) {
        ServerInfo zelestapreview = new ServerInfo("", address, ServerType.OTHER);
        zelestapreview.setStatus(Status.PINGING);
        zelestapreview.label = Text.empty();
        zelestapreview.playerCountLabel = Text.empty();
        this.zelesta$preview = zelestapreview;
        MultiplayerServerListPinger zelestapinger = this.zelesta$pinger;
        MinecraftClient client = MinecraftClient.getInstance();
        NetworkingBackend backend = NetworkingBackend.remote(client.options.shouldUseNativeTransport());
        Util.getDownloadWorkerExecutor().execute(() -> {
            try {
                zelestapinger.add(zelestapreview, () -> {}, () -> zelesta$markPinged(zelestapreview), backend);
            } catch (UnknownHostException exception) {
                zelestapreview.setStatus(Status.UNREACHABLE);
                zelestapreview.label = Text.translatable("multiplayer.status.cannot_resolve");
            } catch (Exception exception2) {
                zelestapreview.setStatus(Status.UNREACHABLE);
                zelestapreview.label = Text.translatable("multiplayer.status.cannot_connect");
            }
        });
    }

    @Unique
    private static void zelesta$markPinged(ServerInfo serverInfo) {
        serverInfo.setStatus(serverInfo.protocolVersion == SharedConstants.getGameVersion().protocolVersion() ? Status.SUCCESSFUL : Status.INCOMPATIBLE);
    }

    @Unique
    private void zelesta$drawCard(DrawContext context, ServerInfo serverInfo, float f) {
        int i = (this.width - 200) / 2;
        int i2 = this.zelesta$cardY() + Math.round((1.0F - f) * 6.0F);
        int b = 7;
        boolean flag = serverInfo.getStatus() == Status.INCOMPATIBLE;
        boolean flag2 = serverInfo.getStatus() == Status.SUCCESSFUL || flag;
        boolean flag3 = serverInfo.getStatus() == Status.PINGING || serverInfo.getStatus() == Status.INITIAL;
        WorldIcon worldIcon = this.zelesta$icon(serverInfo);
        Matrix3x2f matrices = context.getMatrices();
        float m00 = matrices.m00;
        float f2 = matrices.m20 + i * m00;
        float f3 = matrices.m21 + i2 * m00;
        float enterWindowScale = ViewportScale.enterWindowScale();
        Render2D.beginOverlay();
        Draw2D.rect(f2, f3, 200.0F * m00, 46.0F * m00, ColorUtil.multAlpha(-1945235434, f), 10.0F * m00);
        Draw2D.outline(f2, f3, 200.0F * m00, 46.0F * m00, m00, ColorUtil.multAlpha(654311423, f), 10.0F * m00);
        if (worldIcon != null) {
            Draw2D.texture(
                worldIcon.getTextureId(),
                f2 + b * m00,
                f3 + b * m00,
                32.0F * m00,
                32.0F * m00,
                1.0F,
                7.0F * m00,
                ColorUtil.multAlpha(-1, f)
            );
        } else {
            Draw2D.rect(
                f2 + b * m00,
                f3 + b * m00,
                32.0F * m00,
                32.0F * m00,
                ColorUtil.multAlpha(352321535, f),
                7.0F * m00
            );
            IconGlyphs.draw(
                "M", f2 + (b + 16.0F) * m00, f3 + (b + 16.0F) * m00, 16.0F * m00, ColorUtil.multAlpha(-2130706433, f)
            );
        }

        int i3 = !flag2
            ? (flag3 ? -1996488705 : -34182)
            : (flag ? -11930 : (serverInfo.ping < 80L ? -9508960 : (serverInfo.ping < 200L ? -11930 : -34182)));
        Draw2D.rect(
            f2 + (200 - b - 5) * m00,
            f3 + (b + 1) * m00,
            5.0F * m00,
            5.0F * m00,
            ColorUtil.multAlpha(i3, f),
            2.5F * m00
        );
        Render2D.endOverlay();
        ViewportScale.restore(enterWindowScale);
        int x = i + b + ICON + 7;
        int width = i + 200 - b - x;
        int color = ColorUtil.multAlpha(-1, f);
        int color2 = ColorUtil.multAlpha(-5722694, f);
        if (flag3) {
            context.drawText(this.textRenderer, Text.translatable("multiplayer.status.pinging"), x, i2 + b + 1, color2, false);
        } else if (!flag2) {
            context.drawText(this.textRenderer, Text.literal("Offline"), x, i2 + b + 1, ColorUtil.multAlpha(-34182, f), false);
            List<OrderedText> orderedTexts = this.textRenderer.wrapLines(serverInfo.label, width);
            if (!orderedTexts.isEmpty()) {
                context.drawText(this.textRenderer, orderedTexts.getFirst(), x, i2 + b + 13, color2, false);
            }
        } else {
            String text = serverInfo.ping + " ms";
            int width2 = this.textRenderer.getWidth(text);
            int i4 = i + 200 - b - 9 - width2 - 4 - x;
            List<OrderedText> orderedTexts2 = this.textRenderer.wrapLines(flag ? serverInfo.version : serverInfo.playerCountLabel, Math.max(20, i4));
            if (!orderedTexts2.isEmpty()) {
                context.drawText(
                    this.textRenderer,
                    orderedTexts2.getFirst(),
                    x,
                    i2 + b + 1,
                    flag ? ColorUtil.multAlpha(-11930, f) : color,
                    false
                );
            }

            context.drawText(
                this.textRenderer,
                Text.literal(text),
                i + 200 - b - 9 - width2,
                i2 + b + 1,
                ColorUtil.multAlpha(i3, f),
                false
            );
            List<OrderedText> orderedTexts3 = this.textRenderer.wrapLines(serverInfo.label, width);

            for (int j = 0; j < Math.min(2, orderedTexts3.size()); j++) {
                context.drawText(this.textRenderer, orderedTexts3.get(j), x, i2 + b + 13 + j * 10, color, false);
            }
        }
    }

    @Unique
    private WorldIcon zelesta$icon(ServerInfo serverInfo) {
        byte[] favicon = serverInfo.getFavicon();
        if (favicon == this.zelesta$iconBytes) {
            return this.zelesta$icon;
        } else {
            if (this.zelesta$icon != null) {
                this.zelesta$icon.destroy();
                this.zelesta$icon = null;
            }

            this.zelesta$iconBytes = favicon;
            if (favicon == null) {
                return null;
            } else {
                WorldIcon zelestaicon = WorldIcon.forServer(MinecraftClient.getInstance().getTextureManager(), serverInfo.address);

                try {
                    zelestaicon.load(NativeImage.read(favicon));
                } catch (IOException exception) {
                    ZELESTA$LOGGER.warn("Invalid favicon for {}", serverInfo.address, exception);
                    zelestaicon.destroy();
                    return null;
                }

                this.zelesta$icon = zelestaicon;
                return zelestaicon;
            }
        }
    }
}
