package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRotationS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import zelesta.topka.features.module.impl.combat.NoServerDesync;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayNetworkHandler.class})
public class NoServerDesyncMixin {
    @WrapMethod(
        method = {"onPlayerPositionLook(Lnet/minecraft/network/packet/s2c/play/PlayerPositionLookS2CPacket;)V"}
    )
    private void keepCameraOnTeleport(PlayerPositionLookS2CPacket playerPositionLookS2CPacket, Operation<Void> original) {
        keepCamera(() -> original.call(playerPositionLookS2CPacket));
    }

    @WrapMethod(
        method = {"onPlayerRotation(Lnet/minecraft/network/packet/s2c/play/PlayerRotationS2CPacket;)V"}
    )
    private void keepCameraOnRotation(PlayerRotationS2CPacket playerRotationS2CPacket, Operation<Void> original) {
        keepCamera(() -> original.call(playerRotationS2CPacket));
    }

    @Unique
    private static void keepCamera(Runnable action) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null && NoServerDesync.get().isEnabled()) {
            float yaw = player.getYaw();
            float pitch = player.getPitch();
            float lastYaw = player.lastYaw;
            float lastPitch = player.lastPitch;
            action.run();
            player.setYaw(yaw);
            player.setPitch(pitch);
            player.lastYaw = lastYaw;
            player.lastPitch = lastPitch;
        } else {
            action.run();
        }
    }
}
