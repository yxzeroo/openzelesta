package zelesta.hud.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.style.Paint;

@Environment(EnvType.CLIENT)
final class QuadUniforms {
    private static final float[] STOP_POSITIONS = new float[4];

    private QuadUniforms() {
    }

    static void upload(MineeShader shader, String text, Paint paint) {
        int stopCount = paint.stopCount();

        for (int i = 0; i < 4; i++) {
            STOP_POSITIONS[i] = i < stopCount ? paint.done(i) : 1.0F;
        }

        double radians = Math.toRadians(paint.angle() + paint.startServer() * Theme.startTime());
        shader.safeGetUniform(text + "Type").setter(paint.type().ordinal());
        shader.safeGetUniform(text + "Count").setter(stopCount);
        shader.safeGetUniform(text + "Lab").setter(paint.lab());
        shader.safeGetUniform(text + "Pos").setter(STOP_POSITIONS[0], STOP_POSITIONS[1], STOP_POSITIONS[2], STOP_POSITIONS[3]);
        shader.safeGetUniform(text + "Dir").setter((float)Math.cos(radians), (float)Math.sin(radians));
        shader.safeGetUniform(text + "Center").setter(paint.minX(), paint.centerY());
        shader.safeGetUniform(text + "Radius").setter(paint.radius());
    }
}
