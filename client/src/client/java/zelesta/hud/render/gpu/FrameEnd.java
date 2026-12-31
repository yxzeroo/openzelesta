package zelesta.hud.render.gpu;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
public final class FrameEnd {
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static long ticksSinceOpened;

    private FrameEnd() {
    }

    public static long ticksSinceOpened() {
        return ticksSinceOpened;
    }

    public static void onEnd(Runnable action) {
        LISTENERS.add(action);
    }

    public static void end() {
        ticksSinceOpened++;

        try {
            MineeShader.endFrame();
            GuiDraws.endFrame();

            for (Runnable action : LISTENERS) {
                action.run();
            }
        } catch (RuntimeException exception) {
            Minee.LOGGER.error("[zelesta] frame end failed", exception);
        }
    }
}
