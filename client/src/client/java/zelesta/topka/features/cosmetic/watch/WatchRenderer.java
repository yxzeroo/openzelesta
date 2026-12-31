package zelesta.topka.features.cosmetic.watch;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoParser;
import zelesta.topka.features.cosmetic.model.GeoRenderer;
import zelesta.topka.features.cosmetic.skin.SkinAddon;
import zelesta.topka.other.theme.ThemeProvider;

@Environment(EnvType.CLIENT)
public final class WatchRenderer {
    public static final WatchRenderer INSTANCE = new WatchRenderer();
    private static final Identifier MODEL_TEXTURE = CosmeticResources.id("textures/cosmetic/watch/omnitrix.png");
    private static final Identifier GLOW_TEXTURE = CosmeticResources.id("textures/cosmetic/watch/omnitrix_glow.png");
    private static final Identifier WHITE_TEXTURE = CosmeticResources.id("textures/cosmetic/fx/white.png");
    private static final Identifier RING_TEXTURE = CosmeticResources.id("textures/cosmetic/fx/ring.png");
    private static final String MODEL_PATH = "cosmetic/watch/omnitrix.geo.json";
    private static final String DIAL = "dial";
    private static final int FULL_BRIGHT = 15728880;
    private static final float MODEL_UNIT = 0.0625F;
    private static final float RADIANS_PER_DEGREE = (float) (Math.PI / 180.0);
    private static final float FLOAT_NEG_0_45 = -0.45F;
    private static final float ARM_FLIP_DEGREES = 180.0F;
    private static final float FLOAT_NEG_0_375 = -0.375F;
    private static final float FLOAT_NEG_0_625 = -0.625F;
    private static final float[] ARM_POSITION_START = new float[]{-0.46F, -1.05F, -0.92F};
    private static final float[] ARM_POSITION_END = new float[]{-0.33F, -0.3F, -1.05F};
    private static final float[] ARM_DIRECTION_START = new float[]{-0.2F, -0.96F, 0.2F};
    private static final float[] ARM_DIRECTION_END = new float[]{-0.44F, -0.8F, 0.41F};
    private static final float[] ARM_UP_START = new float[]{0.62F, 0.1F, 0.78F};
    private static final float[] ARM_UP_END = new float[]{0.34F, 0.52F, 0.78F};
    private static final float DIAL_YAW_DEGREES = 90.0F;
    private static final float SHELL_TINT_BASE = 0.5F;
    private static final float SHELL_TINT_STRENGTH = 0.5F;
    private static final float GLOW_TINT_STRENGTH = 1.25F;
    private static final float PRESS_SHIFT_Z = 0.05F;
    private static final float PRESS_DROP_Y = 0.03F;
    private static final float SHOCKWAVE_START_SIZE = 0.05F;
    private static final float SHOCKWAVE_END_SIZE = 1.15F;
    private static final float SHOCKWAVE_ALPHA = 0.85F;
    private static final float SHOCKWAVE_FADE_POWER = 2.4F;
    private static final float SHOCKWAVE_ASPECT = 0.72F;
    private static final float HOLOGRAM_GROWTH = 2.6F;
    private static final float HOLOGRAM_DEPTH_SHIFT = 0.55F;
    private static final float HOLOGRAM_HEIGHT = 0.17F;
    private static final float HOLOGRAM_SCALE = 0.145F;
    private static final float HOLOGRAM_ALPHA = 0.78F;
    private static final float HOLOGRAM_SPIN_SPEED = 0.045F;
    private static final long HOLOGRAM_SPIN_PERIOD_MILLIS = 7999L;
    private static final float HOLOGRAM_SWAP_LIFT = 0.1F;
    private static final float HOLOGRAM_SWAP_SPIN_DEGREES = 150.0F;
    private static final float BEAM_BASE_HALF_WIDTH = 0.012F;
    private static final float BEAM_TOP_HALF_WIDTH = 0.055F;
    private static final float BEAM_ALPHA = 0.2F;
    private static final float BEAM_CORE_WIDTH_SCALE = 0.45F;
    private static final float BEAM_CORE_ALPHA = 0.38F;
    private static final float BEAM_COLOR_BOOST = 1.35F;
    private static final float EMPTY_MARKER_SCALE = 0.115F;
    private static final float EMPTY_MARKER_HEIGHT = 0.14F;
    private static final float EMPTY_MARKER_TILT_DEGREES = 22.0F;
    private static final float FLASH_DEPTH_OFFSET = 0.09F;
    private static final float FLASH_HALF_SIZE = 0.9F;
    private static final float FLASH_WHITENESS = 0.65F;
    private static final float MARKER_ARM_LENGTH = 1.15F;
    private static final float MARKER_ARM_THICKNESS = 0.14F;
    private final GeoRenderer geoRenderer = new GeoRenderer();
    private final Tint helper = new Tint();
    private final Tint beamTint = new Tint();
    private final Tint beamCoreTint = new Tint();
    private final Tint shockwaveTint = new Tint();
    private final Tint flashTint = new Tint();
    private final Matrix4f watchMatrix = new Matrix4f();
    private final Vector3f armDirection = new Vector3f();
    private final Vector3f armUp = new Vector3f();
    private final Vector3f armSide = new Vector3f();
    private final Vector3f hologramAnchor = new Vector3f();
    private final Vector3f armPosition = new Vector3f();
    private final Vector3f projectorOrigin = new Vector3f();
    private final Vector3f beamDirection = new Vector3f();
    private final Vector3f beamSide = new Vector3f();
    private final float[] beamVertices = new float[12];
    private final float[] beamCoreVertices = new float[12];
    private final float[] beamRgba = new float[]{1.0F, 1.0F, 1.0F, 1.0F};
    private final float[] beamCoreRgba = new float[]{1.0F, 1.0F, 1.0F, 1.0F};
    private GeoModel geoModel;
    private GeoBone geoBone;
    private boolean loadFailed;

    private WatchRenderer() {
    }

    public boolean render(AbstractClientPlayerEntity player, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light) {
        SkinWheel watchAnimator = SkinWheel.INSTANCE;
        watchAnimator.advance();
        float openAmount = watchAnimator.openAmount();
        if (openAmount <= 0.0F) {
            return false;
        } else {
            int visualColor = ThemeProvider.getVisualColor();
            this.orientArm(openAmount);
            float chargeProgress = watchAnimator.chargeProgress();
            float f = watchAnimator.pressProgress() - chargeProgress;
            this.armPosition
                .set(
                    lerp(ARM_POSITION_START[0], ARM_POSITION_END[0], openAmount),
                    lerp(ARM_POSITION_START[1], ARM_POSITION_END[1], openAmount) - f * PRESS_DROP_Y,
                    lerp(ARM_POSITION_START[2], ARM_POSITION_END[2], openAmount) + f * 0.05F
                );
            matrices.push();
            matrices.translate(this.armPosition.x, this.armPosition.y, this.armPosition.z);
            matrices.multiplyPositionMatrix(this.watchMatrix);
            renderArm(player, matrices, orderedRenderCommandQueue, light);
            this.submitWatch(watchAnimator, matrices, orderedRenderCommandQueue, visualColor, light);
            matrices.pop();
            this.updateProjectorPoints();
            this.submitProjector(matrices, orderedRenderCommandQueue, visualColor, openAmount * (1.0F - chargeProgress));
            this.submitHologram(watchAnimator, matrices, orderedRenderCommandQueue, visualColor, openAmount, chargeProgress);
            this.submitShockwave(matrices, orderedRenderCommandQueue, visualColor, chargeProgress);
            this.submitFlash(watchAnimator, matrices, orderedRenderCommandQueue, visualColor);
            return true;
        }
    }

    private void orientArm(float f) {
        this.armDirection
            .set(lerp(ARM_DIRECTION_START[0], ARM_DIRECTION_END[0], f), lerp(ARM_DIRECTION_START[1], ARM_DIRECTION_END[1], f), lerp(ARM_DIRECTION_START[2], ARM_DIRECTION_END[2], f))
            .normalize();
        this.armUp
            .set(lerp(ARM_UP_START[0], ARM_UP_END[0], f), lerp(ARM_UP_START[1], ARM_UP_END[1], f), lerp(ARM_UP_START[2], ARM_UP_END[2], f));
        float f2 = this.armDirection.dot(this.armUp);
        this.armUp.sub(this.armDirection.x * f2, this.armDirection.y * f2, this.armDirection.z * f2).normalize();
        this.armDirection.cross(this.armUp, this.armSide);
        this.watchMatrix
            .set(
                this.armSide.x,
                this.armSide.y,
                this.armSide.z,
                0.0F,
                this.armDirection.x,
                this.armDirection.y,
                this.armDirection.z,
                0.0F,
                this.armUp.x,
                this.armUp.y,
                this.armUp.z,
                0.0F,
                0.0F,
                0.0F,
                0.0F,
                1.0F
            );
    }

    private static void renderArm(AbstractClientPlayerEntity player, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        PlayerEntityRenderer<AbstractClientPlayerEntity> playerRenderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        if (playerRenderer != null) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(ARM_FLIP_DEGREES));
            matrices.translate(-0.375F, -0.625F, 0.0F);
            playerRenderer.renderLeftArm(matrices, queue, light, player.getSkin().body().texturePath(), player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
            matrices.pop();
        }
    }

    private void submitWatch(SkinWheel watchAnimator, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, int i2) {
        GeoModel watchModel = this.watchModel();
        if (watchModel != null) {
            tint(this.beamRgba, i, 0.5F, 0.5F);
            tint(this.beamCoreRgba, i, 0.0F, GLOW_TINT_STRENGTH);
            float dialAngle = watchAnimator.dialAngle();
            float pressProgress = watchAnimator.pressProgress();
            float[] beamRgba = this.beamRgba.clone();
            float[] beamCoreRgba = this.beamCoreRgba.clone();
            matrices.push();
            matrices.translate(0.0F, 0.15F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(DIAL_YAW_DEGREES));
            matrices.translate(0.375F, -0.953125F, 0.0F);
            orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.entityTranslucent(MODEL_TEXTURE), (entry, vertexConsumer) -> {
                this.poseDial(dialAngle, pressProgress);
                this.geoRenderer.render(watchModel, entry, vertexConsumer, i2, beamRgba[0], beamRgba[1], beamRgba[2], beamRgba[3]);
            });
            matrices.push();
            matrices.translate(-0.0625F, 0.0F, 0.0F);
            orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(GLOW_TEXTURE), (entry2, vertexConsumer2) -> {
                this.poseDial(dialAngle, pressProgress);
                this.geoRenderer.render(watchModel, entry2, vertexConsumer2, 15728880, beamCoreRgba[0], beamCoreRgba[1], beamCoreRgba[2], beamCoreRgba[3]);
            });
            matrices.pop();
            matrices.pop();
        }
    }

    private GeoModel watchModel() {
        if (this.geoModel == null && !this.loadFailed) {
            try {
                this.geoModel = GeoParser.parse(CosmeticResources.read(MODEL_PATH));
                this.geoBone = this.geoModel.bone(DIAL);
            } catch (RuntimeException exception) {
                this.loadFailed = true;
                CosmeticResources.LOGGER.warn("Failed to load watch model", exception);
            }
        }

        return this.geoModel;
    }

    private void poseDial(float f, float f2) {
        if (this.geoBone != null) {
            this.geoBone.rotX = -f * (float) (Math.PI / 180.0);
            this.geoBone.offsetX = f2 * -0.45F;
        }
    }

    private static void tint(float[] floats, int i, float f, float f2) {
        floats[0] = Math.min(f + redOf(i) * f2, 1.0F);
        floats[1] = Math.min(f + greenOf(i) * f2, 1.0F);
        floats[2] = Math.min(f + blueOf(i) * f2, 1.0F);
    }

    private void updateProjectorPoints() {
        this.hologramAnchor.set(0.0F, 0.15F, 0.40625F);
        this.watchMatrix.transformPosition(this.hologramAnchor);
        this.hologramAnchor.y += HOLOGRAM_HEIGHT;
        this.hologramAnchor.add(this.armPosition);
        this.projectorOrigin.set(0.0F, 0.15F, 0.26875F);
        this.watchMatrix.transformPosition(this.projectorOrigin);
        this.projectorOrigin.add(this.armPosition);
    }

    private void submitProjector(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f) {
        this.hologramAnchor.sub(this.projectorOrigin, this.beamDirection);
        this.beamDirection.cross(this.projectorOrigin, this.beamSide);
        if (!(this.beamSide.lengthSquared() <= 0.0F)) {
            this.beamSide.normalize();
            float f2 = Math.min(redOf(i) * BEAM_COLOR_BOOST, 1.0F);
            float f3 = Math.min(greenOf(i) * BEAM_COLOR_BOOST, 1.0F);
            float f4 = Math.min(blueOf(i) * BEAM_COLOR_BOOST, 1.0F);
            this.beamTint.override(f2, f3, f4, 0.2F * f, 15728880);
            this.buildBeamQuad(this.beamVertices, BEAM_BASE_HALF_WIDTH, 0.055F);
            orderedRenderCommandQueue.submitCustom(
                matrices,
                RenderLayers.entityTranslucentEmissive(WHITE_TEXTURE),
                (entry, vertexConsumer) -> emitDoubleSidedQuad(entry, vertexConsumer, this.beamTint, this.beamVertices, 0.0F, 0.0F, 1.0F)
            );
            this.beamCoreTint.override(f2, f3, f4, BEAM_CORE_ALPHA * f, 15728880);
            this.buildBeamQuad(this.beamCoreVertices, 0.0053999997F, 0.02475F);
            orderedRenderCommandQueue.submitCustom(
                matrices,
                RenderLayers.entityTranslucentEmissive(WHITE_TEXTURE),
                (entry2, vertexConsumer2) -> emitDoubleSidedQuad(entry2, vertexConsumer2, this.beamCoreTint, this.beamCoreVertices, 0.0F, 0.0F, 1.0F)
            );
        }
    }

    private void buildBeamQuad(float[] floats, float f, float f2) {
        floats[0] = this.projectorOrigin.x - this.beamSide.x * f;
        floats[1] = this.projectorOrigin.y - this.beamSide.y * f;
        floats[2] = this.projectorOrigin.z - this.beamSide.z * f;
        floats[3] = this.projectorOrigin.x + this.beamSide.x * f;
        floats[4] = this.projectorOrigin.y + this.beamSide.y * f;
        floats[5] = this.projectorOrigin.z + this.beamSide.z * f;
        floats[6] = this.hologramAnchor.x + this.beamSide.x * f2;
        floats[7] = this.hologramAnchor.y + this.beamSide.y * f2;
        floats[8] = this.hologramAnchor.z + this.beamSide.z * f2;
        floats[9] = this.hologramAnchor.x - this.beamSide.x * f2;
        floats[10] = this.hologramAnchor.y - this.beamSide.y * f2;
        floats[11] = this.hologramAnchor.z - this.beamSide.z * f2;
    }

    private void submitShockwave(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f) {
        if (!(f <= 0.0F) && !(f >= 1.0F)) {
            float f2 = lerp(0.05F, 1.15F, f);
            float f3 = SHOCKWAVE_ALPHA * (float)Math.pow(1.0F - f, SHOCKWAVE_FADE_POWER);
            this.shockwaveTint
                .override(
                    Math.min(redOf(i) * GLOW_TINT_STRENGTH, 1.0F),
                    Math.min(greenOf(i) * GLOW_TINT_STRENGTH, 1.0F),
                    Math.min(blueOf(i) * GLOW_TINT_STRENGTH, 1.0F),
                    f3,
                    15728880
                );
            matrices.push();
            matrices.translate(this.projectorOrigin.x, this.projectorOrigin.y, this.projectorOrigin.z);
            orderedRenderCommandQueue.submitCustom(
                matrices,
                RenderLayers.entityTranslucentEmissive(RING_TEXTURE),
                (matrix, vertexConsumer) -> emitTexturedSquare(matrix, vertexConsumer, this.shockwaveTint, f2, f2 * SHOCKWAVE_ASPECT)
            );
            matrices.pop();
        }
    }

    private void submitHologram(SkinWheel watchAnimator, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float f2) {
        float swapProgress = watchAnimator.swapProgress();
        float f3 = Math.min(0.78F * f * swapProgress * swapProgress * (1.0F - f2), 1.0F);
        if (!(f3 <= 0.0F)) {
            float deg = (float)(Util.getMeasuringTimeMs() % HOLOGRAM_SPIN_PERIOD_MILLIS) * HOLOGRAM_SPIN_SPEED + (1.0F - swapProgress) * HOLOGRAM_SWAP_SPIN_DEGREES * watchAnimator.spinDirection();
            matrices.push();
            matrices.translate(this.hologramAnchor.x, this.hologramAnchor.y, this.hologramAnchor.z);
            matrices.translate(0.0F, (1.0F - swapProgress) * 0.1F, f2 * HOLOGRAM_DEPTH_SHIFT);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg));
            SkinAddon selectedSkin = watchAnimator.selectedSkin();
            if (selectedSkin == null) {
                this.submitEmptyMarker(matrices, orderedRenderCommandQueue, i, f3);
            } else {
                GeoModel model = selectedSkin.model();
                if (model != null) {
                    float x = HOLOGRAM_SCALE * (1.0F + f2 * HOLOGRAM_GROWTH);
                    matrices.scale(x, x, x);
                    orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(selectedSkin.texture), (entry, vertexConsumer) -> {
                        model.resetToBasePose();
                        this.geoRenderer.render(model, entry, vertexConsumer, 15728880, 1.0F, 1.0F, 1.0F, f3);
                    });
                }
            }

            matrices.pop();
        }
    }

    private void submitEmptyMarker(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f) {
        this.helper.configure(i, f, 15728880);
        matrices.push();
        matrices.translate(0.0F, 0.14F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(EMPTY_MARKER_TILT_DEGREES));
        matrices.scale(EMPTY_MARKER_SCALE, EMPTY_MARKER_SCALE, EMPTY_MARKER_SCALE);
        orderedRenderCommandQueue.submitCustom(
            matrices, RenderLayers.entityTranslucentEmissive(WHITE_TEXTURE), (entry, vertexConsumer) -> emitEmptyMarker(entry, vertexConsumer, this.helper)
        );
        matrices.pop();
    }

    private void submitFlash(SkinWheel watchAnimator, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i) {
        float flashAmount = watchAnimator.flashAmount();
        if (!(flashAmount <= 0.0F)) {
            this.flashTint
                .override(
                    MathHelper.lerp(0.65F, redOf(i), 1.0F),
                    MathHelper.lerp(0.65F, greenOf(i), 1.0F),
                    MathHelper.lerp(0.65F, blueOf(i), 1.0F),
                    flashAmount,
                    15728880
                );
            matrices.push();
            matrices.translate(0.0F, 0.0F, -0.09F);
            orderedRenderCommandQueue.submitCustom(
                matrices,
                RenderLayers.entityTranslucentEmissive(WHITE_TEXTURE),
                (matrix, vertexConsumer) -> emitQuad(
                    matrix,
                    vertexConsumer,
                    this.flashTint,
                    -0.9F,
                    -0.9F,
                    0.0F,
                    0.9F,
                    -0.9F,
                    0.0F,
                    0.9F,
                    0.9F,
                    0.0F,
                    -0.9F,
                    0.9F,
                    0.0F,
                    0.0F,
                    0.0F,
                    1.0F
                )
            );
            matrices.pop();
        }
    }

    private static void emitEmptyMarker(Entry entry, VertexConsumer vertexConsumer, Tint helper) {
        helper.select(2);

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 4; j++) {
                float f = (j & 1) == 0 ? -1.15F : 1.15F;
                float f2 = (j & 2) == 0 ? -1.15F : 1.15F;
                float f3 = i == 0 ? 0.0F : f;
                float f4 = i == 1 ? 0.0F : (i == 0 ? f : f2);
                float f5 = i == 2 ? 0.0F : f2;
                float f6 = i == 0 ? 1.15F : 0.14F;
                float f7 = i == 1 ? 1.15F : 0.14F;
                float f8 = i == 2 ? 1.15F : 0.14F;
                emitBox(entry, vertexConsumer, helper, f3 * MODEL_UNIT, f4 * MODEL_UNIT, f5 * MODEL_UNIT, f6 * MODEL_UNIT, f7 * MODEL_UNIT, f8 * MODEL_UNIT);
            }
        }
    }

    private static void emitBox(
        Entry matrix, VertexConsumer vertexConsumer, Tint helper, float f, float f2, float f3, float f4, float f5, float f6
    ) {
        float f7 = f - f4;
        float f8 = f + f4;
        float f9 = f2 - f5;
        float f10 = f2 + f5;
        float f11 = f3 - f6;
        float f12 = f3 + f6;
        emitQuad(matrix, vertexConsumer, helper, f7, f9, f12, f8, f9, f12, f8, f10, f12, f7, f10, f12, 0.0F, 0.0F, 1.0F);
        emitQuad(matrix, vertexConsumer, helper, f8, f9, f11, f7, f9, f11, f7, f10, f11, f8, f10, f11, 0.0F, 0.0F, -1.0F);
        emitQuad(matrix, vertexConsumer, helper, f8, f9, f12, f8, f9, f11, f8, f10, f11, f8, f10, f12, 1.0F, 0.0F, 0.0F);
        emitQuad(matrix, vertexConsumer, helper, f7, f9, f11, f7, f9, f12, f7, f10, f12, f7, f10, f11, -1.0F, 0.0F, 0.0F);
        emitQuad(matrix, vertexConsumer, helper, f7, f10, f12, f8, f10, f12, f8, f10, f11, f7, f10, f11, 0.0F, 1.0F, 0.0F);
        emitQuad(matrix, vertexConsumer, helper, f7, f9, f11, f8, f9, f11, f8, f9, f12, f7, f9, f12, 0.0F, -1.0F, 0.0F);
    }

    private static void emitDoubleSidedQuad(
        Entry matrix, VertexConsumer vertexConsumer, Tint helper, float[] floats, float f, float f2, float f3
    ) {
        emitQuad(
            matrix,
            vertexConsumer,
            helper,
            floats[0],
            floats[1],
            floats[2],
            floats[3],
            floats[4],
            floats[5],
            floats[6],
            floats[7],
            floats[8],
            floats[9],
            floats[10],
            floats[11],
            f,
            f2,
            f3
        );
        emitQuad(
            matrix,
            vertexConsumer,
            helper,
            floats[9],
            floats[10],
            floats[11],
            floats[6],
            floats[7],
            floats[8],
            floats[3],
            floats[4],
            floats[5],
            floats[0],
            floats[1],
            floats[2],
            -f,
            -f2,
            -f3
        );
    }

    private static void emitQuad(
        Entry matrix,
        VertexConsumer vertexConsumer,
        Tint helper,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        float f12,
        float f13,
        float f14,
        float f15
    ) {
        emitVertex(matrix, vertexConsumer, helper, f, f2, f3, 0.5F, 0.5F, f13, f14, f15);
        emitVertex(matrix, vertexConsumer, helper, f4, f5, f6, 0.5F, 0.5F, f13, f14, f15);
        emitVertex(matrix, vertexConsumer, helper, f7, f8, f9, 0.5F, 0.5F, f13, f14, f15);
        emitVertex(matrix, vertexConsumer, helper, f10, f11, f12, 0.5F, 0.5F, f13, f14, f15);
    }

    private static void emitTexturedSquare(Entry matrix, VertexConsumer vertexConsumer, Tint helper, float f, float f2) {
        emitVertex(matrix, vertexConsumer, helper, -f, -f2, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F);
        emitVertex(matrix, vertexConsumer, helper, f, -f2, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 1.0F);
        emitVertex(matrix, vertexConsumer, helper, f, f2, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F);
        emitVertex(matrix, vertexConsumer, helper, -f, f2, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    }

    private static void emitVertex(
        Entry matrix,
        VertexConsumer vertexConsumer,
        Tint helper,
        float x,
        float y,
        float z,
        float u,
        float v,
        float x2,
        float y2,
        float z2
    ) {
        vertexConsumer.vertex(matrix, x, y, z)
            .color(helper.red(), helper.green(), helper.blue(), helper.alpha())
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(helper.light())
            .normal(matrix, x2, y2, z2);
    }

    private static float redOf(int i) {
        return (i >> 16 & 0xFF) / 255.0F;
    }

    private static float greenOf(int i) {
        return (i >> 8 & 0xFF) / 255.0F;
    }

    private static float blueOf(int i) {
        return (i & 0xFF) / 255.0F;
    }

    private static float lerp(float f, float f2, float f3) {
        return f + (f2 - f) * f3;
    }

    @Environment(EnvType.CLIENT)
    private static final class Tint {
        static final int SHELL = 0;
        static final int RIM = 1;
        static final int GLOW = 2;
        private static final float SHELL_BASE = 0.055F;
        private static final float SHELL_STRENGTH = 0.13F;
        private static final float RIM_BASE = 0.1F;
        private static final float RIM_STRENGTH = 0.62F;
        private static final float GLOW_BASE = 0.28F;
        private static final float GLOW_STRENGTH = 1.0F;
        private final float[][] phaseColors = new float[3][4];
        private final int[] phaseLights = new int[3];
        private final float[] mixedColor = new float[4];
        private float[] color = this.phaseColors[0];
        private int light;

        void configure(int i, float f, int light) {
            setClamped(
                this.phaseColors[0],
                0.055F + WatchRenderer.redOf(i) * 0.13F,
                0.055F + WatchRenderer.greenOf(i) * 0.13F,
                0.055F + WatchRenderer.blueOf(i) * 0.13F,
                f
            );
            setClamped(
                this.phaseColors[1],
                0.1F + WatchRenderer.redOf(i) * 0.62F,
                0.1F + WatchRenderer.greenOf(i) * 0.62F,
                0.1F + WatchRenderer.blueOf(i) * 0.62F,
                f
            );
            setClamped(
                this.phaseColors[2],
                0.28F + WatchRenderer.redOf(i) * 1.0F,
                0.28F + WatchRenderer.greenOf(i) * 1.0F,
                0.28F + WatchRenderer.blueOf(i) * 1.0F,
                f
            );
            this.phaseLights[0] = light;
            this.phaseLights[1] = light;
            this.phaseLights[2] = 15728880;
            this.color = this.phaseColors[0];
            this.light = light;
        }

        void select(int i) {
            this.color = this.phaseColors[i];
            this.light = this.phaseLights[i];
        }

        void override(float f, float f2, float f3, float f4, int light) {
            setClamped(this.mixedColor, f, f2, f3, f4);
            this.color = this.mixedColor;
            this.light = light;
        }

        float red() {
            return this.color[0];
        }

        float green() {
            return this.color[1];
        }

        float blue() {
            return this.color[2];
        }

        float alpha() {
            return this.color[3];
        }

        int light() {
            return this.light;
        }

        private static void setClamped(float[] floats, float f, float f2, float f3, float f4) {
            floats[0] = Math.min(f, 1.0F);
            floats[1] = Math.min(f2, 1.0F);
            floats[2] = Math.min(f3, 1.0F);
            floats[3] = f4;
        }
    }
}
