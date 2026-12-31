package zelesta.hud.sound;

import java.util.Locale;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum EnableSound {
    TICK,
    CLICK,
    SNAP,
    WOOD,
    BLIP,
    POP,
    BUBBLE,
    WATER,
    BELL,
    CHIME,
    CRYSTAL,
    GLASS,
    METAL,
    COIN,
    PUNCH,
    THUD,
    DRUM,
    LASER,
    ZAP,
    BOING,
    WHOOSH,
    HEARTBEAT,
    FANFARE,
    POWER_UP,
    POWER_DOWN,
    ORB,
    CREAM_PRESS,
    CREAM_LAND,
    CREAM_RETURN,
    CREAM_OPEN,
    CREAM_BUBBLE,
    CREAM_TICK,
    CREAM_ON,
    CREAM_OFF,
    CREAM_KEY,
    CREAM_ERASE,
    CREAM_NOTIFY;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static EnableSound get(String text) {
        for (EnableSound enableSound : values()) {
            if (enableSound.id().equals(text)) {
                return enableSound;
            }
        }

        return null;
    }

    public float[] render() {
        float[] buffer;
        switch (this) {
            case TICK:
                buffer = SoundSynth.buffer(0.06F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 3600.0F, 3300.0F, SoundSynth.Type.SINE, 1.0F, 6.0E-4F, 0.007F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 7100.0F, 6800.0F, SoundSynth.Type.SINE, 0.25F, 4.0E-4F, 0.004F);
                SoundSynth.noise(buffer, 0.0F, 0.006F, 0.35F, 0.0F, 0.0015F, 0.0F, 0.6F, 11L);
                break;
            case CLICK:
                buffer = SoundSynth.buffer(0.05F);
                SoundSynth.tone(buffer, 0.0F, 0.03F, 1900.0F, 1200.0F, SoundSynth.Type.SQUARE, 0.35F, 4.0E-4F, 0.004F);
                SoundSynth.tone(buffer, 0.0F, 0.04F, 620.0F, 520.0F, SoundSynth.Type.SINE, 0.8F, 6.0E-4F, 0.01F);
                break;
            case SNAP:
                buffer = SoundSynth.buffer(0.04F);
                SoundSynth.noise(buffer, 0.0F, 0.03F, 1.0F, 0.0F, 0.004F, 0.0F, 0.82F, 21L);
                SoundSynth.tone(buffer, 0.0F, 0.02F, 2400.0F, 1800.0F, SoundSynth.Type.SINE, 0.3F, 3.0E-4F, 0.004F);
                break;
            case WOOD:
                buffer = SoundSynth.buffer(0.1F);
                SoundSynth.tone(buffer, 0.0F, 0.09F, 880.0F, 840.0F, SoundSynth.Type.SINE, 1.0F, 8.0E-4F, 0.025F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 1760.0F, 1700.0F, SoundSynth.Type.SINE, 0.4F, 5.0E-4F, 0.012F);
                SoundSynth.noise(buffer, 0.0F, 0.005F, 0.3F, 0.0F, 0.002F, 0.3F, 0.0F, 31L);
                break;
            case BLIP:
                buffer = SoundSynth.buffer(0.08F);
                SoundSynth.tone(buffer, 0.0F, 0.07F, 1320.0F, 1320.0F, SoundSynth.Type.SINE, 1.0F, 0.001F, 0.022F);
                SoundSynth.tone(buffer, 0.0F, 0.07F, 2640.0F, 2640.0F, SoundSynth.Type.TRIANGLE, 0.15F, 0.001F, 0.015F);
                break;
            case POP:
                buffer = SoundSynth.buffer(0.12F);
                SoundSynth.tone(buffer, 0.0F, 0.1F, 950.0F, 170.0F, SoundSynth.Type.SINE, 1.0F, 8.0E-4F, 0.035F);
                SoundSynth.noise(buffer, 0.0F, 0.012F, 0.25F, 0.0F, 0.004F, 0.2F, 0.0F, 41L);
                break;
            case BUBBLE:
                buffer = SoundSynth.buffer(0.2F);
                SoundSynth.tone(buffer, 0.0F, 0.1F, 320.0F, 1500.0F, SoundSynth.Type.SINE, 1.0F, 0.004F, 0.06F);
                SoundSynth.tone(buffer, 0.07F, 0.1F, 500.0F, 1900.0F, SoundSynth.Type.SINE, 0.5F, 0.004F, 0.045F);
                break;
            case WATER:
                buffer = SoundSynth.buffer(0.35F);
                Random random = new Random(51L);

                for (int i = 0; i < 5; i++) {
                    float f = random.nextFloat() * 0.24F;
                    float f2 = 500.0F + random.nextFloat() * 500.0F;
                    SoundSynth.tone(
                        buffer, f, 0.08F, f2, f2 * 2.6F, SoundSynth.Type.SINE, 0.5F + random.nextFloat() * 0.5F, 0.003F, 0.03F
                    );
                }
                break;
            case BELL:
                buffer = SoundSynth.buffer(1.2F);
                float[] floats2 = new float[]{1046.5F, 2093.0F, 3139.5F, 4186.0F, 5232.0F};
                float[] floats3 = new float[]{1.0F, 0.5F, 0.28F, 0.14F, 0.07F};

                for (int j = 0; j < floats2.length; j++) {
                    SoundSynth.tone(
                        buffer,
                        0.0F,
                        1.2F,
                        floats2[j],
                        floats2[j] * 0.998F,
                        SoundSynth.Type.SINE,
                        floats3[j],
                        0.002F,
                        0.9F / (1.0F + j * 0.6F)
                    );
                }
                break;
            case CHIME:
                buffer = SoundSynth.buffer(0.7F);
                float[] floats4 = new float[]{1568.0F, 1975.5F, 2349.3F};

                for (int k = 0; k < floats4.length; k++) {
                    SoundSynth.tone(buffer, k * 0.075F, 0.5F, floats4[k], floats4[k], SoundSynth.Type.SINE, 1.0F, 0.002F, 0.28F);
                    SoundSynth.tone(
                        buffer, k * 0.075F, 0.3F, floats4[k] * 2.0F, floats4[k] * 2.0F, SoundSynth.Type.SINE, 0.25F, 0.002F, 0.12F
                    );
                }
                break;
            case CRYSTAL:
                buffer = SoundSynth.buffer(0.8F);
                SoundSynth.tone(buffer, 0.0F, 0.8F, 4186.0F, 4180.0F, SoundSynth.Type.SINE, 1.0F, 0.001F, 0.3F);
                SoundSynth.tone(buffer, 0.01F, 0.6F, 6272.0F, 6260.0F, SoundSynth.Type.SINE, 0.55F, 0.001F, 0.2F);
                SoundSynth.tone(buffer, 0.03F, 0.5F, 8372.0F, 8360.0F, SoundSynth.Type.SINE, 0.25F, 0.001F, 0.12F);
                SoundSynth.tone(buffer, 0.06F, 0.6F, 5274.0F, 5270.0F, SoundSynth.Type.SINE, 0.35F, 0.002F, 0.22F);
                break;
            case GLASS:
                buffer = SoundSynth.buffer(0.45F);
                float[] floats5 = new float[]{2637.0F, 3951.0F, 5274.0F, 6592.0F};

                for (int l = 0; l < floats5.length; l++) {
                    SoundSynth.tone(
                        buffer,
                        0.0F,
                        0.45F,
                        floats5[l] * 1.004F,
                        floats5[l],
                        SoundSynth.Type.SINE,
                        1.0F / (1 + l),
                        8.0E-4F,
                        0.16F / (1.0F + l * 0.4F)
                    );
                }

                SoundSynth.noise(buffer, 0.0F, 0.01F, 0.3F, 0.0F, 0.003F, 0.0F, 0.7F, 61L);
                break;
            case METAL:
                buffer = SoundSynth.buffer(0.9F);
                float[] floats6 = new float[]{523.0F, 1307.0F, 1989.0F, 2903.0F, 3721.0F};

                for (int m = 0; m < floats6.length; m++) {
                    SoundSynth.tone(
                        buffer,
                        0.0F,
                        0.9F,
                        floats6[m],
                        floats6[m],
                        SoundSynth.Type.SINE,
                        1.0F / (1.0F + m * 0.7F),
                        0.001F,
                        0.5F / (1.0F + m * 0.5F)
                    );
                }

                SoundSynth.noise(buffer, 0.0F, 0.015F, 0.4F, 0.0F, 0.005F, 0.0F, 0.5F, 71L);
                break;
            case COIN:
                buffer = SoundSynth.buffer(0.42F);
                SoundSynth.tone(buffer, 0.0F, 0.07F, 988.0F, 988.0F, SoundSynth.Type.SQUARE, 0.5F, 0.001F, 0.2F);
                SoundSynth.tone(buffer, 0.07F, 0.35F, 1319.0F, 1319.0F, SoundSynth.Type.SQUARE, 0.5F, 0.001F, 0.12F);
                SoundSynth.soften(buffer, 0.55F);
                break;
            case PUNCH:
                buffer = SoundSynth.buffer(0.3F);
                SoundSynth.tone(buffer, 0.0F, 0.26F, 130.0F, 44.0F, SoundSynth.Type.SINE, 1.0F, 0.001F, 0.09F);
                SoundSynth.noise(buffer, 0.0F, 0.06F, 0.55F, 0.0F, 0.018F, 0.75F, 0.0F, 81L);
                break;
            case THUD:
                buffer = SoundSynth.buffer(0.3F);
                SoundSynth.tone(buffer, 0.0F, 0.3F, 90.0F, 60.0F, SoundSynth.Type.SINE, 1.0F, 0.002F, 0.12F);
                SoundSynth.noise(buffer, 0.0F, 0.05F, 0.3F, 0.0F, 0.02F, 0.9F, 0.0F, 91L);
                break;
            case DRUM:
                buffer = SoundSynth.buffer(0.25F);
                SoundSynth.noise(buffer, 0.0F, 0.2F, 0.7F, 0.0F, 0.05F, 0.35F, 0.25F, 101L);
                SoundSynth.tone(buffer, 0.0F, 0.2F, 200.0F, 140.0F, SoundSynth.Type.SINE, 0.8F, 0.001F, 0.08F);
                break;
            case LASER:
                buffer = SoundSynth.buffer(0.2F);
                SoundSynth.tone(buffer, 0.0F, 0.18F, 1900.0F, 240.0F, SoundSynth.Type.SAW, 0.8F, 0.001F, 0.07F);
                SoundSynth.soften(buffer, 0.4F);
                break;
            case ZAP:
                buffer = SoundSynth.buffer(0.18F);
                SoundSynth.tone(buffer, 0.0F, 0.16F, 2400.0F, 520.0F, SoundSynth.Type.SAW, 0.6F, 5.0E-4F, 0.05F);
                SoundSynth.noise(buffer, 0.0F, 0.14F, 0.45F, 0.0F, 0.05F, 0.2F, 0.3F, 111L);
                SoundSynth.soften(buffer, 0.3F);
                break;
            case BOING:
                buffer = SoundSynth.buffer(0.45F);
                int length = buffer.length;
                double d = 0.0;

                for (int n = 0; n < length; n++) {
                    float f3 = n / 44100.0F;
                    double d2 = 380.0
                        * Math.pow(0.45, f3 / 0.45)
                        * (1.0 + 0.08 * Math.sin(f3 * 2.0F * Math.PI * 17.0) * Math.exp(-f3 / 0.2));
                    d += d2 / 44100.0;
                    buffer[n] = (float)(Math.sin(d * Math.PI * 2.0) * Math.exp(-f3 / 0.22));
                }
                break;
            case WHOOSH:
                buffer = SoundSynth.buffer(0.4F);
                Random random2 = new Random(121L);
                float f4 = 0.0F;
                float f5 = 0.0F;

                for (int i2 = 0; i2 < buffer.length; i2++) {
                    float f6 = (float)i2 / buffer.length;
                    float f7 = 0.93F - 0.35F * f6;
                    f4 += (random2.nextFloat() * 2.0F - 1.0F - f4) * (1.0F - f7);
                    f5 += (f4 - f5) * 0.08F;
                    float f8 = (float)Math.sin(Math.PI * f6);
                    buffer[i2] = (f4 - f5) * f8 * f8;
                }
                break;
            case HEARTBEAT:
                buffer = SoundSynth.buffer(0.5F);
                SoundSynth.tone(buffer, 0.0F, 0.18F, 70.0F, 50.0F, SoundSynth.Type.SINE, 1.0F, 0.004F, 0.06F);
                SoundSynth.tone(buffer, 0.19F, 0.18F, 64.0F, 46.0F, SoundSynth.Type.SINE, 0.75F, 0.004F, 0.05F);
                break;
            case FANFARE:
                buffer = SoundSynth.buffer(0.7F);
                float[] floats7 = new float[]{523.25F, 659.25F, 783.99F, 1046.5F};

                for (int i3 = 0; i3 < floats7.length; i3++) {
                    boolean flag = i3 == floats7.length - 1;
                    SoundSynth.tone(
                        buffer,
                        i3 * 0.08F,
                        flag ? 0.45F : 0.1F,
                        floats7[i3],
                        floats7[i3],
                        SoundSynth.Type.SQUARE,
                        0.4F,
                        0.002F,
                        flag ? 0.22F : 0.05F
                    );
                    SoundSynth.tone(
                        buffer,
                        i3 * 0.08F,
                        flag ? 0.45F : 0.1F,
                        floats7[i3] * 2.0F,
                        floats7[i3] * 2.0F,
                        SoundSynth.Type.SINE,
                        0.3F,
                        0.002F,
                        flag ? 0.18F : 0.04F
                    );
                }

                SoundSynth.soften(buffer, 0.5F);
                break;
            case POWER_UP:
                buffer = SoundSynth.buffer(0.35F);
                SoundSynth.tone(buffer, 0.0F, 0.32F, 300.0F, 1500.0F, SoundSynth.Type.TRIANGLE, 0.8F, 0.01F, 0.2F);
                SoundSynth.tone(buffer, 0.05F, 0.28F, 600.0F, 3000.0F, SoundSynth.Type.SINE, 0.3F, 0.01F, 0.12F);
                break;
            case POWER_DOWN:
                buffer = SoundSynth.buffer(0.35F);
                SoundSynth.tone(buffer, 0.0F, 0.32F, 1500.0F, 260.0F, SoundSynth.Type.TRIANGLE, 0.8F, 0.004F, 0.18F);
                break;
            case ORB:
                buffer = SoundSynth.buffer(0.35F);
                SoundSynth.tone(buffer, 0.0F, 0.3F, 1760.0F, 1760.0F, SoundSynth.Type.SINE, 1.0F, 0.002F, 0.12F);
                SoundSynth.tone(buffer, 0.04F, 0.3F, 2217.5F, 2217.5F, SoundSynth.Type.SINE, 0.7F, 0.002F, 0.1F);
                break;
            case CREAM_PRESS:
                buffer = SoundSynth.buffer(0.06F);
                SoundSynth.tone(buffer, 0.0F, 0.056F, 250.0F, 165.0F, SoundSynth.Type.SINE, 1.0F, 0.0018F, 0.013F);
                SoundSynth.tone(buffer, 0.0F, 0.03F, 1050.0F, 780.0F, SoundSynth.Type.SINE, 0.42F, 0.0015F, 0.0042F);
                SoundSynth.noise(buffer, 0.0F, 0.01F, 0.1F, 0.001F, 0.0025F, 0.9F, 0.0F, 131L);
                SoundSynth.soften(buffer, 0.62F);
                break;
            case CREAM_LAND:
                buffer = SoundSynth.buffer(0.066F);
                SoundSynth.tone(buffer, 0.0F, 0.06F, 300.0F, 190.0F, SoundSynth.Type.SINE, 0.9F, 0.002F, 0.014F);
                SoundSynth.tone(buffer, 0.0F, 0.04F, 820.0F, 620.0F, SoundSynth.Type.SINE, 0.5F, 0.002F, 0.007F);
                SoundSynth.soften(buffer, 0.66F);
                break;
            case CREAM_RETURN:
                buffer = SoundSynth.buffer(0.11F);
                SoundSynth.tone(buffer, 0.0F, 0.06F, 587.33F, 523.25F, SoundSynth.Type.SINE, 0.72F, 0.004F, 0.018F);
                SoundSynth.tone(buffer, 0.03F, 0.07F, 440.0F, 392.0F, SoundSynth.Type.SINE, 0.82F, 0.004F, 0.022F);
                SoundSynth.tone(buffer, 0.03F, 0.05F, 220.0F, 180.0F, SoundSynth.Type.SINE, 0.4F, 0.003F, 0.012F);
                SoundSynth.soften(buffer, 0.64F);
                break;
            case CREAM_OPEN:
                buffer = SoundSynth.buffer(0.118F);
                SoundSynth.tone(buffer, 0.0F, 0.06F, 392.0F, 440.0F, SoundSynth.Type.SINE, 0.7F, 0.004F, 0.018F);
                SoundSynth.tone(buffer, 0.034F, 0.08F, 587.33F, 659.25F, SoundSynth.Type.SINE, 0.86F, 0.004F, 0.024F);
                SoundSynth.tone(buffer, 0.0F, 0.04F, 196.0F, 180.0F, SoundSynth.Type.SINE, 0.35F, 0.003F, 0.01F);
                SoundSynth.soften(buffer, 0.62F);
                break;
            case CREAM_BUBBLE:
                buffer = SoundSynth.buffer(0.07F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 260.0F, 200.0F, SoundSynth.Type.SINE, 0.6F, 0.002F, 0.011F);
                SoundSynth.tone(buffer, 0.012F, 0.056F, 620.0F, 880.0F, SoundSynth.Type.SINE, 0.85F, 0.003F, 0.013F);
                SoundSynth.soften(buffer, 0.62F);
                break;
            case CREAM_TICK:
                buffer = SoundSynth.buffer(0.03F);
                SoundSynth.tone(buffer, 0.0F, 0.028F, 420.0F, 330.0F, SoundSynth.Type.SINE, 0.55F, 0.0015F, 0.006F);
                SoundSynth.tone(buffer, 0.0F, 0.02F, 1240.0F, 1040.0F, SoundSynth.Type.SINE, 0.5F, 0.0015F, 0.0035F);
                SoundSynth.soften(buffer, 0.68F);
                break;
            case CREAM_ON:
                buffer = SoundSynth.buffer(0.09F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 250.0F, 170.0F, SoundSynth.Type.SINE, 0.95F, 0.0018F, 0.012F);
                SoundSynth.tone(buffer, 0.0F, 0.026F, 1000.0F, 760.0F, SoundSynth.Type.SINE, 0.35F, 0.0015F, 0.004F);
                SoundSynth.tone(buffer, 0.02F, 0.064F, 660.0F, 990.0F, SoundSynth.Type.SINE, 0.75F, 0.003F, 0.016F);
                SoundSynth.noise(buffer, 0.0F, 0.01F, 0.08F, 0.001F, 0.0025F, 0.9F, 0.0F, 211L);
                SoundSynth.soften(buffer, 0.62F);
                break;
            case CREAM_OFF:
                buffer = SoundSynth.buffer(0.086F);
                SoundSynth.tone(buffer, 0.0F, 0.05F, 250.0F, 170.0F, SoundSynth.Type.SINE, 0.95F, 0.0018F, 0.012F);
                SoundSynth.tone(buffer, 0.0F, 0.026F, 1000.0F, 760.0F, SoundSynth.Type.SINE, 0.35F, 0.0015F, 0.004F);
                SoundSynth.tone(buffer, 0.02F, 0.06F, 760.0F, 470.0F, SoundSynth.Type.SINE, 0.62F, 0.003F, 0.014F);
                SoundSynth.noise(buffer, 0.0F, 0.01F, 0.08F, 0.001F, 0.0025F, 0.9F, 0.0F, 307L);
                SoundSynth.soften(buffer, 0.64F);
                break;
            case CREAM_KEY:
                buffer = SoundSynth.buffer(0.044F);
                SoundSynth.tone(buffer, 0.0F, 0.04F, 330.0F, 230.0F, SoundSynth.Type.SINE, 0.8F, 0.0015F, 0.009F);
                SoundSynth.tone(buffer, 0.0F, 0.024F, 1320.0F, 1080.0F, SoundSynth.Type.SINE, 0.45F, 0.0015F, 0.0035F);
                SoundSynth.noise(buffer, 0.0F, 0.008F, 0.07F, 0.001F, 0.002F, 0.88F, 0.0F, 401L);
                SoundSynth.soften(buffer, 0.62F);
                break;
            case CREAM_ERASE:
                buffer = SoundSynth.buffer(0.048F);
                SoundSynth.tone(buffer, 0.0F, 0.044F, 280.0F, 190.0F, SoundSynth.Type.SINE, 0.8F, 0.0015F, 0.01F);
                SoundSynth.tone(buffer, 0.0F, 0.026F, 1080.0F, 820.0F, SoundSynth.Type.SINE, 0.42F, 0.0015F, 0.004F);
                SoundSynth.noise(buffer, 0.0F, 0.008F, 0.06F, 0.001F, 0.002F, 0.9F, 0.0F, 503L);
                SoundSynth.soften(buffer, 0.64F);
                break;
            case CREAM_NOTIFY:
                buffer = SoundSynth.buffer(0.12F);
                SoundSynth.tone(buffer, 0.0F, 0.06F, 659.25F, 659.25F, SoundSynth.Type.SINE, 0.7F, 0.003F, 0.016F);
                SoundSynth.tone(buffer, 0.034F, 0.08F, 987.77F, 987.77F, SoundSynth.Type.SINE, 0.86F, 0.003F, 0.022F);
                SoundSynth.tone(buffer, 0.0F, 0.04F, 220.0F, 200.0F, SoundSynth.Type.SINE, 0.3F, 0.003F, 0.01F);
                SoundSynth.soften(buffer, 0.6F);
                break;
            default:
                buffer = SoundSynth.buffer(0.05F);
        }

        return SoundSynth.finish(buffer, 0.9F);
    }
}
