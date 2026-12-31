package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
final class BlastTargets implements IMinecraft {
    private final ModeSetting targetPriority;

    BlastTargets(Module module) {
        this.targetPriority = new ModeSetting(module, "Target priority", "Nearest", "Low health", "Crosshair");
    }

    PlayerEntity find(float f) {
        PlayerEntity player = null;
        double maxValue = Double.MAX_VALUE;
        double maxValue2 = Double.MAX_VALUE;

        for (PlayerEntity player2 : mc.world.getPlayers()) {
            double squaredDistanceTo = player2.squaredDistanceTo(mc.player);
            if (player2 != mc.player
                && !(squaredDistanceTo > f * f)
                && player2.isAlive()
                && !player2.isCreative()
                && !player2.isSpectator()
                && !Client.get().friendManager().isFriend(player2.getName().getString())) {
                double health = squaredDistanceTo;
                if (this.targetPriority.is("Low health")) {
                    health = BlastSafety.health(player2);
                }

                if (this.targetPriority.is("Crosshair")) {
                    health = -mc.player
                        .getRotationVec(1.0F)
                        .dotProduct(player2.getBoundingBox().getCenter().subtract(mc.player.getEyePos()).normalize());
                }

                if (health < maxValue || health == maxValue && squaredDistanceTo < maxValue2) {
                    player = player2;
                    maxValue = health;
                    maxValue2 = squaredDistanceTo;
                }
            }
        }

        return player;
    }
}
