package zelesta.hud.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class WorldProjection {
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static final Vector4f CLIP_POSITION = new Vector4f();
    private static boolean captured;

    private WorldProjection() {
    }

    public static void capture(Matrix4f matrix4f, Matrix4f matrix4f2) {
        matrix4f2.mul(matrix4f, VIEW_PROJECTION);
        captured = true;
    }

    public static boolean isInFront(Vec3d vec) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (captured && client.gameRenderer != null) {
            Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
            Vector4f vector4f = new Vector4f((float)(vec.x - cameraPos.x), (float)(vec.y - cameraPos.y), (float)(vec.z - cameraPos.z), 1.0F);
            VIEW_PROJECTION.transform(vector4f);
            return vector4f.w > 0.0F;
        } else {
            return false;
        }
    }

    public static float[] project(Vec3d vec, float f, float f2) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (captured && client.gameRenderer != null) {
            Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
            CLIP_POSITION.set((float)(vec.x - cameraPos.x), (float)(vec.y - cameraPos.y), (float)(vec.z - cameraPos.z), 1.0F);
            VIEW_PROJECTION.transform(CLIP_POSITION);
            if (CLIP_POSITION.w <= 0.0F) {
                return null;
            } else {
                float f3 = CLIP_POSITION.x / CLIP_POSITION.w;
                float f4 = CLIP_POSITION.y / CLIP_POSITION.w;
                return new float[]{(f3 * 0.5F + 0.5F) * f, (0.5F - f4 * 0.5F) * f2};
            }
        } else {
            return null;
        }
    }
}
