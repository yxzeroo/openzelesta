package zelesta.topka.features.cosmetic.cape;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import zelesta.topka.features.cosmetic.AnimatedStrip;

@Environment(EnvType.CLIENT)
public final class CapeSurface {
    private static final int SEGMENT_COUNT = 16;
    private static final float HALF_WIDTH = 0.3125F;
    private static final float FLOAT_NEG_0_0625 = -0.0625F;
    private static final float SEGMENT_HEIGHT = 0.0625F;
    private static final float WAVE_AMPLITUDE = 1.5F;
    private final MatrixStack matrixStack = new MatrixStack();
    private final Matrix4f[] segmentMatrices = new Matrix4f[16];
    private final Vector3f[] segmentNormals = new Vector3f[16];
    private final Vector3f[] innerNormals = new Vector3f[16];

    public CapeSurface() {
        for (int i = 0; i < 16; i++) {
            this.segmentMatrices[i] = new Matrix4f();
        }
    }

    public void buildSegments(Matrix4f matrix4f, ClothSimulation clothSimulation, float f, boolean flag) {
        for (int i = 0; i < 16; i++) {
            this.matrixStack.loadIdentity();
            this.matrixStack.peek().getPositionMatrix().set(matrix4f);
            applySegmentTransform(this.matrixStack, clothSimulation, f, i, flag);
            this.segmentMatrices[i].set(this.matrixStack.peek().getPositionMatrix());
        }
    }

    public void emitTextured(VertexConsumer vertexConsumer, int i, AnimatedStrip animatedTexture) {
        boolean flag = i == 15728880;
        float vScale = animatedTexture.vScale();
        float vOffset = animatedTexture.vOffset();

        for (int j = 0; j < 16; j++) {
            int i2 = Math.max(j - 1, 0);
            this.segmentNormals[j] = faceNormal(
                this.segmentMatrices[i2],
                this.segmentMatrices[i2],
                this.segmentMatrices[j],
                0.3125F,
                j * 0.0625F,
                -0.0625F,
                -0.3125F,
                j * 0.0625F,
                -0.0625F,
                0.3125F,
                (j + 1) * 0.0625F,
                -0.0625F,
                flag
            );
            this.innerNormals[j] = faceNormal(
                this.segmentMatrices[i2],
                this.segmentMatrices[i2],
                this.segmentMatrices[j],
                0.3125F,
                (j + 1) * 0.0625F,
                0.0F,
                -0.3125F,
                (j + 1) * 0.0625F,
                0.0F,
                0.3125F,
                j * 0.0625F,
                0.0F,
                flag
            );
        }

        for (int k = 0; k < 16; k++) {
            Matrix4f matrix4f = this.segmentMatrices[k];
            Matrix4f matrix = this.segmentMatrices[Math.max(k - 1, 0)];
            if (k == 0) {
                Vector3f vector3f = faceNormal(
                    this.segmentMatrices[0],
                    this.segmentMatrices[0],
                    this.segmentMatrices[0],
                    0.3125F,
                    0.0F,
                    0.0F,
                    -0.3125F,
                    0.0F,
                    0.0F,
                    0.3125F,
                    0.0F,
                    0.0625F,
                    flag
                );
                texturedVertex(vertexConsumer, this.segmentMatrices[0], 0.3125F, 0.0F, 0.0F, 0.171875F, 0.03125F, i, vector3f, vScale, vOffset);
                texturedVertex(vertexConsumer, this.segmentMatrices[0], -0.3125F, 0.0F, 0.0F, 0.015625F, 0.03125F, i, vector3f, vScale, vOffset);
                texturedVertex(vertexConsumer, this.segmentMatrices[0], -0.3125F, 0.0F, -0.0625F, 0.015625F, 0.0F, i, vector3f, vScale, vOffset);
                texturedVertex(vertexConsumer, this.segmentMatrices[0], 0.3125F, 0.0F, -0.0625F, 0.171875F, 0.0F, i, vector3f, vScale, vOffset);
            }

            if (k == 15) {
                Vector3f vector3f2 = faceNormal(
                    matrix4f, matrix4f, matrix4f, 0.3125F, 1.0F, -0.0625F, -0.3125F, 1.0F, -0.0625F, 0.3125F, 1.0F, 0.0F, flag
                );
                texturedVertex(vertexConsumer, matrix4f, 0.3125F, 1.0F, -0.0625F, 0.328125F, 0.0F, i, vector3f2, vScale, vOffset);
                texturedVertex(vertexConsumer, matrix4f, -0.3125F, 1.0F, -0.0625F, 0.171875F, 0.0F, i, vector3f2, vScale, vOffset);
                texturedVertex(vertexConsumer, matrix4f, -0.3125F, 1.0F, 0.0F, 0.171875F, 0.03125F, i, vector3f2, vScale, vOffset);
                texturedVertex(vertexConsumer, matrix4f, 0.3125F, 1.0F, 0.0F, 0.328125F, 0.03125F, i, vector3f2, vScale, vOffset);
            }

            float f = 0.03125F * (k + 1);
            float f2 = f + 0.03125F;
            float f3 = (k + 1) * 0.0625F;
            float f4 = k * 0.0625F;
            Vector3f vector3f3 = faceNormal(
                matrix4f, matrix4f, matrix, -0.3125F, f3, 0.0F, -0.3125F, f3, -0.0625F, -0.3125F, f4, 0.0F, flag
            );
            texturedVertex(vertexConsumer, matrix4f, -0.3125F, f3, 0.0F, 0.0F, f2, i, vector3f3, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, -0.3125F, f3, -0.0625F, 0.015625F, f2, i, vector3f3, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, -0.3125F, f4, -0.0625F, 0.015625F, f, i, vector3f3, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, -0.3125F, f4, 0.0F, 0.0F, f, i, vector3f3, vScale, vOffset);
            Vector3f vector3f4 = faceNormal(
                matrix4f, matrix4f, matrix, 0.3125F, f3, -0.0625F, 0.3125F, f3, 0.0F, 0.3125F, f4, -0.0625F, flag
            );
            texturedVertex(vertexConsumer, matrix4f, 0.3125F, f3, -0.0625F, 0.171875F, f2, i, vector3f4, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, 0.3125F, f3, 0.0F, 0.1875F, f2, i, vector3f4, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, 0.3125F, f4, 0.0F, 0.1875F, f, i, vector3f4, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, 0.3125F, f4, -0.0625F, 0.171875F, f, i, vector3f4, vScale, vOffset);
            Vector3f vector3f5 = average(this.segmentNormals[k], this.segmentNormals[Math.max(k - 1, 0)]);
            Vector3f vector3f6 = average(this.segmentNormals[k], this.segmentNormals[Math.min(k + 1, 15)]);
            texturedVertex(vertexConsumer, matrix, 0.3125F, f4, -0.0625F, 0.171875F, f, i, vector3f5, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, -0.3125F, f4, -0.0625F, 0.015625F, f, i, vector3f5, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, -0.3125F, f3, -0.0625F, 0.015625F, f2, i, vector3f6, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, 0.3125F, f3, -0.0625F, 0.171875F, f2, i, vector3f6, vScale, vOffset);
            Vector3f vector3f7 = average(this.innerNormals[k], this.innerNormals[Math.max(k - 1, 0)]);
            Vector3f vector3f8 = average(this.innerNormals[k], this.innerNormals[Math.min(k + 1, 15)]);
            texturedVertex(vertexConsumer, matrix, 0.3125F, f4, 0.0F, 0.1875F, f, i, vector3f7, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix, -0.3125F, f4, 0.0F, 0.34375F, f, i, vector3f7, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, -0.3125F, f3, 0.0F, 0.34375F, f2, i, vector3f8, vScale, vOffset);
            texturedVertex(vertexConsumer, matrix4f, 0.3125F, f3, 0.0F, 0.1875F, f2, i, vector3f8, vScale, vOffset);
        }
    }

    public void emitShape(VertexConsumer vertexConsumer) {
        for (int i = 0; i < 16; i++) {
            Matrix4f matrix4f = this.segmentMatrices[i];
            Matrix4f matrix = this.segmentMatrices[Math.max(i - 1, 0)];
            if (i == 0) {
                shapeVertex(vertexConsumer, matrix4f, 0.3125F, 0.0F, 0.0F);
                shapeVertex(vertexConsumer, matrix4f, -0.3125F, 0.0F, 0.0F);
                shapeVertex(vertexConsumer, matrix4f, -0.3125F, 0.0F, -0.0625F);
                shapeVertex(vertexConsumer, matrix4f, 0.3125F, 0.0F, -0.0625F);
            }

            float f = (i + 1) * 0.0625F;
            float f2 = i * 0.0625F;
            shapeVertex(vertexConsumer, matrix4f, -0.3125F, f, 0.0F);
            shapeVertex(vertexConsumer, matrix4f, -0.3125F, f, -0.0625F);
            shapeVertex(vertexConsumer, matrix, -0.3125F, f2, -0.0625F);
            shapeVertex(vertexConsumer, matrix, -0.3125F, f2, 0.0F);
            shapeVertex(vertexConsumer, matrix4f, 0.3125F, f, -0.0625F);
            shapeVertex(vertexConsumer, matrix4f, 0.3125F, f, 0.0F);
            shapeVertex(vertexConsumer, matrix, 0.3125F, f2, 0.0F);
            shapeVertex(vertexConsumer, matrix, 0.3125F, f2, -0.0625F);
            shapeVertex(vertexConsumer, matrix, 0.3125F, f2, -0.0625F);
            shapeVertex(vertexConsumer, matrix, -0.3125F, f2, -0.0625F);
            shapeVertex(vertexConsumer, matrix4f, -0.3125F, f, -0.0625F);
            shapeVertex(vertexConsumer, matrix4f, 0.3125F, f, -0.0625F);
            shapeVertex(vertexConsumer, matrix, 0.3125F, f2, 0.0F);
            shapeVertex(vertexConsumer, matrix, -0.3125F, f2, 0.0F);
            shapeVertex(vertexConsumer, matrix4f, -0.3125F, f, 0.0F);
            shapeVertex(vertexConsumer, matrix4f, 0.3125F, f, 0.0F);
        }

        Matrix4f matrix4f3 = this.segmentMatrices[15];
        shapeVertex(vertexConsumer, matrix4f3, 0.3125F, 1.0F, -0.0625F);
        shapeVertex(vertexConsumer, matrix4f3, -0.3125F, 1.0F, -0.0625F);
        shapeVertex(vertexConsumer, matrix4f3, -0.3125F, 1.0F, 0.0F);
        shapeVertex(vertexConsumer, matrix4f3, 0.3125F, 1.0F, 0.0F);
    }

    private static void applySegmentTransform(MatrixStack matrices, ClothSimulation clothSimulation, float f, int i, boolean flag) {
        matrices.translate(0.0F, 0.0F, 0.125F);
        float f2 = Math.min(clothSimulation.lerpX(i, f) - clothSimulation.lerpX(0, f), 0.0F);
        float f3 = clothSimulation.lerpY(0, f) - i - clothSimulation.lerpY(i, f);
        float f4 = clothSimulation.lerpZ(0, f) - clothSimulation.lerpZ(i, f);
        float f5 = segmentAngle(clothSimulation, f, i);
        float f6 = waveAngle(i, flag);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6.0F + f6));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
        matrices.translate(-f4 / 16.0F, f3 / 16.0F, f2 / 16.0F);
        matrices.translate(0.0F, 0.03F, -0.03F);
        matrices.translate(0.0F, i / 16.0F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-f5));
        matrices.translate(0.0F, -i / 16.0F, 0.0F);
        matrices.translate(0.0F, -0.03F, 0.03F);
    }

    private static float segmentAngle(ClothSimulation clothSimulation, float f, int i) {
        int i2 = i == 15 ? i - 1 : i;
        float f2 = clothSimulation.lerpX(i2, f);
        float f3 = clothSimulation.lerpY(i2, f);
        float f4 = clothSimulation.lerpX(i2 + 1, f);
        float f5 = clothSimulation.lerpY(i2 + 1, f);
        return (float)(Math.toDegrees(Math.atan2(f4 - f2, f5 - f3)) + 180.0);
    }

    private static float waveAngle(int i, boolean flag) {
        long l = System.currentTimeMillis() / (flag ? 9 : 3) % 360L;
        float f = (i + 1) / 16.0F;
        return (float)(Math.sin(Math.toRadians(f * 360.0F - (float)l)) * 1.5);
    }

    private static Vector3f average(Vector3f vector3f, Vector3f vector3f2) {
        return new Vector3f((vector3f.x + vector3f2.x) / 2.0F, (vector3f.y + vector3f2.y) / 2.0F, (vector3f.z + vector3f2.z) / 2.0F);
    }

    private static Vector3f faceNormal(
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        Matrix4f matrix4f3,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        boolean flag
    ) {
        Vector3f vector3f = transformPoint(matrix4f, f, f2, f3);
        Vector3f vector3f2 = transformPoint(matrix4f2, f4, f5, f6).sub(vector3f);
        Vector3f vector3f3 = transformPoint(matrix4f3, f7, f8, f9).sub(vector3f);
        vector3f2.cross(vector3f3).normalize();
        return flag ? vector3f2.mul(-1.0F) : vector3f2;
    }

    private static Vector3f transformPoint(Matrix4f matrix4f, float f, float f2, float f3) {
        Vector4f vector4f = matrix4f.transform(new Vector4f(f, f2, f3, 1.0F));
        return new Vector3f(vector4f.x, vector4f.y, vector4f.z);
    }

    private static void texturedVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float x,
        float y,
        float z,
        float u,
        float f,
        int uv,
        Vector3f vector3f,
        float f2,
        float f3
    ) {
        vertexConsumer.vertex(matrix, x, y, z)
            .color(1.0F, 1.0F, 1.0F, 1.0F)
            .texture(u, f * f2 + f3)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(uv)
            .normal(vector3f.x, vector3f.y, vector3f.z);
    }

    private static void shapeVertex(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z) {
        vertexConsumer.vertex(matrix, x, y, z).color(-1);
    }
}
