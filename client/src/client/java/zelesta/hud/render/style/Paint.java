package zelesta.hud.render.style;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class Paint {
    public static final int MAX_STOPS = 4;
    private final Type type;
    private final int[] colors;
    private final float[] stops;
    private final float angle;
    private final float startServer;
    private final float minX;
    private final float centerY;
    private final float radius;
    private final float[] lab = new float[16];

    private Paint(Type type, int[] ints, float[] floats, float angle, float startServer, float minX, float centerY, float radius) {
        if (ints.length != 0 && ints.length <= 4) {
            this.type = type;
            this.colors = ints.clone();
            this.stops = floats.clone();
            this.angle = angle;
            this.startServer = startServer;
            this.minX = minX;
            this.centerY = centerY;
            this.radius = radius;

            for (int i = 0; i < ints.length; i++) {
                float[] oklab = ArgbUtil.toOklab(ints[i]);
                this.lab[i * 4] = oklab[0];
                this.lab[i * 4 + 1] = oklab[1];
                this.lab[i * 4 + 2] = oklab[2];
                this.lab[i * 4 + 3] = ArgbUtil.getAlpha(ints[i]) / 255.0F;
            }
        } else {
            throw new IllegalArgumentException("Paint needs 1..4 colors");
        }
    }

    public static Paint solid(int i) {
        return new Paint(Type.SOLID, new int[]{i}, new float[]{0.0F}, 0.0F, 0.0F, 0.5F, 0.5F, 1.0F);
    }

    public static Paint linear(float angle, int... ints) {
        return new Paint(Type.LINEAR, ints, evenStops(ints.length), angle, 0.0F, 0.5F, 0.5F, 1.0F);
    }

    public static Paint radial(float minX, float centerY, float radius, int... ints) {
        return new Paint(Type.RADIAL, ints, evenStops(ints.length), 0.0F, 0.0F, minX, centerY, radius);
    }

    public static Paint conic(float angle, int... ints) {
        return new Paint(Type.CONIC, ints, evenStops(ints.length), angle, 0.0F, 0.5F, 0.5F, 1.0F);
    }

    public Paint spinning(float startServer) {
        return new Paint(this.type, this.colors, this.stops, this.angle, startServer, this.minX, this.centerY, this.radius);
    }

    public Paint withStops(float... stops) {
        if (stops.length != this.colors.length) {
            throw new IllegalArgumentException("stops count must match colors");
        } else {
            return new Paint(this.type, this.colors, stops, this.angle, this.startServer, this.minX, this.centerY, this.radius);
        }
    }

    public Paint faded(float f) {
        if (f >= 1.0F) {
            return this;
        } else {
            int[] ints = new int[this.colors.length];

            for (int i = 0; i < this.colors.length; i++) {
                ints[i] = ArgbUtil.fade(this.colors[i], f);
            }

            return new Paint(this.type, ints, this.stops, this.angle, this.startServer, this.minX, this.centerY, this.radius);
        }
    }

    public Type type() {
        return this.type;
    }

    public int stopCount() {
        return this.colors.length;
    }

    public int getColor(int i) {
        return this.colors[i];
    }

    public float done(int i) {
        return this.stops[i];
    }

    public float angle() {
        return this.angle;
    }

    public float startServer() {
        return this.startServer;
    }

    public float minX() {
        return this.minX;
    }

    public float centerY() {
        return this.centerY;
    }

    public float radius() {
        return this.radius;
    }

    public float[] lab() {
        return this.lab;
    }

    private static float[] evenStops(int i) {
        float[] floats = new float[i];

        for (int j = 0; j < i; j++) {
            floats[j] = i == 1 ? 0.0F : (float)j / (i - 1);
        }

        return floats;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        SOLID,
        LINEAR,
        RADIAL,
        CONIC;
    }
}
