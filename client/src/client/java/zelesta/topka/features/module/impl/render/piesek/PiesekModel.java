package zelesta.topka.features.module.impl.render.piesek;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import zelesta.topka.features.module.impl.render.pet.PetCube;

@Environment(EnvType.CLIENT)
public class PiesekModel {
    private static final float PIXEL = 0.0625F;
    private static final float LIMB_SWING_SCALE = 1.0F;
    private static final float FLOAT_NEG_2_1 = -2.1F;
    private static final float FLOAT_NEG_0_8 = -0.8F;
    private static final float FLOAT_NEG_1_9 = -1.9F;
    private static final float FLOAT_NEG_1_57 = -1.57F;
    private static final float MIN_WAG_AMPLITUDE = 0.08F;
    private static final float WAG_AMPLITUDE_RANGE = 0.35F;
    private static final float TONGUE_MOUTH_OPEN = 0.3F;
    private static final float FLOAT_NEG_12_3 = -12.3F;
    private static final float FLOAT_NEG_16_5 = -16.5F;
    private static final float FLOAT_NEG_7_5 = -7.5F;
    private static final float BELLY_ROLL_ANGLE = 2.7915928F;
    private static final float GALLOP_MIN_SPEED = 0.36F;
    private static final float GALLOP_SPEED_RANGE = 0.14F;
    private static final Identifier TEXTURE = Identifier.of("client", "textures/pet/dachshund.png");
    private final PetCube petCube = new PetCube(64.0F, 64.0F);

    public void render(MatrixStack matrices, Immediate immediate, PiesekBrain piesekBrain, float age, float tickDelta, float x, int light) {
        this.petCube.begin(immediate.getBuffer(RenderLayers.entityTranslucent(TEXTURE, false)), light);
        Pose helper = new Pose(piesekBrain, age, tickDelta);
        matrices.push();
        if (x != 1.0F) {
            matrices.scale(x, x, x);
        }

        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(piesekBrain.getBodyYaw(tickDelta)));
        if (helper.latch > 0.01F) {
            rotateAround(matrices, -12.3F, -16.5F, RotationAxis.POSITIVE_X.rotation(-helper.latchPitch));
            rotateAround(matrices, -12.3F, -16.5F, RotationAxis.POSITIVE_Y.rotation(MathHelper.sin(age * 1.7F) * 0.3F * helper.latch));
        }

        rotateAround(matrices, -7.5F, 0.0F, RotationAxis.POSITIVE_Z.rotation(MathHelper.sin(age * 2.3F) * 0.38F * helper.shake));
        float f3 = -Math.abs(MathHelper.sin(helper.cycle)) * 0.5F * helper.stride * (1.0F - helper.gallop);
        float f4 = -Math.abs(MathHelper.sin(helper.cycle)) * 1.2F * helper.gallop;
        float f5 = helper.lay * 3.4F - helper.belly * 0.6F + helper.sit * 4.5F + helper.bow * 0.2F;
        matrices.translate(0.0F, (f5 + f3 + f4) * 0.0625F, 0.0F);
        if (helper.belly > 0.01F) {
            rotateAround(matrices, -7.5F, 0.0F, RotationAxis.POSITIVE_Z.rotation(helper.belly * BELLY_ROLL_ANGLE));
        }

        float rad = helper.bow * 0.36F - helper.sit * 0.45F - helper.leap * 0.3F + MathHelper.sin(helper.cycle) * 0.12F * helper.gallop;
        float f6 = helper.bow > helper.sit ? -7.5F : -4.5F;
        rotateAround(matrices, f6, 5.5F, RotationAxis.POSITIVE_X.rotation(rad));
        this.drawChest(matrices, piesekBrain, helper, rad);
        this.drawHindquarters(matrices, piesekBrain, helper);
        matrices.pop();
    }

    private void drawChest(MatrixStack matrices, PiesekBrain piesekBrain, Pose helper, float f) {
        float x = 1.0F + MathHelper.sin(helper.age * 0.12F) * 0.03F * (1.0F - helper.stride);
        matrices.push();
        matrices.translate(0.0F, -0.46875F, -0.375F);
        matrices.scale(x, x, 1.0F);
        matrices.translate(0.0F, 0.46875F, 0.375F);
        this.petCube.cube(matrices, -3.0F, -11.0F, -9.0F, 6.0F, 7.0F, 6.0F, 0, 0, false);
        matrices.pop();
        float f2 = helper.piesekState == PiesekBrain.PiesekState.DIG ? MathHelper.sin(helper.age * 0.55F) : 0.0F;
        float f3 = helper.belly > 0.05F ? MathHelper.sin(helper.age * 0.45F) * 0.6F : 0.0F;
        float f4 = -(helper.lay + helper.bow) * 1.1F;

        for (int b = -1; b <= 1; b += 2) {
            boolean flag = b > 0;
            float value = helper.cycle + MathHelper.lerp(helper.gallop, flag ? 0.0F : (float) Math.PI, flag ? 0.0F : 0.35F);
            float f5 = MathHelper.cos(value) * (0.85F + helper.gallop * 0.3F) * helper.stride;
            float f6 = Math.max(0.0F, MathHelper.sin(value)) * 1.3F * helper.stride;
            float f7 = flag ? f2 : -f2;
            float start = f5 + f7 * 0.9F;
            start = MathHelper.lerp(helper.rest(), start, -1.45F);
            start = MathHelper.lerp(helper.belly, start, -0.5F + (flag ? f3 : -f3));
            start = MathHelper.lerp(helper.bow, start, -1.56F + f7 * 0.9F);
            start = MathHelper.lerp(helper.sit, start, -f);
            start = MathHelper.lerp(helper.leap, start, -1.3F);
            start = MathHelper.lerp(helper.latch, start, -1.6F + MathHelper.sin(helper.age * 0.9F + b) * 0.35F);
            matrices.push();
            matrices.translate(b * 2.0F * 0.0625F, (-4.0F + f4 - f6) * 0.0625F, -0.40625F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-b * (helper.lay * 0.18F + helper.belly * 0.25F)));
            this.petCube.cube(matrices, -1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F, 34, 24, !flag);
            matrices.pop();
        }

        float barkKick = piesekBrain.getBarkKick(helper.tickDelta);
        float rad = 0.52F - barkKick * 0.25F + helper.sit * 0.2F + helper.rest() * 1.05F + helper.belly * 1.0F;
        matrices.push();
        matrices.translate(0.0F, -0.5625F, -0.46875F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad));
        this.petCube.cube(matrices, -2.0F, -5.0F, -2.0F, 4.0F, 5.0F, 4.0F, 22, 13, false);
        matrices.pop();
        this.drawHead(matrices, piesekBrain, helper, barkKick, rad);
    }

    private void drawHead(MatrixStack matrices, PiesekBrain piesekBrain, Pose helper, float f, float value) {
        float rad = -piesekBrain.getHeadYaw(helper.tickDelta) * (float) (Math.PI / 180.0);
        float f2 = helper.piesekState == PiesekBrain.PiesekState.SNIFF ? MathHelper.sin(helper.age * 1.2F) * 0.09F : 0.0F;
        float rad2 = piesekBrain.getHeadPitch(helper.tickDelta) * (float) (Math.PI / 180.0)
            - f * 0.45F
            + f2
            + MathHelper.sin(helper.cycle * 2.0F) * 0.05F * helper.stride
            - helper.sit * 0.15F;
        float earLoose = piesekBrain.getEarLoose(helper.tickDelta);
        float tongue = piesekBrain.getTongue(helper.tickDelta);
        float f3 = Math.max(piesekBrain.getMouthOpen(helper.tickDelta), tongue * 0.3F);
        float f4 = Math.max(helper.blink(), Math.max(helper.rest(), helper.belly * 0.5F));
        matrices.push();
        matrices.translate(0.0F, (-9.0F - 5.0F * MathHelper.cos(value)) * 0.0625F, (-7.5F - 5.0F * MathHelper.sin(value)) * 0.0625F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rad));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad2));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-helper.belly * 1.1F));
        this.petCube.cube(matrices, -2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 5.0F, 38, 13, false);
        this.petCube.cube(matrices, -1.5F, 0.0F, -6.0F, 3.0F, 2.0F, 3.0F, 0, 24, false);
        this.petCube.cube(matrices, -1.0F, 0.0F, -7.0F, 2.0F, 1.0F, 1.0F, 14, 24, false);
        if (f4 > 0.02F) {
            for (int b = -1; b <= 1; b += 2) {
                this.petCube.cube(matrices, b * 1.45F - 0.85F, -1.45F, -3.08F, 1.7F, 1.7F * f4, 0.1F, 40, 19, false);
            }
        }

        if (f3 > 0.02F) {
            matrices.push();
            matrices.translate(0.0F, 0.13125F, -0.1875F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(f3 * 0.7F));
            this.petCube.cube(matrices, -1.5F, 0.0F, -3.0F, 3.0F, 1.0F, 3.0F, 20, 24, false);
            if (tongue > 0.02F) {
                matrices.translate(0.0F, 0.04375F, -0.0375F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(tongue * (0.3F + MathHelper.sin(helper.age * 0.55F) * 0.12F)));
                matrices.scale(1.0F, 1.0F, tongue);
                this.petCube.cube(matrices, -1.0F, 0.0F, -3.0F, 2.0F, 1.0F, 3.0F, 54, 24, false);
            }

            matrices.pop();
        }

        this.drawEar(matrices, helper, earLoose, 1.0F);
        this.drawEar(matrices, helper, earLoose, -1.0F);
        matrices.pop();
    }

    private void drawEar(MatrixStack matrices, Pose helper, float f, float f2) {
        float f3 = Math.abs(MathHelper.sin(helper.cycle + f2)) * 0.35F * helper.stride
            + Math.abs(MathHelper.sin(helper.age * 2.3F + f2)) * 0.6F * helper.shake
            + Math.abs(MathHelper.sin(helper.age * 1.7F + f2)) * 0.4F * helper.latch;
        float f4 = MathHelper.sin(helper.age * 0.07F + f2 * 2.1F) * 0.05F;
        float rad = 0.12F + helper.stride * 0.45F + f * 0.25F + f3 + f4 + helper.leap * 0.6F;
        float f5 = 0.22F + f * 0.2F + f3 * 0.5F;
        matrices.push();
        matrices.translate(f2 * 2.7F * 0.0625F, -0.1125F, -0.03125F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rad));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-f2 * f5));
        this.petCube.cube(matrices, -0.5F, 0.0F, -1.5F, 1.0F, 5.0F, 3.0F, 46, 24, f2 < 0.0F);
        matrices.pop();
    }

    private void drawHindquarters(MatrixStack matrices, PiesekBrain piesekBrain, Pose helper) {
        matrices.push();
        matrices.translate(0.0F, -0.46875F, -0.1875F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(MathHelper.sin(helper.cycle) * 0.1F * helper.stride));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(MathHelper.sin(helper.cycle + 0.6F) * 0.18F * helper.gallop));
        matrices.translate(0.0F, 0.46875F, 0.1875F);
        this.petCube.cube(matrices, -2.5F, -10.5F, -3.0F, 5.0F, 6.0F, 6.0F, 24, 0, false);
        this.petCube.cube(matrices, -3.0F, -10.5F, 3.0F, 6.0F, 6.0F, 5.0F, 0, 13, false);
        float f = helper.belly > 0.05F ? MathHelper.sin(helper.age * 0.45F + 1.2F) * 0.6F : 0.0F;
        float f2 = -(helper.lay + helper.sit) * 1.5F;

        for (int b = -1; b <= 1; b += 2) {
            boolean flag = b > 0;
            float value = helper.cycle + MathHelper.lerp(helper.gallop, flag ? (float) Math.PI : 0.0F, 2.670354F + (flag ? 0.35F : 0.0F));
            float start = MathHelper.cos(value) * (0.85F + helper.gallop * 0.3F) * helper.stride;
            float f3 = Math.max(0.0F, MathHelper.sin(value)) * 1.3F * helper.stride;
            float f4 = MathHelper.sin(helper.age * 1.4F + b * 1.3F) * 0.55F;
            float start2 = MathHelper.lerp(helper.lay, start, 1.2F);
            start2 = MathHelper.lerp(helper.belly, start2, -0.3F + (flag ? f : -f));
            start2 = MathHelper.lerp(helper.sit, start2, -1.45F);
            start2 = MathHelper.lerp(helper.leap, start2, 1.1F);
            start2 = MathHelper.lerp(helper.latch, start2, helper.latchPitch * 0.6F + f4);
            matrices.push();
            matrices.translate(b * 2.2F * 0.0625F, (-4.0F + f2 - f3) * 0.0625F, 0.3125F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(start2));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-b * (helper.lay * 0.3F + helper.sit * 0.12F)));
            this.petCube.cube(matrices, -1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F, 34, 24, !flag);
            matrices.pop();
        }

        this.drawTail(matrices, piesekBrain, helper);
        matrices.pop();
    }

    private void drawTail(MatrixStack matrices, PiesekBrain piesekBrain, Pose helper) {
        float wagPhase = piesekBrain.getWagPhase(helper.tickDelta);
        float wagAmp = piesekBrain.getWagAmp(helper.tickDelta);
        float delta = MathHelper.clamp((wagAmp - MIN_WAG_AMPLITUDE) / 0.35F, 0.0F, 1.0F);
        float start = MathHelper.lerp(helper.lay, MathHelper.lerp(delta, -2.1F, -0.8F), -1.9F);
        start = MathHelper.lerp(Math.max(helper.belly, helper.leap), start, -1.57F);
        matrices.push();
        matrices.translate(0.0F, -0.59375F, 0.46875F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(start));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(MathHelper.sin(wagPhase) * wagAmp));
        this.petCube.cube(matrices, -1.0F, -7.0F, -1.0F, 2.0F, 7.0F, 2.0F, 0, 32, false);
        matrices.translate(0.0F, -0.4375F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(0.35F * (1.0F - helper.belly)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(MathHelper.sin(wagPhase - 0.7F) * wagAmp * 0.9F));
        this.petCube.cube(matrices, -1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F, 8, 32, false);
        matrices.pop();
    }

    private static void rotateAround(MatrixStack matrices, float f, float f2, Quaternionf quaternion) {
        matrices.translate(0.0F, f * 0.0625F, f2 * 0.0625F);
        matrices.multiply(quaternion);
        matrices.translate(0.0F, -f * 0.0625F, -f2 * 0.0625F);
    }

    @Environment(EnvType.CLIENT)
    private static final class Pose {
        final PiesekBrain.PiesekState piesekState;
        final float age;
        final float tickDelta;
        final float stride;
        final float cycle;
        final float gallop;
        final float lay;
        final float sit;
        final float belly;
        final float bow;
        final float shake;
        final float leap;
        final float latch;
        final float latchPitch;

        Pose(PiesekBrain piesekBrain, float age, float tickDelta) {
            this.piesekState = piesekBrain.getState();
            this.age = age;
            this.tickDelta = tickDelta;
            this.leap = piesekBrain.getLeap(tickDelta);
            this.latch = piesekBrain.getLatch(tickDelta);
            this.latchPitch = piesekBrain.getLatchPitch(tickDelta);
            float f = 1.0F - Math.max(this.leap, this.latch);
            this.stride = piesekBrain.getLimbSwingAmount(tickDelta) * f;
            this.cycle = piesekBrain.getLimbSwing(tickDelta) * 1.0F;
            float horizontalLength = (float)piesekBrain.getSmoothVel().horizontalLength();
            this.gallop = MathHelper.clamp((horizontalLength - 0.36F) / GALLOP_SPEED_RANGE, 0.0F, 1.0F) * this.stride;
            this.lay = piesekBrain.getLay(tickDelta);
            this.sit = piesekBrain.getSit(tickDelta);
            this.belly = piesekBrain.getBelly(tickDelta);
            this.bow = piesekBrain.getBow(tickDelta);
            this.shake = piesekBrain.getShake(tickDelta);
        }

        float rest() {
            return Math.max(0.0F, this.lay - this.belly);
        }

        float blink() {
            float f = this.age % 95.0F;
            return f < 5.0F ? MathHelper.sin(f / 5.0F * (float) Math.PI) : 0.0F;
        }
    }
}
