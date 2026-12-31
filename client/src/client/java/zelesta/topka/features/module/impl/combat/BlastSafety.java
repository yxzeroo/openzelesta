package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.player.ExplosionUtil;

@Environment(EnvType.CLIENT)
final class BlastSafety implements IMinecraft {
    private final SliderSetting maxSelfDamage;
    private final SliderSetting keepHealth;
    private final BooleanSetting protectFriends;
    private final SliderSetting maxFriendDamage;
    private final BooleanSetting pauseOnUse;
    private final BooleanSetting pauseMining;

    BlastSafety(Module module, float floatValue) {
        this.maxSelfDamage = new SliderSetting(module, "Max self damage", floatValue, 0.0F, 36.0F, 0.5F);
        this.keepHealth = new SliderSetting(module, "Keep health", 1.0F, 0.0F, 20.0F, 0.5F);
        this.protectFriends = new BooleanSetting(module, "Protect friends", true);
        this.maxFriendDamage = new SliderSetting(module, "Max friend damage", 4.0F, 0.0F, 20.0F, 0.5F)
            .setVisible(this.protectFriends::getValue);
        this.pauseOnUse = new BooleanSetting(module, "Pause on use", true);
        this.pauseMining = new BooleanSetting(module, "Pause mining", true);
    }

    boolean paused() {
        return mc.player == null
            || mc.world == null
            || mc.interactionManager == null
            || !mc.player.isAlive()
            || mc.player.isSpectator()
            || mc.currentScreen != null
            || AutoTotem.get().isSwapping()
            || this.pauseOnUse.getValue() && mc.player.isUsingItem()
            || this.pauseMining.getValue() && mc.interactionManager.isBreakingBlock();
    }

    boolean anchor(BlockPos pos) {
        return ExplosionUtil.anchorsExplode(pos) && this.isExplosionAcceptable(pos.toCenterPos(), 5.0F, pos);
    }

    boolean crystal(Vec3d vec) {
        return this.isExplosionAcceptable(vec, 6.0F, null);
    }

    private boolean isExplosionAcceptable(Vec3d vec, float f, BlockPos pos) {
        float f2 = ExplosionUtil.damage(vec, f, mc.player, pos);
        if (!BlastReadiness.acceptable(f2, this.maxSelfDamage.getValue(), health(mc.player), this.keepHealth.getValue())) {
            return false;
        } else if (!this.protectFriends.getValue()) {
            return true;
        } else {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player
                    && player.isAlive()
                    && !player.isSpectator()
                    && !player.isCreative()
                    && ExplosionUtil.inRange(vec, f, player)
                    && Client.get().friendManager().isFriend(player.getName().getString())) {
                    float f3 = ExplosionUtil.damage(vec, f, player, pos);
                    if (!BlastReadiness.acceptable(f3, this.maxFriendDamage.getValue(), health(player), 0.0F)) {
                        return false;
                    }
                }
            }

            return true;
        }
    }

    static float health(PlayerEntity player) {
        return player.getHealth() + player.getAbsorptionAmount();
    }
}
