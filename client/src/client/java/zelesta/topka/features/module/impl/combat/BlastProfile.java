package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@Environment(EnvType.CLIENT)
final class BlastProfile implements IMinecraft {
    private final ModeSetting profile;

    BlastProfile(Module module) {
        this.profile = new ModeSetting(module, "Profile", "Custom", "Legit", "Instant", "Grim");
    }

    boolean custom() {
        return this.profile.is("Custom");
    }

    boolean legit() {
        return this.profile.is("Legit");
    }

    boolean instant() {
        return this.profile.is("Instant");
    }

    boolean grim() {
        return this.profile.is("Grim");
    }

    boolean singleAction() {
        return this.legit() || this.grim();
    }

    long delay(long l) {
        if (this.instant()) {
            return 0L;
        } else {
            return this.legit() ? Math.max(100L, l) : l;
        }
    }

    double reach(double d) {
        return this.singleAction() ? Math.min(d, mc.player.getBlockInteractionRange()) : d;
    }

    BlockHitResult crosshair() {
        return mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK ? blockHitResult : null;
    }

    BlockHitResult interact(BlockPos o) {
        if (!this.legit()) {
            return TargetPlaceUtil.buildInteractHit(o);
        } else {
            BlockHitResult crosshair = this.crosshair();
            return crosshair != null && crosshair.getBlockPos().equals(o) ? crosshair : null;
        }
    }

    BlockHitResult placement(BlockPos o) {
        if (!this.legit()) {
            return TargetPlaceUtil.buildPlacementHit(o);
        } else {
            BlockHitResult crosshair = this.crosshair();
            return crosshair != null && crosshair.getBlockPos().offset(crosshair.getSide()).equals(o) ? crosshair : null;
        }
    }

    boolean reachable(BlockHitResult blockHitResult, double d) {
        if (blockHitResult == null) {
            return false;
        } else {
            Vec3d eyePos = mc.player.getEyePos();
            double reach = this.reach(d);
            if (eyePos.squaredDistanceTo(blockHitResult.getPos()) > reach * reach) {
                return false;
            } else if (!this.legit()) {
                if (!this.grim()) {
                    return true;
                } else {
                    Vec3d end = blockHitResult.getPos().lerp(eyePos, -0.005);
                    return this.isSameFace(
                        mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player)), blockHitResult
                    );
                }
            } else {
                BlockHitResult crosshair = this.crosshair();
                return crosshair != null && this.isSameFace(crosshair, blockHitResult);
            }
        }
    }

    private boolean isSameFace(BlockHitResult blockHitResult, BlockHitResult blockHitResult2) {
        return blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(blockHitResult2.getBlockPos()) && blockHitResult.getSide() == blockHitResult2.getSide();
    }

    boolean aim(BlockHitResult blockHitResult, boolean flag) {
        if (this.legit()) {
            return blockHitResult != null && this.crosshair() != null && this.isSameFace(this.crosshair(), blockHitResult);
        } else if (!this.grim() && (!this.custom() || !flag)) {
            return !flag || TargetPlaceUtil.aimInTick(blockHitResult);
        } else {
            boolean flag2 = TargetPlaceUtil.verifySentRotation(blockHitResult);
            TargetPlaceUtil.aimAt(blockHitResult.getPos());
            return flag2;
        }
    }
}
