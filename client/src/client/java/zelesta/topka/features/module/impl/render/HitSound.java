package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.DelimiterSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.SoundUtil;

@ModuleInfo(
    name = "Hit Sound",
    category = Category.RENDER,
    desc = "Custom hit sound"
)
@Environment(EnvType.CLIENT)
public class HitSound extends Module {
    private final ModeSetting sound = new ModeSetting(
        this,
        "Sound",
        "Orb",
        "Levelup",
        "Pop",
        "Meow",
        "Glass",
        "Bell",
        "Bubble",
        "Drum",
        "Chime",
        "Slime",
        "Pickup",
        "UwU",
        "Bonk",
        "Bonk 2",
        "Signal",
        "Screenshot",
        "Screenshot 2",
        "Oplata",
        "Aura"
    );
    private final BooleanSetting onlyCrits = new BooleanSetting(this, "Only crits", false);
    private final BooleanSetting critSound = new BooleanSetting(this, "Crit sound", false);
    public final BooleanSetting suppressVanilla = new BooleanSetting(this, "Suppress attack sounds", false);
    private final SliderSetting hitWindow = new SliderSetting(this, "Hit window", 0.0F, 0.0F, 1500.0F, 50.0F)
        .setVisible(() -> !this.sound.is("Meow"));
    private long lastHitTime;
    private final SliderSetting volume = new SliderSetting(this, "Volume", 80.0F, 1.0F, 100.0F, 1.0F);
    private final SliderSetting pitch = new SliderSetting(this, "Pitch", 1.0F, 0.5F, 2.0F, 0.05F);
    public final DelimiterSetting vanillaTitle = new DelimiterSetting(this, "Vanilla sounds");
    public final SliderSetting sweepVolume = new SliderSetting(this, "Sweep volume", 1.0F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting critVolume = new SliderSetting(this, "Crit volume", 1.0F, 0.0F, 2.0F, 0.05F);
    public final SliderSetting knockbackVolume = new SliderSetting(this, "Knockback volume", 1.0F, 0.0F, 2.0F, 0.05F);

    public static HitSound get() {
        return Instance.get(HitSound.class);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null) {
            if (event.getTarget() instanceof LivingEntity) {
                if (!this.onlyCrits.getValue() || this.isCriticalHit()) {
                    if (!(this.hitWindow.getValue() > 0.0F)
                        || System.currentTimeMillis() - this.lastHitTime >= this.hitWindow.getValue().longValue()) {
                        this.lastHitTime = System.currentTimeMillis();
                        if (this.critSound.getValue() && this.isCriticalHit()) {
                            mc.world
                                .playSound(
                                    mc.player,
                                    mc.player.getBlockPos(),
                                    SoundEvents.ENTITY_PLAYER_LEVELUP,
                                    SoundCategory.MASTER,
                                    this.volume.getValue() / 100.0F,
                                    1.25F
                                );
                        } else if (this.sound.getValue().equals("Meow")) {
                            SoundUtil.playSound_wav("meow", this.volume.getValue() / 100.0F, this.pitch.getValue());
                        } else {
                            String soundFileName = this.soundFileName();
                            if (soundFileName != null) {
                                mc.world
                                    .playSound(
                                        mc.player,
                                        mc.player.getBlockPos(),
                                        SoundEvent.of(Identifier.of("client", "hits/" + soundFileName)),
                                        SoundCategory.MASTER,
                                        this.volume.getValue() / 100.0F,
                                        this.pitch.getValue()
                                    );
                            } else {
                                SoundEvent soundEvent = switch (this.sound.getValue()) {
                                    case "Pickup" -> SoundEvents.ENTITY_ITEM_PICKUP;
                                    case "Pop" -> SoundEvents.ENTITY_CHICKEN_EGG;
                                    case "Bell" -> SoundEvents.BLOCK_BELL_RESONATE;
                                    case "Drum" -> SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value();
                                    case "Chime" -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
                                    case "Glass" -> SoundEvents.BLOCK_GLASS_BREAK;
                                    case "Slime" -> SoundEvents.BLOCK_SLIME_BLOCK_BREAK;
                                    case "Levelup" -> SoundEvents.ENTITY_PLAYER_LEVELUP;
                                    case "Bubble" -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
                                    default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                                };
                                mc.world
                                    .playSound(
                                        mc.player,
                                        mc.player.getBlockPos(),
                                        soundEvent,
                                        SoundCategory.MASTER,
                                        this.volume.getValue() / 100.0F,
                                        this.pitch.getValue()
                                    );
                            }
                        }
                    }
                }
            }
        }
    }

    private String soundFileName() {
        switch (this.sound.getValue()) {
            case "Oplata":
                return "oplata";
            case "Signal":
                return "signal";
            case "Screenshot 2":
                return "screenshot2";
            case "UwU":
                return "uwu";
            case "Aura":
                return "aura";
            case "Bonk":
                return "bonk";
            case "Screenshot":
                return "screenshot";
            case "Bonk 2":
                return "bonk2";
        }

        return null;
    }

    private boolean isCriticalHit() {
        return mc.player.fallDistance > 0.0
            && !mc.player.isOnGround()
            && !mc.player.isTouchingWater()
            && !mc.player.isClimbing()
            && !mc.player.hasVehicle();
    }
}
