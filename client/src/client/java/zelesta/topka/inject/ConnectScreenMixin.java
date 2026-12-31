package zelesta.topka.inject;

import io.netty.channel.ChannelFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.network.ClientConnection;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({ConnectScreen.class})
public abstract class ConnectScreenMixin extends Screen {
    @Unique
    private static final long CONNECT_TIMEOUT_MS = 15000L;
    @Shadow
    volatile ClientConnection connection;
    @Shadow
    ChannelFuture future;
    @Shadow
    volatile boolean connectingCancelled;
    @Shadow
    @Final
    Screen parent;
    @Shadow
    @Final
    Text failureErrorMessage;
    @Shadow
    private Text status;
    @Unique
    private long zelesta$futureSeenAt = -1L;

    protected ConnectScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "tick()V", at = @At("TAIL"), require = 1)
    private void zelesta$timeoutUnreachable(CallbackInfo ci) {
        boolean flag = this.status.getContent() instanceof TranslatableTextContent translatableTextContent
            && "connect.connecting".equals(translatableTextContent.getKey())
            && (this.future == null || !this.future.isDone());
        if (flag && !this.connectingCancelled) {
            if (this.future != null) {
                if (this.zelesta$futureSeenAt < 0L) {
                    this.zelesta$futureSeenAt = Util.getMeasuringTimeMs();
                } else if (Util.getMeasuringTimeMs() - this.zelesta$futureSeenAt >= CONNECT_TIMEOUT_MS) {
                    this.connectingCancelled = true;
                    if (this.future != null) {
                        this.future.cancel(true);
                        this.future = null;
                    }

                    if (this.connection != null) {
                        this.connection.disconnect(ConnectScreen.ABORTED_TEXT);
                    }

                    this.client
                        .setScreen(new DisconnectedScreen(this.parent, this.failureErrorMessage, Text.literal("Connection timed out")));
                }
            }
        }
    }
}
