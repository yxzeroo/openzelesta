package zelesta.hud.sound;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.BufferUtils;

@Environment(EnvType.CLIENT)
public final class SoundSynth {
    public static final int RATE = 44100;

    private SoundSynth() {
    }

    public static float[] buffer(float f) {
        return new float[Math.max(1, Math.round(f * 44100.0F))];
    }

    public static void tone(
        float[] floats, float f, float f2, float f3, float f4, Type type, float f5, float f6, float f7
    ) {
        int i = Math.round(f * 44100.0F);
        int i2 = Math.round(f2 * 44100.0F);
        double d = 0.0;

        for (int j = 0; j < i2 && i + j < floats.length; j++) {
            float f8 = j / 44100.0F;
            float f9 = i2 <= 1 ? 0.0F : (float)j / (i2 - 1);
            double d2 = f3 * Math.pow(f4 / f3, f9);
            d += d2 / 44100.0;
            double d3 = d - Math.floor(d);

            float f10 = switch (type) {
                case SINE -> (float)Math.sin(d3 * Math.PI * 2.0);
                case SQUARE -> d3 < 0.5 ? 1.0F : -1.0F;
                case SAW -> (float)(d3 * 2.0 - 1.0);
                case TRIANGLE -> (float)(d3 < 0.5 ? d3 * 4.0 - 1.0 : 3.0 - d3 * 4.0);
            };
            floats[i + j] = floats[i + j] + f10 * envelope(f8, f6, f7) * f5;
        }
    }

    public static void noise(float[] floats, float f, float f2, float f3, float f4, float f5, float f6, float f7, long l) {
        Random random = new Random(l);
        int i = Math.round(f * 44100.0F);
        int i2 = Math.round(f2 * 44100.0F);
        float f8 = 0.0F;
        float f9 = 0.0F;

        for (int j = 0; j < i2 && i + j < floats.length; j++) {
            float f10 = j / 44100.0F;
            float f11 = random.nextFloat() * 2.0F - 1.0F;
            if (f6 > 0.0F) {
                f8 += (f11 - f8) * (1.0F - f6);
                f11 = f8;
            }

            if (f7 > 0.0F) {
                f9 += (f11 - f9) * (1.0F - f7);
                f11 -= f9;
            }

            floats[i + j] = floats[i + j] + f11 * envelope(f10, f4, f5) * f3;
        }
    }

    private static float envelope(float f, float f2, float f3) {
        float f4 = f2 <= 0.0F ? 1.0F : Math.min(1.0F, f / f2);
        return f4 * (float)Math.exp(-f / Math.max(5.0E-4F, f3));
    }

    public static void soften(float[] floats, float f) {
        float f2 = 0.0F;

        for (int i = 0; i < floats.length; i++) {
            f2 += (floats[i] - f2) * (1.0F - f);
            floats[i] = f2;
        }
    }

    public static float[] finish(float[] floats, float f) {
        float f2 = 0.0F;

        for (float f3 : floats) {
            f2 = Math.max(f2, Math.abs(f3));
        }

        float f4 = f2 <= 0.0F ? 1.0F : f / f2;
        int i = Math.min(floats.length / 4, 220);

        for (int j = 0; j < floats.length; j++) {
            float f5 = 1.0F;
            if (j < 40) {
                f5 = j / 40.0F;
            }

            if (j > floats.length - i) {
                f5 = Math.min(f5, (float)(floats.length - j) / i);
            }

            floats[j] *= f4 * f5;
        }

        return floats;
    }

    public static ByteBuffer toPcm(float[] floats) {
        ByteBuffer byteBuffer = BufferUtils.createByteBuffer(floats.length * 2).order(ByteOrder.LITTLE_ENDIAN);

        for (float f : floats) {
            byteBuffer.putShort((short)Math.round(Math.clamp(f, -1.0F, 1.0F) * 32767.0F));
        }

        byteBuffer.flip();
        return byteBuffer;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        SINE,
        SQUARE,
        SAW,
        TRIANGLE;
    }
}
