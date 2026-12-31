package zelesta.topka.other.utils.aura;

import java.util.Optional;
import java.util.function.Predicate;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.World;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class RayTraceUtil implements IMinecraft {
    public static EntityHitResult traceEntities(Entity entity, Vec3d from, Vec3d to, Box box, Predicate<Entity> predicate, double d) {
        World entityWorld = entity.getEntityWorld();
        double d2 = d;
        Entity entity2 = null;
        Vec3d pos = null;

        for (Entity otherEntity : entityWorld.getOtherEntities(entity, box, predicate)) {
            Box expand = otherEntity.getBoundingBox().expand(otherEntity.getTargetingMargin());
            Optional<Vec3d> optional = expand.raycast(from, to);
            if (expand.contains(from) || optional.isPresent()) {
                double d3 = optional.map(from::squaredDistanceTo).orElse(0.0);
                d3 = Math.sqrt(d3);
                if ((d3 < d2 || d2 == 0.0) && otherEntity.getRootVehicle() != entity.getRootVehicle()) {
                    entity2 = otherEntity;
                    pos = optional.orElse(from);
                    d2 = d3;
                }
            }
        }

        return entity2 == null ? null : new EntityHitResult(entity2, pos);
    }

    public static HitResult calculateRayTrace(double value, float f, float f2, Entity entity, boolean flag) {
        float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
        Vec3d cameraPosVec = mc.player.getCameraPosVec(tickProgress);
        Vec3d vectorForRotation = getVectorForRotation(f2, f);
        Vec3d max = cameraPosVec.add(vectorForRotation.multiply(value));
        HitResult hitResult = traceBlock(cameraPosVec, max, ShapeType.COLLIDER, FluidHandling.NONE);
        double squaredDistanceTo = hitResult.getPos().squaredDistanceTo(cameraPosVec);
        Box expand = entity.getBoundingBox().stretch(vectorForRotation.multiply(value)).expand(1.0);
        EntityHitResult entityHitResult = ProjectileUtil.raycast(
            entity, cameraPosVec, max, expand, entity2 -> !entity2.isSpectator() && entity2.isAlive() && entity2.canHit(), value * value
        );
        return (entityHitResult == null || !flag && !(entityHitResult.getPos().squaredDistanceTo(cameraPosVec) < squaredDistanceTo) ? hitResult : entityHitResult);
    }

    public static boolean rayTraceEntity(float f, float f2, double value, Entity entity) {
        float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
        Vec3d cameraPosVec = mc.player.getCameraPosVec(tickProgress);
        Vec3d vectorForRotation = getVectorForRotation(f2, f);
        Vec3d to = cameraPosVec.add(vectorForRotation.multiply(value));
        if (mc.player != null && mc.player.isGliding() && entity.distanceTo(entity) > value * 3.0) {
            return true;
        } else {
            Box boundingBox = entity.getBoundingBox();
            return boundingBox.contains(cameraPosVec) || boundingBox.raycast(cameraPosVec, to).isPresent();
        }
    }

    public static Vec3d getVectorForRotation(float f, float f2) {
        float value = -f2 * (float) (Math.PI / 180.0) - (float) Math.PI;
        float value2 = -f * (float) (Math.PI / 180.0);
        float f3 = MathHelper.cos(value);
        float f4 = MathHelper.sin(value);
        float f5 = -MathHelper.cos(value2);
        float y = MathHelper.sin(value2);
        return new Vec3d(f4 * f5, y, f3 * f5);
    }

    public static HitResult traceBlock(Vec3d start, Vec3d end, ShapeType shapeType, FluidHandling fluidHandling) {
        return mc.world.raycast(new RaycastContext(start, end, shapeType, fluidHandling, mc.player));
    }

    public static Vec3d calculateViewVector(float f, float f2) {
        float value = (float)(f2 * (Math.PI / 180.0));
        float value2 = (float)(-f * (Math.PI / 180.0));
        float f3 = MathHelper.cos(value2);
        float f4 = MathHelper.sin(value2);
        float f5 = MathHelper.cos(value);
        float f6 = MathHelper.sin(value);
        return new Vec3d(f4 * f5, -f6, f3 * f5);
    }
}
