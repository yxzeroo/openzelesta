package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.DelimiterSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.HandPoseModule;
import zelesta.topka.other.utils.render.HandSway;
import zelesta.topka.other.utils.render.HandTransforms;
import zelesta.topka.other.utils.render.SwingTransforms;

@ModuleInfo(
    name = "Hold My Items",
    category = Category.RENDER,
    desc = "3D held item hands"
)
@Environment(EnvType.CLIENT)
public class HoldMyItems extends Module implements HandPoseModule {
    public final ModeSetting hmiMode = new ModeSetting(this, "Mode", "HMI", "Classic", "Sharp", "Pouch");
    public final SliderSetting smoothness = new SliderSetting(this, "Animation smoothness", 1.0F, 0.35F, 2.5F, 0.05F);
    public final SliderSetting strength = new SliderSetting(this, "Pouch swing strength", 1.0F, 0.55F, 1.55F, 0.05F)
        .setVisible(() -> this.hmiMode.is("Pouch"));
    public final BooleanSetting alternate = new BooleanSetting(this, "Alternate swings", true);
    public final DelimiterSetting poseHeader = new DelimiterSetting(this, "View model");
    public final SliderSetting rightX = new SliderSetting(this, "Right X", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting rightY = new SliderSetting(this, "Right Y", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting rightZ = new SliderSetting(this, "Right Z", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting rightSize = new SliderSetting(this, "Right hand size", 1.0F, 0.4F, 2.0F, 0.05F);
    public final SliderSetting leftX = new SliderSetting(this, "Left X", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting leftY = new SliderSetting(this, "Left Y", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting leftZ = new SliderSetting(this, "Left Z", 0.0F, -1.5F, 1.5F, 0.01F);
    public final SliderSetting leftSize = new SliderSetting(this, "Left hand size", 1.0F, 0.4F, 2.0F, 0.05F);
    public final DelimiterSetting gripHeader = new DelimiterSetting(this, "Grip");
    public final SliderSetting gripSlide = new SliderSetting(this, "Grip slide", 0.0F, -0.2F, 0.4F, 0.01F);
    public final SliderSetting gripForward = new SliderSetting(this, "Grip forward", 0.0F, -0.2F, 0.5F, 0.01F);
    public final SliderSetting gripOut = new SliderSetting(this, "Grip out", 0.0F, -0.25F, 0.25F, 0.01F);
    public final SliderSetting gripExtend = new SliderSetting(this, "Grip extend", 0.0F, -0.3F, 1.2F, 0.02F);
    public final SliderSetting gripRoll = new SliderSetting(this, "Grip roll", 0.0F, -180.0F, 180.0F, 5.0F);
    public final SliderSetting gripTilt = new SliderSetting(this, "Grip tilt", 0.0F, -90.0F, 90.0F, 5.0F);
    public final SliderSetting gripTurn = new SliderSetting(this, "Grip turn", 0.0F, -90.0F, 90.0F, 5.0F);
    public final SliderSetting itemScale = new SliderSetting(this, "Item scale", 1.0F, 0.4F, 1.5F, 0.05F);
    public final DelimiterSetting thrustHeader = new DelimiterSetting(this, "Rapier thrust");
    public final BooleanSetting thrustEnabled = new BooleanSetting(this, "Rapier (every 3rd)", true);
    public final SliderSetting thrustReach = new SliderSetting(this, "Thrust reach", 0.9F, 0.78F, 1.25F, 0.01F)
        .setVisible(this.thrustEnabled::getValue);
    public final SliderSetting thrustAngle = new SliderSetting(this, "Thrust angle", 38.0F, 28.0F, 48.0F, 1.0F)
        .setVisible(this.thrustEnabled::getValue);
    public final SliderSetting thrustCenter = new SliderSetting(this, "Thrust centering", 0.52F, 0.44F, 0.7F, 0.01F)
        .setVisible(this.thrustEnabled::getValue);
    public final DelimiterSetting inspectHeader = new DelimiterSetting(this, "Weapon inspect");
    public final BindSetting weaponInspectKey = new BindSetting(this, "Inspect key", 86);
    public final SliderSetting weaponInspectTime = new SliderSetting(this, "Inspect time", 1.35F, 0.75F, 2.5F, 0.05F);
    public final ModeSetting weaponInspectStyle = new ModeSetting(this, "Inspect style", "Alternating", "Both sides", "360 spin");
    private static final float HAND_OFFSET_X = 0.56F;
    private static final float FLOAT_NEG_0_52 = -0.52F;
    private static final float FLOAT_NEG_0_72 = -0.72F;
    private final SwingTransforms swingTransforms = new SwingTransforms(8);
    public final HandSway motion = new HandSway();
    private long inspectStartNanos;
    private int inspectVariant = -1;
    private int swingCount;
    private boolean thrustSwing;
    private float lastSwingProgress;

    public static HoldMyItems get() {
        return Instance.get(HoldMyItems.class);
    }

    @Override
    protected void onEnable() {
        this.resetAnimationState();
    }

    @Override
    protected void onDisable() {
        this.resetAnimationState();
    }

    private void resetAnimationState() {
        this.inspectStartNanos = 0L;
        this.inspectVariant = -1;
        this.swingCount = 0;
        this.thrustSwing = false;
        this.lastSwingProgress = 0.0F;
        this.motion.reset();
    }

    public void beginWeaponInspect() {
        if (mc.player != null && !mc.player.isUsingItem() && !mc.player.isUsingSpyglass()) {
            ItemStack mainHandStack = mc.player.getMainHandStack();
            if (HandTransforms.heldAlongTheFist(mainHandStack)) {
                if (this.weaponInspectStyle.is("360 spin")) {
                    this.inspectVariant = 1;
                } else if (this.weaponInspectStyle.is("Both sides")) {
                    this.inspectVariant = 0;
                } else {
                    this.inspectVariant = this.inspectVariant == 1 ? 0 : 1;
                }

                this.inspectStartNanos = System.nanoTime();
            }
        }
    }

    public float weaponInspectProgress() {
        if (this.inspectStartNanos == 0L) {
            return -1.0F;
        } else {
            float f = this.inspectVariant == 1 ? 0.9F : 1.18F;
            long l = Math.max(1L, (long)(this.weaponInspectTime.getValue() * f * 1.0E9F));
            float f2 = (float)((double)(System.nanoTime() - this.inspectStartNanos) / l);
            if (f2 >= 1.0F) {
                this.inspectStartNanos = 0L;
                return -1.0F;
            } else {
                return Math.max(0.0F, f2);
            }
        }
    }

    public void applyGrip(MatrixStack matrices, Arm arm, ItemStack stack, Hand hand) {
        if (this.isEnabled() && HandTransforms.heldAlongTheFist(stack)) {
            if (mc.player != null && !mc.player.isUsingSpyglass()) {
                if (!mc.player.isUsingItem() || mc.player.getActiveHand() != hand) {
                    HandTransforms.applyGrip(
                        matrices,
                        arm == Arm.RIGHT ? 1 : -1,
                        this.gripExtend.getValue(),
                        this.gripSlide.getValue(),
                        this.gripOut.getValue(),
                        this.gripForward.getValue(),
                        this.gripTilt.getValue(),
                        this.gripTurn.getValue(),
                        this.gripRoll.getValue(),
                        this.itemScale.getValue()
                    );
                }
            }
        }
    }

    public void applyWeaponInspectArm(MatrixStack matrices, int i) {
        if (this.isEnabled() && this.inspectStartNanos != 0L && this.inspectVariant != 1) {
            if (mc.player != null && HandTransforms.heldAlongTheFist(mc.player.getMainHandStack())) {
                float weaponInspectProgress = this.weaponInspectProgress();
                if (!(weaponInspectProgress < 0.0F)) {
                    HandTransforms.applyWeaponInspect(matrices, i, weaponInspectProgress, this.inspectVariant);
                }
            } else {
                this.inspectStartNanos = 0L;
            }
        }
    }

    public void applyWeaponInspectItem(MatrixStack matrices, ItemStack stack, Hand hand, int i) {
        if (this.isEnabled() && this.inspectStartNanos != 0L && this.inspectVariant == 1 && hand == Hand.MAIN_HAND && HandTransforms.heldAlongTheFist(stack)) {
            float weaponInspectProgress = this.weaponInspectProgress();
            if (!(weaponInspectProgress < 0.0F)) {
                HandTransforms.applyKarambitItemSpin(matrices, i, weaponInspectProgress);
            }
        }
    }

    public void trackMainHandSwing(float lastSwingProgress) {
        boolean flag2 = lastSwingProgress > 0.0F && (this.lastSwingProgress <= 0.0F || lastSwingProgress < this.lastSwingProgress - 0.01F);
        if (flag2) {
            this.inspectStartNanos = 0L;
            this.swingCount = (this.swingCount + 1) % 3;
            this.thrustSwing = this.swingCount == 2;
        } else if (lastSwingProgress <= 0.0F) {
            this.thrustSwing = false;
        }

        this.lastSwingProgress = lastSwingProgress;
    }

    public void applyThrust(MatrixStack matrices, ItemStack stack, Hand hand, Arm arm, float f) {
        if (this.isEnabled() && this.thrustSwing && hand == Hand.MAIN_HAND && this.thrustEnabled.getValue()) {
            HandTransforms.applyThrust(
                matrices, stack, arm, f, this.thrustReach.getValue(), this.thrustAngle.getValue(), this.thrustCenter.getValue()
            );
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (this.isEnabled() && mc.player != null && event.getKey() == this.weaponInspectKey.getValue()) {
            this.beginWeaponInspect();
        }
    }

    public void applyPose(MatrixStack matrices, Arm arm) {
        boolean flag2 = arm == Arm.RIGHT;
        int i = flag2 ? 0 : 4;
        boolean editing = HandsEditor.isEditing();
        float x = this.swingTransforms.get(i, (flag2 ? this.rightX : this.leftX).getValue(), editing);
        float y = this.swingTransforms.get(i + 1, (flag2 ? this.rightY : this.leftY).getValue(), editing);
        float z = this.swingTransforms.get(i + 2, (flag2 ? this.rightZ : this.leftZ).getValue(), editing);
        float swingTransform = this.swingTransforms.get(i + 3, (flag2 ? this.rightSize : this.leftSize).getValue(), editing);
        matrices.translate(x, y, z);
        if (swingTransform != 1.0F) {
            float f = flag2 ? 1.0F : -1.0F;
            matrices.translate(f * 0.56F, -0.52F, -0.72F);
            matrices.scale(swingTransform, swingTransform, swingTransform);
            matrices.translate(-f * 0.56F, 0.52F, 0.72F);
        }
    }

    public float poseOffsetX(Arm arm) {
        boolean flag2 = arm == Arm.RIGHT;
        return this.swingTransforms.get(flag2 ? 0 : 4, (flag2 ? this.rightX : this.leftX).getValue(), HandsEditor.isEditing());
    }

    @Override
    public SliderSetting poseX(Arm arm) {
        return arm == Arm.RIGHT ? this.rightX : this.leftX;
    }

    @Override
    public SliderSetting poseY(Arm arm) {
        return arm == Arm.RIGHT ? this.rightY : this.leftY;
    }

    @Override
    public SliderSetting poseScale(Arm arm) {
        return arm == Arm.RIGHT ? this.rightSize : this.leftSize;
    }

    @Override
    public void resetPose(Arm arm) {
        boolean flag2 = arm == Arm.RIGHT;
        (flag2 ? this.rightX : this.leftX).set(0.0F);
        (flag2 ? this.rightY : this.leftY).set(0.0F);
        (flag2 ? this.rightZ : this.leftZ).set(0.0F);
        (flag2 ? this.rightSize : this.leftSize).set(1.0F);
    }

    @Override
    public Module poseModule() {
        return this;
    }
}
