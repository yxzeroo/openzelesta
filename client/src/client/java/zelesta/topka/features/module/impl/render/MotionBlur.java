package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.MotionBlurRenderer;

@ModuleInfo(
    name = "Motion Blur",
    desc = "Smooths fast camera movement",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class MotionBlur extends Module {
    private static final float REFERENCE_FRAME_SECONDS = 0.033333335F;
    private static final float BLEND_TIME_SCALE = 0.08F;
    private static final float MAX_FRAME_GAP_SECONDS = 0.25F;
    private static final double MAX_CAMERA_JUMP = 8.0;
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Camera", "Frame blend");
    public final SliderSetting strength = new SliderSetting(this, "Strength", 0.5F, 0.1F, 1.0F, 0.05F);
    private final MotionBlurRenderer motionBlurRenderer = new MotionBlurRenderer();
    private final Matrix4f previousViewProjection = new Matrix4f();
    private Vec3d previousCameraPos;
    private Object lastWorld;
    private String lastMode;
    private long lastFrameNanos;

    public static MotionBlur get() {
        return Instance.get(MotionBlur.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.previousCameraPos = null;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.motionBlurRenderer.close();
        this.previousCameraPos = null;
        this.lastWorld = null;
    }

    public void renderWorld(Camera camera, Matrix4f matrix4f) {
        if (this.isEnabled() && mc.world != null) {
            long nanoTime = System.nanoTime();
            float f = (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
            Vec3d cameraPos = camera.getCameraPos();
            Matrix4f matrix4f3 = new Matrix4f(matrix4f)
                .rotateX((float)Math.toRadians(camera.getPitch()))
                .rotateY((float)Math.toRadians(camera.getYaw() + 180.0F));
            boolean flag = this.previousCameraPos != null
                && this.lastWorld == mc.world
                && this.mode.getValue().equals(this.lastMode)
                && f > 0.0F
                && f < MAX_FRAME_GAP_SECONDS
                && this.previousCameraPos.squaredDistanceTo(cameraPos) < 64.0;
            if (this.mode.is("Camera")) {
                if (flag) {
                    Vec3d vec = cameraPos.subtract(this.previousCameraPos);
                    Matrix4f matrix4f4 = new Matrix4f(this.previousViewProjection)
                        .translate((float)vec.x, (float)vec.y, (float)vec.z)
                        .mul(new Matrix4f(matrix4f3).invert());
                    this.motionBlurRenderer.drawCamera(matrix4f4, this.strength.getValue() * REFERENCE_FRAME_SECONDS / f);
                }
            } else {
                float f2 = flag ? (float)Math.exp(-f / (this.strength.getValue() * BLEND_TIME_SCALE)) : 0.0F;
                this.motionBlurRenderer.drawBlend(f2);
            }

            this.previousViewProjection.set(matrix4f3);
            this.previousCameraPos = cameraPos;
            this.lastWorld = mc.world;
            this.lastMode = this.mode.getValue();
            this.lastFrameNanos = nanoTime;
        }
    }
}
