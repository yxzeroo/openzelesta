package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;

@Environment(EnvType.CLIENT)
@Mixin({CapeFeatureRenderer.class})
public abstract class CarsCapeMixin {
    @Shadow
    @Final
    private BipedEntityModel<PlayerEntityRenderState> model;

    @WrapOperation(
        method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
        )}
    )
    private void zelesta$cars_cape(
        OrderedRenderCommandQueue orderedRenderCommandQueue,
        Model<?> model,
        Object object,
        MatrixStack matrices,
        RenderLayer renderLayer,
        int i,
        int i2,
        int i3,
        @Nullable CrumblingOverlayCommand crumblingOverlayCommand,
        Operation<Void> original
    ) {
        if (!(object instanceof PlayerEntityRenderState playerEntityRenderState && CompositeHelper.inClosedCabin(playerEntityRenderState))) {
            original.call(orderedRenderCommandQueue, model, object, matrices, renderLayer, i, i2, i3, crumblingOverlayCommand);
        }
    }
}
