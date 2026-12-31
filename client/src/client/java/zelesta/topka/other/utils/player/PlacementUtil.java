package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class PlacementUtil implements IMinecraft {
    private PlacementUtil() {
    }

    public static boolean place(BlockPos pos, int slot, boolean flag, boolean flag2) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            BlockHitResult placementHit = TargetPlaceUtil.buildPlacementHit(pos);
            if (placementHit == null) {
                return false;
            } else {
                if (flag) {
                    TargetPlaceUtil.aimAt(placementHit.getPos());
                }

                return TargetPlaceUtil.place(placementHit, slot, flag2);
            }
        } else {
            return false;
        }
    }

    public static void aimAt(Vec3d vec) {
        if (mc.player != null) {
            Vec3d vec2 = vec.subtract(mc.player.getEyePos());
            float degrees = (float)Math.toDegrees(Math.atan2(vec2.z, vec2.x)) - 90.0F;
            float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec2.y, Math.hypot(vec2.x, vec2.z))), -90.0, 90.0);
            RotationComponent.update(new Rotation(MathHelper.wrapDegrees(degrees), pitch), 180.0F, 180.0F, 0, 3);
        }
    }

    public static Direction sideTowardsPlayer(BlockPos vec) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d ofCenter = Vec3d.ofCenter(vec);
        double d = eyePos.x - ofCenter.x;
        double d2 = eyePos.y - ofCenter.y;
        double d3 = eyePos.z - ofCenter.z;
        if (Math.abs(d) > Math.abs(d2) && Math.abs(d) > Math.abs(d3)) {
            return d > 0.0 ? Direction.EAST : Direction.WEST;
        } else if (Math.abs(d3) > Math.abs(d2)) {
            return d3 > 0.0 ? Direction.SOUTH : Direction.NORTH;
        } else {
            return d2 > 0.0 ? Direction.UP : Direction.DOWN;
        }
    }
}
