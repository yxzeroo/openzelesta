package zelesta.topka.features.cosmetic.melee;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;
import zelesta.topka.inject.HeldItemRendererAccessor;

@Environment(EnvType.CLIENT)
public final class MeleeRenderer {
    private static final float FLOAT_NEG_0_6 = -0.6F;
    private static final float FLOAT_NEG_0_5 = -0.5F;
    private static final float FLOAT_NEG_0_8 = -0.8F;
    private static final float ARM_ROLL_RADIANS = 0.1F;
    private static final RenderPipeline HOLY_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(CosmeticResources.id("pipeline/melee_holy"))
            .withVertexShader(CosmeticResources.id("core/melee_holy"))
            .withFragmentShader(CosmeticResources.id("core/melee_holy"))
            .withSampler("Sampler0")
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .build()
    );
    private static final Function<Identifier, RenderLayer> HOLY_LAYER = Util.memoize(
        id -> RenderLayer.of("zelesta_melee_holy", RenderSetup.builder(HOLY_PIPELINE).texture("Sampler0", id).translucent().build())
    );
    private static final BoneBuffers MAIN_BUFFERS = new BoneBuffers();
    private static final BoneBuffers OFF_HAND_BUFFERS = new BoneBuffers();
    private static final Matrix4f LOCAL_MATRIX = new Matrix4f();
    private static final Matrix4f ATTACH_MATRIX = new Matrix4f();
    private static final Matrix3f NORMAL_MATRIX = new Matrix3f();
    private static final Quaternionf ROTATION = new Quaternionf();
    private static final Vector3f NORMAL = new Vector3f();
    private static boolean[] holyBoneFlags = new boolean[0];
    private static String holyBonesSkinKey;
    private static boolean hasHolyBones;
    private static boolean mainHandRendered;
    private static boolean mainHandMirrored;
    private static MeleeModel meleeModel;
    private static ItemStack renderingStack;
    private static Hand renderingHand = Hand.OFF_HAND;
    private static float equipProgress;

    private MeleeRenderer() {
    }

    public static boolean appliesTo(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.isIn(ItemTags.SWORDS);
    }

    public static boolean active() {
        return CosmeticManager.equipped(CosmeticSlot.MELEE) != null;
    }

    public static boolean holdsSkinnedItem(Hand hand) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && appliesTo(client.player.getStackInHand(hand));
    }

    public static boolean handlesAnyHand() {
        return active() && (holdsSkinnedItem(Hand.MAIN_HAND) || holdsSkinnedItem(Hand.OFF_HAND));
    }

    public static boolean handlesFirstPerson() {
        return CosmeticManager.meleeFirstPerson() && handlesAnyHand();
    }

    public static boolean handlesThirdPerson() {
        return CosmeticManager.meleeThirdPerson() && handlesAnyHand();
    }

    public static boolean rendersFirstPerson(ItemStack stack) {
        return active() && CosmeticManager.meleeFirstPerson() && appliesTo(stack);
    }

    public static boolean rendersThirdPerson(ItemStack stack) {
        return active() && CosmeticManager.meleeThirdPerson() && appliesTo(stack);
    }

    public static boolean hidesEmptyMainHand(AbstractClientPlayerEntity player, Hand hand, ItemStack stack) {
        return stack != null && stack.isEmpty() && player != null && hand == Hand.MAIN_HAND && rendersFirstPerson(player.getOffHandStack());
    }

    public static boolean usesHand(PlayerEntity player, Hand hand) {
        return player != null && player.isUsingItem() && player.getActiveHand() == hand;
    }

    public static boolean attachesHandItem(AbstractClientPlayerEntity player, Hand hand, ItemStack stack) {
        return player != null
                && stack != null
                && !stack.isEmpty()
                && !stack.contains(DataComponentTypes.MAP_ID)
                && !stack.contains(DataComponentTypes.BLOCKS_ATTACKS)
                && CosmeticManager.meleeFirstPerson()
                && active()
            ? holdsSkinnedItem(otherHand(hand)) && (!usesHand(player, hand) || isEatingOrDrinking(player, hand))
            : false;
    }

    private static Hand otherHand(Hand hand) {
        return hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
    }

    private static boolean isEatingOrDrinking(PlayerEntity player, Hand hand) {
        if (!usesHand(player, hand)) {
            return false;
        } else {
            UseAction useAction = player.getStackInHand(hand).getUseAction();
            return useAction == UseAction.EAT || useAction == UseAction.DRINK;
        }
    }

    private static void applyEatOrDrinkTransform(AbstractClientPlayerEntity player, Hand hand, Arm arm, MatrixStack matrices) {
        if (isEatingOrDrinking(player, hand)) {
            MinecraftClient client = MinecraftClient.getInstance();
            ((HeldItemRendererAccessor)client.getEntityRenderDispatcher().getHeldItemRenderer())
                .zelesta$applyEatOrDrinkTransformation(
                    matrices, client.getRenderTickCounter().getTickProgress(false), arm, player.getStackInHand(hand), player
                );
        }
    }

    public static void beginHands() {
        meleeModel = null;
        renderingStack = null;
        mainHandRendered = false;
    }

    public static boolean deferHandItem(ItemStack stack, Hand hand, float equipProgress2) {
        MeleeSkin meleeSkin = CosmeticManager.equipped(CosmeticSlot.MELEE);
        if (meleeSkin != null && MeleeModels.get(meleeSkin) != null) {
            renderingStack = stack;
            renderingHand = hand;
            equipProgress = equipProgress2;
            return true;
        } else {
            return false;
        }
    }

    public static void flushHandItem(
        HeldItemRenderer heldItemRenderer, AbstractClientPlayerEntity player, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light
    ) {
        ItemStack itemStack = renderingStack;
        MeleeModel meleeModel2 = meleeModel;
        renderingStack = null;
        if (itemStack != null && meleeModel2 != null) {
            int leftHandBone = meleeModel2.leftHandBone;
            PlayerEntityRenderer<AbstractClientPlayerEntity> playerRenderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
            if (leftHandBone >= 0 && leftHandBone < MAIN_BUFFERS.world.length && playerRenderer != null) {
                PlayerEntityModel model = playerRenderer.getModel();
                ModelTransform defaultTransform = (mainHandMirrored ? model.rightArm : model.leftArm).getDefaultTransform();
                Arm arm = renderingHand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
                matrices.push();
                applyEatOrDrinkTransform(player, renderingHand, arm, matrices);
                applyViewTransform(meleeModel2, MeleeHand.MAIN, mainHandMirrored, equipProgress, matrices);
                matrices.multiplyPositionMatrix(ATTACH_MATRIX.set(MAIN_BUFFERS.world[leftHandBone]).translate(0.0625F, 0.5F, 0.0F));
                if (mainHandMirrored) {
                    matrices.scale(-1.0F, 1.0F, 1.0F);
                }

                matrices.translate(defaultTransform.x() / 16.0F, defaultTransform.y() / 16.0F, defaultTransform.z() / 16.0F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
                matrices.translate((mainHandMirrored ? 1.0F : -1.0F) / 16.0F, 0.125F, -0.625F);
                heldItemRenderer.renderItem(
                    player,
                    itemStack,
                    mainHandMirrored ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    matrices,
                    orderedRenderCommandQueue,
                    light
                );
                matrices.pop();
            }
        }
    }

    private static void applyViewTransform(MeleeModel meleeModel, MeleeHand meleeHand, boolean flag4, float f, MatrixStack matrices) {
        matrices.translate(0.0F, f * -0.6F, 0.0F);
        if (flag4) {
            matrices.scale(-1.0F, 1.0F, 1.0F);
        }

        float meleeViewScale = CosmeticManager.meleeViewScale();
        if (meleeViewScale != 1.0F) {
            matrices.translate(0.0F, -0.5F, -0.8F);
            matrices.scale(meleeViewScale, meleeViewScale, meleeViewScale);
            matrices.translate(0.0F, 0.5F, 0.8F);
        }

        applyCameraBone(meleeModel, meleeHand, matrices);
        applyViewAnchor(meleeModel, matrices);
    }

    public static boolean renderFirstPerson(
        AbstractClientPlayerEntity player, Hand hand, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, float f
    ) {
        MeleeSkin meleeSkin = CosmeticManager.equipped(CosmeticSlot.MELEE);
        if (meleeSkin == null) {
            return false;
        } else {
            Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
            boolean mainHandMirrored2 = arm == Arm.LEFT;
            boolean flag5 = !mainHandRendered;
            MeleeHand meleeHand = flag5 ? MeleeHand.MAIN : MeleeHand.OFF_HAND;
            MeleeModel meleeModel2 = meleeHand.prepare(player, hand);
            if (meleeModel2 == null) {
                return false;
            } else {
                BoneBuffers helper = flag5 ? MAIN_BUFFERS : OFF_HAND_BUFFERS;
                boolean isEatingOrDrinking2 = isEatingOrDrinking(player, otherHand(hand));
                matrices.push();
                applyViewTransform(meleeModel2, meleeHand, mainHandMirrored2, f, matrices);
                computeBoneMatrices(helper, meleeModel2, meleeHand.pose(), meleeHand.hidden());
                submitModel(helper, meleeModel2, meleeSkin, matrices, orderedRenderCommandQueue, light, mainHandMirrored2);
                if (flag5) {
                    renderPlayerArm(helper, meleeModel2.rightHandBone, true, mainHandMirrored2, player, matrices, orderedRenderCommandQueue, light);
                    if (!isEatingOrDrinking2) {
                        renderPlayerArm(helper, meleeModel2.leftHandBone, false, mainHandMirrored2, player, matrices, orderedRenderCommandQueue, light);
                    }
                }

                matrices.pop();
                if (flag5 && isEatingOrDrinking2) {
                    matrices.push();
                    applyEatOrDrinkTransform(player, otherHand(hand), arm.getOpposite(), matrices);
                    applyViewTransform(meleeModel2, meleeHand, mainHandMirrored2, f, matrices);
                    renderPlayerArm(helper, meleeModel2.leftHandBone, false, mainHandMirrored2, player, matrices, orderedRenderCommandQueue, light);
                    matrices.pop();
                }

                if (flag5) {
                    mainHandRendered = true;
                    mainHandMirrored = mainHandMirrored2;
                    meleeModel = meleeModel2;
                }

                return true;
            }
        }
    }

    public static boolean renderThirdPerson(
        AbstractClientPlayerEntity player,
        PlayerEntityModel playerEntityModel,
        PlayerEntityRenderState playerEntityRenderState,
        Arm arm,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i
    ) {
        MeleeSkin meleeSkin = CosmeticManager.equipped(CosmeticSlot.MELEE);
        Hand hand = arm == player.getMainArm() ? Hand.MAIN_HAND : Hand.OFF_HAND;
        MeleeModel meleeModel = meleeSkin == null ? null : MeleeHand.MAIN.prepare(player, hand);
        if (meleeSkin != null && meleeModel != null && meleeModel.rightHandBone >= 0) {
            computeBoneMatrices(OFF_HAND_BUFFERS, meleeModel, MeleeHand.MAIN.pose(), MeleeHand.MAIN.hidden());
            boolean flag4 = arm == Arm.LEFT;
            ModelTransform defaultTransform = playerEntityModel.rightArm.getDefaultTransform();
            matrices.push();
            playerEntityModel.setArmAngle(playerEntityRenderState, arm, matrices);
            if (flag4) {
                matrices.scale(-1.0F, 1.0F, 1.0F);
            }

            matrices.multiplyPositionMatrix(
                ATTACH_MATRIX.set(OFF_HAND_BUFFERS.world[meleeModel.rightHandBone])
                    .translate(-0.0625F, 0.5F, 0.0F)
                    .translate(defaultTransform.x() / 16.0F, defaultTransform.y() / 16.0F, defaultTransform.z() / 16.0F)
                    .rotate(ROTATION.rotationZYX(ARM_ROLL_RADIANS, defaultTransform.yaw(), defaultTransform.pitch()))
                    .invert()
            );
            submitModel(OFF_HAND_BUFFERS, meleeModel, meleeSkin, matrices, orderedRenderCommandQueue, i, flag4);
            matrices.pop();
            return true;
        } else {
            return false;
        }
    }

    private static void applyCameraBone(MeleeModel meleeModel, MeleeHand meleeHand, MatrixStack matrices) {
        int cameraBone = meleeModel.cameraBone;
        if (cameraBone >= 0) {
            float[] pose = meleeHand.pose();
            int i = cameraBone * 9;
            if (i + 9 <= pose.length) {
                matrices.translate(pose[i + 3] / 16.0F, -pose[i + 4] / 16.0F, -pose[i + 5] / 16.0F);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-pose[i + 2]));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(pose[i + 1]));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[i]));
            }
        }
    }

    private static void applyViewAnchor(MeleeModel meleeModel, MatrixStack matrices) {
        int viewAnchorBone = meleeModel.viewAnchorBone;
        if (viewAnchorBone >= 0) {
            matrices.translate(-meleeModel.pivotX(viewAnchorBone) / 16.0F, -meleeModel.pivotY(viewAnchorBone) / 16.0F, -meleeModel.pivotZ(viewAnchorBone) / 16.0F);
        }
    }

    private static void computeBoneMatrices(BoneBuffers helper, MeleeModel meleeModel, float[] floats, boolean[] flags) {
        int boneCount = meleeModel.boneCount();
        helper.ensureCapacity(boneCount);
        float f = (float) (Math.PI / 180.0);

        for (int i = 0; i < boneCount; i++) {
            helper.visible[i] = i >= flags.length || !flags[i];
            int i2 = i * 9;
            LOCAL_MATRIX.identity().translate(-floats[i2 + 3] / 16.0F, floats[i2 + 4] / 16.0F, floats[i2 + 5] / 16.0F);
            setLocalBoneTransform(
                meleeModel,
                i,
                meleeModel.restRotation(i, 0) - floats[i2] * f,
                meleeModel.restRotation(i, 1) - floats[i2 + 1] * f,
                meleeModel.restRotation(i, 2) + floats[i2 + 2] * f,
                floats[i2 + 6],
                floats[i2 + 7],
                floats[i2 + 8]
            );
            applyParentTransform(helper, meleeModel, i);
        }

        hideHandBones(helper, meleeModel);
    }

    private static void setLocalBoneTransform(MeleeModel meleeModel, int i, float f, float f2, float f3, float f4, float f5, float f6) {
        float f7 = meleeModel.pivotX(i) / 16.0F;
        float f8 = meleeModel.pivotY(i) / 16.0F;
        float f9 = meleeModel.pivotZ(i) / 16.0F;
        LOCAL_MATRIX.translate(f7, f8, f9);
        LOCAL_MATRIX.rotate(ROTATION.rotationZ(f3).rotateY(f2).rotateX(f));
        LOCAL_MATRIX.scale(f4, f5, f6);
        LOCAL_MATRIX.translate(-f7, -f8, -f9);
    }

    private static void applyParentTransform(BoneBuffers helper, MeleeModel meleeModel, int i) {
        int parentOf = meleeModel.parentOf(i);
        if (parentOf < 0) {
            helper.world[i].set(LOCAL_MATRIX);
        } else {
            helper.world[i].set(helper.world[parentOf]).mul(LOCAL_MATRIX);
        }
    }

    private static void hideHandBones(BoneBuffers helper, MeleeModel meleeModel) {
        if (meleeModel.rightHandBone >= 0) {
            helper.visible[meleeModel.rightHandBone] = false;
        }

        if (meleeModel.leftHandBone >= 0) {
            helper.visible[meleeModel.leftHandBone] = false;
        }
    }

    private static void submitModel(
        BoneBuffers helper,
        MeleeModel meleeModel,
        MeleeSkin meleeSkin,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        boolean flag4
    ) {
        updateHolyBones(meleeModel, meleeSkin);
        submitPass(helper, meleeModel, RenderLayers.entityTranslucent(meleeSkin.texture), matrices, orderedRenderCommandQueue, i, false, flag4);
        if (hasHolyBones) {
            submitPass(helper, meleeModel, HOLY_LAYER.apply(meleeSkin.texture), matrices, orderedRenderCommandQueue, i, true, flag4);
        }
    }

    private static void updateHolyBones(MeleeModel meleeModel, MeleeSkin meleeSkin) {
        int boneCount = meleeModel.boneCount();
        if (!meleeSkin.key().equals(holyBonesSkinKey) || holyBoneFlags.length != boneCount) {
            holyBonesSkinKey = meleeSkin.key();
            holyBoneFlags = new boolean[boneCount];
            hasHolyBones = meleeModel.markBranches(meleeSkin.holyBones, holyBoneFlags);
        }
    }

    private static void submitPass(
        BoneBuffers helper,
        MeleeModel meleeModel,
        RenderLayer renderLayer,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        boolean flag4,
        boolean flag5
    ) {
        boolean[] flagArray = holyBoneFlags;
        orderedRenderCommandQueue.submitCustom(matrices, renderLayer, (entry, vertexConsumer) -> {
            for (int j = 0; j < meleeModel.boneCount(); j++) {
                float[] mesh = meleeModel.mesh(j);
                if (mesh != null && helper.visible[j] && flagArray[j] == flag4) {
                    Matrix4f matrix4f = helper.combined[j].set(entry.getPositionMatrix()).mul(helper.world[j]);
                    Matrix3f matrix3f = helper.normals[j].set(entry.getNormalMatrix()).mul(NORMAL_MATRIX.set(helper.world[j]));

                    for (int b = 0; b < mesh.length; b += 32) {
                        for (int k = 0; k < 4; k++) {
                            int i2 = flag5 ? 3 - k : k;
                            emitVertex(vertexConsumer, matrix4f, matrix3f, mesh, b + i2 * 8, i);
                        }
                    }
                }
            }
        });
    }

    private static void emitVertex(VertexConsumer vertexConsumer, Matrix4f matrix, Matrix3f matrix3f, float[] floats, int i, int uv) {
        NORMAL.set(floats[i + 5], floats[i + 6], floats[i + 7]).mul(matrix3f).normalize();
        vertexConsumer.vertex(matrix, floats[i], floats[i + 1], floats[i + 2])
            .color(1.0F, 1.0F, 1.0F, 1.0F)
            .texture(floats[i + 3], floats[i + 4])
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(uv)
            .normal(NORMAL.x, NORMAL.y, NORMAL.z);
    }

    private static void renderPlayerArm(
        BoneBuffers helper,
        int i,
        boolean flag4,
        boolean flag5,
        AbstractClientPlayerEntity player,
        MatrixStack matrices,
        OrderedRenderCommandQueue queue,
        int light
    ) {
        if (i >= 0) {
            PlayerEntityRenderer<AbstractClientPlayerEntity> playerRenderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
            if (playerRenderer != null) {
                Identifier texturePath = player.getSkin().body().texturePath();
                matrices.push();
                matrices.multiplyPositionMatrix(ATTACH_MATRIX.set(helper.world[i]).translate(flag4 ? -0.0625F : 0.0625F, 0.5F, 0.0F));
                if (flag5) {
                    matrices.scale(-1.0F, 1.0F, 1.0F);
                }

                if (flag4 != flag5) {
                    playerRenderer.renderRightArm(matrices, queue, light, texturePath, player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
                } else {
                    playerRenderer.renderLeftArm(matrices, queue, light, texturePath, player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
                }

                matrices.pop();
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class BoneBuffers {
        Matrix4f[] world = new Matrix4f[0];
        Matrix4f[] combined = new Matrix4f[0];
        Matrix3f[] normals = new Matrix3f[0];
        boolean[] visible = new boolean[0];

        void ensureCapacity(int i) {
            if (this.world.length < i) {
                this.world = growMatrices(this.world, i);
                this.combined = growMatrices(this.combined, i);
                Matrix3f[] normals = new Matrix3f[i];
                System.arraycopy(this.normals, 0, normals, 0, this.normals.length);

                for (int j = this.normals.length; j < i; j++) {
                    normals[j] = new Matrix3f();
                }

                this.normals = normals;
                this.visible = new boolean[i];
            }
        }

        private static Matrix4f[] growMatrices(Matrix4f[] matrix4fs, int i) {
            Matrix4f[] matrix4fs2 = new Matrix4f[i];
            System.arraycopy(matrix4fs, 0, matrix4fs2, 0, matrix4fs.length);

            for (int j = matrix4fs.length; j < i; j++) {
                matrix4fs2[j] = new Matrix4f();
            }

            return matrix4fs2;
        }
    }
}
