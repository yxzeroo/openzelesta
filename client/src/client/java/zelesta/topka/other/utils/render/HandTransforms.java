package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

@Environment(EnvType.CLIENT)
public final class HandTransforms {
    private static final float GRIP_PIVOT_X = 0.3F;
    private static final float FLOAT_NEG_0_4 = -0.4F;
    private static final float GRIP_PIVOT_Z = 0.0F;

    private HandTransforms() {
    }

    public static void applyPouchHandSwing(MatrixStack matrices, int i, float f, boolean flag, boolean flag2, float f2, float f3) {
        if (!(f <= 0.0F) && !(f >= 1.0F)) {
            float x = i * 0.545234F;
            float y = -0.276085F - f3 * 0.3F;
            float z = -0.803617F;
            matrices.translate(x, y, z);
            applyPouchSwing(matrices, i, f, flag, flag2, f2);
            matrices.translate(-x, -y, -z);
        }
    }

    public static void applyWeaponInspect(MatrixStack matrices, int i, float f, int i2) {
        if (i2 != 1) {
            applyInspectPose(matrices, i, f);
        }
    }

    private static void applyInspectPose(MatrixStack matrices, int i, float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        float f2 = smoothStep(0.0F, 0.16F, f);
        float f3 = 1.0F - smoothStep(0.86F, 1.0F, f);
        float f4 = f2 * f3;
        if (!(f4 <= 1.0E-4F)) {
            float f5 = smoothStep(0.07F, 0.24F, f) * (1.0F - smoothStep(0.37F, 0.51F, f));
            float f6 = smoothStep(0.39F, 0.57F, f) * (1.0F - smoothStep(0.77F, 0.94F, f));
            matrices.translate(-0.22F * i * f4, 0.075F * f4, -0.19F * f4);
            float x = 0.56F * i;
            float y = -0.52F;
            float z = -0.72F;
            matrices.translate(x, y, z);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-i * (15.0F * f4 + 10.0F * f5 - 8.0F * f6)));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (11.0F * f4 + 57.0F * f5 - 64.0F * f6)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10.0F * f4 + 7.0F * (f5 + f6)));
            matrices.translate(-x, -y, -z);
        }
    }

    public static void applyKarambitItemSpin(MatrixStack matrices, int i, float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        float f2 = smoothStep(0.08F, 0.78F, f);
        float f3 = MathHelper.sin(f2 * (float) Math.PI);
        matrices.translate(0.018F * i * f3, 0.035F * f3, -0.025F * f3);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-360.0F * i * f2));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 20.0F * f3));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(8.0F * f3));
    }

    public static void applyPouchSwing(MatrixStack matrices, int i, float value, boolean flag, boolean flag2, float value2) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        if (!(f <= 0.0F) && !(f >= 1.0F)) {
            float f2 = MathHelper.clamp(value2, 0.55F, 1.55F) * (flag ? 1.0F : 0.65F);
            float f3 = flag2 ? -1.0F : 1.0F;
            float f4 = smoothStep(0.0F, 0.3F, f) * (1.0F - smoothStep(0.48F, 1.0F, f));
            float f5 = smoothStep(0.04F, 0.36F, f) * (1.0F - smoothStep(0.5F, 1.0F, f));
            matrices.translate(-i * 0.1F * f4 * f2, -0.035F * f4 * f2, -0.055F * f5 * f2);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-i * f3 * 72.0F * f4 * f2));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * f3 * 12.0F * f5 * f2));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18.0F * f5 * f2));
        }
    }

    public static void applyGrip(
        MatrixStack matrices, int i, float f, float y, float f2, float f3, float deg, float f4, float f5, float x
    ) {
        if (f != 0.0F) {
            matrices.translate(0.32F * i * f, 0.0F, -0.95F * f);
        }

        if (y != 0.0F || f2 != 0.0F || f3 != 0.0F) {
            matrices.translate(f2 * i, y, -f3);
        }

        if (deg != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
        }

        if (f4 != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f4 * i));
        }

        if (f5 != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f5 * i));
        }

        if (Math.abs(x - 1.0F) > 1.0E-4F) {
            matrices.scale(x, x, x);
        }
    }

    public static boolean heldAlongTheFist(ItemStack stack) {
        return stack != null && !stack.isEmpty()
            ? stack.isIn(ItemTags.SWORDS)
                || stack.isIn(ItemTags.AXES)
                || stack.isIn(ItemTags.PICKAXES)
                || stack.isIn(ItemTags.SHOVELS)
                || stack.isIn(ItemTags.HOES)
                || stack.isOf(Items.MACE)
                || stack.isOf(Items.TRIDENT)
                || stack.isOf(Items.FISHING_ROD)
                || stack.isOf(Items.CARROT_ON_A_STICK)
                || stack.isOf(Items.WARPED_FUNGUS_ON_A_STICK)
                || stack.isOf(Items.STICK)
                || stack.isOf(Items.BLAZE_ROD)
                || stack.isOf(Items.BREEZE_ROD)
                || stack.isOf(Items.BONE)
                || stack.isOf(Items.DEBUG_STICK)
            : false;
    }

    public static void applyThrust(MatrixStack matrices, ItemStack stack, Arm arm, float f, float value, float value2, float value3) {
        if (!(f <= 0.0F) && isRapierWeapon(stack)) {
            float thrustExtension2 = thrustExtension(f);
            float windupAmount2 = windupAmount(f);
            int i = arm == Arm.RIGHT ? 1 : -1;
            float f4 = MathHelper.clamp(value, 0.78F, 1.25F);
            float f5 = MathHelper.clamp(value3, 0.44F, 0.7F);
            float f6 = MathHelper.clamp(value2, 28.0F, 48.0F);
            matrices.translate((0.018F * windupAmount2 - f5 * thrustExtension2) * i, -0.05F * thrustExtension2 - 0.01F * windupAmount2, -f4 * thrustExtension2 + 0.045F * windupAmount2);
            matrices.translate(0.3F * i, -0.4F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(3.0F * windupAmount2 - f6 * thrustExtension2));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((4.0F * windupAmount2 - 10.0F * thrustExtension2) * i));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((6.0F * windupAmount2 - 8.0F * thrustExtension2) * i));
            matrices.translate(-0.3F * i, 0.4F, -0.0F);
        }
    }

    private static float thrustExtension(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        if (f < 0.07F) {
            return 0.0F;
        } else if (f < 0.25F) {
            float f2 = (f - 0.07F) / 0.18F;
            float f3 = 1.0F - f2;
            return 1.0F - f3 * f3 * f3 * f3;
        } else if (f < 0.43F) {
            return 1.0F;
        } else {
            float f4 = MathHelper.clamp((f - 0.43F) / 0.5F, 0.0F, 1.0F);
            f4 = f4 * f4 * (3.0F - 2.0F * f4);
            return 1.0F - f4;
        }
    }

    private static float windupAmount(float f) {
        float f2 = MathHelper.clamp(f / 0.16F, 0.0F, 1.0F);
        return MathHelper.sin(f2 * (float) Math.PI);
    }

    public static boolean isRapierWeapon(ItemStack stack) {
        return stack != null && !stack.isEmpty() && (stack.isIn(ItemTags.SWORDS) || stack.isOf(Items.TRIDENT));
    }

    public static float easeInOutBack(float f) {
        float f2 = 1.70158F;
        float f3 = f2 * 1.525F;
        return f < 0.5F
            ? (float)(Math.pow(2.0F * f, 2.0) * ((f3 + 1.0F) * 2.0F * f - f3) / 2.0)
            : (float)((Math.pow(2.0F * f - 2.0F, 2.0) * ((f3 + 1.0F) * (f * 2.0F - 2.0F) + f3) + 2.0) / 2.0);
    }

    public static float smoothStep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }
}
