package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.DelimiterSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.HandPoseModule;
import zelesta.topka.other.utils.render.SwingTransforms;

@ModuleInfo(
    name = "ViewModel",
    desc = "Hand and item position and size. Drag in chat (T), wheel resizes",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ViewModel extends Module implements HandPoseModule {
    private static final float HAND_PIVOT_X = 0.56F;
    private static final float FLOAT_NEG_0_52 = -0.52F;
    private static final float FLOAT_NEG_0_72 = -0.72F;
    public DelimiterSetting rightTitle = new DelimiterSetting(this, "Right hand");
    public SliderSetting rightX = new SliderSetting(this, "Right X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rightY = new SliderSetting(this, "Right Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rightZ = new SliderSetting(this, "Right Z", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting rScale = new SliderSetting(this, "Right hand size", 1.0F, 0.1F, 3.0F, 0.05F);
    public ButtonSetting resetRightButton = new ButtonSetting(this, "Reset right", this::resetRight);
    public DelimiterSetting leftTitle = new DelimiterSetting(this, "Left hand");
    public SliderSetting leftX = new SliderSetting(this, "Left X", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting leftY = new SliderSetting(this, "Left Y", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting leftZ = new SliderSetting(this, "Left Z", 0.0F, -2.0F, 2.0F, 0.05F);
    public SliderSetting lScale = new SliderSetting(this, "Left hand size", 1.0F, 0.1F, 3.0F, 0.05F);
    public ButtonSetting resetLeftButton = new ButtonSetting(this, "Reset left", this::resetLeft);
    public BooleanSetting mirror = new BooleanSetting(this, "Mirror right to left", false);
    private static final int X_CHANNEL = 0;
    private static final int Y_CHANNEL = 1;
    private static final int Z_CHANNEL = 2;
    private static final int SCALE_CHANNEL = 3;
    private static final int LEFT_CHANNEL_OFFSET = 10;
    private final SwingTransforms swingTransforms = new SwingTransforms(20);

    public static ViewModel get() {
        return Instance.get(ViewModel.class);
    }

    private float armValue(Arm arm, int i, SliderSetting sliderSetting, SliderSetting sliderSetting2) {
        boolean flag = arm == Arm.LEFT && this.mirror.rawValue();
        boolean flag2 = arm == Arm.RIGHT || flag;
        float f = flag2 ? sliderSetting.getValue() : sliderSetting2.getValue();
        return this.swingTransforms.get(arm == Arm.RIGHT ? i : i + LEFT_CHANNEL_OFFSET, f, HandsEditor.isEditing());
    }

    public void applyHandTranslation(MatrixStack matrices, Arm arm) {
        if (this.shouldApplyTransforms()) {
            this.applyHandOffset(matrices, arm);
        }
    }

    public void applyHmiPose(MatrixStack matrices, Arm arm) {
        if (this.isEnabled()) {
            this.applyHandOffset(matrices, arm);
            this.scaleHandMatrix(matrices, arm);
        }
    }

    public void applyArmScale(MatrixStack matrices, Arm arm) {
        if (this.shouldApplyTransforms()) {
            this.scaleHandMatrix(matrices, arm);
        }
    }

    private void scaleHandMatrix(MatrixStack matrices, Arm arm) {
        float x = this.armValue(arm, 3, this.rScale, this.lScale);
        if (x != 1.0F) {
            float f = arm == Arm.RIGHT ? 1.0F : -1.0F;
            matrices.translate(f * 0.56F, -0.52F, -0.72F);
            matrices.scale(x, x, x);
            matrices.translate(-f * 0.56F, 0.52F, 0.72F);
        }
    }

    public float hmiOffsetX(Arm arm) {
        return !this.isEnabled() ? 0.0F : this.armValue(arm, 0, this.rightX, this.leftX) * this.poseXDirection(arm);
    }

    private void applyHandOffset(MatrixStack matrices, Arm arm) {
        matrices.translate(
            this.armValue(arm, 0, this.rightX, this.leftX) * this.poseXDirection(arm),
            this.armValue(arm, 1, this.rightY, this.leftY),
            this.armValue(arm, 2, this.rightZ, this.leftZ)
        );
    }

    public void applyHandScale(MatrixStack matrices, Arm arm) {
        if (this.shouldApplyTransforms()) {
            float x = this.armValue(arm, 3, this.rScale, this.lScale);
            if (x != 1.0F) {
                matrices.scale(x, x, x);
            }
        }
    }

    public boolean shouldApplyTransforms() {
        if (!this.isEnabled()) {
            return false;
        } else {
            HoldMyItems holdMyItems = HoldMyItems.get();
            return holdMyItems == null || !holdMyItems.isEnabled();
        }
    }

    @Override
    public SliderSetting poseX(Arm arm) {
        return arm != Arm.RIGHT && !this.mirror.rawValue() ? this.leftX : this.rightX;
    }

    @Override
    public float poseXDirection(Arm arm) {
        return arm == Arm.LEFT && this.mirror.rawValue() ? -1.0F : 1.0F;
    }

    @Override
    public SliderSetting poseY(Arm arm) {
        return arm != Arm.RIGHT && !this.mirror.rawValue() ? this.leftY : this.rightY;
    }

    @Override
    public SliderSetting poseScale(Arm arm) {
        return arm != Arm.RIGHT && !this.mirror.rawValue() ? this.lScale : this.rScale;
    }

    @Override
    public void resetPose(Arm arm) {
        if (arm == Arm.RIGHT) {
            this.resetRight();
        } else {
            this.resetLeft();
        }
    }

    @Override
    public Module poseModule() {
        return this;
    }

    public void resetRight() {
        this.rightX.set(0.0F);
        this.rightY.set(0.0F);
        this.rightZ.set(0.0F);
        this.rScale.set(1.0F);
    }

    public void resetLeft() {
        this.leftX.set(0.0F);
        this.leftY.set(0.0F);
        this.leftZ.set(0.0F);
        this.lScale.set(1.0F);
    }
}
