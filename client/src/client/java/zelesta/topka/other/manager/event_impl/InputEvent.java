package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
public class InputEvent extends CancellableEvent {
    private PlayerInput input;

    public void setJumping(boolean jumping) {
        this.input = new PlayerInput(
            this.input.forward(),
            this.input.backward(),
            this.input.left(),
            this.input.right(),
            jumping,
            this.input.sneak(),
            this.input.sprint()
        );
    }

    public void setDirectional(boolean forward, boolean backward, boolean left, boolean right) {
        this.input = new PlayerInput(forward, backward, left, right, this.input.jump(), this.input.sneak(), this.input.sprint());
    }

    public void setSneaking(boolean sneaking) {
        this.input = new PlayerInput(
            this.input.forward(),
            this.input.backward(),
            this.input.left(),
            this.input.right(),
            this.input.jump(),
            sneaking,
            this.input.sprint()
        );
    }

    public void inputNone() {
        this.input = new PlayerInput(false, false, false, false, false, false, false);
    }

    public int forward() {
        return this.input.forward() ? 1 : (this.input.backward() ? -1 : 0);
    }

    public float sideways() {
        return this.input.left() ? 1.0F : (this.input.right() ? -1.0F : 0.0F);
    }
}
