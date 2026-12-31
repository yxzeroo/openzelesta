package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.OnGroundOnly;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti Hunger",
    desc = "Reduces sprint hunger loss",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AntiHunger extends Module {
    public final BooleanSetting sprint = new BooleanSetting(this, "Sprint", true);
    public final BooleanSetting ground = new BooleanSetting(this, "Ground", true);

    public static AntiHunger get() {
        return Instance.get(AntiHunger.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && mc.world != null && event.isSend()) {
            if (!mc.player.isGliding() && !mc.player.hasVehicle()) {
                if (event.getPacket() instanceof PlayerMoveC2SPacket playerMoveC2SPacket && this.ground.getValue()) {
                    if (playerMoveC2SPacket.isOnGround()) {
                        return;
                    }

                    if (mc.player.fallDistance > 3.0) {
                        return;
                    }

                    Object packet;
                    if (playerMoveC2SPacket.changesPosition() && playerMoveC2SPacket.changesLook()) {
                        packet = new Full(
                            playerMoveC2SPacket.getX(0.0),
                            playerMoveC2SPacket.getY(0.0),
                            playerMoveC2SPacket.getZ(0.0),
                            playerMoveC2SPacket.getYaw(0.0F),
                            playerMoveC2SPacket.getPitch(0.0F),
                            true,
                            playerMoveC2SPacket.horizontalCollision()
                        );
                    } else if (playerMoveC2SPacket.changesPosition()) {
                        packet = new PositionAndOnGround(playerMoveC2SPacket.getX(0.0), playerMoveC2SPacket.getY(0.0), playerMoveC2SPacket.getZ(0.0), true, playerMoveC2SPacket.horizontalCollision());
                    } else if (playerMoveC2SPacket.changesLook()) {
                        packet = new LookAndOnGround(playerMoveC2SPacket.getYaw(0.0F), playerMoveC2SPacket.getPitch(0.0F), true, playerMoveC2SPacket.horizontalCollision());
                    } else {
                        packet = new OnGroundOnly(true, playerMoveC2SPacket.horizontalCollision());
                    }

                    event.setPacket((Packet<?>)packet);
                } else if (event.getPacket() instanceof ClientCommandC2SPacket clientCommandC2SPacket
                    && this.sprint.getValue()
                    && (clientCommandC2SPacket.getMode() == Mode.START_SPRINTING || clientCommandC2SPacket.getMode() == Mode.STOP_SPRINTING)) {
                    event.cancel();
                }
            }
        }
    }
}
