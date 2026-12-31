package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public final class FovEffect {
    private static final float RIDE_MAX_FOV = 84.0F;
    private static float rideBlend;
    private static long lastFrameNanos;

    private FovEffect() {
    }

    public static void frame() {
        long nanoTime = System.nanoTime();
        float f = lastFrameNanos == 0L ? 0.0F : Math.min(0.1F, (float)(nanoTime - lastFrameNanos) / 1.0E9F);
        lastFrameNanos = nanoTime;
        SpecHelper.frame(f);
        float f2 = SpecHelper.mounted() && !MinecraftClient.getInstance().options.getPerspective().isFirstPerson() ? 1.0F : 0.0F;
        rideBlend = rideBlend + (f2 - rideBlend) * Math.min(1.0F, f * 8.0F);
    }

    public static float fov(float f) {
        float f2 = Math.clamp(rideBlend, 0.0F, 1.0F);
        if (f2 > 0.001F && f > RIDE_MAX_FOV) {
            double d = Math.tan(Math.toRadians(f) / 2.0);
            double d2 = Math.tan(Math.toRadians(84.0) / 2.0);
            return (float)Math.toDegrees(2.0 * Math.atan(d + (d2 - d) * f2));
        } else {
            return f;
        }
    }
}
