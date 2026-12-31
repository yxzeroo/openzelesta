package zelesta.launcher.ui;

import java.util.SplittableRandom;

final class Backdrop {
    final int width;
    final int height;
    final int[] base;
    final int[] frosted;

    private Backdrop(int width, int height, int[] base, int[] frosted) {
        this.width = width;
        this.height = height;
        this.base = base;
        this.frosted = frosted;
    }

    static Backdrop render(int width, int height) {
        byte b = 2;
        int i3 = width / b + 2;
        int i4 = height / b + 2;
        double[] doubles = new double[i3 * i4];
        double[] doubles2 = new double[i3 * i4];

        for (int j = 0; j < i4; j++) {
            for (int k = 0; k < i3; k++) {
                double d = (double)k * b / width;
                double d2 = (double)j * b / height;
                double d3 = shadeAt(d, d2, width, height);
                doubles[j * i3 + k] = d3;
                doubles2[j * i3 + k] = d3 + smokeGain(d, d2, width, height) * smoke(d * 2.7, d2 * height / width * 2.7, 0.0);
            }
        }

        double[] doubles3 = boxBlur(boxBlur(doubles2, i3, i4, 5), i3, i4, 5);
        return new Backdrop(
            width,
            height,
            ditherToPixels(doubles, i3, i4, b, width, height, 1.0, 94496122L),
            ditherToPixels(doubles3, i3, i4, b, width, height, 0.72, 133191661L)
        );
    }

    private static double lightGain(double d, double d2, int i, int i2) {
        double d3 = (d - 0.44) * i;
        double d4 = (d2 - 0.26) * i2 * 1.15;
        double d5 = Math.hypot(i * 0.62, i2 * 0.86);
        double d6 = Math.pow(1.0 - Math.min(1.0, Math.hypot(d3, d4) / d5), 1.7);
        double d7 = (d - 0.96) * i * 0.9;
        double d8 = (d2 - 0.52) * i2 * 1.3;
        double d9 = Math.hypot(i * 1.05, i2 * 1.1);
        double d10 = 0.85 * Math.pow(1.0 - Math.min(1.0, Math.hypot(d7, d8) / d9), 1.4);
        return Math.min(1.25, d6 * 0.86 + d10 + 0.16);
    }

    private static double vignette(double d, double d2) {
        double d3 = (d - 0.5) * 2.0;
        double d4 = (d2 - 0.5) * 2.0;
        return Math.clamp(1.0 - 0.24 * (d3 * d3 * 0.7 + d4 * d4), 0.0, 1.0);
    }

    private static double shadeAt(double d, double d2, int i, int i2) {
        return (4.0 + 12.0 * lightGain(d, d2, i, i2)) * vignette(d, d2);
    }

    static double smokeGain(double d, double d2, int i, int i2) {
        return (16.0 + 62.0 * lightGain(d, d2, i, i2)) * vignette(d, d2);
    }

    static double smoke(double d, double d2, double d3) {
        double d4 = fractalNoise(d + 0.07 * d3, d2 - 0.04 * d3, 4);
        double d5 = fractalNoise(d + 5.2 - 0.05 * d3, d2 + 1.3 + 0.06 * d3, 4);
        double d6 = fractalNoise(d + 3.6 * d4 + 1.7 + 0.12 * d3, d2 + 3.6 * d5 + 9.2 - 0.03 * d3, 4);
        double d7 = fractalNoise(d + 3.6 * d4 + 8.3 - 0.04 * d3, d2 + 3.6 * d5 + 2.8 + 0.1 * d3, 4);
        double d8 = fractalNoise(d + 3.2 * d6 + 0.03 * d3, d2 + 3.2 * d7, 5);
        double d9 = Math.clamp(1.0 - Math.abs(d8 - 0.5) * 7.5, 0.0, 1.0);
        double d10 = d9 * d9;
        double d11 = d10 * Math.sqrt(Math.sqrt(d9));
        double d12 = Math.clamp((d8 - 0.35) * 2.2, 0.0, 1.0);
        return d11 * 0.75 + d12 * d12 * 0.35;
    }

    private static double fractalNoise(double d, double d2, int i) {
        double d3 = 0.0;
        double d4 = 0.5;

        for (int j = 0; j < i; j++) {
            d3 += d4 * valueNoise(d, d2);
            double d5 = d * 1.6 - d2 * 1.2;
            d2 = d * 1.2 + d2 * 1.6;
            d = d5;
            d4 *= 0.5;
        }

        return d3 / (1.0 - 2.0 * d4);
    }

    private static double valueNoise(double d, double d2) {
        int i = (int)Math.floor(d);
        int i2 = (int)Math.floor(d2);
        double d3 = d - i;
        double d4 = d2 - i2;
        double d5 = d3 * d3 * (3.0 - 2.0 * d3);
        double d6 = d4 * d4 * (3.0 - 2.0 * d4);
        double d7 = hash(i, i2);
        double d8 = hash(i + 1, i2);
        double d9 = hash(i, i2 + 1);
        double d10 = hash(i + 1, i2 + 1);
        return d7 + (d8 - d7) * d5 + (d9 - d7) * d6 + (d7 - d8 - d9 + d10) * d5 * d6;
    }

    private static double hash(int i, int i2) {
        int i3 = i * 374761393 + i2 * 668265263;
        i3 = (i3 ^ i3 >>> 13) * 1274126177;
        i3 ^= i3 >>> 16;
        return (i3 & 16777215) / 1.6777215E7;
    }

    private static double[] boxBlur(double[] doubles, int i, int i2, int i3) {
        double[] doubles2 = new double[doubles.length];
        double[] doubles3 = new double[doubles.length];

        for (int j = 0; j < i2; j++) {
            for (int k = 0; k < i; k++) {
                double d = 0.0;
                int i4 = 0;

                for (int l = Math.max(0, k - i3); l <= Math.min(i - 1, k + i3); i4++) {
                    d += doubles[j * i + l];
                    l++;
                }

                doubles2[j * i + k] = d / i4;
            }
        }

        for (int m = 0; m < i2; m++) {
            for (int n = 0; n < i; n++) {
                double d2 = 0.0;
                int i5 = 0;

                for (int k2 = Math.max(0, m - i3); k2 <= Math.min(i2 - 1, m + i3); i5++) {
                    d2 += doubles2[k2 * i + n];
                    k2++;
                }

                doubles3[m * i + n] = d2 / i5;
            }
        }

        return doubles3;
    }

    private static double sampleBilinear(double[] doubles, int i, int i2, double d, double d2) {
        int i3 = Math.min((int)d, i - 2);
        int i4 = Math.min((int)d2, i2 - 2);
        double d3 = d - i3;
        double d4 = d2 - i4;
        double d5 = doubles[i4 * i + i3] * (1.0 - d3) + doubles[i4 * i + i3 + 1] * d3;
        double d6 = doubles[(i4 + 1) * i + i3] * (1.0 - d3) + doubles[(i4 + 1) * i + i3 + 1] * d3;
        return d5 * (1.0 - d4) + d6 * d4;
    }

    private static int[] ditherToPixels(double[] doubles, int i, int i2, int i3, int i4, int i5, double d, long l) {
        int[] ints = new int[i4 * i5];
        SplittableRandom splittableRandom = new SplittableRandom(l);

        for (int j = 0; j < i5; j++) {
            for (int k = 0; k < i4; k++) {
                double d2 = sampleBilinear(doubles, i, i2, (double)k / i3, (double)j / i3) * d + 1.5;
                double d3 = splittableRandom.nextDouble() - splittableRandom.nextDouble();
                int i6 = Math.clamp(Math.round(d2 * 0.93 + d3), 0, 255);
                int i7 = Math.clamp(Math.round(d2 * 0.98 + d3), 0, 255);
                int i8 = Math.clamp(Math.round(d2 * 1.08 + 0.6 + d3), 0, 255);
                ints[j * i4 + k] = 0xFF000000 | i6 << 16 | i7 << 8 | i8;
            }
        }

        return ints;
    }
}
