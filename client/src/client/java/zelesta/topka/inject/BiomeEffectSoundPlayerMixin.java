package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.BiomeEffectSoundPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.utils.player.RegionLoader;

@Environment(EnvType.CLIENT)
@Mixin({BiomeEffectSoundPlayer.class})
public class BiomeEffectSoundPlayerMixin {
    @ModifyExpressionValue(
        method = {"tick()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getEntityPos()Lnet/minecraft/util/math/Vec3d;"
        )},
        require = 0
    )
    private Vec3d spectator$ambientPos(Vec3d vec) {
        Entity target2 = RegionLoader.getTarget();
        return target2 != null ? target2.getEntityPos() : vec;
    }

    @ModifyExpressionValue(
        method = {"method_75840(Lnet/minecraft/world/World;Lnet/minecraft/sound/BiomeMoodSound;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getX()D"
        )},
        require = 0
    )
    private double spectator$moodX(double d) {
        Entity target2 = RegionLoader.getTarget();
        return target2 != null ? target2.getX() : d;
    }

    @ModifyExpressionValue(
        method = {"method_75840(Lnet/minecraft/world/World;Lnet/minecraft/sound/BiomeMoodSound;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getEyeY()D"
        )},
        require = 0
    )
    private double spectator$moodY(double d) {
        Entity target2 = RegionLoader.getTarget();
        return target2 != null ? target2.getEyeY() : d;
    }

    @ModifyExpressionValue(
        method = {"method_75840(Lnet/minecraft/world/World;Lnet/minecraft/sound/BiomeMoodSound;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getZ()D"
        )},
        require = 0
    )
    private double spectator$moodZ(double d) {
        Entity target2 = RegionLoader.getTarget();
        return target2 != null ? target2.getZ() : d;
    }
}
