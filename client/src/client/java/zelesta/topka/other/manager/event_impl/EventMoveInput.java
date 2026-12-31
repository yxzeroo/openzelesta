package zelesta.topka.other.manager.event_impl;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
public class EventMoveInput extends CancellableEvent {
    private PlayerInput input;
    private float forward;
    private float strafe;
    private boolean fixed;
    private boolean jumpManaged;

    public EventMoveInput(PlayerInput input, float forward, float strafe) {
        this.input = input;
        this.forward = forward;
        this.strafe = strafe;
    }

    public void setDirectionalLow(boolean forward, boolean backward, boolean left, boolean right) {
        this.input = new PlayerInput(forward, backward, left, right, this.input.jump(), this.input.sneak(), this.input.sprint());
    }
}
