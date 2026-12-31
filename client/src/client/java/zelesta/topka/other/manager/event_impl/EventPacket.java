package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.Packet;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
public class EventPacket extends CancellableEvent {
    private Packet<?> packet;
    private Type type;

    public boolean isSend() {
        return this.type.equals(Type.SEND);
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        SEND,
        RECEIVE;
    }
}
