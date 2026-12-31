package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.cosmetic.CosmeticFeatureRenderer;
import zelesta.topka.features.module.impl.render.BabyMod;
import zelesta.topka.features.module.impl.render.LiquidArmor;
import zelesta.topka.features.module.impl.render.SeeInvisibles;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntityRenderer.class})
public abstract class LivingEntityRendererMixin {
    @Unique
    private static final Map<LivingEntityRenderState, Float> zelesta$ghostAlpha = new WeakHashMap<>();
    @Unique
    private boolean zelesta$babyScaleApplied;

    @Shadow
    protected abstract Identifier getTexture(LivingEntityRenderState livingEntityRenderState);

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$revealInvisible(LivingEntity entity, LivingEntityRenderState livingEntityRenderState, float f, CallbackInfo ci) {
        SeeInvisibles seeInvisibles = SeeInvisibles.get();
        boolean flag = entity instanceof PlayerEntity || seeInvisibles != null && seeInvisibles.armorStands.getValue() && entity instanceof ArmorStandEntity;
        if (seeInvisibles != null && seeInvisibles.isEnabled() && flag && entity != MinecraftClient.getInstance().player && entity.isInvisible()) {
            float alpha = seeInvisibles.alpha.getValue();
            if (alpha >= 1.0F) {
                zelesta$ghostAlpha.remove(livingEntityRenderState);
            } else {
                zelesta$ghostAlpha.put(livingEntityRenderState, alpha);
            }

            livingEntityRenderState.invisible = false;
        } else {
            zelesta$ghostAlpha.remove(livingEntityRenderState);
        }
    }

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V"},
        at = {@At("TAIL")},
        require = 1
    )
    private void zelesta$trackArmorWearer(LivingEntity entity, LivingEntityRenderState livingEntityRenderState, float f, CallbackInfo ci) {
        LiquidArmor liquidArmor = LiquidArmor.getInstance();
        if (liquidArmor != null && liquidArmor.isEnabled()) {
            liquidArmor.trackWearer(entity, livingEntityRenderState);
        }
    }

    @Inject(
        method = {"getRenderLayer(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/render/RenderLayer;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$ghostLayer(
        LivingEntityRenderState livingEntityRenderState, boolean flag, boolean flag2, boolean flag3, CallbackInfoReturnable<RenderLayer> cir
    ) {
        Float f = zelesta$ghostAlpha.get(livingEntityRenderState);
        if (f != null) {
            cir.setReturnValue(RenderLayers.ITEM_ENTITY_TRANSLUCENT_CULL.apply(this.getTexture(livingEntityRenderState)));
        }
    }

    @Inject(
        method = {"getMixColor(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)I"},
        at = {@At("TAIL")},
        cancellable = true
    )
    private void zelesta$ghostColor(LivingEntityRenderState livingEntityRenderState, CallbackInfoReturnable<Integer> cir) {
        Float f = zelesta$ghostAlpha.get(livingEntityRenderState);
        if (f != null) {
            int i = Math.round(f * 255.0F) & 0xFF;
            cir.setReturnValue(cir.getReturnValue() & 16777215 | i << 24);
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$babyScaleStart(
        LivingEntityRenderState livingEntityRenderState, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean flag = client.player != null && livingEntityRenderState instanceof PlayerEntityRenderState playerEntityRenderState && playerEntityRenderState.id == client.player.getId();
        float x = livingEntityRenderState instanceof PlayerEntityRenderState ? BabyMod.scaleFor(flag) : 1.0F;
        this.zelesta$babyScaleApplied = x != 1.0F;
        if (this.zelesta$babyScaleApplied) {
            matrices.push();
            matrices.scale(x, x, x);
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At("RETURN")}
    )
    private void zelesta$babyScaleEnd(
        LivingEntityRenderState livingEntityRenderState, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, CameraRenderState cameraRenderState, CallbackInfo ci
    ) {
        if (this.zelesta$babyScaleApplied) {
            matrices.pop();
            this.zelesta$babyScaleApplied = false;
        }
    }

    @WrapWithCondition(
        method = {"render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
        )}
    )
    private boolean zelesta$hideBodyUnderCosmeticSkin(
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        Model<?> model,
        Object object,
        MatrixStack matrices,
        RenderLayer renderLayer,
        int i,
        int i2,
        int i3,
        Sprite sprite,
        int i4,
        CrumblingOverlayCommand crumblingOverlayCommand
    ) {
        return !CosmeticFeatureRenderer.hidesVanillaModel(object);
    }
}
