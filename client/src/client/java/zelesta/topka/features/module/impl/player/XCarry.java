package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "X Carry",
    category = Category.PLAYER,
    desc = "Keeps items in crafting grid"
)
@Environment(EnvType.CLIENT)
public class XCarry extends Module {
    public static XCarry get() {
        return Instance.get(XCarry.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() && mc.player != null) {
            if (event.getPacket() instanceof CloseHandledScreenC2SPacket closeHandledScreenC2SPacket && closeHandledScreenC2SPacket.getSyncId() == 0) {
                event.cancel();
            }
        }
    }
}
