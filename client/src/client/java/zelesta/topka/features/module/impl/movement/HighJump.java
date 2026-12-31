package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.Box;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "High Jump",
    category = Category.MOVEMENT,
    desc = "Higher jump boost"
)
@Environment(EnvType.CLIENT)
public class HighJump extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Vertical", "Long", "Jump boost", "Boat");
    private final SliderSetting motion = new SliderSetting(this, "Motion", 1.0F, 0.5F, 2.0F, 0.05F)
        .setVisible(() -> this.mode.is("Vertical"));
    private final SliderSetting boost = new SliderSetting(this, "Boost", 1.5F, 1.0F, 4.0F, 0.05F).setVisible(() -> this.mode.is("Long"));
    private final SliderSetting amplifier = new SliderSetting(this, "Amplifier", 6.0F, 1.0F, 30.0F, 1.0F)
        .setVisible(() -> this.mode.is("Jump boost"));
    private final SliderSetting boatBoost = new SliderSetting(this, "Boat boost", 0.82F, 0.3F, 1.5F, 0.01F)
        .setVisible(() -> this.mode.is("Boat"));
    private int jumpBoostTicks;
    private boolean boatJumped;

    public static HighJump get() {
        return Instance.get(HighJump.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.jumpBoostTicks = 0;
        this.boatJumped = false;
        if (mc.player != null && this.mode.is("Jump boost")) {
            mc.player.removeStatusEffect(StatusEffects.JUMP_BOOST);
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Boat")) {
                this.boatJump();
            } else if (this.mode.is("Jump boost")) {
                StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.JUMP_BOOST);
                if (statusEffect == null || statusEffect.getDuration() < 2) {
                    mc.player
                        .addStatusEffect(
                            new StatusEffectInstance(
                                StatusEffects.JUMP_BOOST, 200, this.amplifier.getValue().intValue() - 1, true, false, false
                            )
                        );
                }
            } else if (mc.player.isOnGround() && mc.player.fallDistance <= 0.0) {
                this.jumpBoostTicks = 0;
            } else {
                if (this.jumpBoostTicks < 5 && mc.player.getVelocity().y > 0.0) {
                    this.jumpBoostTicks++;
                    if (this.mode.is("Vertical")) {
                        mc.player.setVelocity(mc.player.getVelocity().x, this.motion.getValue().floatValue(), mc.player.getVelocity().z);
                    } else {
                        double d = Math.sqrt(
                            mc.player.getVelocity().x * mc.player.getVelocity().x + mc.player.getVelocity().z * mc.player.getVelocity().z
                        );
                        if (d < 1.0E-4) {
                            return;
                        }

                        double d2 = d * this.boost.getValue().floatValue() / d;
                        mc.player
                            .setVelocity(mc.player.getVelocity().x * d2, mc.player.getVelocity().y, mc.player.getVelocity().z * d2);
                    }
                }
            }
        }
    }

    private void boatJump() {
        if (mc.player.getVehicle() == null) {
            Box expand = mc.player.getBoundingBox().expand(1.0);
            boolean flag2 = false;

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof AbstractBoatEntity abstractBoatEntity && !abstractBoatEntity.hasPassenger(mc.player) && abstractBoatEntity.getBoundingBox().intersects(expand)) {
                    flag2 = true;
                    break;
                }
            }

            if (mc.player.isOnGround()) {
                if (flag2 && mc.options.jumpKey.isPressed() && !this.boatJumped) {
                    mc.player.setVelocity(mc.player.getVelocity().x, this.boatBoost.getValue().floatValue(), mc.player.getVelocity().z);
                    this.boatJumped = true;
                }
            } else {
                this.boatJumped = false;
            }
        }
    }
}
