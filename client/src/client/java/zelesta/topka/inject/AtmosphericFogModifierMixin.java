package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.CustomFog;

@Environment(EnvType.CLIENT)
@Mixin({AtmosphericFogModifier.class})
public class AtmosphericFogModifierMixin {
    @Inject(
        method = {"applyStartEndModifier(Lnet/minecraft/client/render/fog/FogData;Lnet/minecraft/client/render/Camera;Lnet/minecraft/client/world/ClientWorld;FLnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("RETURN")}
    )
    private void onApplyStartEnd(FogData fogData, Camera camera, ClientWorld clientWorld, float f, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        CustomFog customFog = CustomFog.get();
        if (customFog != null && customFog.paintsVanilla()) {
            float distance = customFog.distance.getValue();
            float environmentalEnd = Math.max(4.0F, distance);
            fogData.environmentalStart = customFog.fogStart(environmentalEnd, distance);
            fogData.environmentalEnd = environmentalEnd;
            if (customFog.affectSky.getValue()) {
                fogData.skyEnd = customFog.skyEnd(environmentalEnd);
                fogData.cloudEnd = environmentalEnd;
            } else {
                fogData.skyEnd = 1000000.0F;
                fogData.cloudEnd = 1000000.0F;
            }
        }
    }
}
