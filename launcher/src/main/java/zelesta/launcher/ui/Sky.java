package zelesta.launcher.ui;

import java.util.stream.IntStream;

final class Sky {
    static final int STEP = 2;
    private static final double NOISE_SCALE = 2.7;
    private static final double DRIFT_SPEED = 0.45;
    private static final int SMOKE_RGB = 15790320;
    final int width;
    final int height;
    private final double[] columnCoords;
    private final double[] rowCoords;
    private final double[] smokeGains;

    Sky(double d, double d2) {
        this.width = (int)Math.ceil(d / 2.0) + 1;
        this.height = (int)Math.ceil(d2 / 2.0) + 1;
        int i = (int)d;
        int i2 = (int)d2;
        this.columnCoords = new double[this.width];
        this.rowCoords = new double[this.height];
        this.smokeGains = new double[this.width * this.height];

        for (int j = 0; j < this.width; j++) {
            this.columnCoords[j] = j * 2.0 / d * 2.7;
        }

        for (int k = 0; k < this.height; k++) {
            this.rowCoords[k] = k * 2.0 / d * 2.7;
        }

        for (int l = 0; l < this.height; l++) {
            for (int m = 0; m < this.width; m++) {
                this.smokeGains[l * this.width + m] = Backdrop.smokeGain(m * 2.0 / d, l * 2.0 / d2, i, i2);
            }
        }
    }

    int[] frame() {
        return new int[this.width * this.height];
    }

    void render(double d, int[] ints) {
        double d2 = d * DRIFT_SPEED;
        IntStream.range(0, this.height).parallel().forEach(i -> {
            int i2 = i * this.width;

            for (int j = 0; j < this.width; j++) {
                double d3 = Backdrop.smoke(this.columnCoords[j], this.rowCoords[i], d2) * this.smokeGains[i2 + j];
                double d4 = 52.9829189 * ((0.06711056 * j + 0.00583715 * i) % 1.0);
                double d5 = d4 - Math.floor(d4) - 0.5;
                int i3 = Math.clamp(Math.round(d3 + d5 * 0.85), 0, 255);
                ints[i2 + j] = i3 << 24 | SMOKE_RGB;
            }
        });
    }
}
