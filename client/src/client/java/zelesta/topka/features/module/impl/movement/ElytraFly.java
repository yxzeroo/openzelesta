package zelesta.topka.features.module.impl.movement;

import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.OnGroundOnly;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@ModuleInfo(
    name = "Elytra Fly",
    category = Category.MOVEMENT,
    desc = "Custom elytra flight"
)
@Environment(EnvType.CLIENT)
public class ElytraFly extends Module {
    private final ModeSetting mode = new ModeSetting(
        this, "Mode", "Vanilla", "Pitch40", "Bounce", "Up", "Vertical", "GrimGlide", "Dragon", "Climb"
    );
    private final SliderSetting speed = new SliderSetting(this, "Speed", 1.6F, 0.5F, 10.0F, 0.05F)
        .setVisible(
            () -> this.mode.is("Vanilla")
                || this.mode.is("Pitch40")
                || this.mode.is("Bounce")
                || this.mode.is("Dragon")
                || this.mode.is("Climb")
        );
    private final SliderSetting verticalSpeed = new SliderSetting(this, "Vertical speed", 0.8F, 0.2F, 5.0F, 0.05F)
        .setVisible(() -> this.mode.is("Vanilla") || this.mode.is("Dragon"));
    private final BooleanSetting verticalControl = new BooleanSetting(this, "Vertical control", true)
        .setVisible(() -> this.mode.is("Vanilla") || this.mode.is("Dragon"));
    private final BooleanSetting stopOnLanding = new BooleanSetting(this, "Stop on landing", true)
        .setVisible(() -> !this.mode.is("Vertical"));
    private final SliderSetting pitchAngle = new SliderSetting(this, "Pitch angle", 40.0F, 10.0F, 80.0F, 1.0F)
        .setVisible(() -> this.mode.is("Pitch40"));
    private final SliderSetting bounceHeight = new SliderSetting(this, "Bounce height", 0.42F, 0.2F, 1.0F, 0.02F)
        .setVisible(() -> this.mode.is("Bounce"));
    private final SliderSetting upSpeed = new SliderSetting(this, "Up speed", 0.0305F, 0.01F, 0.1F, 5.0E-4F)
        .setVisible(() -> this.mode.is("Up"));
    private final SliderSetting boostSpeed = new SliderSetting(this, "Boost speed", 0.05F, 0.01F, 0.2F, 0.005F)
        .setVisible(() -> this.mode.is("Vertical"));
    private final SliderSetting rampTime = new SliderSetting(this, "Ramp time", 100.0F, 10.0F, 500.0F, 10.0F)
        .setVisible(() -> this.mode.is("Vertical"));
    private final SliderSetting pitchBoost = new SliderSetting(this, "Pitch boost", 0.06F, 0.0F, 0.2F, 0.01F)
        .setVisible(() -> this.mode.is("Vertical"));
    private final SliderSetting maxVerticalSpeed = new SliderSetting(this, "Max vertical speed", 1.11F, 0.5F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Vertical"));
    private final ModeSetting grimMode = new ModeSetting(this, "Grim mode", "Normal", "RWFlag", "ReallyWorld")
        .setVisible(() -> this.mode.is("GrimGlide"));
    private final BooleanSetting grimClimb = new BooleanSetting(this, "Grim climb", true).setVisible(() -> this.mode.is("GrimGlide"));
    private final ModeSetting climbTrigger = new ModeSetting(this, "Climb trigger", "On jump", "Always")
        .setVisible(() -> this.mode.is("GrimGlide") && this.grimClimb.getValue());
    private final BooleanSetting recast = new BooleanSetting(this, "Recast", false);
    private final ModeSetting recastMethod = new ModeSetting(this, "Recast method", "Jump", "Packet").setVisible(this.recast::getValue);
    private final SliderSetting recastPitch = new SliderSetting(this, "Recast pitch", 55.0F, -90.0F, 90.0F, 5.0F)
        .setVisible(() -> this.recast.getValue() && this.recastMethod.is("Packet"));
    private final BooleanSetting autoWalk = new BooleanSetting(this, "Auto walk", true)
        .setVisible(() -> this.recast.getValue() && this.recastMethod.is("Packet"));
    private final BooleanSetting allowBroken = new BooleanSetting(this, "Allow broken", false).setVisible(this.recast::getValue);
    private final BindSetting swapElytraKey = new BindSetting(this, "Swap elytra key").setVisible(this.recast::getValue);
    private final BindSetting fireworkKey = new BindSetting(this, "Firework key").setVisible(this.recast::getValue);
    private final BooleanSetting chestplateOnLand = new BooleanSetting(this, "Chestplate on land", false).setVisible(this.recast::getValue);
    private final BooleanSetting autoFly = new BooleanSetting(this, "Auto /fly", false).setVisible(this.recast::getValue);
    private final BooleanSetting hoverAssist = new BooleanSetting(this, "Hover assist", false);
    private final SliderSetting hoverDistance = new SliderSetting(this, "Hover distance", 1.0F, 0.1F, 3.0F, 0.1F)
        .setVisible(this.hoverAssist::getValue);
    private final SliderSetting verticalHover = new SliderSetting(this, "Vertical hover", 0.02F, -0.05F, 0.1F, 0.01F)
        .setVisible(this.hoverAssist::getValue);
    private final BooleanSetting stopHorizontal = new BooleanSetting(this, "Stop horizontal", true).setVisible(this.hoverAssist::getValue);
    private boolean justJumped;
    private boolean climbStarted;
    private long climbStartMillis;
    private int flagCooldownTicks;
    private boolean skipGroundSpoof;
    private boolean regainingSpeed;
    private int flagModeTicks;
    private int recastTicks = -1;
    private float pitch = 0.0F;
    private boolean wasGliding;

    public static ElytraFly get() {
        return Instance.get(ElytraFly.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.climbStarted = false;
        this.flagCooldownTicks = 0;
        this.skipGroundSpoof = false;
        this.regainingSpeed = false;
        this.flagModeTicks = 0;
        this.recastTicks = -1;
        this.wasGliding = false;
        if (mc.player != null) {
            this.pitch = mc.player.getPitch();
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.justJumped = false;
        this.climbStarted = false;
        this.flagCooldownTicks = 0;
        this.skipGroundSpoof = false;
        this.regainingSpeed = false;
        this.flagModeTicks = 0;
        this.recastTicks = -1;
        this.wasGliding = false;
        TimerSpeed.resetSpeed();
        this.restorePitch();
        if (mc.player != null) {
            if (this.mode.is("Vertical")) {
                mc.player.setVelocity(Vec3d.ZERO);
            } else if (this.stopOnLanding.getValue() && mc.player.isGliding()) {
                mc.player.setVelocity(mc.player.getVelocity().multiply(0.3));
            }

            if (!InputUtil.isKeyPressed(mc.getWindow(), mc.options.forwardKey.getDefaultKey().getCode())) {
                mc.options.forwardKey.setPressed(false);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.climbStarted = false;
        this.flagCooldownTicks = 0;
        this.skipGroundSpoof = false;
        this.regainingSpeed = false;
        this.flagModeTicks = 0;
        this.recastTicks = -1;
        this.wasGliding = false;
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Up")) {
                if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                    return;
                }

                if (mc.player.isOnGround()) {
                    PlayerInput input = event.getInput();
                    if (!input.jump()) {
                        event.setInput(
                            new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint())
                        );
                    }

                    this.justJumped = true;
                } else if (!mc.player.isGliding()) {
                    if (!this.justJumped) {
                        if (mc.player.networkHandler != null) {
                            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                        }

                        mc.player.startGliding();
                    } else {
                        this.justJumped = false;
                    }
                } else {
                    this.justJumped = false;
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && mc.world != null) {
            if (event.isSend()) {
                if (this.mode.is("GrimGlide")
                    && this.grimMode.is("Normal")
                    && event.getPacket() instanceof PlayerMoveC2SPacket
                    && mc.player.isGliding()
                    && this.flagCooldownTicks == 0
                    && !this.skipGroundSpoof) {
                    this.skipGroundSpoof = true;

                    try {
                        mc.player.networkHandler.sendPacket(new OnGroundOnly(true, true));
                    } finally {
                        this.skipGroundSpoof = false;
                    }

                    event.cancel();
                }
            } else if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                this.flagCooldownTicks = 2;
                this.skipGroundSpoof = true;
                if (this.mode.is("GrimGlide") && this.grimMode.is("ReallyWorld")) {
                    TimerSpeed.resetSpeed();
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            if (this.hoverAssist.getValue() && mc.player.isGliding()) {
                this.hoverOverTarget();
            }

            if (this.mode.is("Vertical")) {
                this.tickVertical();
            } else if (this.mode.is("Dragon")) {
                this.tickDragon();
            } else if (this.mode.is("GrimGlide")) {
                this.tickGrimGlide();
            } else if (this.mode.is("Climb")) {
                this.tickClimb();
            } else if (mc.player.isGliding()) {
                if (this.mode.is("Up")) {
                    mc.player.setPitch(0.0F);
                    Vec3d velocity = mc.player.getVelocity();
                    mc.player.setVelocity(velocity.x, velocity.y + this.upSpeed.getValue().floatValue(), velocity.z);
                } else if (this.mode.is("Pitch40")) {
                    mc.player.setPitch(-this.pitchAngle.getValue());
                    Vec3d rotationVec = mc.player.getRotationVec(1.0F);
                    mc.player.setVelocity(rotationVec.multiply(this.speed.getValue().floatValue()));
                    mc.player.fallDistance = 0.0;
                } else if (this.mode.is("Bounce")) {
                    Vec3d rotationVec2 = mc.player.getRotationVec(1.0F);
                    double floatValue = this.speed.getValue().floatValue();
                    Vec3d velocity2 = mc.player.getVelocity();
                    if (mc.player.isOnGround()) {
                        mc.player.setVelocity(velocity2.x * floatValue, this.bounceHeight.getValue().floatValue(), velocity2.z * floatValue);
                    } else {
                        mc.player.setVelocity(rotationVec2.multiply(floatValue).x, velocity2.y, rotationVec2.multiply(floatValue).z);
                    }

                    mc.player.fallDistance = 0.0;
                } else {
                    Vec3d rotationVec3 = mc.player.getRotationVec(1.0F);
                    double speed = this.speed.getValue().floatValue();
                    double x = rotationVec3.x * speed;
                    double y = rotationVec3.y * speed;
                    double z = rotationVec3.z * speed;
                    if (this.verticalControl.getValue()) {
                        if (mc.options.jumpKey.isPressed()) {
                            y = this.verticalSpeed.getValue().floatValue();
                        } else if (mc.options.sneakKey.isPressed()) {
                            y = -this.verticalSpeed.getValue();
                        } else {
                            y = Math.max(y, -0.15);
                        }
                    }

                    boolean flag6 = mc.player.input != null && mc.player.input.playerInput.forward();
                    if (!flag6) {
                        x *= 0.1;
                        z *= 0.1;
                        y = Math.max(y * 0.1, -0.05);
                    }

                    mc.player.setVelocity(x, y, z);
                    mc.player.fallDistance = 0.0;
                }
            }
        }
    }

    private void tickDragon() {
        if (mc.player.getAbilities().flying || mc.player.isGliding()) {
            float forwardSpeed = mc.player.forwardSpeed;
            float sidewaysSpeed = mc.player.sidewaysSpeed;
            float f = this.speed.getValue() / 3.0F;
            double x = 0.0;
            double z = 0.0;
            if (forwardSpeed != 0.0F || sidewaysSpeed != 0.0F) {
                float value = mc.player.getYaw() * (float) (Math.PI / 180.0);
                x = -MathHelper.sin(value) * f * forwardSpeed + MathHelper.cos(value) * f * sidewaysSpeed;
                z = MathHelper.cos(value) * f * forwardSpeed + MathHelper.sin(value) * f * sidewaysSpeed;
            }

            double y = 0.0;
            if (this.verticalControl.getValue()) {
                if (mc.options.jumpKey.isPressed()) {
                    y = this.verticalSpeed.getValue().floatValue();
                } else if (mc.options.sneakKey.isPressed()) {
                    y = -this.verticalSpeed.getValue();
                }
            }

            mc.player.setVelocity(x, y, z);
        }
    }

    private void tickClimb() {
        if (mc.player.isGliding()) {
            Vec3d rotationVec = mc.player.getRotationVec(1.0F);
            double d = Math.sqrt(rotationVec.x * rotationVec.x + rotationVec.z * rotationVec.z);
            double floatValue = this.speed.getValue().floatValue();
            double x = d > 1.0E-4 ? rotationVec.x / d * floatValue * 0.4 : 0.0;
            double z = d > 1.0E-4 ? rotationVec.z / d * floatValue * 0.4 : 0.0;
            double y = mc.options.jumpKey.isPressed() ? floatValue * 0.6 : 0.2;
            mc.player.setVelocity(x, y, z);
            mc.player.fallDistance = 0.0;
        }
    }

    private void tickGrimGlide() {
        if (!mc.player.isGliding()) {
            this.regainingSpeed = false;
        } else {
            if (this.flagCooldownTicks > 0) {
                this.flagCooldownTicks--;
            }

            if (this.grimMode.is("ReallyWorld")) {
                if (this.flagCooldownTicks == 0) {
                    TimerSpeed.setSpeed(mc.player.age % 2 == 0 ? 1.6F : 0.35F);
                } else {
                    TimerSpeed.resetSpeed();
                }
            } else if (this.grimMode.is("RWFlag")) {
                this.flagModeTicks++;
                if (this.flagModeTicks % 4 == 0) {
                    double horizontalSpeed = this.horizontalSpeed();
                    float f = 50.0F;
                    double d2 = horizontalSpeed >= f ? 0.0 : 0.01;
                    float yaw = mc.player.getYaw();
                    double x = -Math.sin(Math.toRadians(yaw)) * d2 * 0.8;
                    double z = Math.cos(Math.toRadians(yaw)) * d2 * 0.8;
                    mc.player.setVelocity(x, mc.player.getVelocity().y - 0.01, z);
                }
            } else {
                Vec3d velocity = mc.player.getVelocity();
                Vec3d rotationVector = mc.player.getRotationVector();
                float value = mc.player.getPitch() * (float) (Math.PI / 180.0);
                double d3 = Math.sqrt(rotationVector.x * rotationVector.x + rotationVector.z * rotationVector.z);
                double d4 = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
                double d5 = velocity.y <= 0.0 && mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING) ? 0.01 : 0.08;
                double d6 = MathHelper.cos(value);
                d6 *= d6;
                velocity = velocity.add(0.0, d5 * (-1.0 + d6 * 0.75), 0.0);
                if (velocity.y < 0.0 && d3 > 0.0) {
                    double y = velocity.y * -0.1 * d6;
                    velocity = velocity.add(rotationVector.x * y / d3, y, rotationVector.z * y / d3);
                }

                if (value < 0.0F && d3 > 0.0) {
                    double d7 = d4 * -MathHelper.sin(value) * 0.04;
                    velocity = velocity.add(-rotationVector.x * d7 / d3, d7 * 3.2, -rotationVector.z * d7 / d3);
                }

                if (d3 > 0.0) {
                    velocity = velocity.add((rotationVector.x / d3 * d4 - velocity.x) * 0.1, 0.0, (rotationVector.z / d3 * d4 - velocity.z) * 0.1);
                }

                double radians = Math.toRadians(mc.player.getYaw());
                double d8 = -Math.sin(radians);
                double d9 = Math.cos(radians);
                if (this.flagCooldownTicks >= 1) {
                    mc.player.setVelocity(velocity.multiply(0.99, 0.98, 0.99).add(d8 * 0.09, 0.03, d9 * 0.09));
                } else {
                    mc.player.setVelocity(velocity.multiply(0.3, 0.3, 0.3));
                }
            }

            if (this.grimClimb.getValue()) {
                boolean flag6 = this.climbTrigger.is("Always") || mc.options.jumpKey.isPressed();
                if (flag6) {
                    double horizontalSpeed2 = this.horizontalSpeed();
                    if (this.regainingSpeed) {
                        if (horizontalSpeed2 >= 18.9) {
                            this.regainingSpeed = false;
                        }
                    } else if (horizontalSpeed2 < 14.0) {
                        this.regainingSpeed = true;
                    }

                    float pitch = !this.regainingSpeed && mc.player.getY() >= 320.0 ? 0.0F : (this.regainingSpeed ? 60.0F : -60.0F);
                    RotationComponent.update(new Rotation(mc.player.getYaw(), pitch), 25.0F, 25.0F, 0, 3);
                }
            }
        }
    }

    private double horizontalSpeed() {
        double d = mc.player.getX() - mc.player.lastX;
        double d2 = mc.player.getZ() - mc.player.lastZ;
        return Math.round(Math.sqrt(d * d + d2 * d2) * 2000.0) / 100.0;
    }

    private void hoverOverTarget() {
        AttackAura attackAura = AttackAura.get();
        if (attackAura != null && attackAura.isEnabled()) {
            LivingEntity target = AttackAura.target;
            if (target != null && target.isAlive()) {
                double d = Math.max(1.0, 3.0 - this.hoverDistance.getValue().floatValue());
                if (mc.player.distanceTo(target) < d) {
                    Vec3d velocity = mc.player.getVelocity();
                    double x = this.stopHorizontal.getValue() ? 0.0 : velocity.x * 0.5;
                    double z = this.stopHorizontal.getValue() ? 0.0 : velocity.z * 0.5;
                    mc.player.setVelocity(x, this.verticalHover.getValue().floatValue(), z);
                }
            }
        }
    }

    private void tickVertical() {
        Vec3d velocity = mc.player.getVelocity();
        boolean flag6 = velocity.y > 0.08 || mc.player.fallDistance > 0.1F;
        boolean flag7 = Math.abs(velocity.x) <= 0.01 && Math.abs(velocity.z) <= 0.01;
        if (flag6 && flag7) {
            mc.player.setVelocity(0.0, velocity.y, 0.0);
            if (!this.climbStarted) {
                this.climbStartMillis = System.currentTimeMillis();
                this.climbStarted = true;
            }

            float f = Math.min((float)(System.currentTimeMillis() - this.climbStartMillis) / this.rampTime.getValue(), 1.0F);
            float f2 = mc.player.getPitch() / 90.0F;
            double d = this.boostSpeed.getValue() * f + this.pitchBoost.getValue() * f2 * f2;
            double y = Math.min(velocity.y + d, (double)this.maxVerticalSpeed.getValue().floatValue());
            mc.player.setVelocity(0.0, y, 0.0);
        } else {
            this.climbStarted = false;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            if (this.recast.getValue()) {
                if (this.chestplateOnLand.getValue()) {
                    boolean gliding = mc.player.isGliding();
                    if (gliding) {
                        this.wasGliding = true;
                    } else if (this.wasGliding && mc.player.isOnGround() && ArmorUtil.releaseChest(Items.ELYTRA)) {
                        this.wasGliding = false;
                    }
                } else {
                    this.wasGliding = false;
                }

                if (this.recastMethod.is("Packet")) {
                    if (this.autoWalk.getValue()) {
                        mc.options.forwardKey.setPressed(true);
                    }

                    if (!mc.player.isGliding()) {
                        if (mc.player.isOnGround()) {
                            this.recastTicks = -1;
                            return;
                        }

                        if (!this.hasUsableElytra() || mc.player.getVelocity().y >= 0.0 || this.riptideLevel() > 0) {
                            this.recastTicks = -1;
                            return;
                        }

                        if (this.recastTicks == -1) {
                            this.recastTicks = 0;
                            return;
                        }

                        this.recastTicks++;
                        if (this.recastTicks == 1) {
                            this.pitch = mc.player.getPitch();
                            mc.player.setPitch(this.recastPitch.getValue());
                        } else if (this.recastTicks == 2) {
                            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                        } else if (this.recastTicks > 4) {
                            this.restorePitch();
                            this.recastTicks = -1;
                        }
                    } else if (this.recastTicks != -1) {
                        this.restorePitch();
                        this.recastTicks = -1;
                    }
                } else if (!mc.player.getInventory().getStack(38).isOf(Items.ELYTRA)) {
                    this.recastTicks = -1;
                } else if (mc.player.isGliding()) {
                    this.recastTicks = -1;
                } else if (!mc.player.isOnGround() || !MoveUtil.isMoving()) {
                    this.recastTicks = -1;
                } else if (this.recastTicks == -1) {
                    this.recastTicks = 0;
                } else {
                    this.recastTicks++;
                    if (this.recastTicks == 1) {
                        mc.options.jumpKey.setPressed(true);
                    } else if (this.recastTicks == 2) {
                        mc.options.jumpKey.setPressed(false);
                        this.recastTicks = -1;
                    }
                }
            }
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            if (this.recast.getValue()) {
                if (event.getKey() == this.swapElytraKey.get() || event.getKey() == this.fireworkKey.get()) {
                    if (event.getKey() == this.fireworkKey.get()) {
                        if (mc.player.isGliding()) {
                            InvUtil.inventorySwapClick(Items.FIREWORK_ROCKET, false);
                        }
                    } else {
                        if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                            ArmorUtil.releaseChest(Items.ELYTRA);
                        } else if (ArmorUtil.equipChest(Items.ELYTRA) && this.autoFly.getValue()) {
                            mc.player.networkHandler.sendChatCommand("fly");
                        }
                    }
                }
            }
        }
    }

    private boolean hasUsableElytra() {
        ItemStack equippedStack = mc.player.getEquippedStack(EquipmentSlot.CHEST);
        if (!equippedStack.isOf(Items.ELYTRA)) {
            return false;
        } else {
            return equippedStack.isDamageable() && equippedStack.getMaxDamage() - equippedStack.getDamage() <= 1 ? this.allowBroken.getValue() : true;
        }
    }

    private void restorePitch() {
        if (mc.player != null) {
            mc.player.setPitch(this.pitch);
        }
    }

    private int riptideLevel() {
        Optional<RegistryEntry.Reference<Enchantment>> entry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.RIPTIDE.getValue());
        return entry.<Integer>map(enchantment -> EnchantmentHelper.getLevel(enchantment, mc.player.getMainHandStack())).orElse(0);
    }
}
