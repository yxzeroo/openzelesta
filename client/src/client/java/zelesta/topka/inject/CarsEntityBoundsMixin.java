package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderer.class})
public abstract class CarsEntityBoundsMixin {
    @Inject(method = "getBoundingBox(Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Box;", at = @At("RETURN"), cancellable = true)
    private void zelesta$cars_mountBounds(Entity entity, CallbackInfoReturnable<Box> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == client.player && client.player != null && SpecHelper.visible()) {
            float partialTick = CompositeHelper.partialTick();
            if (SpecHelper.mounted() || !(SpecHelper.boarding(partialTick) <= 0.0F)) {
                Vec3d riderOffset = CompositeHelper.riderOffset(partialTick);
                Box returnValue = cir.getReturnValue();
                Box expand = returnValue.offset(riderOffset).expand(0.8 * client.player.getScale());
                cir.setReturnValue(returnValue.union(expand));
            }
        }
    }
}
