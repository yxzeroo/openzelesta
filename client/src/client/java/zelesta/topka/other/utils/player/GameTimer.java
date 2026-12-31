package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface GameTimer {
    float getSpeed();

    void setSpeed(float speed);

    default void resetSpeed() {
        this.setSpeed(1.0F);
    }
}
