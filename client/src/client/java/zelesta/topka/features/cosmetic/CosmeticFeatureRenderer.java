package zelesta.topka.features.cosmetic;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import zelesta.topka.features.cosmetic.backpack.BackpackCosmetic;
import zelesta.topka.features.cosmetic.cape.CapeCosmetic;
import zelesta.topka.features.cosmetic.cape.CapeSurface;
import zelesta.topka.features.cosmetic.cape.ClothSimulation;
import zelesta.topka.features.cosmetic.hat.HatCosmetic;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoRenderer;
import zelesta.topka.features.cosmetic.skin.HeadFit;
import zelesta.topka.features.cosmetic.skin.SkinAddon;
import zelesta.topka.features.cosmetic.skin.SkinAnimator;
import zelesta.topka.features.cosmetic.wings.Wing;
import zelesta.topka.features.module.impl.render.Capes;
import zelesta.topka.features.module.impl.render.Emotes;

@Environment(EnvType.CLIENT)
public final class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    static final float BODY_ATTACH_Y = -0.3F;
    private static final float BACKPACK_CHESTPLATE_OFFSET = 0.078125F;
    private static final float BACKPACK_WINGS_OFFSET = 0.1375F;
    private static final float HAT_HELMET_OFFSET = 0.03125F;
    private static final float SKIN_HAT_OFFSET = 0.5F;
    static final float SKIN_FEET_Y = -1.375F;
    private static final GeoRenderer GEO_RENDERER = new GeoRenderer();
    private static final SkinAnimator SKIN_ANIMATOR = new SkinAnimator();
    private static final float CAPE_CHESTPLATE_OFFSET = 0.1F;
    private static final CapeSurface CAPE_SURFACE = new CapeSurface();
    private static final BufferAllocator BUFFER_ALLOCATOR = new BufferAllocator(8192);
    private static RenderLayer pendingOutlineLayer;
    private static AnimatedStrip animatedStrip;
    private static boolean outlineCapeShapeOnly;
    private static int outlineCapeLight;

    public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    public static AbstractClientPlayerEntity cosmeticOwner(PlayerEntityRenderState playerEntityRenderState) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.world != null
                && client.player != null
                && playerEntityRenderState.id == client.player.getId()
                && !client.player.isInvisible()
                && !Emotes.isPlaying()
            ? client.player
            : null;
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        AbstractClientPlayerEntity player = cosmeticOwner(state);
        if (player != null) {
            PlayerEntityModel contextModel = this.getContextModel();
            SkinAddon skinAddon = CosmeticManager.equipped(CosmeticSlot.SKINS);
            HatCosmetic hatCosmetic = CosmeticManager.equipped(CosmeticSlot.HATS);
            if (skinAddon != null) {
                renderSkin(skinAddon, hatCosmetic, matrices, queue, light, contextModel, player);
            }

            Wing wingCosmetic = CosmeticManager.equipped(CosmeticSlot.WINGS);
            if (wingCosmetic != null) {
                renderOnPart(wingCosmetic.model, contextModel.body, -0.3F, 0.0F, matrices, queue, light, player);
            }

            BackpackCosmetic backpackCosmetic = CosmeticManager.equipped(CosmeticSlot.BACKPACKS);
            if (backpackCosmetic != null) {
                ItemStack equippedStack = player.getEquippedStack(EquipmentSlot.CHEST);
                if (!equippedStack.contains(DataComponentTypes.GLIDER)) {
                    EquippableComponent equippableComponent = equippedStack.get(DataComponentTypes.EQUIPPABLE);
                    float f = equippableComponent != null && equippableComponent.slot() == EquipmentSlot.CHEST ? BACKPACK_CHESTPLATE_OFFSET : 0.0F;
                    if (wingCosmetic != null) {
                        f = Math.max(f, BACKPACK_WINGS_OFFSET);
                    }

                    renderOnPart(backpackCosmetic.model, contextModel.body, -0.3F, f, matrices, queue, light, player);
                }
            }

            if (hatCosmetic != null && skinAddon == null) {
                float f2 = player.getEquippedStack(EquipmentSlot.HEAD).isEmpty() ? 0.0F : HAT_HELMET_OFFSET;
                renderOnPart(hatCosmetic.model, contextModel.head, f2, 0.0F, matrices, queue, light, player);
            }
        }
    }

    private static void renderSkin(
        SkinAddon skinAddon,
        HatCosmetic hatCosmetic,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        PlayerEntityModel playerEntityModel,
        AbstractClientPlayerEntity player
    ) {
        GeoModel model = skinAddon.model();
        if (model != null) {
            skinAddon.pose(model, SkinAddon.captureLimbs(playerEntityModel), SKIN_ANIMATOR, player);
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            matrices.translate(0.0F, SKIN_FEET_Y, 0.0F);
            orderedRenderCommandQueue.submitCustom(
                matrices,
                RenderLayers.entityTranslucent(skinAddon.texture),
                (entry, vertexConsumer) -> GEO_RENDERER.render(model, entry, vertexConsumer, i, 1.0F, 1.0F, 1.0F, 1.0F)
            );
            HeadFit headFit = skinAddon.headFit();
            if (hatCosmetic != null && headFit != null) {
                GEO_RENDERER.applyBoneChain(matrices, skinAddon.headBone());
                matrices.translate(headFit.centerX(), headFit.topY(), headFit.centerZ());
                matrices.scale(headFit.scale(), headFit.scale(), headFit.scale());
                submitAttached(hatCosmetic.model, -0.5F, 0.0F, matrices, orderedRenderCommandQueue, i, player);
            }

            matrices.pop();
        }
    }

    public static boolean renderCape(
        MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int i, PlayerEntityRenderState playerEntityRenderState, PlayerEntityModel playerEntityModel
    ) {
        AbstractClientPlayerEntity player = cosmeticOwner(playerEntityRenderState);
        if (player == null) {
            return false;
        } else {
            CapeCosmetic capeCosmetic = CosmeticManager.equipped(CosmeticSlot.CAPES);
            if (capeCosmetic != null) {
                return submitCape(
                    matrices, orderedRenderCommandQueue, i, playerEntityRenderState, playerEntityModel, player, capeCosmetic.layer(), capeCosmetic.outlineLayer(), capeCosmetic.strip, capeCosmetic.shaderLayer != null
                );
            } else {
                Capes capes = Capes.get();
                Identifier texture = capes == null ? null : capes.animatedCape();
                if (texture == null) {
                    return false;
                } else {
                    RenderLayer entityTranslucent = RenderLayers.entityTranslucent(texture);
                    return submitCape(matrices, orderedRenderCommandQueue, i, playerEntityRenderState, playerEntityModel, player, entityTranslucent, entityTranslucent, AnimatedStrip.STATIC, false);
                }
            }
        }
    }

    private static boolean submitCape(
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int outlineCapeLight2,
        PlayerEntityRenderState playerEntityRenderState,
        PlayerEntityModel playerEntityModel,
        AbstractClientPlayerEntity player,
        RenderLayer renderLayer,
        RenderLayer renderLayer3,
        AnimatedStrip animatedTexture,
        boolean outlineCapeShapeOnly2
    ) {
        ItemStack equippedStack = player.getEquippedStack(EquipmentSlot.CHEST);
        if (equippedStack.contains(DataComponentTypes.GLIDER)) {
            return false;
        } else {
            ClothSimulation simulation = CosmeticManager.capePhysics().simulation();
            float tickProgress = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
            boolean submergedInWater = player.isSubmergedInWater();
            matrices.push();
            playerEntityModel.getRootPart().applyTransform(matrices);
            playerEntityModel.body.applyTransform(matrices);
            if (!equippedStack.isEmpty()) {
                matrices.translate(0.0F, 0.0F, CAPE_CHESTPLATE_OFFSET);
            }

            int outlineColor = playerEntityRenderState.outlineColor;
            orderedRenderCommandQueue.submitCustom(matrices, renderLayer, (entry, vertexConsumer) -> {
                CAPE_SURFACE.buildSegments(entry.getPositionMatrix(), simulation, tickProgress, submergedInWater);
                emitCape(outlineCapeShapeOnly2, animatedTexture, vertexConsumer, outlineCapeLight2);
                if (outlineColor != 0) {
                    OutlineVertexConsumerProvider outlineVertexConsumers = MinecraftClient.getInstance().getBufferBuilders().getOutlineVertexConsumers();
                    outlineVertexConsumers.setColor(outlineColor);
                    CAPE_SURFACE.emitTextured(outlineVertexConsumers.getBuffer(renderLayer3), outlineCapeLight2, animatedTexture);
                    pendingOutlineLayer = renderLayer;
                    animatedStrip = animatedTexture;
                    outlineCapeShapeOnly = outlineCapeShapeOnly2;
                    outlineCapeLight = outlineCapeLight2;
                }
            });
            matrices.pop();
            return true;
        }
    }

    public static void drawCapeOverOutlines(Matrix4f matrix4f) {
        RenderLayer renderLayer = pendingOutlineLayer;
        pendingOutlineLayer = null;
        if (renderLayer != null) {
            Immediate immediate = VertexConsumerProvider.immediate(BUFFER_ALLOCATOR);
            Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
            modelViewStack.pushMatrix().mul(matrix4f);
            emitCape(outlineCapeShapeOnly, animatedStrip, immediate.getBuffer(renderLayer), outlineCapeLight);
            immediate.draw();
            modelViewStack.popMatrix();
        }
    }

    private static void emitCape(boolean flag2, AnimatedStrip animatedTexture, VertexConsumer vertexConsumer, int i) {
        if (flag2) {
            CAPE_SURFACE.emitShape(vertexConsumer);
        } else {
            CAPE_SURFACE.emitTextured(vertexConsumer, i, animatedTexture);
        }
    }

    public static boolean hidesVanillaModel(Object object) {
        return object instanceof PlayerEntityRenderState playerEntityRenderState
            && cosmeticOwner(playerEntityRenderState) != null
            && CosmeticManager.equipped(CosmeticSlot.SKINS) != null;
    }

    private static void renderOnPart(
        AttachedModel attachedModel,
        ModelPart modelPart,
        float f,
        float f2,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int i,
        AbstractClientPlayerEntity player
    ) {
        matrices.push();
        applyPartTransform(matrices, modelPart);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
        submitAttached(attachedModel, f, f2, matrices, orderedRenderCommandQueue, i, player);
        matrices.pop();
    }

    private static void submitAttached(
        AttachedModel attachedModel,
        float f,
        float f2,
        MatrixStack matrices,
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        int light,
        AbstractClientPlayerEntity player
    ) {
        matrices.push();
        matrices.translate(attachedModel.offsetX, attachedModel.offsetY + f, attachedModel.offsetZ + f2);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(attachedModel.rotationY));
        matrices.scale(attachedModel.scale, attachedModel.scale, attachedModel.scale);
        orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.entityTranslucent(attachedModel.texture), (entry, vertexConsumer) -> {
            GeoModel geoModel = attachedModel.pose(player);
            if (geoModel != null) {
                GEO_RENDERER.render(geoModel, entry, vertexConsumer, light, 1.0F, 1.0F, 1.0F, 1.0F, attachedModel.strip.vScale(), attachedModel.strip.vOffset());
            }
        });
        matrices.pop();
    }

    private static void applyPartTransform(MatrixStack matrices, ModelPart modelPart) {
        matrices.translate(modelPart.originX / 16.0F, modelPart.originY / 16.0F, modelPart.originZ / 16.0F);
        if (modelPart.roll != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(modelPart.roll));
        }

        if (modelPart.yaw != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(modelPart.yaw));
        }

        if (modelPart.pitch != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(modelPart.pitch));
        }
    }
}
