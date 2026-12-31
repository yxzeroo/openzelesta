package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Long Jump",
    desc = "Longer horizontal jumps",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class LongJump extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Simple", "Staged", "FunTime", "Boat");
    private final SliderSetting boost = new SliderSetting(this, "Boost", 1.4F, 1.0F, 2.5F, 0.05F).setVisible(() -> this.mode.is("Simple"));
    private final BooleanSetting onlySprint = new BooleanSetting(this, "Only Sprint", true).setVisible(() -> this.mode.is("Simple"));
    private final SliderSetting stagedSpeed = new SliderSetting(this, "Staged speed", 1.35F, 0.1F, 10.0F, 0.05F)
        .setVisible(() -> this.mode.is("Staged"));
    private final SliderSetting maxDistance = new SliderSetting(this, "Max distance", 10.0F, 5.0F, 40.0F, 1.0F)
        .setVisible(() -> this.mode.is("Staged"));
    private final BooleanSetting autoDisable = new BooleanSetting(this, "Auto disable", true).setVisible(() -> this.mode.is("Staged"));
    private final SliderSetting boatBoost = new SliderSetting(this, "Boat boost", 0.9F, 0.2F, 2.0F, 0.05F)
        .setVisible(() -> this.mode.is("Boat"));
    private int stage;
    private Vec3d entityPos;
    private double stageSpeed;
    private double lastDistance;
    private boolean funtimeJumped;
    private boolean boatJumped;

    public static LongJump get() {
        return Instance.get(LongJump.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetStages();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetStages();
    }

    private void resetStages() {
        this.stage = 0;
        this.stageSpeed = 0.0;
        this.lastDistance = 0.0;
        this.boatJumped = false;
        if (mc.player != null) {
            this.entityPos = mc.player.getEntityPos();
        }
    }

    @EventHandler
    public void onJump(EventJump event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Staged")) {
                this.resetStages();
            } else if (!this.onlySprint.getValue() || mc.player.isSprinting()) {
                Vec3d velocity = mc.player.getVelocity();
                if (!(Math.abs(velocity.x) < 1.0E-4) || !(Math.abs(velocity.z) < 1.0E-4)) {
                    mc.player.setVelocity(velocity.x * this.boost.getValue().floatValue(), velocity.y, velocity.z * this.boost.getValue().floatValue());
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.mode.is("Staged") && !event.isSend() && mc.player != null) {
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket && this.autoDisable.getValue()) {
                this.setEnabled(false);
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Boat")) {
                this.boatJump();
            } else if (this.mode.is("FunTime")) {
                this.tickFunTime();
            } else if (this.mode.is("Staged")) {
                if (!MoveUtil.isMoving()) {
                    this.resetStages();
                } else {
                    Vec3d velocity = mc.player.getVelocity();
                    this.lastDistance = Math.hypot(mc.player.getX() - mc.player.lastX, mc.player.getZ() - mc.player.lastZ);
                    if (this.entityPos != null
                        && mc.player.squaredDistanceTo(this.entityPos) > this.maxDistance.getValue() * this.maxDistance.getValue()) {
                        if (this.autoDisable.getValue()) {
                            this.setEnabled(false);
                        }

                        this.resetStages();
                    } else if (mc.player.isOnGround() && this.stage >= 3) {
                        if (this.autoDisable.getValue()) {
                            this.setEnabled(false);
                        }

                        this.resetStages();
                    } else {
                        switch (this.stage) {
                            case 0:
                                this.stageSpeed = this.stagedSpeed.getValue().floatValue() * 0.2873;
                                this.stage = 1;
                                break;
                            case 1:
                                double d = mc.player.hasStatusEffect(StatusEffects.JUMP_BOOST) ? 0.2 : 0.0;
                                mc.player.setVelocity(velocity.x, 0.42 + d, velocity.z);
                                this.stageSpeed *= 2.149;
                                this.stage = 2;
                                break;
                            case 2:
                                this.stageSpeed = this.lastDistance - 0.66 * (this.lastDistance - 0.2873);
                                this.stage = 3;
                                break;
                            default:
                                this.stageSpeed = this.lastDistance - this.lastDistance / 159.0;
                        }

                        this.stageSpeed = Math.max(0.2873, this.stageSpeed);
                        MoveUtil.setSpeed(this.stageSpeed);
                    }
                }
            }
        }
    }

    private void tickFunTime() {
        if (!MoveUtil.isMoving()) {
            this.funtimeJumped = false;
        } else {
            if (mc.player.isOnGround()) {
                this.funtimeJumped = false;
            }

            if (mc.player.isOnGround()
                && mc.world.getBlockState(mc.player.getBlockPos().down()).isAir()
                && mc.player.fallDistance < mc.player.getStepHeight()) {
                mc.player.jump();
                this.funtimeJumped = true;
            }

            if (this.funtimeJumped && mc.player.fallDistance < 0.5) {
                Vec3d velocity = mc.player.getVelocity();
                mc.player.setVelocity(velocity.x * 1.05, velocity.y, velocity.z * 1.05);
            }
        }
    }

    private void boatJump() {
        if (mc.player.getVehicle() == null) {
            Box expand = mc.player.getBoundingBox().expand(1.0);
            boolean flag3 = false;

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof AbstractBoatEntity abstractBoatEntity && !abstractBoatEntity.hasPassenger(mc.player) && abstractBoatEntity.getBoundingBox().intersects(expand)) {
                    flag3 = true;
                    break;
                }
            }

            if (mc.player.isOnGround()) {
                if (flag3 && mc.options.jumpKey.isPressed() && !this.boatJumped && mc.player.isSprinting()) {
                    double floatValue = this.boatBoost.getValue().floatValue();
                    Vec3d velocity = mc.player.getVelocity();
                    mc.player
                        .setVelocity(
                            velocity.x - Math.sin(Math.toRadians(mc.player.getYaw())) * floatValue,
                            velocity.y,
                            velocity.z + Math.cos(Math.toRadians(mc.player.getYaw())) * floatValue
                        );
                    this.boatJumped = true;
                }
            } else {
                this.boatJumped = false;
            }
        }
    }
}
