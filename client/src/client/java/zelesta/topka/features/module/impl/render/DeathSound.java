package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.SoundUtil;

@ModuleInfo(
    name = "Death Sound",
    desc = "Plays a sound when you die",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class DeathSound extends Module {
    private final ModeSetting sound = new ModeSetting(
        this, "Sound", "Aura", "Bonk", "Bonk 2", "Oplata", "Screenshot", "Screenshot 2", "Signal", "Uwu"
    );
    private final SliderSetting volume = new SliderSetting(this, "Volume", 100.0F, 10.0F, 200.0F, 5.0F);
    private final SliderSetting pitch = new SliderSetting(this, "Pitch", 1.0F, 0.5F, 2.0F, 0.05F);
    private boolean wasDead;

    public static DeathSound get() {
        return Instance.get(DeathSound.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.wasDead = false;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            boolean dead = mc.player.isDead();
            if (dead && !this.wasDead) {
                SoundUtil.playHitSound(SoundUtil.hitFile(this.sound.getValue()), this.volume.getValue() / 100.0F, this.pitch.getValue());
            }

            this.wasDead = dead;
        }
    }
}
