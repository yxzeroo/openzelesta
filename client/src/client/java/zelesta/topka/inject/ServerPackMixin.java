package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.client.network.ClientConfigurationNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.utils.NoServerPack;

@Environment(EnvType.CLIENT)
@Mixin({ClientCommonNetworkHandler.class})
public abstract class ServerPackMixin {
    @Shadow
    @Final
    protected ClientConnection connection;

    @Inject(
        method = {"onResourcePackSend(Lnet/minecraft/network/packet/s2c/common/ResourcePackSendS2CPacket;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 1
    )
    private void zelesta$blockServerPack(ResourcePackSendS2CPacket resourcePackSendS2CPacket, CallbackInfo ci) {
        boolean flag = (Object)this instanceof ClientConfigurationNetworkHandler;
        if (NoServerPack.get().block(resourcePackSendS2CPacket, this.connection, flag)) {
            ci.cancel();
        }
    }
}
