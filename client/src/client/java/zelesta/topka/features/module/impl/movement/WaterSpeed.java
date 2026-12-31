package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Water Speed",
    category = Category.MOVEMENT,
    desc = "Faster movement in water"
)
@Environment(EnvType.CLIENT)
public class WaterSpeed extends Module {
    private final ModeSetting mode = new ModeSetting(
        this, "Mode", "Multiplier", "Dolphin's Grace", "Matrix", "FunTime", "Intave", "HVH", "MetaHvH", "MetaHvH2"
    );
    private final SliderSetting multiplier = new SliderSetting(this, "Multiplier", 1.3F, 1.0F, 3.0F, 0.05F)
        .setVisible(() -> this.mode.is("Multiplier"));
    private final SliderSetting verticalBoost = new SliderSetting(this, "Vertical boost", 0.1F, 0.0F, 0.5F, 0.01F)
        .setVisible(() -> this.mode.is("Multiplier"));
    private final SliderSetting graceAmplifier = new SliderSetting(this, "Grace amplifier", 2.0F, 0.0F, 4.0F, 1.0F)
        .setVisible(() -> this.mode.is("Dolphin's Grace"));
    private final SliderSetting matrixSpeed = new SliderSetting(this, "Matrix speed", 1.0F, 0.1F, 5.0F, 0.1F)
        .setVisible(() -> this.mode.is("Matrix"));
    private final BooleanSetting withSpeedPotion = new BooleanSetting(this, "With speed potion", true)
        .setVisible(() -> this.mode.is("Matrix"));
    private final SliderSetting hvhSpeed = new SliderSetting(this, "HVH speed", 0.5F, 0.1F, 2.0F, 0.05F)
        .setVisible(() -> this.mode.is("HVH"));
    private final BooleanSetting waterBoost = new BooleanSetting(this, "Water boost", true).setVisible(() -> this.mode.is("MetaHvH"));
    private final ModeSetting boostMode = new ModeSetting(this, "Boost mode", "Auto", "Manual")
        .setVisible(() -> this.mode.is("MetaHvH") && this.waterBoost.getValue());
    private final SliderSetting boostInterval = new SliderSetting(this, "Boost interval", 0.6F, 0.1F, 1.0F, 0.1F)
        .setVisible(() -> this.mode.is("MetaHvH") && this.waterBoost.getValue());
    private final TimerUtil timerUtil = new TimerUtil();
    private final TimerUtil autoBurstTimer = new TimerUtil();
    private boolean burstPending;
    private double boostFactor = 1.12;

    public static WaterSpeed get() {
        return Instance.get(WaterSpeed.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null && mc.player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE)) {
            mc.player.removeStatusEffect(StatusEffects.DOLPHINS_GRACE);
        }

        this.burstPending = false;
        this.boostFactor = 1.12;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Dolphin's Grace")) {
                if (mc.player.isTouchingWater()) {
                    mc.player
                        .addStatusEffect(
                            new StatusEffectInstance(
                                StatusEffects.DOLPHINS_GRACE, 40, this.graceAmplifier.getValue().intValue(), false, false, false
                            )
                        );
                } else if (mc.player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE)) {
                    mc.player.removeStatusEffect(StatusEffects.DOLPHINS_GRACE);
                }
            } else if (mc.player.isTouchingWater() || mc.player.isInLava()) {
                switch (this.mode.getValue()) {
                    case "Intave" -> {
                        this.tickIntave();
                        return;
                    }
                    case "Matrix" -> {
                        this.tickMatrix();
                        return;
                    }
                    case "MetaHvH" -> {
                        this.tickMetaHvh();
                        return;
                    }
                    case "MetaHvH2" -> {
                        this.tickMetaHvh2();
                        return;
                    }
                    case "HVH" -> {
                        this.tickHvh();
                        return;
                    }
                    case "FunTime" -> {
                        this.tickFunTime();
                        return;
                    }
                }

                Vec3d velocity = mc.player.getVelocity();
                mc.player
                    .setVelocity(
                        velocity.x * this.multiplier.getValue().floatValue(),
                        velocity.y + this.verticalBoost.getValue().floatValue(),
                        velocity.z * this.multiplier.getValue().floatValue()
                    );
            }
        }
    }

    private void tickMatrix() {
        if (!this.withSpeedPotion.getValue() || mc.player.hasStatusEffect(StatusEffects.SPEED)) {
            MoveUtil.setSpeed(this.matrixSpeed.getValue().floatValue());
            double d = mc.player.age % 2 == 0 ? 0.01 : -0.001;
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x, velocity.y + d, velocity.z);
        }
    }

    private void tickFunTime() {
        if (mc.player.hurtTime <= 0) {
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x * 1.011, velocity.y, velocity.z * 1.011);
            if (mc.player.hasStatusEffect(StatusEffects.SPEED)) {
                velocity = mc.player.getVelocity();
                mc.player.setVelocity(velocity.x * 1.1270499974489212, velocity.y, velocity.z * 1.1270499974489212);
            }
        }
    }

    private void tickIntave() {
        if (mc.player.hurtTime > 0) {
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x * 1.02, velocity.y, velocity.z * 1.02);
        }
    }

    private void tickHvh() {
        if (MoveUtil.isMoving()) {
            Vec2f movementInput = mc.player.input.getMovementInput();
            float y = movementInput.y;
            float x = movementInput.x;
            float yaw = mc.player.getYaw();
            if (y < 0.0F) {
                yaw += 180.0F;
            }

            float f = y < 0.0F ? -0.5F : (y > 0.0F ? 0.5F : 1.0F);
            if (x > 0.0F) {
                yaw -= 90.0F * f;
            } else if (x < 0.0F) {
                yaw += 90.0F * f;
            }

            double radians = Math.toRadians(yaw);
            double doubleValue = this.hvhSpeed.getValue().doubleValue();
            mc.player.setVelocity(-Math.sin(radians) * doubleValue, mc.player.getVelocity().y, Math.cos(radians) * doubleValue);
        }
    }

    private void tickMetaHvh() {
        if (mc.player.isAlive() && mc.player.isTouchingWater()) {
            double d = this.waterBoost.getValue() ? this.boostFactor : 1.188;
            if (this.waterBoost.getValue() && MoveUtil.isMoving()) {
                if (this.boostMode.is("Auto")) {
                    if (this.autoBurstTimer.isReached(1000L)) {
                        this.boostFactor = 1.1;
                        this.burstPending = true;
                        this.autoBurstTimer.reset();
                    }

                    if (this.burstPending) {
                        double burstMultiplier = this.burstMultiplier();
                        d *= burstMultiplier;
                        this.burstPending = false;
                        this.boostFactor = 1.12;
                    }
                } else if (this.timerUtil.isReached((long)(this.boostInterval.getValue() * 1000.0F))) {
                    double burstMultiplier2 = this.burstMultiplier();
                    d *= burstMultiplier2;
                    this.timerUtil.reset();
                    this.boostFactor = 1.12;
                } else {
                    d *= this.sustainMultiplier();
                }
            }

            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x * d, velocity.y, velocity.z * d);
        }
    }

    private double burstMultiplier() {
        StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.SPEED);
        if (statusEffect == null) {
            return 4.0;
        } else {
            int amplifier = statusEffect.getAmplifier();
            if (amplifier >= 2) {
                return 4.0;
            } else {
                return amplifier == 1 ? 3.0 : 2.0;
            }
        }
    }

    private double sustainMultiplier() {
        StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.SPEED);
        if (statusEffect == null) {
            return 1.0;
        } else {
            int amplifier = statusEffect.getAmplifier();
            if (amplifier >= 2) {
                return 1.07;
            } else {
                return amplifier == 1 ? 1.09 : 1.02;
            }
        }
    }

    private void tickMetaHvh2() {
        if ((mc.player.isTouchingWater() || mc.player.isInLava()) && MoveUtil.isMoving()) {
            String string = mc.player.getMainHandStack().getName().getString();
            String string2 = mc.player.getOffHandStack().getName().getString();
            boolean flag2 = string.contains("Талисман Венома") || string2.contains("Талисман Венома");
            boolean flag3 = string.contains("Шар Геракла 2") || string2.contains("Шар Геракла 2");
            boolean flag4 = string.contains("Ломтик Дыни") || string2.contains("Ломтик Дыни");
            StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.SPEED);
            StatusEffectInstance statusEffect2 = mc.player.getStatusEffect(StatusEffects.SLOWNESS);
            float f;
            if (statusEffect != null) {
                int amplifier = statusEffect.getAmplifier();
                if (flag4 && amplifier == 1) {
                    f = 0.6837F;
                } else if (amplifier >= 2) {
                    f = 0.6962F;
                    if (flag2) {
                        f *= 1.25F;
                    }

                    if (flag3) {
                        f *= 1.2F;
                    }
                } else if (amplifier == 1) {
                    f = 0.6372F;
                    if (flag2) {
                        f *= 1.25F;
                    }

                    if (flag3) {
                        f *= 1.2F;
                    }
                } else {
                    f = 0.59F;
                    if (flag2) {
                        f *= 1.25F;
                    }
                }
            } else {
                f = 0.4012F;
            }

            if (statusEffect2 != null) {
                f *= 0.85F;
            }

            double radians = Math.toRadians(mc.player.getYaw());
            mc.player.setVelocity(-Math.sin(radians) * f, mc.player.getVelocity().y, Math.cos(radians) * f);
        }
    }
}
