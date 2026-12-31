package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.SmoothCamera;

@Environment(EnvType.CLIENT)
@Mixin({AbstractClientPlayerEntity.class})
public class RemovalsFovMixin {
    @ModifyReturnValue(method = "getFovMultiplier(ZF)F", at = @At("RETURN"), require = 1)
    private float zelesta$noDynamicFov(float heldFov) {
        if (Removals.hides("Dynamic FOV")) {
            return 1.0F;
        }

        SmoothCamera smoothCamera = SmoothCamera.get();
        return smoothCamera != null ? smoothCamera.stabilizeFov(heldFov) : heldFov;
    }
}
