package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Safe Walk",
    desc = "Prevents edge falls",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class SafeWalk extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Clamp", "Sneak");

    public static SafeWalk get() {
        return Instance.get(SafeWalk.class);
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.mode.is("Sneak")) {
            if (mc.player != null && mc.world != null) {
                if (mc.player.isOnGround() && !mc.player.isSneaking()) {
                    Vec3d velocity = mc.player.getVelocity();
                    double x = velocity.x != 0.0
                        ? velocity.x
                        : (mc.player.forwardSpeed > 0.0F ? -Math.sin(Math.toRadians(mc.player.getYaw())) * 0.2 : 0.0);
                    double z = velocity.z != 0.0
                        ? velocity.z
                        : (mc.player.forwardSpeed > 0.0F ? Math.cos(Math.toRadians(mc.player.getYaw())) * 0.2 : 0.0);
                    if (mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(x, -1.0, z))) {
                        PlayerInput input = event.getInput();
                        event.setInput(
                            new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), input.jump(), true, input.sprint())
                        );
                    }
                }
            }
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        clampToLedge(event);
    }

    static void clampToLedge(MoveEvent event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.isOnGround() && !mc.player.isSneaking()) {
                Vec3d movement = event.getMovement();
                double x = movement.x;
                double z = movement.z;
                if (x != 0.0 || z != 0.0) {
                    while (x != 0.0 && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(x, -1.0, 0.0))) {
                        if (x < 0.05 && x >= -0.05) {
                            x = 0.0;
                        } else if (x > 0.0) {
                            x -= 0.05;
                        } else {
                            x += 0.05;
                        }
                    }

                    while (z != 0.0 && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, -1.0, z))) {
                        if (z < 0.05 && z >= -0.05) {
                            z = 0.0;
                        } else if (z > 0.0) {
                            z -= 0.05;
                        } else {
                            z += 0.05;
                        }
                    }

                    while (
                        x != 0.0 && z != 0.0 && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(x, -1.0, z))
                    ) {
                        x = x < 0.05 && x >= -0.05 ? 0.0 : (x > 0.0 ? x - 0.05 : x + 0.05);
                        z = z < 0.05 && z >= -0.05 ? 0.0 : (z > 0.0 ? z - 0.05 : z + 0.05);
                    }

                    event.setMovement(new Vec3d(x, movement.y, z));
                }
            }
        }
    }
}
