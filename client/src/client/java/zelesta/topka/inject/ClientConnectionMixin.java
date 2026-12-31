package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.proxy.HttpProxyHandler;
import io.netty.handler.proxy.Socks4ProxyHandler;
import io.netty.handler.proxy.Socks5ProxyHandler;
import java.net.InetSocketAddress;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.handler.PacketSizeLogger;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CustomPayloadC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.AutoGApple;
import zelesta.topka.features.module.impl.utils.ClientSpoofer;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.ScreenCloseEvent;
import zelesta.topka.other.proxy.Proxy;
import zelesta.topka.other.proxy.ProxyManager;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({ClientConnection.class})
public class ClientConnectionMixin {
    @Unique
    private static boolean stackOverflowFix;

    @WrapOperation(
        method = {"handlePacket(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/packet/Packet;apply(Lnet/minecraft/network/listener/PacketListener;)V"
        )}
    )
    private static <T extends PacketListener> void triggerReceivePacketEvent(Packet<T> packet, PacketListener packetListener, Operation<Void> original) {
        if (packetListener.getSide() != NetworkSide.CLIENTBOUND) {
            original.call(packet, packetListener);
        } else {
            EventPacket event = new EventPacket(packet, EventPacket.Type.RECEIVE);
            event.hook();
            if (!event.isCancelled()) {
                original.call(event.getPacket(), packetListener);
            }
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    public void triggerSendPacketEvent(Packet<?> packet, CallbackInfo ci) {
        if (!stackOverflowFix && ((ClientConnection)(Object)this).getSide() == NetworkSide.CLIENTBOUND) {
            EventPacket event = new EventPacket(packet, EventPacket.Type.SEND);
            event.hook();
            if (event.isCancelled()) {
                ci.cancel();
            } else {
                Packet<?> packet2 = event.getPacket();
                if (packet2 != packet) {
                    ci.cancel();
                    stackOverflowFix = true;

                    try {
                        if (IMinecraft.mc.getNetworkHandler() != null) {
                            IMinecraft.mc.getNetworkHandler().sendPacket(packet2);
                        }
                    } finally {
                        stackOverflowFix = false;
                    }
                } else {
                    if (packet instanceof CloseHandledScreenC2SPacket closeHandledScreenC2SPacket) {
                        MinecraftClient client = MinecraftClient.getInstance();
                        ScreenCloseEvent event2 = new ScreenCloseEvent(client.currentScreen, closeHandledScreenC2SPacket.getSyncId());
                        event2.hook();
                        if (event2.isCancelled()) {
                            ci.cancel();
                        }
                    }
                }
            }
        }
    }

    @WrapMethod(
        method = {"send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V"}
    )
    private void spoofClient(Packet<?> packet, ChannelFutureListener channelFutureListener, boolean flag, Operation<Void> original) {
        Object show = packet;
        if (packet instanceof CustomPayloadC2SPacket customPayloadC2SPacket && ((ClientConnection)(Object)this).getSide() == NetworkSide.CLIENTBOUND) {
            show = ClientSpoofer.show(customPayloadC2SPacket);
        }

        if (show != null) {
            original.call(show, channelFutureListener, flag);
        }
    }

    @Inject(
        method = {"sendInternal(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V"},
        at = {@At("RETURN")},
        require = 1
    )
    private void traceGappleNetworkWrite(Packet<?> packet, ChannelFutureListener channelFutureListener, boolean flag, CallbackInfo ci) {
        if (AutoGApple.isTracedOutgoingPacket(packet)) {
            if (((ClientConnection)(Object)this).getSide() == NetworkSide.CLIENTBOUND && Client.get() != null) {
                AutoGApple autoGApple = AutoGApple.get();
                if (autoGApple != null) {
                    autoGApple.onNetworkWrite(packet, flag);
                }
            }
        }
    }

    @Inject(
        method = {"addHandlers(Lio/netty/channel/ChannelPipeline;Lnet/minecraft/network/NetworkSide;ZLnet/minecraft/network/handler/PacketSizeLogger;)V"},
        at = {@At("RETURN")}
    )
    private static void addProxyHandler(ChannelPipeline channelPipeline, NetworkSide networkSide, boolean flag, PacketSizeLogger packetSizeLogger, CallbackInfo ci) {
        Proxy proxy = currentProxy();
        if (proxy != null && networkSide == NetworkSide.CLIENTBOUND && !flag) {
            InetSocketAddress inetSocketAddress = new InetSocketAddress(proxy.getHost(), proxy.getPort());
            switch (proxy.getType()) {
                case SOCKS4:
                    channelPipeline.addFirst(
                        "zelesta_socks4_proxy",
                        proxy.getUser().isEmpty() ? new Socks4ProxyHandler(inetSocketAddress) : new Socks4ProxyHandler(inetSocketAddress, proxy.getUser())
                    );
                    break;
                case HTTP:
                    channelPipeline.addFirst(
                        "zelesta_http_proxy",
                        proxy.getUser().isEmpty() ? new HttpProxyHandler(inetSocketAddress) : new HttpProxyHandler(inetSocketAddress, proxy.getUser(), proxy.getPass())
                    );
                    break;
                default:
                    channelPipeline.addFirst(
                        "zelesta_socks5_proxy",
                        proxy.getUser().isEmpty()
                            ? new Socks5ProxyHandler(inetSocketAddress)
                            : new Socks5ProxyHandler(inetSocketAddress, proxy.getUser(), proxy.getPass())
                    );
            }
        }
    }

    @Unique
    private static Proxy currentProxy() {
        if (Client.get() == null) {
            return null;
        } else {
            ProxyManager proxyManager = Client.get().proxyManager();
            return proxyManager == null ? null : proxyManager.getActive();
        }
    }
}
