package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import zelesta.topka.features.module.impl.player.NoPush;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntity.class})
public abstract class LivingEntityTravelMixin {
    @Redirect(
        method = {"travel(Lnet/minecraft/util/math/Vec3d;)V", "travelGliding(Lnet/minecraft/util/math/Vec3d;)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;updateMovementInFluid(Lnet/minecraft/registry/tag/TagKey;D)Z"
        ),
        require = 0
    )
    private boolean zelesta$noFluidPush(Entity entity, TagKey<Fluid> tag, double speed) {
        if (entity == MinecraftClient.getInstance().player) {
            NoPush noPush = NoPush.get();
            if (noPush != null && noPush.isEnabled()) {
                if (tag == FluidTags.WATER && noPush.water.getValue()) {
                    return false;
                }

                if (tag == FluidTags.LAVA && noPush.lava.getValue()) {
                    return false;
                }
            }
        }

        return entity.updateMovementInFluid(tag, speed);
    }
}
