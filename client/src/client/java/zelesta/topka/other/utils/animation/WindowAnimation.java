package zelesta.topka.other.utils.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Animations;

@Environment(EnvType.CLIENT)
public final class WindowAnimation {
    public static final float SCALE_MIN = 0.9F;
    public static final float SLIDE_OFFSET = 24.0F;
    private static float originX = -1.0F;
    private static float originY = -1.0F;

    private WindowAnimation() {
    }

    public static boolean active() {
        Animations animations = animationsModule();
        if (animations != null && animations.isEnabled() && animations.inventory.getValue()) {
            MinecraftClient client = MinecraftClient.getInstance();
            return client != null && client.world != null;
        } else {
            return false;
        }
    }

    public static float[] transform(float f, float f2) {
        float scale2 = scale();
        float slideY2 = slideY();
        float centerX2 = centerX();
        float centerY2 = centerY();
        return new float[]{centerX2 + (f - centerX2) * scale2, centerY2 + (f2 - centerY2) * scale2 + slideY2};
    }

    public static void setCenter(float originX2, float originY2) {
        originX = originX2;
        originY = originY2;
    }

    public static float eased() {
        Animations animations = animationsModule();
        return animations != null ? animations.inventory() : 0.0F;
    }

    public static float scale() {
        return SCALE_MIN + 0.100000024F * eased();
    }

    public static float slideY() {
        return (1.0F - eased()) * SLIDE_OFFSET;
    }

    public static float centerX() {
        return originX >= 0.0F ? originX : MinecraftClient.getInstance().getWindow().getScaledWidth() / 2.0F;
    }

    public static float centerY() {
        return originY >= 0.0F ? originY : MinecraftClient.getInstance().getWindow().getScaledHeight() / 2.0F;
    }

    private static Animations animationsModule() {
        return Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
    }
}
