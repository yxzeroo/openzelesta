package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.other.utils.render.HandPatternRenderer;

@Environment(EnvType.CLIENT)
@Pseudo
@Mixin(
    targets = {"net/raphimc/immediatelyfast/feature/core/BatchableBufferSource"}
)
public class ImmediatelyFastBatchingMixin {
    @Inject(method = {"getBuffer", "method_73477"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void zelesta$handPattern(RenderLayer renderLayer, CallbackInfoReturnable<VertexConsumer> cir) {
        VertexConsumer vertexConsumer = HandPatternRenderer.substitute((VertexConsumerProvider)this, renderLayer);
        if (vertexConsumer != null) {
            cir.setReturnValue(vertexConsumer);
        }
    }
}
