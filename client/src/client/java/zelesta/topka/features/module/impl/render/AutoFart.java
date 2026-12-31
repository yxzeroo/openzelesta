package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.SoundUtil;

@ModuleInfo(
    name = "SneakFart",
    desc = "Sneak fart effects",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class AutoFart extends Module {
    private final ModeSetting trigger = new ModeSetting(this, "Trigger", "Sneak start", "While sneaking");
    private final SliderSetting interval = new SliderSetting(this, "Interval", 0.5F, 0.1F, 3.0F, 0.1F)
        .setVisible(() -> this.trigger.is("While sneaking"));
    private final ModeSetting particle = new ModeSetting(this, "Particle", "Cloud", "Poof", "Smoke", "Sneeze");
    private final SliderSetting amount = new SliderSetting(this, "Amount", 8.0F, 1.0F, 30.0F, 1.0F);
    private final SliderSetting offset = new SliderSetting(this, "Offset", 0.3F, 0.0F, 1.0F, 0.05F);
    private final SliderSetting volume = new SliderSetting(this, "Volume", 1.0F, 0.0F, 1.0F, 0.05F);
    private final SliderSetting pitch = new SliderSetting(this, "Pitch", 1.0F, 0.5F, 2.0F, 0.05F);
    private static final String PIERD = "pierd";
    private boolean wasSneaking;
    private int ticks;

    public static AutoFart get() {
        return Instance.get(AutoFart.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.wasSneaking = mc.player != null && mc.player.isSneaking();
        this.ticks = 0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.wasSneaking = false;
        this.ticks = 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            boolean sneaking = mc.player.isSneaking();
            if (!sneaking) {
                this.wasSneaking = false;
                this.ticks = 0;
            } else {
                boolean flag2 = this.trigger.is("Sneak start") ? !this.wasSneaking : ++this.ticks >= this.getIntervalTicks();
                if (flag2) {
                    this.ticks = 0;
                    this.fart();
                }

                this.wasSneaking = true;
            }
        } else {
            this.wasSneaking = false;
            this.ticks = 0;
        }
    }

    private int getIntervalTicks() {
        return Math.max(1, (int)(this.interval.getValue() * 20.0F));
    }

    private void fart() {
        SoundUtil.playSound_wav(PIERD, this.volume.getValue(), this.pitch.getValue());
        float f = mc.player.getYaw() * (float) (Math.PI / 180.0);
        double d = Math.sin(f);
        double d2 = -Math.cos(f);
        Vec3d entityPos = mc.player.getEntityPos();
        double floatValue = this.offset.getValue().floatValue();
        double d3 = entityPos.x + d * floatValue;
        double d4 = entityPos.y + mc.player.getHeight() * 0.35;
        double d5 = entityPos.z + d2 * floatValue;
        SimpleParticleType parameters = switch (this.particle.getValue()) {
            case "Sneeze" -> ParticleTypes.SNEEZE;
            case "Poof" -> ParticleTypes.POOF;
            case "Smoke" -> ParticleTypes.SMOKE;
            default -> ParticleTypes.CLOUD;
        };
        int intValue = this.amount.getValue().intValue();

        for (int i = 0; i < intValue; i++) {
            mc.particleManager
                .addParticle(
                    parameters,
                    d3 + (mc.world.random.nextDouble() - 0.5) * 0.2,
                    d4 + (mc.world.random.nextDouble() - 0.5) * 0.2,
                    d5 + (mc.world.random.nextDouble() - 0.5) * 0.2,
                    d * 0.05,
                    0.01,
                    d2 * 0.05
                );
        }
    }
}
