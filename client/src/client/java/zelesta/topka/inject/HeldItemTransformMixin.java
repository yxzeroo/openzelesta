package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.TorchBlock;
import net.minecraft.block.WallTorchBlock;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.module.impl.render.HoldMyItems;
import zelesta.topka.features.module.impl.render.SwingAnimation;
import zelesta.topka.features.module.impl.render.ViewModel;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.render.HandSway;
import zelesta.topka.other.utils.render.HandTransforms;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public abstract class HeldItemTransformMixin {
    @Shadow
    private EntityRenderManager entityRenderDispatcher;
    @Unique
    private float hmi$previousSwing;
    @Unique
    private boolean hmi$leftSwing;

    @Shadow
    public abstract void renderItem(
        LivingEntity entity, ItemStack stack, ItemDisplayContext itemDisplayContext, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i
    );

    @Inject(
        method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void hmi$renderFirstPersonItem(
        AbstractClientPlayerEntity player,
        float f,
        float f2,
        Hand hand,
        float hmi$previousSwing,
        ItemStack stack,
        float f3,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int light,
        CallbackInfo ci
    ) {
        HoldMyItems holdMyItems = HoldMyItems.get();
        SwingAnimation swingAnimation = SwingAnimation.get();
        if (holdMyItems != null
            && holdMyItems.isEnabled()
            && !stack.isEmpty()
            && !player.isUsingSpyglass()
            && !MeleeRenderer.handlesFirstPerson()
            && (swingAnimation == null || !swingAnimation.replacesSwing(player, hand, stack))) {
            UseAction useAction = stack.getUseAction();
            boolean flag = player.isUsingItem() && player.getActiveHand() == hand && (useAction == UseAction.EAT || useAction == UseAction.DRINK);
            boolean flag2 = player.isUsingItem() && player.getActiveHand() == hand && useAction == UseAction.BLOCK;
            if (!player.isUsingItem() || player.getActiveHand() != hand || flag || flag2) {
                Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
                int i2 = arm == Arm.RIGHT ? 1 : -1;
                boolean editing = HandsEditor.isEditing();
                if (editing) {
                    hmi$previousSwing = 0.0F;
                }

                float f4 = MathHelper.clamp(holdMyItems.smoothness.getValue(), 0.35F, 2.5F);
                float value3 = (float)Math.pow(MathHelper.clamp(hmi$previousSwing, 0.0F, 1.0F), f4);
                float f5 = value3 < 0.6F
                    ? MathHelper.sin(MathHelper.clamp(value3, 0.0F, 0.12506F) * 12.56F)
                    : MathHelper.sin(MathHelper.clamp(value3, 0.62532F, 0.75038F) * 12.56F);
                float f6 = HandTransforms.easeInOutBack(MathHelper.sin(value3 * 3.14F));
                if (hand == Hand.MAIN_HAND && hmi$previousSwing > 0.0F && (this.hmi$previousSwing <= 0.0F || hmi$previousSwing < this.hmi$previousSwing - 0.01F)) {
                    this.hmi$leftSwing = !this.hmi$leftSwing;
                    holdMyItems.trackMainHandSwing(hmi$previousSwing);
                }

                if (hand == Hand.MAIN_HAND) {
                    this.hmi$previousSwing = hmi$previousSwing;
                }

                boolean isIn = stack.isIn(ItemTags.AXES);
                boolean isIn2 = stack.isIn(ItemTags.SHOVELS);
                boolean flag5 = stack.isIn(ItemTags.SWORDS) || stack.isOf(Items.MACE);
                boolean flag6 = flag5 && holdMyItems.hmiMode.is("Sharp");
                boolean flag7 = holdMyItems.hmiMode.is("Pouch");
                boolean flag8 = flag5 || isIn || isIn2 || stack.isIn(ItemTags.PICKAXES);
                boolean flag9 = holdMyItems.alternate.getValue() && this.hmi$leftSwing;
                float strength = holdMyItems.strength.getValue();
                matrices.push();
                ViewModel viewModel = ViewModel.get();
                if (viewModel == null || !viewModel.isEnabled()) {
                    HandsEditor.getInstance().capturePoseAxes(arm, matrices);
                }

                holdMyItems.applyPose(matrices, arm);
                if (viewModel != null && viewModel.isEnabled()) {
                    HandsEditor.getInstance().capturePoseAxes(arm, matrices);
                }

                if (viewModel != null) {
                    viewModel.applyHmiPose(matrices, arm);
                }

                int ordinal = hand.ordinal();
                boolean flag10 = useAction == UseAction.BLOCK;
                holdMyItems.motion.update(player, ordinal, hmi$previousSwing, flag10, flag2);
                if (!editing) {
                    holdMyItems.motion.apply(matrices, i2, ordinal, f2, stack.getItem() instanceof BlockItem);
                }

                if (hand == Hand.MAIN_HAND && !editing) {
                    holdMyItems.applyWeaponInspectArm(matrices, i2);
                }

                if (flag) {
                    this.hmi$applyEatAnimation(player, stack, matrices, i2, f);
                } else if (flag7) {
                    HandTransforms.applyPouchHandSwing(matrices, i2, value3, flag8, flag9, strength, f3);
                } else {
                    this.hmi$applyOriginalSwing(matrices, i2, f5, f6, flag5, isIn, isIn2, flag6, flag9);
                }

                if (flag10) {
                    float f8 = holdMyItems.poseOffsetX(arm) + (viewModel != null ? viewModel.hmiOffsetX(arm) : 0.0F);
                    this.hmi$applyShieldPose(matrices, i2, holdMyItems.motion.shield(ordinal), flag2, f8, f3);
                    matrices.push();
                    this.hmi$applyArmBehindItem(matrices, i2);
                    this.hmi$renderSkinArm(player, matrices, orderedRenderCommandQueue, light, i2, arm);
                    matrices.pop();
                    this.hmi$applyItemBase(matrices, i2);
                } else {
                    this.hmi$applyArmBase(matrices, i2, f3);
                    this.hmi$renderSkinArm(player, matrices, orderedRenderCommandQueue, light, i2, arm);
                    holdMyItems.applyGrip(matrices, arm, stack, hand);
                    matrices.translate(-0.3F * i2, 0.65F, -0.1F);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-65.0F * i2));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10.0F));
                    this.hmi$applyOriginalItemPose(matrices, stack, i2, f6, f5, flag5, flag6, flag7, isIn2);
                }

                if (hand == Hand.MAIN_HAND && !editing) {
                    holdMyItems.applyThrust(matrices, stack, hand, arm, hmi$previousSwing);
                    holdMyItems.applyWeaponInspectItem(matrices, stack, hand, i2);
                }

                HandsEditor.getInstance().updateHandBounds(arm, matrices);
                this.renderItem(
                    player,
                    stack,
                    arm == Arm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    matrices,
                    orderedRenderCommandQueue,
                    light
                );
                matrices.pop();
                ci.cancel();
            }
        }
    }

    @Unique
    private void hmi$applyShieldPose(MatrixStack matrices, int i, float f, boolean flag, float f2, float f3) {
        float originX = 0.3F * i;
        matrices.translate(0.2F * i, -0.12F - 0.6F * f3, -0.16F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-6.0F * i));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6.0F));
        matrices.translate(0.2F * i, 0.0F, 0.1F);
        HandSway.rotate(matrices, RotationAxis.POSITIVE_Y, 20.0F * i, originX);
        float f5 = HandTransforms.easeInOutBack(f);
        matrices.translate(-f2 * f5 + 0.1F * i * f5, 0.0F, 0.0F);
        HandSway.rotate(matrices, RotationAxis.POSITIVE_Y, -15.0F * f5 * i, originX);
        HandSway.rotate(matrices, RotationAxis.POSITIVE_X, 13.0F * MathHelper.clamp(MathHelper.sin(f * 4.14F), 0.0F, 1.0F), originX);
        HandSway.rotate(matrices, RotationAxis.POSITIVE_X, -15.0F * f5, originX);
        if (flag) {
            float f6 = MathHelper.sin(f3 * f3 * f3);
            matrices.translate(-0.25F * f6 * i * f, 0.0F, 0.0F);
            HandSway.rotate(matrices, RotationAxis.POSITIVE_Z, 10.0F * i * f6 * f, originX);
        }

        matrices.translate(0.0F, -0.35F, 0.2F);
    }

    @Unique
    private void hmi$applyArmBehindItem(MatrixStack matrices, int i) {
        float originX = 0.5F * i;
        matrices.translate(1.5F * i, -0.3F, -0.6F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F), originX, 0.5F, 0.5F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35.0F * i), originX, 0.5F, 0.5F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-65.0F * i), originX, 0.5F, 0.5F);
        matrices.scale(0.9F, 0.9F, 0.9F);
    }

    @Unique
    private void hmi$applyItemBase(MatrixStack matrices, int i) {
        matrices.translate(0.5F * i, -0.15F, -0.85F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F), 0.5F, 0.5F, 0.5F);
        matrices.scale(0.9F, 0.9F, 0.9F);
    }

    @Unique
    private void hmi$applyEatAnimation(AbstractClientPlayerEntity user, ItemStack stack, MatrixStack matrices, int i, float f) {
        float f2 = user.getItemUseTimeLeft() - f + 1.0F;
        float f3 = Math.max(1.0F, (float)stack.getMaxUseTime(user));
        float f4 = f2 / f3;
        if (f4 < 0.8F) {
            matrices.translate(0.0F, MathHelper.abs(MathHelper.cos(f2 / 4.0F * (float) Math.PI) * 0.1F), 0.0F);
        }

        float f5 = 1.0F - (float)Math.pow(f4, 27.0);
        matrices.translate(f5 * 0.6F * i, f5 * -0.5F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f5 * 90.0F * i));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f5 * 10.0F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f5 * 30.0F * i));
    }

    @Unique
    private void hmi$applyArmBase(MatrixStack matrices, int i, float f) {
        matrices.translate((float)i, -f * 0.3F, 0.3F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F * i));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40.0F * i));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F));
        matrices.scale(0.9F, 0.9F, 0.9F);
    }

    @Unique
    private void hmi$renderSkinArm(
        AbstractClientPlayerEntity player, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int i, Arm arm
    ) {
        matrices.translate(i * 0.64000005F, -0.6F, -0.71999997F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 45.0F));
        matrices.translate(i * -1.0F, 3.6F, 3.5F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * 120.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * -135.0F));
        matrices.translate(i * 5.6F, 0.0F, 0.0F);
        PlayerEntityRenderer<AbstractClientPlayerEntity> playerRenderer = this.entityRenderDispatcher.getPlayerRenderer(player);
        Identifier texturePath = player.getSkin().body().texturePath();
        if (arm == Arm.RIGHT) {
            playerRenderer.renderRightArm(matrices, queue, light, texturePath, player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
        } else {
            playerRenderer.renderLeftArm(matrices, queue, light, texturePath, player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
        }
    }

    @Unique
    private void hmi$applyOriginalItemPose(
        MatrixStack matrices, ItemStack stack, int i, float f, float f2, boolean flag, boolean flag2, boolean flag3, boolean flag4
    ) {
        UseAction useAction = stack.getUseAction();
        boolean flag5 = useAction == UseAction.SPEAR;
        boolean flag6 = useAction == UseAction.BOW;
        boolean flag7 = stack.isIn(ItemTags.SWORDS)
            || stack.isOf(Items.MACE)
            || stack.isIn(ItemTags.AXES)
            || stack.isIn(ItemTags.PICKAXES)
            || stack.isIn(ItemTags.SHOVELS)
            || stack.isIn(ItemTags.HOES)
            || stack.isOf(Items.SHEARS)
            || stack.isOf(Items.FISHING_ROD)
            || stack.isOf(Items.CARROT_ON_A_STICK)
            || stack.isOf(Items.WARPED_FUNGUS_ON_A_STICK)
            || flag5
            || flag6
            || useAction == UseAction.SPYGLASS;
        boolean flag8 = stack.getItem() instanceof BlockItem && useAction != UseAction.EAT && useAction != UseAction.DRINK;
        if (flag8) {
            Block blockFromItem = Block.getBlockFromItem(stack.getItem());
            BlockState defaultState = blockFromItem.getDefaultState();
            boolean flag9 = stack.isIn(ItemTags.CANDLES) || blockFromItem instanceof TorchBlock || blockFromItem instanceof WallTorchBlock;
            boolean flag10 = stack.isOf(Items.LANTERN) || stack.isOf(Items.SOUL_LANTERN) || stack.isIn(ItemTags.HANGING_SIGNS);
            boolean flag11 = defaultState.isIn(BlockTags.DOORS)
                || defaultState.isIn(BlockTags.TRAPDOORS)
                || stack.isOf(Items.STRING)
                || stack.isOf(Items.REDSTONE)
                || stack.isOf(Items.LEVER)
                || stack.isOf(Items.TRIPWIRE_HOOK)
                || defaultState.isIn(BlockTags.RAILS)
                || defaultState.isIn(BlockTags.CLIMBABLE);
            if (!flag9 && !flag10 && !flag11) {
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(25.0F * i));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(5.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75.0F * i));
                matrices.translate(0.2F * i, 0.2F, 0.05F);
            } else {
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(5.0F * i));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75.0F * i));
                matrices.translate(0.0F, -0.05F, -0.1F);
                matrices.scale(0.7F, 0.7F, 0.7F);
            }
        } else if (!flag7) {
            matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(5.0F * i));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(75.0F * i));
            matrices.translate(0.0F, -0.05F, -0.1F);
            matrices.scale(0.7F, 0.7F, 0.7F);
        } else {
            if (flag5) {
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(75.0F * i));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45.0F * i));
                matrices.translate(-0.3F * i, 0.0F, 0.0F);
            } else {
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(75.0F * i));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(70.0F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45.0F * i));
            }

            matrices.scale(1.2F, 1.2F, 1.2F);
            if (flag3 && flag) {
                matrices.translate(0.04F * i, -0.025F, -0.035F);
                matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(-7.0F * i));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(5.0F * i));
            }

            if ((flag || stack.isOf(Items.MACE)) && !flag2 && !flag3) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F * f));
                matrices.translate(0.0F, 0.1F * f, -0.1F * f);
            }

            if (flag4 && !flag3) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F * f2));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F * f));
            } else if (flag5 && !flag3) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-40.0F * f2));
            }

            if (flag6) {
                matrices.translate(-0.1F * i, -0.2F, 0.0F);
            }
        }
    }

    @Unique
    private void hmi$applyOriginalSwing(
        MatrixStack matrices, int i, float f, float f2, boolean flag, boolean flag2, boolean flag3, boolean flag4, boolean flag5
    ) {
        if (flag3) {
            matrices.translate(0.0F, 0.15F * f, -0.25F * f);
            matrices.translate(0.0F, 0.0F, -0.2F * f2);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-35.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F * f2));
        } else if (flag4) {
            matrices.translate(0.1F * i * f, 0.1F * f, -0.5F * f2);
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * f2));
        } else if (flag && flag5) {
            matrices.translate(0.8F * i * f, 0.3F * f, -0.5F * f2);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-20.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-70.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * f2));
        } else if (flag) {
            matrices.translate(-0.55F * i * f, -0.8F * f, -0.77F * f2);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(5.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(70.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(50.0F * f2));
        } else if (flag2) {
            matrices.translate(0.8F * i * f, 0.3F * f, -0.5F * f2);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-20.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-70.0F * f * i));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0F * f2));
        } else {
            matrices.translate(0.1F * i * f, 0.1F * f, -0.1F * f2);
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(-30.0F * f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-10.0F * f * i));
            matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(40.0F * f2));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(10.0F * f2 * i));
        }
    }
}
