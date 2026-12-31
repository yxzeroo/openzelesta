package zelesta.topka.features.module.impl.movement;

import java.util.Iterator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityAttachS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.VehicleMoveS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec2f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Boat Fly",
    desc = "Fly while riding",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class BoatFly extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Motion", "Packet");
    public final SliderSetting speed = new SliderSetting(this, "Speed", 2.5F, 0.5F, 10.0F, 0.1F);
    public final SliderSetting verticalSpeed = new SliderSetting(this, "Vertical speed", 0.8F, 0.1F, 5.0F, 0.05F);
    public final BooleanSetting remount = new BooleanSetting(this, "Remount", true);
    public final BooleanSetting autoMount = new BooleanSetting(this, "Auto mount", false);
    public final BooleanSetting phase = new BooleanSetting(this, "Phase", false);
    public final BooleanSetting antiKick = new BooleanSetting(this, "Anti kick", true);
    public final BooleanSetting stopUnloaded = new BooleanSetting(this, "Stop in unloaded", false);
    public final BooleanSetting cancelVehiclePackets = new BooleanSetting(this, "Cancel vehicle packets", false);
    private Entity boat;
    private boolean sendingVehiclePacket;

    public static BoatFly get() {
        return Instance.get(BoatFly.class);
    }

    @Override
    public void onDisable() {
        this.boat = null;
        if (mc.player != null && mc.player.getVehicle() != null) {
            mc.player.getVehicle().noClip = false;
        }

        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            Entity vehicle = mc.player.getVehicle();
            if (vehicle == null) {
                if (this.autoMount.getValue() && mc.player.age % 10 == 0) {
                    this.mountNearestBoat();
                }

                if (this.remount.getValue()
                    && this.boat != null
                    && this.boat.isAlive()
                    && this.boat.getEntityWorld() == mc.world
                    && mc.player.squaredDistanceTo(this.boat) < 9.0
                    && mc.player.age % 10 == 0) {
                    mc.player
                        .networkHandler
                        .sendPacket(PlayerInteractEntityC2SPacket.interact(this.boat, mc.player.isSneaking(), Hand.MAIN_HAND));
                }
            } else {
                this.boat = vehicle;
                vehicle.fallDistance = 0.0;
                mc.player.fallDistance = 0.0;
                vehicle.noClip = this.phase.getValue();
                if (this.stopUnloaded.getValue() && this.isUnsafePosition(vehicle)) {
                    vehicle.setVelocity(0.0, vehicle.getVelocity().y, 0.0);
                } else {
                    Vec2f movementInput = mc.player.input.getMovementInput();
                    double y = movementInput.y;
                    double x = movementInput.x;
                    double d = Math.sqrt(y * y + x * x);
                    double verticalSpeed = 0.0;
                    if (mc.options.jumpKey.isPressed()) {
                        verticalSpeed = this.verticalSpeed.getValue().floatValue();
                    } else if (mc.options.sneakKey.isPressed()) {
                        verticalSpeed = -this.verticalSpeed.getValue();
                    }

                    if (this.mode.is("Packet")) {
                        double d2 = 0.0;
                        double d3 = 0.0;
                        if (d > 1.0E-4) {
                            y /= d;
                            x /= d;
                            double radians = Math.toRadians(mc.player.getYaw());
                            d2 = (-y * Math.sin(radians) + x * Math.cos(radians)) * this.speed.getValue().floatValue();
                            d3 = (y * Math.cos(radians) + x * Math.sin(radians)) * this.speed.getValue().floatValue();
                        }

                        vehicle.setPosition(vehicle.getX() + d2, vehicle.getY() + verticalSpeed, vehicle.getZ() + d3);
                        vehicle.setVelocity(0.0, 0.0, 0.0);
                    } else if (d > 1.0E-4) {
                        y /= d;
                        x /= d;
                        double radians2 = Math.toRadians(mc.player.getYaw());
                        double d4 = -y * Math.sin(radians2) + x * Math.cos(radians2);
                        double d5 = y * Math.cos(radians2) + x * Math.sin(radians2);
                        vehicle.setVelocity(d4 * this.speed.getValue().floatValue(), verticalSpeed, d5 * this.speed.getValue().floatValue());
                    } else {
                        vehicle.setVelocity(0.0, verticalSpeed, 0.0);
                    }

                    if (this.antiKick.getValue() && mc.player.age % 40 == 0) {
                        vehicle.setPosition(vehicle.getX(), vehicle.getY() - 0.04, vehicle.getZ());
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null) {
            if (this.cancelVehiclePackets.getValue() && !event.isSend()) {
                Entity vehicle = mc.player.getVehicle();
                if (vehicle != null) {
                    if (event.getPacket() instanceof VehicleMoveS2CPacket || event.getPacket() instanceof EntityAttachS2CPacket) {
                        event.cancel();
                        return;
                    }

                    if (event.getPacket() instanceof EntityS2CPacket entityS2CPacket && entityS2CPacket.getEntity(mc.world) == vehicle) {
                        event.cancel();
                        return;
                    }
                }
            }

            if (this.mode.is("Packet") && event.isSend()) {
                if (event.getPacket() instanceof VehicleMoveC2SPacket) {
                    if (!this.sendingVehiclePacket) {
                        Entity vehicle2 = mc.player.getVehicle();
                        if (vehicle2 != null) {
                            event.cancel();
                            this.sendingVehiclePacket = true;

                            try {
                                mc.player.networkHandler.sendPacket(VehicleMoveC2SPacket.fromVehicle(vehicle2));
                            } finally {
                                this.sendingVehiclePacket = false;
                            }
                        }
                    }
                }
            }
        }
    }

    private void mountNearestBoat() {
        if (mc.interactionManager != null) {
            Iterator<BoatEntity> iterator = mc.world
                .getEntitiesByClass(BoatEntity.class, mc.player.getBoundingBox().expand(5.0), boatEntity -> !boatEntity.hasPassengers())
                .iterator();
            if (iterator.hasNext()) {
                BoatEntity entity = iterator.next();
                mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.interact(entity, mc.player.isSneaking(), Hand.MAIN_HAND));
            }
        }
    }

    private boolean isUnsafePosition(Entity entity) {
        return entity.getY() < -60.0
            ? true
            : !mc.world.isChunkLoaded(ChunkSectionPos.getSectionCoord(entity.getX()), ChunkSectionPos.getSectionCoord(entity.getZ()));
    }
}
