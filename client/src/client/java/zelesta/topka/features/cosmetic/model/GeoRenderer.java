package zelesta.topka.features.cosmetic.model;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Quaternionf;

@Environment(EnvType.CLIENT)
public final class GeoRenderer {
    private final MatrixStack matrixStack = new MatrixStack();
    private final Quaternionf boneRotation = new Quaternionf();
    private VertexConsumer vertexConsumer;
    private int light;
    private float red;
    private float green;
    private float blue;
    private float alpha;
    private float vScale;
    private float vOffset;

    public void render(GeoModel geoModel, Entry entry, VertexConsumer vertexConsumer, int light, float red, float green, float blue, float alpha) {
        this.render(geoModel, entry, vertexConsumer, light, red, green, blue, alpha, 1.0F, 0.0F);
    }

    public void render(
        GeoModel geoModel, Entry entry, VertexConsumer vertexConsumer, int light, float red, float green, float blue, float alpha, float vScale, float vOffset
    ) {
        this.vertexConsumer = vertexConsumer;
        this.light = light;
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.alpha = alpha;
        this.vScale = vScale;
        this.vOffset = vOffset;
        this.matrixStack.loadIdentity();
        this.matrixStack.peek().copy(entry);

        for (GeoBone root : geoModel.roots) {
            this.renderBone(root);
        }

        this.vertexConsumer = null;
    }

    public void applyBoneChain(MatrixStack matrices, GeoBone geoBone) {
        if (geoBone.parent != null) {
            this.applyBoneChain(matrices, geoBone.parent);
        }

        this.applyBoneTransform(matrices, geoBone);
    }

    private void applyBoneTransform(MatrixStack matrices, GeoBone geoBone) {
        matrices.translate(-geoBone.offsetX / 16.0F, geoBone.offsetY / 16.0F, geoBone.offsetZ / 16.0F);
        matrices.translate(geoBone.pivotX / 16.0F, geoBone.pivotY / 16.0F, geoBone.pivotZ / 16.0F);
        this.rotate(matrices, geoBone.rotX, geoBone.rotY, geoBone.rotZ);
        matrices.scale(geoBone.scaleX, geoBone.scaleY, geoBone.scaleZ);
        matrices.translate(-geoBone.pivotX / 16.0F, -geoBone.pivotY / 16.0F, -geoBone.pivotZ / 16.0F);
    }

    private void renderBone(GeoBone geoBone) {
        if (!geoBone.hidden) {
            this.matrixStack.push();
            this.applyBoneTransform(this.matrixStack, geoBone);

            for (GeoCube cube : geoBone.cubes) {
                this.renderCube(cube);
            }

            for (GeoBone geoBone2 : geoBone.children) {
                this.renderBone(geoBone2);
            }

            this.matrixStack.pop();
        }
    }

    private void renderCube(GeoCube geoCube) {
        this.matrixStack.push();
        this.matrixStack.translate(geoCube.pivotX / 16.0F, geoCube.pivotY / 16.0F, geoCube.pivotZ / 16.0F);
        this.rotate(this.matrixStack, geoCube.rotX, geoCube.rotY, geoCube.rotZ);
        this.matrixStack.translate(-geoCube.pivotX / 16.0F, -geoCube.pivotY / 16.0F, -geoCube.pivotZ / 16.0F);
        Entry matrix = this.matrixStack.peek();

        for (GeoQuad quad : geoCube.quads) {
            float x = geoCube.faceNormalX(quad);
            float y = geoCube.faceNormalY(quad);
            float z = geoCube.faceNormalZ(quad);

            for (int i = 0; i < 4; i++) {
                this.vertexConsumer
                    .vertex(matrix, quad.positions[i * 3], quad.positions[i * 3 + 1], quad.positions[i * 3 + 2])
                    .color(this.red, this.green, this.blue, this.alpha)
                    .texture(quad.u[i], quad.v[i] * this.vScale + this.vOffset)
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(this.light)
                    .normal(matrix, x, y, z);
            }
        }

        this.matrixStack.pop();
    }

    private void rotate(MatrixStack matrices, float f, float f2, float f3) {
        if (f3 != 0.0F) {
            matrices.multiply(this.boneRotation.rotationZ(f3));
        }

        if (f2 != 0.0F) {
            matrices.multiply(this.boneRotation.rotationY(f2));
        }

        if (f != 0.0F) {
            matrices.multiply(this.boneRotation.rotationX(f));
        }
    }
}
