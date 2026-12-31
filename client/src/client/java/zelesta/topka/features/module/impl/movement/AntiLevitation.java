package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti Levitation",
    desc = "Blocks levitation",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class AntiLevitation extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Cancel", "Control");
    public final SliderSetting upSpeed = new SliderSetting(this, "Up speed", 0.1F, 0.01F, 1.0F, 0.01F)
        .setVisible(() -> this.mode.is("Control"));
    public final SliderSetting downSpeed = new SliderSetting(this, "Down speed", 0.1F, 0.01F, 1.0F, 0.01F)
        .setVisible(() -> this.mode.is("Control"));

    public static AntiLevitation get() {
        return Instance.get(AntiLevitation.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.hasStatusEffect(StatusEffects.LEVITATION)) {
                if (!mc.player.hasVehicle()) {
                    if (this.mode.is("Cancel")) {
                        mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
                        mc.player.fallDistance = 0.0;
                    } else {
                        StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.LEVITATION);
                        int i = statusEffect == null ? 0 : statusEffect.getAmplifier() + 1;
                        double d = 0.05 * (i + 1);
                        if (mc.options.jumpKey.isPressed()) {
                            mc.player
                                .setVelocity(
                                    mc.player.getVelocity().x,
                                    d * this.upSpeed.getValue().floatValue() * 10.0,
                                    mc.player.getVelocity().z
                                );
                        } else if (mc.options.sneakKey.isPressed()) {
                            mc.player
                                .setVelocity(
                                    mc.player.getVelocity().x,
                                    -d * this.downSpeed.getValue().floatValue() * 10.0,
                                    mc.player.getVelocity().z
                                );
                        } else {
                            mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
                        }

                        mc.player.fallDistance = 0.0;
                    }
                }
            }
        }
    }
}
