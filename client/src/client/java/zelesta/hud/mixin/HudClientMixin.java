package zelesta.hud.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.hud.util.SystemStats;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public abstract class HudClientMixin {
    @ModifyExpressionValue(
        method = {"render(Z)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/debug/DebugHudProfile;isEntryVisible(Lnet/minecraft/util/Identifier;)Z"
        )},
        require = 1,
        allow = 1
    )
    private boolean zelesta$measureGpuForHud(boolean flag) {
        return flag || SystemStats.gpuMeasurementWanted();
    }
}
