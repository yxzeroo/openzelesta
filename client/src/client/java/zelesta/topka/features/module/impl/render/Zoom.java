package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Zoom",
    desc = "Hold the Zoom key to zoom",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Zoom extends Module {
    public final BindSetting key = new BindSetting(this, "Zoom key", 67);
    public final SliderSetting level = new SliderSetting(this, "Level", 4.0F, 1.0F, 10.0F, 0.1F);
    public final BooleanSetting smooth = new BooleanSetting(this, "Smooth", true);
    public final SliderSetting speed = new SliderSetting(this, "Speed", 12.0F, 2.0F, 30.0F, 0.5F).setVisible(() -> this.smooth.getValue());
    public final BooleanSetting cinematic = new BooleanSetting(this, "Cinematic camera", true);
    private float zoomProgress;
    private long lastFrameNanos = System.nanoTime();
    private boolean zooming;
    private boolean previousSmoothCamera;

    public static Zoom get() {
        return Instance.get(Zoom.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.zoomProgress = 0.0F;
        this.lastFrameNanos = System.nanoTime();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.zoomProgress = 0.0F;
        this.stopZoom();
    }

    public float apply(float f) {
        long nanoTime = System.nanoTime();
        float f2 = this.lastFrameNanos == 0L ? 0.016666668F : Math.min((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.1F);
        this.lastFrameNanos = nanoTime;
        boolean flag3 = this.isEnabled() && mc.currentScreen == null && this.isZoomKeyDown();
        if (this.cinematic.getValue()) {
            if (flag3 && !this.zooming) {
                this.zooming = true;
                this.previousSmoothCamera = mc.options.smoothCameraEnabled;
                mc.options.smoothCameraEnabled = true;
            } else if (!flag3 && this.zooming) {
                this.stopZoom();
            }
        } else if (this.zooming) {
            this.stopZoom();
        }

        if (this.smooth.getValue()) {
            float f3 = 1.0F - (float)Math.exp(-this.speed.getValue() * f2);
            this.zoomProgress = this.zoomProgress + ((flag3 ? 1.0F : 0.0F) - this.zoomProgress) * f3;
        } else {
            this.zoomProgress = flag3 ? 1.0F : 0.0F;
        }

        return this.zoomProgress < 1.0E-4F ? f : f / (1.0F + (this.level.getValue() - 1.0F) * this.zoomProgress);
    }

    private void stopZoom() {
        if (this.zooming) {
            this.zooming = false;
            mc.options.smoothCameraEnabled = this.previousSmoothCamera;
        }
    }

    private boolean isZoomKeyDown() {
        int code = this.key.getValue();
        if (code < 0) {
            return false;
        } else {
            return code <= 7
                ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code) == 1
                : InputUtil.isKeyPressed(mc.getWindow(), code);
        }
    }
}
