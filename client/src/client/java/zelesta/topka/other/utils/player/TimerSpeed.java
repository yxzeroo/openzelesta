package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public class TimerSpeed {
    public static void setSpeed(float speed) {
        if (MinecraftClient.getInstance().getRenderTickCounter() instanceof GameTimer gameTimer) {
            gameTimer.setSpeed(speed);
        }
    }

    public static float getSpeed() {
        return MinecraftClient.getInstance().getRenderTickCounter() instanceof GameTimer gameTimer ? gameTimer.getSpeed() : 1.0F;
    }

    public static void resetSpeed() {
        setSpeed(1.0F);
    }
}
