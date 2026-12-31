package zelesta.topka.features.module.impl.render.pet;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public final class PetCube {
    private static final float PIXEL = 0.0625F;
    private final float textureWidth;
    private final float textureHeight;
    private VertexConsumer vertexConsumer;
    private int light;

    public PetCube(float textureWidth, float textureHeight) {
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
    }

    public void begin(VertexConsumer vertexConsumer, int light) {
        this.vertexConsumer = vertexConsumer;
        this.light = light;
    }

    public void cube(
        MatrixStack matrices, float f, float f2, float f3, float f4, float f5, float f6, int i, int i2, boolean flag
    ) {
        float f7 = f * 0.0625F;
        float f8 = (f + f4) * 0.0625F;
        float f9 = f2 * 0.0625F;
        float f10 = (f2 + f5) * 0.0625F;
        float f11 = f3 * 0.0625F;
        float f12 = (f3 + f6) * 0.0625F;
        float f13 = i / this.textureWidth;
        float f14 = (i + f6) / this.textureWidth;
        float f15 = (i + f6 + f4) / this.textureWidth;
        float f16 = (i + 2.0F * f6 + f4) / this.textureWidth;
        float f17 = (i + 2.0F * f6 + 2.0F * f4) / this.textureWidth;
        float f18 = i2 / this.textureHeight;
        float f19 = (i2 + f6) / this.textureHeight;
        float f20 = (i2 + f6 + f5) / this.textureHeight;
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        this.quad(
            positionMatrix,
            flag,
            f8,
            f9,
            f12,
            f14,
            f19,
            f8,
            f9,
            f11,
            f13,
            f19,
            f8,
            f10,
            f11,
            f13,
            f20,
            f8,
            f10,
            f12,
            f14,
            f20,
            1.0F,
            0.0F,
            0.0F
        );
        this.quad(
            positionMatrix,
            flag,
            f7,
            f9,
            f11,
            f16,
            f19,
            f7,
            f9,
            f12,
            f15,
            f19,
            f7,
            f10,
            f12,
            f15,
            f20,
            f7,
            f10,
            f11,
            f16,
            f20,
            -1.0F,
            0.0F,
            0.0F
        );
        this.quad(
            positionMatrix,
            flag,
            f8,
            f9,
            f12,
            f15,
            f18,
            f7,
            f9,
            f12,
            f14,
            f18,
            f7,
            f9,
            f11,
            f14,
            f19,
            f8,
            f9,
            f11,
            f15,
            f19,
            0.0F,
            -1.0F,
            0.0F
        );
        this.quad(
            positionMatrix,
            flag,
            f8,
            f10,
            f11,
            f17,
            f18,
            f7,
            f10,
            f11,
            f15,
            f18,
            f7,
            f10,
            f12,
            f15,
            f19,
            f8,
            f10,
            f12,
            f17,
            f19,
            0.0F,
            1.0F,
            0.0F
        );
        this.quad(
            positionMatrix,
            flag,
            f8,
            f9,
            f11,
            f15,
            f19,
            f7,
            f9,
            f11,
            f14,
            f19,
            f7,
            f10,
            f11,
            f14,
            f20,
            f8,
            f10,
            f11,
            f15,
            f20,
            0.0F,
            0.0F,
            -1.0F
        );
        this.quad(
            positionMatrix,
            flag,
            f7,
            f9,
            f12,
            f17,
            f19,
            f8,
            f9,
            f12,
            f16,
            f19,
            f8,
            f10,
            f12,
            f16,
            f20,
            f7,
            f10,
            f12,
            f17,
            f20,
            0.0F,
            0.0F,
            1.0F
        );
    }

    public void triangle(MatrixStack matrices, float f, float f2, float f3, int i, int i2) {
        float f4 = f * 0.5F * 0.0625F;
        float f5 = -f2 * 0.0625F;
        float f6 = f3 * 0.0625F;
        float f7 = i / this.textureWidth;
        float f8 = (i + f * 0.5F) / this.textureWidth;
        float f9 = (i + f) / this.textureWidth;
        float f10 = (i + f) / this.textureWidth;
        float f11 = (i + 2.0F * f) / this.textureWidth;
        float f12 = (i + 1.5F * f) / this.textureWidth;
        float f13 = i2 / this.textureHeight;
        float f14 = (i2 + f2) / this.textureHeight;
        float f15 = (i + 2.0F * f + 0.5F) / this.textureWidth;
        float f16 = (i2 + 0.5F) / this.textureHeight;
        float f17 = (float)Math.hypot(f2, f * 0.5F);
        float f18 = f2 / f17;
        float f19 = -f * 0.5F / f17;
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        this.quad(
            positionMatrix,
            false,
            -f4,
            0.0F,
            0.0F,
            f7,
            f14,
            f4,
            0.0F,
            0.0F,
            f9,
            f14,
            0.0F,
            f5,
            0.0F,
            f8,
            f13,
            0.0F,
            f5,
            0.0F,
            f8,
            f13,
            0.0F,
            0.0F,
            -1.0F
        );
        this.quad(
            positionMatrix,
            false,
            f4,
            0.0F,
            f6,
            f10,
            f14,
            -f4,
            0.0F,
            f6,
            f11,
            f14,
            0.0F,
            f5,
            f6,
            f12,
            f13,
            0.0F,
            f5,
            f6,
            f12,
            f13,
            0.0F,
            0.0F,
            1.0F
        );
        this.quad(
            positionMatrix,
            false,
            -f4,
            0.0F,
            0.0F,
            f15,
            f16,
            0.0F,
            f5,
            0.0F,
            f15,
            f16,
            0.0F,
            f5,
            f6,
            f15,
            f16,
            -f4,
            0.0F,
            f6,
            f15,
            f16,
            -f18,
            f19,
            0.0F
        );
        this.quad(
            positionMatrix,
            false,
            f4,
            0.0F,
            0.0F,
            f15,
            f16,
            0.0F,
            f5,
            0.0F,
            f15,
            f16,
            0.0F,
            f5,
            f6,
            f15,
            f16,
            f4,
            0.0F,
            f6,
            f15,
            f16,
            f18,
            f19,
            0.0F
        );
        this.quad(
            positionMatrix,
            false,
            -f4,
            0.0F,
            0.0F,
            f15,
            f16,
            f4,
            0.0F,
            0.0F,
            f15,
            f16,
            f4,
            0.0F,
            f6,
            f15,
            f16,
            -f4,
            0.0F,
            f6,
            f15,
            f16,
            0.0F,
            1.0F,
            0.0F
        );
    }

    private void quad(
        Matrix4f matrix4f,
        boolean flag,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        float f12,
        float f13,
        float f14,
        float f15,
        float f16,
        float f17,
        float f18,
        float f19,
        float f20,
        float f21,
        float f22,
        float f23
    ) {
        if (flag) {
            float f24 = f4;
            f4 = f9;
            f9 = f24;
            float f25 = f14;
            f14 = f19;
            f19 = f25;
        }

        this.vertex(matrix4f, f, f2, f3, f4, f5, f21, f22, f23);
        this.vertex(matrix4f, f6, f7, f8, f9, f10, f21, f22, f23);
        this.vertex(matrix4f, f11, f12, f13, f14, f15, f21, f22, f23);
        this.vertex(matrix4f, f16, f17, f18, f19, f20, f21, f22, f23);
    }

    private void vertex(Matrix4f matrix, float x, float y, float z, float u, float v, float x2, float y2, float z2) {
        this.vertexConsumer
            .vertex(matrix, x, y, z)
            .color(1.0F, 1.0F, 1.0F, 1.0F)
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(this.light)
            .normal(x2, y2, z2);
    }
}
