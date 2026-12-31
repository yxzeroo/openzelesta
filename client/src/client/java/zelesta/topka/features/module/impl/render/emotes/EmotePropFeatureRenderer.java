package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.LoadedEntityModels;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class EmotePropFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final Identifier DARK_OAK_LOG_TEXTURE = Identifier.ofVanilla("textures/block/dark_oak_log.png");
    private static final Identifier HAY_TEXTURE = Identifier.ofVanilla("textures/block/hay_block_side.png");
    private static final Identifier PURPLE_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/purple_wool.png");
    private static final Identifier AMETHYST_TEXTURE = Identifier.ofVanilla("textures/block/amethyst_block.png");
    private static final Identifier PINK_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/pink_wool.png");
    private static final Identifier HORSE_TEXTURE = Identifier.ofVanilla("textures/entity/horse/horse_white.png");
    private static final Identifier POLAR_BEAR_TEXTURE = Identifier.ofVanilla("textures/entity/bear/polarbear.png");
    private static final Identifier PIG_TEXTURE = Identifier.ofVanilla("textures/entity/pig/temperate_pig.png");
    private static final Identifier TNT_SIDE_TEXTURE = Identifier.ofVanilla("textures/block/tnt_side.png");
    private static final Identifier TNT_TOP_TEXTURE = Identifier.ofVanilla("textures/block/tnt_top.png");
    private static final Identifier TNT_BOTTOM_TEXTURE = Identifier.ofVanilla("textures/block/tnt_bottom.png");
    private static final Identifier WHITE_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/white_wool.png");
    private static final Identifier MAGENTA_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/magenta_wool.png");
    private static final Identifier CARPET_TRIM_TEXTURE = Identifier.ofVanilla("textures/block/gold_block.png");
    private static final Identifier YELLOW_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/yellow_wool.png");
    private static final Identifier SPRUCE_PLANKS_TEXTURE = Identifier.ofVanilla("textures/block/spruce_planks.png");
    private static final Identifier BLACK_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/black_wool.png");
    private static final Identifier IRON_BLOCK_TEXTURE = Identifier.ofVanilla("textures/block/iron_block.png");
    private static final Identifier ORANGE_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/orange_wool.png");
    private static final Identifier GREEN_WOOL_TEXTURE = Identifier.ofVanilla("textures/block/green_wool.png");
    private static final Identifier CASH_TEXTURE = Identifier.of("client", "textures/particles/cash.png");
    private static final Identifier ACACIA_PLANKS_TEXTURE = Identifier.ofVanilla("textures/block/acacia_planks.png");
    private static final Identifier NETHERITE_TEXTURE = Identifier.ofVanilla("textures/block/netherite_block.png");
    private static final Identifier BLACK_CONCRETE_TEXTURE = Identifier.ofVanilla("textures/block/black_concrete.png");
    private static final Identifier TINTED_GLASS_TEXTURE = Identifier.ofVanilla("textures/block/tinted_glass.png");
    private static final Identifier GOLD_BLOCK_TEXTURE = Identifier.ofVanilla("textures/block/gold_block.png");
    private static final Identifier SEA_LANTERN_TEXTURE = Identifier.ofVanilla("textures/block/sea_lantern.png");
    private static final Identifier REDSTONE_BLOCK_TEXTURE = Identifier.ofVanilla("textures/block/redstone_block.png");
    private static final float TNT_HALF_SIZE = 5.0F;
    private static final int CARPET_SEGMENTS = 8;
    private static final float CARPET_HALF_WIDTH = 8.0F;
    private static final float CARPET_HALF_LENGTH = 12.0F;
    private static final float CARPET_THICKNESS = 0.7F;
    private static final float FLOAT_NEG_0_55 = -0.55F;
    private static final float PIXEL = 0.0625F;
    private static final int INT_NEG_1 = -1;
    private static final int ORB_GLOW_COLOR = 1889947135;
    private static final float HORSE_HEAD_SCALE = 0.55F;
    private static final float HORSE_HEAD_PITCH = (float) (Math.PI / 6);
    private static final float FLOAT_NEG_0_7 = -0.7F;
    private static final float HORSE_STICK_HALF_LENGTH = 12.4F;
    private static final float BROOM_BRUSH_END_Z = 24.0F;
    private static final float[] CORNER_U = new float[]{0.0F, 1.0F, 1.0F, 0.0F};
    private static final float[] CORNER_V = new float[]{0.0F, 0.0F, 1.0F, 1.0F};
    private static final int[][] BOX_FACES = new int[][]{{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};
    private static final float[][] FACE_NORMALS = new float[][]{
        {-1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F}, {0.0F, -1.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, 0.0F, -1.0F}, {0.0F, 0.0F, 1.0F}
    };
    private static LoadedEntityModels loadedEntityModels;
    private static ModelPart horseHead;
    private static ModelPart bear;
    private static ModelPart bearHead;
    private static ModelPart bearRightHindLeg;
    private static ModelPart bearLeftHindLeg;
    private static ModelPart bearRightFrontLeg;
    private static ModelPart bearLeftFrontLeg;
    private static ModelPart pig;
    private static ModelPart pigHead;
    private static ModelPart pigRightHindLeg;
    private static ModelPart pigLeftHindLeg;
    private static ModelPart pigRightFrontLeg;
    private static ModelPart pigLeftFrontLeg;

    private EmotePropFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, livingEntityRenderer, registrationHelper, context) -> {
            if (livingEntityRenderer instanceof PlayerEntityRenderer playerEntityRenderer) {
                registrationHelper.register(new EmotePropFeatureRenderer(playerEntityRenderer));
            }
        });
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (state instanceof EmoteState emoteState && emoteState.getStampedEmote() != null) {
            EmoteProp prop = emoteState.getStampedEmote().getProp();
            if (prop != EmoteProp.NONE) {
                float stampedTime = emoteState.getStampedTime();
                float stampedWeight = emoteState.getStampedWeight();
                matrices.push();
                this.getContextModel().getRootPart().applyTransform(matrices);
                switch (prop) {
                    case BROOM:
                        renderBroom(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case HOBBY_HORSE:
                        renderHobbyHorse(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case BEAR:
                        renderBear(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case TNT:
                        renderTnt(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case CARPET:
                        renderCarpet(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case GUITAR:
                        renderGuitar(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case PIG:
                        renderPig(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case CASH:
                        renderCash(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case AK47:
                        renderRifle(matrices, queue, light, stampedTime, stampedWeight);
                        break;
                    case MAYBACH:
                        renderMaybach(matrices, queue, light, stampedTime, stampedWeight);
                    case NONE:
                }

                matrices.pop();
            }
        }
    }

    private static void renderCash(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        RenderLayer renderLayer = RenderLayers.entityCutoutNoCull(CASH_TEXTURE);
        int i2 = 15728880;
        float f2 = MathHelper.sin(f * 9.5F);
        matrices.push();
        matrices.scale(x, x, x);

        for (int b = -1; b <= 1; b += 2) {
            matrices.push();
            matrices.translate(b * 5.2F * 0.0625F, 0.45F, -0.53125F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(b * 0.45F + f2 * 0.25F));

            for (int j = -2; j <= 2; j++) {
                matrices.push();
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(j * 0.24F));
                cuboid(orderedRenderCommandQueue, matrices, renderLayer, -2.6F, -1.2F, -0.15F, 2.6F, 1.2F, 0.15F, -1, Math.max(i, i2 / 2));
                matrices.pop();
            }

            matrices.pop();
        }

        matrices.pop();
    }

    private static void renderRifle(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        float f2 = Math.max(0.0F, MathHelper.sin(f * 32.0F));
        float rad = MathHelper.sin(f * 2.6F) * 0.35F;
        RenderLayer renderLayer = RenderLayers.entityCutoutNoCull(ACACIA_PLANKS_TEXTURE);
        RenderLayer entityCutoutNoCull = RenderLayers.entityCutoutNoCull(NETHERITE_TEXTURE);
        matrices.push();
        matrices.scale(x, x, x);
        matrices.translate(-0.325F, 0.3875F, (-7.0F + f2 * 1.4F) * 0.0625F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rad));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(f2 * 0.08F));
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, -0.9F, -1.4F, -6.5F, 0.9F, 1.0F, 3.0F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, -0.45F, -0.55F, -15.0F, 0.45F, 0.35F, -6.5F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -0.65F, -0.25F, -11.0F, 0.65F, 0.75F, -6.5F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -0.7F, -1.3F, 3.0F, 0.7F, 0.8F, 9.5F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -0.55F, 0.8F, -0.8F, 0.55F, 3.8F, 1.2F, -1, i);
        matrices.push();
        matrices.translate(0.0F, 0.075F, -0.28125F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(-0.32F));
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, -0.55F, 0.0F, -1.2F, 0.55F, 5.2F, 1.1F, -1, i);
        matrices.pop();
        if (f2 > 0.6F) {
            int i2 = 15728880;
            cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityTranslucent(GOLD_BLOCK_TEXTURE), -1.6F, -1.6F, -18.5F, 1.6F, 1.2F, -14.8F, -855659998, i2);
        }

        matrices.pop();
    }

    private static void renderMaybach(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        float f2 = Math.abs(MathHelper.sin(f * 6.0F)) * 1.1F;
        int i2 = 15728880;
        RenderLayer renderLayer = RenderLayers.entityCutoutNoCull(BLACK_CONCRETE_TEXTURE);
        RenderLayer entityTranslucent = RenderLayers.entityTranslucent(TINTED_GLASS_TEXTURE);
        RenderLayer entityCutoutNoCull = RenderLayers.entityCutoutNoCull(GOLD_BLOCK_TEXTURE);
        matrices.push();
        matrices.scale(x, x, x);
        matrices.translate(0.0F, (19.0F - f2 * 0.5F) * 0.0625F, 0.0F);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -11.5F, -3.5F, -22.0F, 11.5F, 3.2F, 22.0F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, -11.7F, -0.8F, -22.2F, 11.7F, 0.0F, 22.2F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, entityTranslucent, -9.8F, -8.5F, -9.0F, 9.8F, -3.5F, 12.0F, -1191182337, i);
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, -5.5F, -2.0F, -22.5F, 5.5F, 2.2F, -21.8F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(SEA_LANTERN_TEXTURE), -10.5F, -2.2F, -22.6F, -6.5F, -0.5F, -21.8F, -1, i2);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(SEA_LANTERN_TEXTURE), 6.5F, -2.2F, -22.6F, 10.5F, -0.5F, -21.8F, -1, i2);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(REDSTONE_BLOCK_TEXTURE), -10.5F, -2.2F, 21.8F, -6.0F, -0.6F, 22.5F, -1, i2);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(REDSTONE_BLOCK_TEXTURE), 6.0F, -2.2F, 21.8F, 10.5F, -0.6F, 22.5F, -1, i2);

        for (int b = -1; b <= 1; b += 2) {
            for (int b2 = -1; b2 <= 1; b2 += 2) {
                float f3 = b * 11.4F;
                float f4 = b2 * 13.5F;
                cuboid(orderedRenderCommandQueue, matrices, renderLayer, f3 - 1.4F, 0.5F, f4 - 3.6F, f3 + 1.4F, 6.2F, f4 + 3.6F, -1, i);
                cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, f3 - 1.6F, 1.9F, f4 - 2.1F, f3 + 1.6F, 4.8F, f4 + 2.1F, -1, i);
            }
        }

        matrices.pop();
    }

    private static void renderBroom(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        float f2 = -22.0F;
        matrices.push();
        matrices.translate(0.0F, 0.71875F, 0.0F);
        matrices.scale(x, x, x);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(DARK_OAK_LOG_TEXTURE), -0.8F, -0.8F, f2, 0.8F, 0.8F, 13.0F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(PURPLE_WOOL_TEXTURE), -1.6F, -1.6F, 11.0F, 1.6F, 1.6F, 13.5F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(HAY_TEXTURE), -2.6F, -2.6F, 13.5F, 2.6F, 2.6F, BROOM_BRUSH_END_Z, -1, i);
        matrices.translate(0.0F, 0.0F, (f2 - 1.2F) * 0.0625F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(f * 3.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(f * 2.0F));
        int i2 = 15728880;
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(AMETHYST_TEXTURE), -1.2F, -1.2F, -1.2F, 1.2F, 1.2F, 1.2F, -1, i2);
        float f3 = 2.2F + MathHelper.sin(f * 6.0F) * 0.4F;
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityTranslucent(AMETHYST_TEXTURE), -f3, -f3, -f3, f3, f3, f3, ORB_GLOW_COLOR, i2);
        matrices.pop();
    }

    private static void renderHobbyHorse(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, float f, float x) {
        ensureModels();
        matrices.push();
        matrices.scale(x, x, x);
        matrices.push();
        matrices.translate(0.0F, 0.8125F, -0.15625F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(-0.7F));
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(DARK_OAK_LOG_TEXTURE), -0.7F, -0.7F, -12.4F, 0.7F, 0.7F, HORSE_STICK_HALF_LENGTH, -1, light);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(PINK_WOOL_TEXTURE), -1.2F, -1.2F, -12.4F, 1.2F, 1.2F, -10.599999F, -1, light);
        matrices.pop();
        matrices.translate(0.0F, 0.125F, -0.75F);
        matrices.scale(0.55F, 0.55F, 0.55F);
        horseHead.pitch = (float) (Math.PI / 6) + EmotesAnimator.horseNod(f);
        orderedRenderCommandQueue.submitModelPart(horseHead, matrices, RenderLayers.entityCutoutNoCull(HORSE_TEXTURE), light, OverlayTexture.DEFAULT_UV, null);
        matrices.pop();
    }

    private static void renderBear(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, float f, float x) {
        ensureModels();
        float pitch = MathHelper.sin(EmotesAnimator.bearStride(f)) * 0.55F * EmotesAnimator.bearWalking(f);
        float bearRear = EmotesAnimator.bearRear(f);
        bearRightHindLeg.pitch = pitch;
        bearLeftHindLeg.pitch = -pitch;
        bearRightFrontLeg.pitch = -pitch - 0.9F * bearRear;
        bearLeftFrontLeg.pitch = pitch - 0.9F * bearRear;
        bearHead.pitch = -0.4F * bearRear;
        bearHead.yaw = MathHelper.sin(f * 1.3F) * 0.25F * (1.0F - bearRear);
        matrices.push();
        matrices.translate(0.0F, 1.9375F, 0.0F);
        matrices.scale(x, x, x);
        matrices.translate(0.0F, -1.5F, 0.0F);
        orderedRenderCommandQueue.submitModelPart(bear, matrices, RenderLayers.entityCutoutNoCull(POLAR_BEAR_TEXTURE), light, OverlayTexture.DEFAULT_UV, null);
        matrices.pop();
    }

    private static void ensureModels() {
        LoadedEntityModels loadedEntityModels2 = MinecraftClient.getInstance().getLoadedEntityModels();
        if (loadedEntityModels2 != loadedEntityModels) {
            loadedEntityModels = loadedEntityModels2;
            horseHead = loadedEntityModels2.getModelPart(EntityModelLayers.HORSE).getChild("head_parts");
            horseHead.originX = 0.0F;
            horseHead.originY = 0.0F;
            horseHead.originZ = 0.0F;
            bear = loadedEntityModels2.getModelPart(EntityModelLayers.POLAR_BEAR);
            bearHead = bear.getChild("head");
            bearRightHindLeg = bear.getChild("right_hind_leg");
            bearLeftHindLeg = bear.getChild("left_hind_leg");
            bearRightFrontLeg = bear.getChild("right_front_leg");
            bearLeftFrontLeg = bear.getChild("left_front_leg");
            pig = loadedEntityModels2.getModelPart(EntityModelLayers.PIG);
            pigHead = pig.getChild("head");
            pigRightHindLeg = pig.getChild("right_hind_leg");
            pigLeftHindLeg = pig.getChild("left_hind_leg");
            pigRightFrontLeg = pig.getChild("right_front_leg");
            pigLeftFrontLeg = pig.getChild("left_front_leg");
        }
    }

    private static void renderTnt(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        if (EmotesAnimator.tntVisible(f)) {
            float f2 = 5.0F;
            float f3 = f2 + 0.02F;
            matrices.push();
            matrices.translate(0.0F, 1.125F, 0.0F);
            matrices.scale(x, x, x);
            cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(TNT_SIDE_TEXTURE), -f2, -f2, -f2, f2, f2, f2, -1, i);
            cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(TNT_TOP_TEXTURE), -f3, -f3, -f3, f3, 0.04F - f3, f3, -1, i);
            cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(TNT_BOTTOM_TEXTURE), -f3, f3 - 0.04F, -f3, f3, f3, f3, -1, i);
            float tntFlash = EmotesAnimator.tntFlash(f);
            if (tntFlash > 0.0F) {
                float f5 = f2 + 0.1F;
                cuboid(
                    orderedRenderCommandQueue,
                    matrices,
                    RenderLayers.entityTranslucent(WHITE_WOOL_TEXTURE),
                    -f5,
                    -f5,
                    -f5,
                    f5,
                    f5,
                    f5,
                    ColorUtil.replAlpha(-1, tntFlash),
                    15728880
                );
            }

            matrices.pop();
        }
    }

    private static void renderCarpet(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        float f2 = 3.0F;
        float f3 = carpetWave(f, 0);
        float f4 = carpetWave(f, 7);
        matrices.push();
        matrices.translate(0.0F, 0.84375F, 0.0F);
        matrices.scale(x, x, x);
        orderedRenderCommandQueue.submitCustom(
            matrices,
            RenderLayers.entityCutoutNoCull(MAGENTA_WOOL_TEXTURE),
            (matrix, vertexConsumer) -> {
                for (int j = 0; j < CARPET_SEGMENTS; j++) {
                    float f5 = carpetWave(f, j);
                    float f6 = -12.0F + j * f2;
                    emitBoxVertices(
                        matrix,
                        vertexConsumer,
                        -0.5F,
                        f5 * 0.0625F,
                        (f6 - 0.15F) * 0.0625F,
                        0.5F,
                        (f5 + 0.7F) * 0.0625F,
                        (f6 + f2 + 0.15F) * 0.0625F,
                        -1,
                        i
                    );
                }
            }
        );
        cuboid(
            orderedRenderCommandQueue,
            matrices,
            RenderLayers.entityCutoutNoCull(CARPET_TRIM_TEXTURE),
            -8.0F,
            f3 - 0.05F,
            -12.6F,
            8.0F,
            f3 + 0.7F + 0.05F,
            -12.0F,
            -1,
            i
        );
        cuboid(
            orderedRenderCommandQueue,
            matrices,
            RenderLayers.entityCutoutNoCull(CARPET_TRIM_TEXTURE),
            -8.0F,
            f4 - 0.05F,
            12.0F,
            8.0F,
            f4 + 0.7F + 0.05F,
            12.6F,
            -1,
            i
        );
        orderedRenderCommandQueue.submitCustom(
            matrices,
            RenderLayers.entityCutoutNoCull(YELLOW_WOOL_TEXTURE),
            (matrix2, vertexConsumer2) -> {
                for (int k = 0; k < 4; k++) {
                    float f7 = (k & 1) == 0 ? -7.5F : 7.5F;
                    boolean flag = (k & 2) == 0;
                    float f8 = flag ? -12.3F : 12.3F;
                    float f9 = (flag ? f3 : f4) + 0.7F;
                    float f10 = MathHelper.sin(f * 7.0F + k) * 0.4F;
                    emitBoxVertices(
                        matrix2,
                        vertexConsumer2,
                        (f7 - 0.4F) * 0.0625F,
                        f9 * 0.0625F,
                        (f8 - 0.4F + f10) * 0.0625F,
                        (f7 + 0.4F) * 0.0625F,
                        (f9 + 1.6F) * 0.0625F,
                        (f8 + 0.4F + f10) * 0.0625F,
                        -1,
                        i
                    );
                }
            }
        );
        matrices.pop();
    }

    private static float carpetWave(float f, int i) {
        return MathHelper.sin(f * 5.0F - i * 0.9F) * 0.9F;
    }

    private static void renderGuitar(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, float f, float x) {
        matrices.push();
        matrices.translate(0.0F, 0.6875F, -0.2625F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-0.55F - EmotesAnimator.guitarLift(f)));
        matrices.scale(x, x, x);
        RenderLayer renderLayer = RenderLayers.entityCutoutNoCull(SPRUCE_PLANKS_TEXTURE);
        RenderLayer entityCutoutNoCull = RenderLayers.entityCutoutNoCull(BLACK_WOOL_TEXTURE);
        RenderLayer renderLayer3 = RenderLayers.entityCutoutNoCull(IRON_BLOCK_TEXTURE);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -4.5F, -3.5F, -1.2F, 3.5F, 3.5F, 1.2F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer, -6.5F, -2.5F, -1.1F, -4.5F, 2.5F, 1.1F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, 0.2F, -1.0F, -1.35F, 2.2F, 1.0F, -1.2F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(DARK_OAK_LOG_TEXTURE), 3.5F, -0.8F, -0.6F, 15.0F, 0.8F, 0.6F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, entityCutoutNoCull, 15.0F, -1.3F, -0.7F, 18.0F, 1.3F, 0.7F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer3, -3.0F, -0.45F, -1.4F, 3.5F, 0.45F, -1.25F, -1, i);
        cuboid(orderedRenderCommandQueue, matrices, renderLayer3, 3.5F, -0.45F, -0.75F, 15.0F, 0.45F, -0.62F, -1, i);
        matrices.pop();
    }

    private static void renderPig(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, float f, float x) {
        ensureModels();
        float pigStride = EmotesAnimator.pigStride(f);
        float pitch = MathHelper.sin(pigStride) * 0.8F * Math.max(0.25F, EmotesAnimator.pigRunning(f));
        pigRightHindLeg.pitch = pitch;
        pigLeftHindLeg.pitch = -pitch;
        pigRightFrontLeg.pitch = -pitch;
        pigLeftFrontLeg.pitch = pitch;
        pigHead.pitch = MathHelper.sin(pigStride * 2.0F) * 0.08F;
        matrices.push();
        matrices.translate(0.0F, 1.65625F, 0.0F);
        matrices.scale(x, x, x);
        matrices.translate(0.0F, -1.5F, 0.0F);
        orderedRenderCommandQueue.submitModelPart(pig, matrices, RenderLayers.entityCutoutNoCull(PIG_TEXTURE), light, OverlayTexture.DEFAULT_UV, null);
        matrices.pop();
        matrices.push();
        matrices.scale(x, x, x);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(DARK_OAK_LOG_TEXTURE), -5.6F, 1.6F, -22.0F, -4.4F, 2.6F, -9.5F, -1, light);
        matrices.translate(-0.3125F, 0.1625F, -1.35F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(MathHelper.sin(f * 8.0F) * 0.3F));
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(WHITE_WOOL_TEXTURE), -0.1F, 0.0F, -0.1F, 0.1F, 4.0F, 0.1F, -1, light);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(GREEN_WOOL_TEXTURE), -0.6F, 4.0F, -0.6F, 0.6F, 5.0F, 0.6F, -1, light);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(ORANGE_WOOL_TEXTURE), -0.9F, 5.0F, -0.9F, 0.9F, 8.0F, 0.9F, -1, light);
        cuboid(orderedRenderCommandQueue, matrices, RenderLayers.entityCutoutNoCull(ORANGE_WOOL_TEXTURE), -0.5F, 8.0F, -0.5F, 0.5F, 9.5F, 0.5F, -1, light);
        matrices.pop();
    }

    private static void cuboid(
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        MatrixStack matrices,
        RenderLayer renderLayer,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        int argb,
        int i2
    ) {
        orderedRenderCommandQueue.submitCustom(
            matrices,
            renderLayer,
            (matrix, vertexConsumer) -> emitBoxVertices(
                matrix, vertexConsumer, f * 0.0625F, f2 * 0.0625F, f3 * 0.0625F, f4 * 0.0625F, f5 * 0.0625F, f6 * 0.0625F, argb, i2
            )
        );
    }

    private static void emitBoxVertices(
        Entry matrix, VertexConsumer vertexConsumer, float f, float f2, float f3, float f4, float f5, float f6, int argb, int uv
    ) {
        for (int i = 0; i < BOX_FACES.length; i++) {
            int[] ints = BOX_FACES[i];
            float[] floats = FACE_NORMALS[i];

            for (int j = 0; j < ints.length; j++) {
                int i2 = ints[j];
                vertexConsumer.vertex(matrix, (i2 & 1) == 0 ? f : f4, (i2 & 2) == 0 ? f2 : f5, (i2 & 4) == 0 ? f3 : f6)
                    .color(argb)
                    .texture(CORNER_U[j], CORNER_V[j])
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(uv)
                    .normal(matrix, floats[0], floats[1], floats[2]);
            }
        }
    }
}
