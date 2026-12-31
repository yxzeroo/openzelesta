package zelesta.topka.features.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record AnimatedStrip(int frames, long frameMillis) {
    public static final AnimatedStrip STATIC = new AnimatedStrip(1, 1L);

    public float vScale() {
        return 1.0F / this.frames;
    }

    public float vOffset() {
        return (float)(System.currentTimeMillis() / this.frameMillis % this.frames) / this.frames;
    }
}
