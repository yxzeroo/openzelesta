package zelesta.topka.features.module.impl.movement;

import java.util.LinkedList;
import java.util.Optional;
import java.util.Queue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "TridentFly",
    desc = "Riptide flight boost",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class TridentFly extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Motion", "Factor", "Velocity");
    public final SliderSetting factor = new SliderSetting(this, "Factor", 1.0F, 0.1F, 20.0F, 0.1F);
    public final SliderSetting cooldown = new SliderSetting(this, "Cooldown", 10.0F, 0.0F, 20.0F, 1.0F);
    public final BooleanSetting anyWeather = new BooleanSetting(this, "AnyWeather", true);
    public final SliderSetting velocityMultiplier = new SliderSetting(this, "Velocity multiplier", 1.05F, 1.0F, 1.2F, 0.01F)
        .setVisible(() -> this.mode.is("Velocity"));
    public final BooleanSetting blink = new BooleanSetting(this, "Blink", false).setVisible(() -> !this.mode.is("Velocity"));
    public final SliderSetting blinkDelay = new SliderSetting(this, "Blink Delay", 5.0F, 0.0F, 10.0F, 1.0F)
        .setVisible(() -> this.blink.getValue());
    public final SliderSetting blinkDuration = new SliderSetting(this, "Blink Duration", 400.0F, 1.0F, 1000.0F, 10.0F)
        .setVisible(() -> this.blink.getValue());
    private final Queue<Packet<?>> blinkPackets = new LinkedList<>();
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private boolean releasingPackets = false;
    private boolean blinking = false;
    private boolean blinkScheduled = false;
    private int lastUseAge = Integer.MIN_VALUE;

    public static TridentFly get() {
        return Instance.get(TridentFly.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.blinking = false;
        this.blinkScheduled = false;
        this.releaseHeldPackets();
    }

    @EventHandler
    public void onUseItem(UsingItemEvent event) {
        if (event.getType() == -1 && mc.player != null && mc.world != null) {
            if (mc.player.getMainHandStack().getItem() instanceof TridentItem) {
                if (this.lastUseAge == Integer.MIN_VALUE || !(mc.player.age - this.lastUseAge < this.cooldown.getValue())) {
                    Optional<RegistryEntry.Reference<Enchantment>> entry = mc.world
                        .getRegistryManager()
                        .getOrThrow(RegistryKeys.ENCHANTMENT)
                        .getEntry(Enchantments.RIPTIDE.getValue());
                    int i = entry.<Integer>map(enchantment -> EnchantmentHelper.getLevel(enchantment, mc.player.getMainHandStack())).orElse(0);
                    if (i > 0) {
                        if (this.anyWeather.getValue() || mc.player.isTouchingWaterOrRain()) {
                            float yaw = mc.player.getYaw();
                            float pitch = mc.player.getPitch();
                            float f = -MathHelper.sin(yaw * (float) (Math.PI / 180.0))
                                * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
                            float f2 = -MathHelper.sin(pitch * (float) (Math.PI / 180.0));
                            float f3 = MathHelper.cos(yaw * (float) (Math.PI / 180.0))
                                * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
                            float f4 = MathHelper.sqrt(f * f + f2 * f2 + f3 * f3);
                            float f5 = this.mode.is("Factor")
                                ? this.factor.getValue() * 3.0F * ((1.0F + i) / 4.0F)
                                : this.factor.getValue();
                            mc.player.setVelocity(f * f5 / f4, f2 * f5 / f4, f3 * f5 / f4);
                            this.lastUseAge = mc.player.age;
                            if (this.blink.getValue()) {
                                this.blinkScheduled = true;
                                this.reloadTimer.reset();
                            }

                            event.cancel();
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            if (this.mode.is("Velocity")) {
                this.boostGlide();
            } else {
                if (this.blinkScheduled && this.reloadTimer.finished(this.blinkDelay.getValue() * 1000.0F)) {
                    this.blinkScheduled = false;
                    this.blinking = true;
                    this.reloadTimer.reset();
                }

                if (this.blinking && this.reloadTimer.finished(this.blinkDuration.getValue().floatValue())) {
                    this.blinking = false;
                    this.releaseHeldPackets();
                }
            }
        }
    }

    private void boostGlide() {
        if (mc.player.isGliding()) {
            Vec3d velocity = mc.player.getVelocity();
            if (Math.abs(velocity.y) > 0.1) {
                double d = this.velocityMultiplier.getValue().floatValue() + Math.random() * 0.01;
                mc.player.setVelocity(velocity.x * d, velocity.y, velocity.z * d);
                if (mc.player.horizontalCollision) {
                    mc.player.setVelocity(velocity.x * 0.95, velocity.y, velocity.z * 0.95);
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() && !this.releasingPackets && this.blinking && mc.player != null) {
            Packet<?> packet = event.getPacket();
            if (packet instanceof PlayerMoveC2SPacket
                || packet instanceof PlayerInteractEntityC2SPacket
                || packet instanceof PlayerInteractBlockC2SPacket
                || packet instanceof PlayerInteractItemC2SPacket) {
                this.blinkPackets.add(packet);
                event.cancel();
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private void resetState() {
        this.blinkPackets.clear();
        this.blinking = false;
        this.blinkScheduled = false;
        this.lastUseAge = Integer.MIN_VALUE;
    }

    private void releaseHeldPackets() {
        if (!this.releasingPackets && !this.blinkPackets.isEmpty() && mc.player != null && mc.player.networkHandler != null) {
            this.releasingPackets = true;

            Packet<?> packet;
            try {
                while ((packet = this.blinkPackets.poll()) != null) {
                    mc.player.networkHandler.sendPacket(packet);
                }
            } finally {
                this.releasingPackets = false;
            }
        }
    }
}
