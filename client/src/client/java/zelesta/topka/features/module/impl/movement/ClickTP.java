package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Click TP",
    desc = "Click-to-teleport",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class ClickTP extends Module {
    private static final double MAX_STEP_DISTANCE = 8.5;
    private final BindSetting teleportKey = new BindSetting(this, "Teleport key");
    private final BindSetting backKey = new BindSetting(this, "Back key");
    private final SliderSetting maxDistance = new SliderSetting(this, "Max distance", 50.0F, 5.0F, 100.0F, 1.0F);
    private Vec3d previousPos;

    @Override
    public void onDisable() {
        super.onDisable();
        this.previousPos = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.previousPos = null;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            int i = event.getKey();
            if (i != -1) {
                if (i == this.teleportKey.getValue()) {
                    Vec3d aimedDestination = this.aimedDestination();
                    if (aimedDestination != null) {
                        Vec3d entityPos = mc.player.getEntityPos();
                        if (this.teleportTo(aimedDestination)) {
                            this.previousPos = entityPos;
                        }
                    }
                } else if (i == this.backKey.getValue() && this.previousPos != null && this.teleportTo(this.previousPos)) {
                    this.previousPos = null;
                }
            }
        }
    }

    private Vec3d aimedDestination() {
        HitResult hitResult = mc.player.raycast(this.maxDistance.getValue().floatValue(), 1.0F, false);
        if (hitResult instanceof BlockHitResult blockHitResult && hitResult.getType() == Type.BLOCK) {
            BlockPos pos = blockHitResult.getBlockPos().up();
            return mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty()
                    && mc.world.getBlockState(pos.up()).getCollisionShape(mc.world, pos.up()).isEmpty()
                ? new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)
                : null;
        } else {
            return null;
        }
    }

    private boolean teleportTo(Vec3d position) {
        Vec3d entityPos = mc.player.getEntityPos();
        double distanceTo = entityPos.distanceTo(position);
        if (distanceTo > this.maxDistance.getValue().floatValue() + 2.0) {
            return false;
        } else {
            int i = Math.max(1, (int)Math.ceil(distanceTo / MAX_STEP_DISTANCE));

            for (int j = 1; j <= i; j++) {
                Vec3d vec = entityPos.lerp(position, (double)j / i);
                mc.player.networkHandler.sendPacket(new PositionAndOnGround(vec.x, vec.y, vec.z, j == i, false));
            }

            mc.player.setPosition(position);
            mc.player.setVelocity(Vec3d.ZERO);
            return true;
        }
    }
}
