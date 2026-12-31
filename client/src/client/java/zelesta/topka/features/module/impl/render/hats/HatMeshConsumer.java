package zelesta.topka.features.module.impl.render.hats;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4fc;

@Environment(EnvType.CLIENT)
public final class HatMeshConsumer implements VertexConsumer {
    private static final float TEXTURE_SCALE = 16.0F;
    private final VertexConsumer vertexConsumer;
    private final int light;
    private Matrix4fc matrix4fc;
    private float pendingX;
    private float pendingY;
    private float pendingZ;

    public HatMeshConsumer(VertexConsumer vertexConsumer, int light) {
        this.vertexConsumer = vertexConsumer;
        this.light = light;
    }

    @Override
    public VertexConsumer vertex(Matrix4fc matrix, float x, float y, float z) {
        this.matrix4fc = matrix;
        this.pendingX = x;
        this.pendingY = y;
        this.pendingZ = z;
        return this;
    }

    @Override
    public VertexConsumer vertex(float x, float y, float z) {
        return this.vertex((Matrix4fc)null, x, y, z);
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        return this.color(alpha << 24 | red << 16 | green << 8 | blue);
    }

    @Override
    public VertexConsumer color(int argb) {
        if (this.matrix4fc == null) {
            this.vertexConsumer.vertex(this.pendingX, this.pendingY, this.pendingZ);
        } else {
            this.vertexConsumer.vertex(this.matrix4fc, this.pendingX, this.pendingY, this.pendingZ);
        }

        this.vertexConsumer
            .color(argb)
            .texture(this.pendingX * 16.0F, this.pendingZ * 16.0F)
            .overlay(Math.round(this.pendingY * 16.0F * 16.0F), 0)
            .light(this.light)
            .normal(0.0F, 1.0F, 0.0F);
        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer light(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer lineWidth(float width) {
        return this;
    }
}
