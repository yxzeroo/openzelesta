package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ElytraPhysics;

@ModuleInfo(
    name = "Super Firework",
    category = Category.MOVEMENT,
    desc = "Stronger firework boost"
)
@Environment(EnvType.CLIENT)
public class SuperFirework extends Module {
    private final BooleanSetting strongerBoost = new BooleanSetting(this, "Stronger boost", true);
    private final BooleanSetting preferLongRockets = new BooleanSetting(this, "Prefer long rockets", false);
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Simple", "Angled", "Grim").setVisible(this.strongerBoost::getValue);
    private final SliderSetting boost = new SliderSetting(this, "Boost", 2.0F, 1.1F, 5.0F, 0.1F)
        .setVisible(() -> this.strongerBoost.getValue() && (this.mode.is("Simple") || this.mode.is("Grim")));
    private final SliderSetting boostCapBS = new SliderSetting(this, "Boost cap (b/s)", 0.0F, 0.0F, 100.0F, 1.0F)
        .setVisible(this.strongerBoost::getValue);
    private final BooleanSetting autoRescale = new BooleanSetting(this, "Auto rescale", true)
        .setVisible(() -> this.strongerBoost.getValue() && this.mode.is("Grim"));
    private final SliderSetting rescaleAmount = new SliderSetting(this, "Rescale amount", 2.0F, 0.5F, 5.0F, 0.05F)
        .setVisible(() -> this.mode.is("Grim") && this.autoRescale.getValue());
    private final SliderSetting xz05 = this.angleSlider("XZ 0-5");
    private final SliderSetting xz510 = this.angleSlider("XZ 5-10");
    private final SliderSetting xz1015 = this.angleSlider("XZ 10-15");
    private final SliderSetting xz1520 = this.angleSlider("XZ 15-20");
    private final SliderSetting xz2025 = this.angleSlider("XZ 20-25");
    private final SliderSetting xz2530 = this.angleSlider("XZ 25-30");
    private final SliderSetting xz3035 = this.angleSlider("XZ 30-35");
    private final SliderSetting xz3540 = this.angleSlider("XZ 35-40");
    private final SliderSetting xz4045 = this.angleSlider("XZ 40-45");
    private final SliderSetting y05 = this.angleSlider("Y 0-5");
    private final SliderSetting y510 = this.angleSlider("Y 5-10");
    private final SliderSetting y1015 = this.angleSlider("Y 10-15");
    private final SliderSetting y1520 = this.angleSlider("Y 15-20");
    private final SliderSetting y2025 = this.angleSlider("Y 20-25");
    private final SliderSetting y2530 = this.angleSlider("Y 25-30");
    private final SliderSetting y3035 = this.angleSlider("Y 30-35");
    private final SliderSetting y3540 = this.angleSlider("Y 35-40");
    private final SliderSetting y4045 = this.angleSlider("Y 40-45");
    private final ButtonSetting bravohvhPreset = new ButtonSetting(this, "BravoHvH preset", () -> {
        this.xz05.set(1.64F);
        this.xz510.set(1.65F);
        this.xz1015.set(1.66F);
        this.xz1520.set(1.67F);
        this.xz2025.set(1.68F);
        this.xz2530.set(1.69F);
        this.xz3035.set(1.93F);
        this.xz3540.set(1.96F);
        this.xz4045.set(1.96F);
        this.y05.set(1.55F);
        this.y510.set(1.56F);
        this.y1015.set(1.57F);
        this.y1520.set(1.61F);
        this.y2025.set(1.62F);
        this.y2530.set(1.63F);
        this.y3035.set(1.93F);
        this.y3540.set(1.96F);
        this.y4045.set(1.96F);
    }).setVisible(this::isStrongerAngleBoost);
    private final ButtonSetting reallyworldPreset = new ButtonSetting(
            this,
            "ReallyWorld preset",
            () -> {
                for (SliderSetting sliderSetting : new SliderSetting[]{
                    this.xz05,
                    this.xz510,
                    this.xz1015,
                    this.xz1520,
                    this.xz2025,
                    this.xz2530,
                    this.xz3035,
                    this.xz3540,
                    this.xz4045,
                    this.y05,
                    this.y510,
                    this.y1015,
                    this.y1520,
                    this.y2025,
                    this.y2530,
                    this.y3035,
                    this.y3540,
                    this.y4045
                }) {
                    sliderSetting.set(1.5F);
                }
            }
        )
        .setVisible(this::isStrongerAngleBoost);
    private boolean wasGliding;
    private Vec3d velocity;
    private float pitch;
    private float yaw;
    private boolean touchingWater;
    private boolean inLava;

    public static SuperFirework get() {
        return Instance.get(SuperFirework.class);
    }

    private SliderSetting angleSlider(String visibleInternal) {
        return new SliderSetting(this, visibleInternal, 1.6F, 1.5F, 3.0F, 0.01F).setVisible(this::isStrongerAngleBoost);
    }

    private boolean isStrongerAngleBoost() {
        return this.strongerBoost.getValue() && this.mode.is("Angled");
    }

    public void selectLongerRocket() {
        if (this.isEnabled() && this.preferLongRockets.getValue() && mc.player != null && mc.player.isGliding()) {
            PlayerInventory inventory = mc.player.getInventory();
            int selectedSlot = inventory.getSelectedSlot();
            int plainRocketDuration2 = plainRocketDuration(inventory.getStack(selectedSlot));
            if (plainRocketDuration2 >= 0) {
                int slot = selectedSlot;

                for (int j = 0; j < PlayerInventory.getHotbarSize(); j++) {
                    int plainRocketDuration3 = plainRocketDuration(inventory.getStack(j));
                    if (plainRocketDuration3 > plainRocketDuration2) {
                        plainRocketDuration2 = plainRocketDuration3;
                        slot = j;
                    }
                }

                if (slot != selectedSlot) {
                    inventory.setSelectedSlot(slot);
                }
            }
        }
    }

    private static int plainRocketDuration(ItemStack stack) {
        if (!stack.isOf(Items.FIREWORK_ROCKET)) {
            return -1;
        } else {
            FireworksComponent fireworksComponent = stack.get(DataComponentTypes.FIREWORKS);
            return fireworksComponent != null && fireworksComponent.explosions().isEmpty() ? fireworksComponent.flightDuration() : -1;
        }
    }

    @Override
    public void onDisable() {
        this.resetState();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private void resetState() {
        this.wasGliding = false;
        this.velocity = null;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            this.velocity = mc.player.getVelocity();
            this.pitch = mc.player.getPitch();
            this.yaw = mc.player.getYaw();
            this.touchingWater = mc.player.isTouchingWater();
            this.inLava = mc.player.isInLava();
            boolean gliding = mc.player.isGliding();
            if (this.strongerBoost.getValue() && !this.mode.is("Grim") && gliding && !this.wasGliding && this.velocity.lengthSquared() > 0.25) {
                Vec3d vec;
                if (this.mode.is("Angled")) {
                    float foldAngle = this.foldAngle(mc.player.getPitch());
                    float f2 = Math.abs(foldAngle);
                    if (f2 > 45.0F) {
                        f2 = 90.0F - f2;
                    }

                    float foldAngle2 = this.foldAngle(mc.player.getYaw());
                    float f4 = Math.abs(foldAngle2);
                    if (f4 > 45.0F) {
                        f4 = 90.0F - f4;
                    }

                    float x = this.sliderValueForAngle(
                        f4,
                        this.xz05,
                        this.xz510,
                        this.xz1015,
                        this.xz1520,
                        this.xz2025,
                        this.xz2530,
                        this.xz3035,
                        this.xz3540,
                        this.xz4045
                    );
                    float y = this.sliderValueForAngle(
                        f2, this.y05, this.y510, this.y1015, this.y1520, this.y2025, this.y2530, this.y3035, this.y3540, this.y4045
                    );
                    vec = this.velocity.multiply(x, y, x);
                } else {
                    vec = this.velocity.multiply(this.boost.getValue().floatValue());
                }

                mc.player.setVelocity(this.capVelocity(this.velocity, vec));
            }

            this.wasGliding = gliding;
        }
    }

    public Vec3d limitFireworkBoost(Vec3d vec) {
        if (this.strongerBoost.getValue() && this.mode.is("Grim")) {
            Vec3d limitBoost = vec.multiply(this.boost.getValue().floatValue());
            if (this.autoRescale.getValue()) {
                limitBoost = this.limitBoost(limitBoost);
            }

            return this.capVelocity(vec, limitBoost);
        } else {
            return vec;
        }
    }

    private Vec3d capVelocity(Vec3d vec, Vec3d vec2) {
        double d = this.boostCapBS.getValue().floatValue() / 20.0;
        if (d == 0.0) {
            return vec2;
        } else {
            double d2 = Math.max(d * d, vec.lengthSquared());
            double lengthSquared = vec2.lengthSquared();
            return lengthSquared > d2 ? vec2.multiply(Math.sqrt(d2 / lengthSquared)) : vec2;
        }
    }

    private Vec3d limitBoost(Vec3d vec) {
        Vec3d velocity = this.velocity;
        if (mc.player != null && mc.world != null && velocity != null) {
            if (vec.lengthSquared() < 1.0E-6) {
                return vec;
            } else {
                Vec3d vec2 = Vec3d.fromPolar(mc.player.getPitch(), mc.player.getYaw());
                Vec3d vec3 = !this.touchingWater && !this.inLava
                    ? ElytraPhysics.calculateGlidingVelocity(mc.player, velocity, vec2)
                    : ElytraPhysics.simulateTravelInFluidVelocity(mc.player, velocity, this.touchingWater, this.inLava);
                Vec3d vec4 = vec2.normalize();
                Vec3d vec5 = Vec3d.fromPolar(this.pitch, this.yaw).normalize();
                double d = 0.05;
                double d2 = Math.min(-d, vec4.x) + Math.min(-d, vec5.x);
                double d3 = Math.min(-d, vec4.y) + Math.min(-d, vec5.y);
                double d4 = Math.min(-d, vec4.z) + Math.min(-d, vec5.z);
                double d5 = Math.max(d, vec4.x) + Math.max(d, vec5.x);
                double d6 = Math.max(d, vec4.y) + Math.max(d, vec5.y);
                double d7 = Math.max(d, vec4.z) + Math.max(d, vec5.z);
                double d8 = Math.min((double)this.rescaleAmount.getValue().floatValue(), vec.length());
                d2 = Math.max(-d8, d2 * d8);
                d5 = Math.min(d8, d5 * d8);
                d3 = Math.max(-d8, d3 * d8);
                d6 = Math.min(d8, d6 * d8);
                d4 = Math.max(-d8, d4 * d8);
                d7 = Math.min(d8, d7 * d8);
                double d9 = Math.min(0.0, d2 - velocity.x);
                double d10 = Math.max(0.0, d5 - velocity.x);
                double d11 = Math.min(0.0, d3 - velocity.y);
                double d12 = Math.max(0.0, d6 - velocity.y);
                double d13 = Math.min(0.0, d4 - velocity.z);
                double d14 = Math.max(0.0, d7 - velocity.z);
                double d15 = vec3.x + d9;
                double d16 = vec3.x + d10;
                double d17 = vec3.y + d11;
                double d18 = vec3.y + d12;
                double d19 = vec3.z + d13;
                double d20 = vec3.z + d14;
                double x = vec.x;
                double y = vec.y;
                double z = vec.z;
                double d21 = 0.0;
                double d22 = 0.0;
                double d23 = 0.0;
                if (x > 0.0) {
                    d21 = x / d16;
                } else if (x < 0.0) {
                    d21 = x / d15;
                }

                if (y > 0.0) {
                    d22 = y / d18;
                } else if (y < 0.0) {
                    d22 = y / d17;
                }

                if (z > 0.0) {
                    d23 = z / d20;
                } else if (z < 0.0) {
                    d23 = z / d19;
                }

                double d24 = Math.max(d21, Math.max(d22, d23));
                if (d24 < 1.0E-6) {
                    return vec;
                } else {
                    Vec3d glidingVelocity = ElytraPhysics.calculateGlidingVelocity(mc.player, vec, vec2);
                    double d25 = vec.length() / glidingVelocity.length();
                    return d24 >= d25 ? vec : vec.multiply(1.0 / d24);
                }
            }
        } else {
            return vec;
        }
    }

    private float sliderValueForAngle(float f, SliderSetting sliderSetting, SliderSetting... sliderSettings) {
        if (f <= 5.0F) {
            return sliderSetting.getValue();
        } else {
            int i = (int)Math.ceil(f / 5.0F) - 2;
            i = Math.max(0, Math.min(i, sliderSettings.length - 1));
            return sliderSettings[i].getValue();
        }
    }

    private float foldAngle(float f) {
        float f2 = f % 180.0F;
        if (f2 > 90.0F) {
            f2 -= 180.0F;
        } else if (f2 < -90.0F) {
            f2 += 180.0F;
        }

        return f2;
    }
}
