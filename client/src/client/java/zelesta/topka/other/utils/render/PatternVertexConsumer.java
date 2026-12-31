package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.util.math.Direction.Axis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

@Environment(EnvType.CLIENT)
public record PatternVertexConsumer(VertexConsumer delegate, int color, int code) implements VertexConsumer {
    private static final int INT_NEG_32768 = -32768;
    public static final float SURFACE_SUBTEXELS = 16.0F;
    private static final float OVERLAY_UV_SCALE = 256.0F;

    @Override
    public VertexConsumer vertex(float x, float y, float z) {
        this.delegate.vertex(x, y, z).color(this.color).light(this.code).overlay(-32768, -32768).normal(0.0F, 1.0F, 0.0F);
        return this;
    }

    @Override
    public void quad(
        Entry matrixEntry, BakedQuad quad, float[] brightnesses, float red, float green, float blue, float alpha, int[] lights, int overlay
    ) {
        Matrix4f positionMatrix = matrixEntry.getPositionMatrix();
        Axis axis = quad.face().getAxis();
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 4; i++) {
            Vector3fc position = quad.getPosition(i);
            long texcoords = quad.getTexcoords(i);
            positionMatrix.transformPosition(position, vector3f);
            float f = axis == Axis.X ? position.z() : position.x();
            float f2 = axis == Axis.Y ? position.z() : position.y();
            this.delegate
                .vertex(vector3f.x(), vector3f.y(), vector3f.z())
                .color(this.color)
                .texture(Vector2f.getX(texcoords), Vector2f.getY(texcoords))
                .overlay(Math.round(f * 256.0F), Math.round(f2 * 256.0F))
                .light(this.code)
                .normal(0.0F, 1.0F, 0.0F);
        }
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        return this;
    }

    @Override
    public VertexConsumer color(int argb) {
        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v) {
        this.delegate.texture(u, v);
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
