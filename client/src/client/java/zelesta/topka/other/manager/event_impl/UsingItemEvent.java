package zelesta.topka.other.manager.event_impl;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
public class UsingItemEvent extends CancellableEvent {
    byte type;
    Hand hand;
    float speedMultiplier = 1.0F;

    public UsingItemEvent(byte type) {
        this.type = type;
    }

    public UsingItemEvent(byte type, Hand hand) {
        this.type = type;
        this.hand = hand;
    }
}
