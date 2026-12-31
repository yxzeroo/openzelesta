package zelesta.topka.features.module.impl.render.hats;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
final class HatMesh {
    private static final float LIGHT_X = 0.36F;
    private static final float LIGHT_Y = 0.8F;
    private static final float LIGHT_Z = 0.48F;
    private final VertexConsumer vertexConsumer;
    private final VertexConsumer lineConsumer;
    private final Matrix4f matrix;

    HatMesh(VertexConsumer vertexConsumer, VertexConsumer lineConsumer, Matrix4f matrix) {
        this.vertexConsumer = vertexConsumer;
        this.lineConsumer = lineConsumer;
        this.matrix = matrix;
    }

    Matrix4f matrix() {
        return this.matrix;
    }

    HatMesh with(Matrix4f matrix4f) {
        return new HatMesh(this.vertexConsumer, this.lineConsumer, matrix4f);
    }

    HatMesh with(Matrix4f matrix4f, VertexConsumer vertexConsumer) {
        return new HatMesh(vertexConsumer, this.lineConsumer, matrix4f);
    }

    static P p(float x, float y, float z, int color) {
        return new P(x, y, z, color);
    }

    void tri(P spot, P spot2, P spot3) {
        float f = spot2.x - spot.x;
        float f2 = spot2.y - spot.y;
        float f3 = spot2.z - spot.z;
        float f4 = spot3.x - spot.x;
        float f5 = spot3.y - spot.y;
        float f6 = spot3.z - spot.z;
        float f7 = f2 * f6 - f3 * f5;
        float f8 = f3 * f4 - f * f6;
        float f9 = f * f5 - f2 * f4;
        float f10 = (float)Math.sqrt(f7 * f7 + f8 * f8 + f9 * f9);
        float f11 = f10 < 1.0E-8F ? 1.0F : 0.58F + 0.42F * Math.abs((f7 * LIGHT_X + f8 * LIGHT_Y + f9 * LIGHT_Z) / f10);
        this.vertex(spot, f11);
        this.vertex(spot2, f11);
        this.vertex(spot3, f11);
    }

    void quad(P spot, P spot2, P spot3, P spot4) {
        this.tri(spot, spot2, spot3);
        this.tri(spot, spot3, spot4);
    }

    void rawTri(P spot, P spot2, P spot3) {
        this.vertex(spot, 1.0F);
        this.vertex(spot2, 1.0F);
        this.vertex(spot3, 1.0F);
    }

    void rawQuad(P spot, P spot2, P spot3, P spot4) {
        this.rawTri(spot, spot2, spot3);
        this.rawTri(spot, spot3, spot4);
    }

    void line(P spot, P spot2) {
        this.lineConsumer.vertex(this.matrix, spot.x, spot.y, spot.z).color(spot.color);
        this.lineConsumer.vertex(this.matrix, spot2.x, spot2.y, spot2.z).color(spot2.color);
    }

    void sphere(float f, float f2, float f3, float f4, int i, int i2, int color) {
        for (int j = 0; j < i; j++) {
            float f5 = (float) Math.PI * j / i - (float) (Math.PI / 2);
            float f6 = (float) Math.PI * (j + 1) / i - (float) (Math.PI / 2);

            for (int k = 0; k < i2; k++) {
                float f7 = (float)((Math.PI * 2) * k / i2);
                float f8 = (float)((Math.PI * 2) * (k + 1) / i2);
                P spot = spherePoint(f, f2, f3, f4, f5, f7, color);
                P spot2 = spherePoint(f, f2, f3, f4, f5, f8, color);
                P spot3 = spherePoint(f, f2, f3, f4, f6, f8, color);
                P spot4 = spherePoint(f, f2, f3, f4, f6, f7, color);
                this.quad(spot, spot2, spot3, spot4);
            }
        }
    }

    void diamond(float f, float f2, float f3, float f4, float f5, int color, int color2) {
        P spot = p(f, f2 + f5, f3, color2);
        P spot2 = p(f, f2 - f5, f3, shade(color, 0.7F));
        P[] spots = new P[]{
            p(f + f4, f2, f3, color),
            p(f, f2, f3 + f4, color),
            p(f - f4, f2, f3, color),
            p(f, f2, f3 - f4, color)
        };

        for (int j = 0; j < 4; j++) {
            P spot3 = spots[(j + 1) % 4];
            this.tri(spot, spots[j], spot3);
            this.tri(spot2, spot3, spots[j]);
        }
    }

    void star(float f, float f2, float f3, float f4, int color) {
        int color2 = alpha(color, 0.0F);
        float f5 = f4 * 0.28F;
        this.rawQuad(
            p(f, f2 + f4, f3, color2),
            p(f - f5, f2, f3, color),
            p(f, f2 - f4, f3, color2),
            p(f + f5, f2, f3, color)
        );
        this.rawQuad(
            p(f - f4, f2, f3, color2),
            p(f, f2 + f5, f3, color),
            p(f + f4, f2, f3, color2),
            p(f, f2 - f5, f3, color)
        );
        this.rawQuad(
            p(f, f2 + f4, f3, color2),
            p(f, f2, f3 - f5, color),
            p(f, f2 - f4, f3, color2),
            p(f, f2, f3 + f5, color)
        );
        this.rawQuad(
            p(f, f2, f3 - f4, color2),
            p(f, f2 + f5, f3, color),
            p(f, f2, f3 + f4, color2),
            p(f, f2 - f5, f3, color)
        );
    }

    private static P spherePoint(float f, float f2, float f3, float f4, float f5, float f6, int color) {
        float f7 = (float)Math.cos(f5);
        return p(
            f + f4 * f7 * (float)Math.cos(f6),
            f2 + f4 * (float)Math.sin(f5),
            f3 + f4 * f7 * (float)Math.sin(f6),
            color
        );
    }

    private void vertex(P spot, float f) {
        this.vertexConsumer.vertex(this.matrix, spot.x, spot.y, spot.z).color(f == 1.0F ? spot.color : shade(spot.color, f));
    }

    static int shade(int i, float f) {
        int i2 = MathHelper.clamp((int)((i >> 16 & 0xFF) * f), 0, 255);
        int i3 = MathHelper.clamp((int)((i >> 8 & 0xFF) * f), 0, 255);
        int i4 = MathHelper.clamp((int)((i & 0xFF) * f), 0, 255);
        return i & 0xFF000000 | i2 << 16 | i3 << 8 | i4;
    }

    static int alpha(int i, float f) {
        return MathHelper.clamp((int)(f * 255.0F), 0, 255) << 24 | i & 16777215;
    }

    static int mix(int i, int i2, float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        int i3 = (int)((i >> 24 & 0xFF) + ((i2 >> 24 & 0xFF) - (i >> 24 & 0xFF)) * value);
        int i4 = (int)((i >> 16 & 0xFF) + ((i2 >> 16 & 0xFF) - (i >> 16 & 0xFF)) * value);
        int i5 = (int)((i >> 8 & 0xFF) + ((i2 >> 8 & 0xFF) - (i >> 8 & 0xFF)) * value);
        int i6 = (int)((i & 0xFF) + ((i2 & 0xFF) - (i & 0xFF)) * value);
        return i3 << 24 | i4 << 16 | i5 << 8 | i6;
    }

    @Environment(EnvType.CLIENT)
    record P(float x, float y, float z, int color) {
    }
}
