package zelesta.hud.render.pipeline;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BatchFlusher {
    public static boolean isEnabled = true;

    private BatchFlusher() {
    }

    public static void flush() {
    }
}
