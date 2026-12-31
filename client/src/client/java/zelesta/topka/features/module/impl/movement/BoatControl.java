package zelesta.topka.features.module.impl.movement;

import java.util.Iterator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Boat Control",
    desc = "Boat motion control",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class BoatControl extends Module {
    private BoatEntity boatEntity;

    public static BoatControl get() {
        return Instance.get(BoatControl.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.boatEntity = null;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            this.boatEntity = null;
            Iterator<BoatEntity> iterator = mc.world.getEntitiesByClass(BoatEntity.class, mc.player.getBoundingBox().expand(3.0), boatEntity -> true).iterator();
            if (iterator.hasNext()) {
                BoatEntity boatEntity3 = iterator.next();
                this.boatEntity = boatEntity3;
            }

            if (this.boatEntity != null) {
                mc.player.fallDistance = 1.0;
            }
        } else {
            this.boatEntity = null;
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player != null && this.boatEntity != null) {
            if (!(mc.player.distanceTo(this.boatEntity) <= 2.5)) {
                Vec3d movement = event.getMovement();
                Vec3d vec = mc.player.getEntityPos().add(movement);
                if (vec.distanceTo(this.boatEntity.getEntityPos()) > mc.player.distanceTo(this.boatEntity)) {
                    event.setMovement(Vec3d.ZERO);
                }
            }
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && this.boatEntity != null) {
            double x = mc.player.getX();
            double y = mc.player.getY();
            double z = mc.player.getZ();
            mc.player
                .networkHandler
                .sendPacket(
                    new Full(x, y + 0.1, z, mc.player.getYaw(), mc.player.getPitch(), false, mc.player.horizontalCollision)
                );
            mc.player
                .networkHandler
                .sendPacket(new Full(x, y, z, mc.player.getYaw(), mc.player.getPitch(), false, mc.player.horizontalCollision));
        }
    }
}
