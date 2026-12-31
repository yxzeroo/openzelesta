package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.SwingAnimationType;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.SwingDurationEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Swing Animation",
    category = Category.RENDER,
    desc = "First-person swings for weapons and tools"
)
@Environment(EnvType.CLIENT)
public class SwingAnimation extends Module {
    private final ModeSetting mode = new ModeSetting(
        this, "Mode", "Swipe", "Default", "Bonk", "Rubber", "Akrien", "Flip", "Snap", "Hook", "Tap", "Inject", "Slap"
    );
    private final SliderSetting speed = new SliderSetting(this, "Speed", 0.5F, 0.2F, 2.0F, 0.1F);

    public static SwingAnimation get() {
        return Instance.get(SwingAnimation.class);
    }

    public boolean replacesSwing(AbstractClientPlayerEntity player, Hand hand, ItemStack stack) {
        return this.isEnabled()
            && hand == Hand.MAIN_HAND
            && stack.contains(DataComponentTypes.WEAPON)
            && stack.getSwingAnimation().type() == SwingAnimationType.WHACK
            && !player.isUsingSpyglass()
            && !player.isUsingRiptide()
            && (!player.isUsingItem() || player.getActiveHand() != hand);
    }

    @EventHandler
    public void onSwingDuration(SwingDurationEvent event) {
        if (mc.player != null && mc.world != null) {
            Hand preferredHand = mc.player.preferredHand;
            if (preferredHand != null && this.replacesSwing(mc.player, preferredHand, mc.player.getStackInHand(preferredHand))) {
                event.setAnimation(1.0F / this.speed.getValue());
                event.cancel();
            }
        }
    }

    public void applyPose(MatrixStack matrices, Arm arm, float value, float f) {
        int i = arm == Arm.RIGHT ? 1 : -1;
        float f2 = MathHelper.sin(MathHelper.sqrt(value) * (float) Math.PI);
        matrices.translate(0.0F, f * 0.6F, 0.0F);
        switch (this.mode.getValue()) {
            case "Inject" -> {
                matrices.translate(0.0F, 0.0F, -f2 / 4.0F);
                rotateX(matrices, -120.0F);
                return;
            }
            case "Rubber" -> {
                rotateX(matrices, -360.0F * elasticOut(value));
                return;
            }
            case "Default" -> {
                applyDefaultSwing(matrices, i, value, f2);
                return;
            }
            case "Tap" -> {
                applySwing(matrices, i, -60.0F, 110.0F + 20.0F * f2);
                return;
            }
            case "Bonk" -> {
                rotateX(matrices, -90.0F * elasticOut(value));
                return;
            }
            case "Flip" -> {
                rotateX(matrices, -360.0F * MathHelper.sin(value * (float) (Math.PI / 2)));
                return;
            }
            case "Hook" -> {
                applySwing(matrices, i, -60.0F + 30.0F * f2, 110.0F);
                return;
            }
            case "Slap" -> {
                rotateX(matrices, -60.0F * MathHelper.sin(value * 3.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -60.0F * f2));
                return;
            }
            case "Snap" -> {
                rotateX(matrices, -360.0F * backOut(value));
                return;
            }
            case "Akrien" -> {
                applyAkrienSwing(matrices, i, value, f2);
                return;
            }
        }

        applySwing(matrices, i, -50.0F - 60.0F * f2, 110.0F);
    }

    private static void rotateX(MatrixStack matrices, float deg) {
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
    }

    private static void applySwing(MatrixStack matrices, int i, float f, float f2) {
        rotateX(matrices, 50.0F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * f));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * f2));
    }

    private static void applyDefaultSwing(MatrixStack matrices, int i, float f, float f2) {
        float f3 = MathHelper.sin(f * f * (float) Math.PI);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (45.0F - 20.0F * f3)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -20.0F * f2));
        rotateX(matrices, -80.0F * f2);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * -45.0F));
    }

    private static void applyAkrienSwing(MatrixStack matrices, int i, float f, float f2) {
        if (!(f <= 0.0F)) {
            matrices.translate(0.0F, 0.02F, 0.02F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 45.0F));
            rotateX(matrices, -85.0F * f2);
            matrices.translate(i * -0.1F, 0.28F, 0.2F);
            rotateX(matrices, -85.0F);
        }
    }

    private static float elasticOut(float value) {
        return !(value <= 0.0F) && !(value >= 1.0F)
            ? (float)(Math.pow(2.0, -10.0 * value) * Math.sin((value * 10.0 - 0.75) * (Math.PI * 2.0 / 3.0)) * 0.5 + 1.0)
            : MathHelper.clamp(value, 0.0F, 1.0F);
    }

    private static float backOut(float f) {
        float f2 = f - 1.0F;
        return 1.0F + 2.70158F * f2 * f2 * f2 + 1.70158F * f2 * f2;
    }
}
