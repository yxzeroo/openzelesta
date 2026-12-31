package zelesta.topka.features.module.impl.render.pet;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

@Environment(EnvType.CLIENT)
public class CatRenderer {
    private static final float PIXEL = 0.0625F;
    private static final float LIMB_SWING_SCALE = 1.0F;
    private static final float HALF_PI = (float) (Math.PI / 2);
    private static final Identifier TEXTURE = Identifier.of("client", "textures/pet/cat.png");
    private static final float[] TAIL_REST_PITCH = new float[]{-1.85F, -0.3F, -0.25F, 0.5F};
    private static final float[] TAIL_RAISED_PITCH = new float[]{-1.0F, 0.4F, 0.35F, 0.35F};
    private static final float TAIL_WALK_RAISE = 0.35F;
    private static final float TAIL_SWAY = 0.1F;
    private static final float BLISS_HEAD_SWAY = 0.16F;
    private static final float[] TAIL_LOAF_PITCH = new float[]{-2.0F, 0.45F, 0.0F, 0.0F};
    private static final float[] TAIL_WRAP_PITCH = new float[]{-1.55F, 0.0F, 0.0F, 0.0F};
    private static final float[] TAIL_WRAP_CURL = new float[]{0.0F, 0.62F, 0.62F, 0.62F};
    private static final float[] TAIL_LEAP_PITCH = new float[]{-1.45F, 0.1F, 0.1F, 0.1F};
    private static final float FLOAT_NEG_9_0 = -9.0F;
    private static final float FLOAT_NEG_7_0 = -7.0F;
    private static final float LOAF_TWIST = 0.55F;
    private final PetCube petCube = new PetCube(64.0F, 64.0F);

    public void render(MatrixStack matrices, Immediate immediate, CatBrain catBrain, float age, float tickDelta, float x, int light) {
        this.petCube.begin(immediate.getBuffer(RenderLayers.entityTranslucent(TEXTURE, false)), light);
        Pose helper = new Pose(catBrain, age, tickDelta);
        matrices.push();
        if (x != 1.0F) {
            matrices.scale(x, x, x);
        }

        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(catBrain.getBodyYaw(tickDelta)));
        if (helper.latch > 0.01F) {
            rotateAround(matrices, -9.0F, -7.0F, RotationAxis.POSITIVE_X.rotation(-helper.latchPitch));
            rotateAround(matrices, -9.0F, -7.0F, RotationAxis.POSITIVE_Z.rotation(MathHelper.sin(helper.age * 1.2F) * 0.12F * helper.latch));
        }

        float f3 = -Math.abs(MathHelper.sin(helper.cycle)) * 0.35F * helper.stride;
        matrices.translate(0.0F, (helper.lower() + f3) * 0.0625F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(MathHelper.sin(helper.cycle) * 0.035F * helper.stride));
        rotateAround(matrices, -8.5F, 3.5F, RotationAxis.POSITIVE_X.rotation(helper.pitch()));
        this.drawHindquarters(matrices, helper);
        this.drawForequarters(matrices, catBrain, helper);
        matrices.pop();
    }

    private void drawHindquarters(MatrixStack matrices, Pose helper) {
        matrices.push();
        rotateAround(matrices, -8.5F, -1.0F, RotationAxis.POSITIVE_X.rotation(-helper.arch * 0.3F));
        rotateAround(
            matrices, -8.5F, -1.0F, RotationAxis.POSITIVE_Y.rotation(MathHelper.sin(helper.age * 1.4F) * 0.2F * helper.wiggle - helper.loaf * 0.55F)
        );
        this.petCube.cube(matrices, -3.0F, -11.0F, -1.0F, 6.0F, 5.0F, 6.0F, 22, 0, false);

        for (int b = -1; b <= 1; b += 2) {
            boolean flag = b > 0;
            float f = MathHelper.sin(helper.cycle + (flag ? 0.0F : (float) Math.PI));
            float f2 = MathHelper.sin(helper.age * 1.1F + b) * 0.5F;
            float start = -0.45F + f * 0.5F * helper.stride;
            float start2 = 0.7F + Math.max(0.0F, -f) * 0.8F * helper.stride;
            start = MathHelper.lerp(helper.sit, start, -0.2F);
            start2 = MathHelper.lerp(helper.sit, start2, -0.57F);
            start = MathHelper.lerp(helper.loaf, start, -0.3F);
            start2 = MathHelper.lerp(helper.loaf, start2, -1.27F);
            start = MathHelper.lerp(helper.stretch, start, -0.65F);
            start2 = MathHelper.lerp(helper.stretch, start2, 0.2F);
            start = MathHelper.lerp(helper.crouch, start, -0.9F);
            start2 = MathHelper.lerp(helper.crouch, start2, 1.8F);
            start = MathHelper.lerp(helper.leap, start, 0.9F);
            start2 = MathHelper.lerp(helper.leap, start2, 0.2F);
            start = MathHelper.lerp(helper.latch, start, -0.9F + f2 * 0.3F);
            start2 = MathHelper.lerp(helper.latch, start2, 1.2F + f2);
            start += helper.arch * 0.3F;
            matrices.push();
            matrices.translate(b * 2.0F * 0.0625F, -0.53125F, 0.21875F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start));
            this.petCube.cube(matrices, -1.5F, -2.0F, -1.5F, 3.0F, 5.0F, 3.0F, 8, 19, !flag);
            matrices.translate(0.0F, 0.1875F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start2));
            this.petCube.cube(matrices, -1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, 20, 19, !flag);
            matrices.pop();
        }

        this.drawTail(matrices, helper);
        matrices.pop();
    }

    private void drawTail(MatrixStack matrices, Pose helper) {
        float f = 1.0F - helper.stride * 0.4F;
        float wrap = helper.wrap;
        float loaf = helper.loaf;
        matrices.push();
        matrices.translate(0.0F, -0.625F, 0.3F);
        float x = 1.0F + helper.puff * 0.45F;
        float delta = Math.max(helper.puff, helper.stride * 0.35F);

        for (int i = 0; i < 4; i++) {
            float start = MathHelper.lerp(delta, TAIL_REST_PITCH[i], TAIL_RAISED_PITCH[i]);
            float start2 = MathHelper.lerp(wrap, start, TAIL_WRAP_PITCH[i]);
            start2 = MathHelper.lerp(loaf, start2, TAIL_LOAF_PITCH[i]);
            start2 = MathHelper.lerp(helper.leap, start2, TAIL_LEAP_PITCH[i]);
            float f2 = MathHelper.sin(helper.age * 0.09F - i * 0.8F) * (0.1F + i * 0.05F) * f;
            float f3 = MathHelper.sin(helper.age * 0.32F - i * 0.9F) * (0.1F + i * 0.1F) * helper.tailWag;
            float rad = TAIL_WRAP_CURL[i] * wrap + f2 + f3 + MathHelper.sin(helper.age * 0.6F - i) * 0.1F * helper.puff;
            rad += loaf * 0.3F * (i == 0 ? 0.0F : 1.0F);
            if (i == 0) {
                start2 += helper.arch * -0.2F;
            }

            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start2));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rad));
            matrices.push();
            matrices.scale(x, 1.0F, x);
            this.petCube.cube(matrices, -1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F, 28, 19, false);
            matrices.pop();
            matrices.translate(0.0F, -0.25F, 0.0F);
        }

        matrices.pop();
    }

    private void drawForequarters(MatrixStack matrices, CatBrain catBrain, Pose helper) {
        matrices.push();
        rotateAround(matrices, -8.5F, -1.0F, RotationAxis.POSITIVE_X.rotation(helper.arch * 0.3F));
        rotateAround(matrices, -8.5F, -1.0F, RotationAxis.POSITIVE_Y.rotation(helper.loaf * 0.55F));
        float x = 1.0F + MathHelper.sin(helper.age * 0.1F) * 0.035F * (1.0F - helper.stride);
        matrices.push();
        matrices.translate(0.0F, -0.53125F, -0.21875F);
        matrices.scale(x, x, 1.0F);
        matrices.translate(0.0F, 0.53125F, 0.21875F);
        this.petCube.cube(matrices, -3.0F, -11.0F, -6.0F, 6.0F, 5.0F, 5.0F, 0, 0, false);
        matrices.pop();
        float pitch = helper.pitch();

        for (int b = -1; b <= 1; b += 2) {
            boolean flag = b > 0;
            float value = helper.cycle + (flag ? (float) (Math.PI / 2) : (float) (Math.PI * 3.0 / 2.0));
            float f = MathHelper.sin(value);
            float f2 = Math.max(0.0F, -MathHelper.cos(value)) * helper.stride;
            float start = f * 0.55F * helper.stride;
            start = MathHelper.lerp(helper.sit, start, -pitch);
            start = MathHelper.lerp(helper.loaf, start, 1.5F);
            start = MathHelper.lerp(helper.stretch, start, -1.45F - pitch);
            start = MathHelper.lerp(helper.crouch, start, -1.1F);
            start = MathHelper.lerp(helper.leap, start, -1.4F);
            start = MathHelper.lerp(helper.latch, start, -2.3F + MathHelper.sin(helper.age * 1.6F + (flag ? 0.0F : (float) Math.PI)) * 0.8F);
            start -= helper.arch * 0.3F;
            if (flag) {
                start = MathHelper.lerp(helper.groom, start, -2.35F - helper.wipe() * 0.5F);
            }

            matrices.push();
            matrices.translate(b * 2.0F * 0.0625F, (-8.0F - f2) * 0.0625F, -0.21875F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start));
            if (flag) {
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-helper.groom * 0.35F));
            }

            this.petCube.cube(matrices, -1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F, 0, 19, !flag);
            matrices.pop();
        }

        float rad = 0.5F - helper.sit * 0.5F + helper.stretch * 0.5F + helper.loaf * 1.1F;
        matrices.push();
        matrices.translate(0.0F, -0.5625F, -0.3125F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad));
        this.petCube.cube(matrices, -1.5F, -3.0F, -1.5F, 3.0F, 3.0F, 3.0F, 46, 0, false);
        this.petCube.cube(matrices, -1.7F, -1.0F, -1.7F, 3.4F, 0.7F, 3.4F, 24, 44, false);
        this.petCube.cube(matrices, -0.35F, -0.75F, -2.35F, 0.7F, 0.7F, 0.7F, 40, 44, false);
        matrices.pop();
        this.drawHead(matrices, catBrain, helper, rad);
        matrices.pop();
    }

    private void drawHead(MatrixStack matrices, CatBrain catBrain, Pose helper, float value) {
        float f = MathHelper.sin(helper.age * 0.1F) * BLISS_HEAD_SWAY * helper.bliss * (1.0F - helper.loaf);
        float rad = -catBrain.getHeadYaw(helper.tickDelta) * (float) (Math.PI / 180.0) + f + helper.loaf * 0.6F + helper.groom * 0.35F;
        float f2 = MathHelper.sin(helper.age * 0.9F) * 0.12F * helper.groom * (1.0F - helper.wipe());
        float rad2 = catBrain.getHeadPitch(helper.tickDelta) * (float) (Math.PI / 180.0)
            + f2
            + MathHelper.sin(helper.cycle * 2.0F) * 0.04F * helper.stride;
        float rad3 = helper.groom * helper.wipe() * 0.3F;
        float f3 = Math.max(helper.bliss * 0.65F, Math.max(helper.blink(), helper.loaf));
        float f4 = Math.max(helper.mouth, helper.groom * (1.0F - helper.wipe()) * 0.35F);
        matrices.push();
        matrices.translate(0.0F, (-9.0F - 3.0F * MathHelper.cos(value)) * 0.0625F, (-5.0F - 3.0F * MathHelper.sin(value)) * 0.0625F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rad));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad2));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rad3));
        this.petCube.cube(matrices, -2.75F, -2.25F, -3.3F, 5.5F, 4.5F, 4.5F, 0, 32, false);
        this.petCube.cube(matrices, -1.1F, 0.35F, -3.95F, 2.2F, 1.3F, 0.75F, 34, 32, false);
        this.petCube.cube(matrices, -0.45F, 0.25F, -4.05F, 0.9F, 0.45F, 0.25F, 44, 32, false);
        this.drawJaw(matrices, f4);
        this.drawEyes(matrices, helper, f3);
        this.drawWhiskers(matrices, helper);
        this.drawEar(matrices, helper, 1.0F);
        this.drawEar(matrices, helper, -1.0F);
        matrices.pop();
    }

    private void drawJaw(MatrixStack matrices, float f) {
        matrices.push();
        matrices.translate(0.0F, 0.103125F, -0.20625F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(f * 0.8F));
        this.petCube.cube(matrices, -0.8F, 0.0F, -0.7F, 1.6F, 0.5F, 0.7F, 48, 32, false);
        if (f > 0.25F) {
            this.petCube.cube(matrices, -0.45F, -0.12F, -0.85F, 0.9F, 0.25F, 1.0F, 56, 32, false);
        }

        matrices.pop();
    }

    private void drawEyes(MatrixStack matrices, Pose helper, float f) {
        float f2 = 0.2F + 0.75F * helper.dilate();

        for (int b = -1; b <= 1; b += 2) {
            float f3 = b * 1.3F;
            this.petCube.cube(matrices, f3 - 0.8F, -1.05F, -3.36F, 1.6F, 1.3F, 0.05F, 0, 44, b < 0);
            this.petCube.cube(matrices, f3 - f2 * 0.5F, -0.95F, -3.4F, f2, 1.1F, 0.03F, 6, 44, false);
            this.petCube.cube(matrices, f3 + 0.12F, -0.85F, -3.42F, 0.35F, 0.35F, 0.02F, 8, 44, false);
            this.petCube.cube(matrices, f3 - 0.4F, -0.1F, -3.42F, 0.15F, 0.15F, 0.02F, 8, 44, false);
            if (f > 0.02F) {
                this.petCube.cube(matrices, f3 - 0.85F, -1.1F, -3.47F, 1.7F, 1.4F * f, 0.05F, 10, 44, false);
            }
        }
    }

    private void drawWhiskers(MatrixStack matrices, Pose helper) {
        float f = MathHelper.sin(helper.age * 0.3F) * 0.02F * (1.0F + helper.bliss);

        for (int b = -1; b <= 1; b += 2) {
            for (int j = 0; j < 3; j++) {
                matrices.push();
                matrices.translate(b * 1.0F * 0.0625F, (0.85F + j * 0.3F) * 0.0625F, -0.2375F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(b * (0.25F + j * 0.2F) + f));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(b * (j - 1) * 0.12F));
                this.petCube.cube(matrices, b > 0 ? 0.0F : -2.8F, -0.025F, -0.025F, 2.8F, 0.05F, 0.05F, 52, 19, false);
                matrices.pop();
            }
        }
    }

    private void drawEar(MatrixStack matrices, Pose helper, float f) {
        float f2 = Math.max(0.0F, MathHelper.sin(helper.age * 0.043F + f * 1.7F) - 0.9F) * 10.0F;
        float f3 = f2 * MathHelper.sin(helper.age * 2.3F) * 0.4F;
        float rad = 0.1F + helper.puff * 0.55F + helper.crouch * 0.25F + helper.bliss * 0.15F + helper.latch * 0.3F;
        matrices.push();
        matrices.translate(f * 1.55F * 0.0625F, -0.140625F, -0.08125F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(f * (0.15F + helper.puff * 0.45F) + f3));
        this.petCube.triangle(matrices, 3.0F, 3.4F, 0.6F, 16, 44);
        matrices.pop();
    }

    private static void rotateAround(MatrixStack matrices, float f, float f2, Quaternionf quaternion) {
        matrices.translate(0.0F, f * 0.0625F, f2 * 0.0625F);
        matrices.multiply(quaternion);
        matrices.translate(0.0F, -f * 0.0625F, -f2 * 0.0625F);
    }

    @Environment(EnvType.CLIENT)
    private static final class Pose {
        final float age;
        final float tickDelta;
        final float stride;
        final float cycle;
        final float sit;
        final float loaf;
        final float stretch;
        final float arch;
        final float crouch;
        final float groom;
        final float bliss;
        final float mouth;
        final float wrap;
        final float puff;
        final float wiggle;
        final float tailWag;
        final float leap;
        final float latch;
        final float latchPitch;

        Pose(CatBrain catBrain, float age, float tickDelta) {
            this.age = age;
            this.tickDelta = tickDelta;
            this.leap = catBrain.getLeap(tickDelta);
            this.latch = catBrain.getLatch(tickDelta);
            this.latchPitch = catBrain.getLatchPitch(tickDelta);
            this.stride = catBrain.getLimbSwingAmount(tickDelta) * (1.0F - Math.max(this.leap, this.latch));
            this.cycle = catBrain.getLimbSwing(tickDelta) * 1.0F;
            this.sit = catBrain.getSit(tickDelta);
            this.loaf = catBrain.getLoaf(tickDelta);
            this.stretch = catBrain.getStretch(tickDelta);
            this.arch = catBrain.getArch(tickDelta);
            this.crouch = catBrain.getCrouch(tickDelta);
            this.groom = catBrain.getGroom(tickDelta);
            this.bliss = catBrain.getBliss(tickDelta);
            this.mouth = catBrain.getMouth(tickDelta);
            this.wrap = catBrain.getWrap(tickDelta);
            this.puff = catBrain.getPuff(tickDelta);
            this.wiggle = catBrain.getWiggle(tickDelta);
            this.tailWag = catBrain.getTailWag(tickDelta);
        }

        float lower() {
            return this.sit * 5.2F + this.loaf * 5.6F + this.crouch * 3.2F;
        }

        float pitch() {
            return this.stretch * 0.65F - this.sit * 0.8F + this.crouch * 0.12F - this.leap * 0.2F;
        }

        float dilate() {
            return Math.max(Math.max(this.puff, this.crouch), Math.max(this.leap, this.latch));
        }

        float wipe() {
            return Math.max(0.0F, MathHelper.sin(this.age * 0.12F));
        }

        float blink() {
            float f = this.age % 110.0F;
            float f2 = this.age % 260.0F;
            float f3 = f < 6.0F ? MathHelper.sin(f / 6.0F * (float) Math.PI) : 0.0F;
            float f4 = f2 < 30.0F ? MathHelper.sin(f2 / 30.0F * (float) Math.PI) * 0.85F : 0.0F;
            return Math.max(f3, f4);
        }
    }
}
