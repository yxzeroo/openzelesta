package zelesta.topka.features.module.impl.render.cars;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public final class PickHelper {
    private static final ThreadLocal<CameraDelta> ACTIVE_PICK = new ThreadLocal<>();

    private PickHelper() {
    }

    public static HitResult pick(Entity camera, float delta, Supplier<HitResult> supplier) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (SpecHelper.driving() && camera == client.player && (client.isIntegratedServerRunning() || SpecHelper.spec().car())) {
            CameraDelta data = ACTIVE_PICK.get();
            ACTIVE_PICK.set(new CameraDelta(camera, delta));

            HitResult hitResult;
            try {
                hitResult = supplier.get();
            } finally {
                if (data == null) {
                    ACTIVE_PICK.remove();
                } else {
                    ACTIVE_PICK.set(data);
                }
            }

            return hitResult;
        } else {
            return supplier.get();
        }
    }

    public static boolean applies(Entity entity) {
        CameraDelta data = ACTIVE_PICK.get();
        return data != null && data.camera == entity;
    }

    public static Vec3d view(Entity entity) {
        float delta = ACTIVE_PICK.get().delta;
        return entity.getRotationVector(entity.getPitch(delta), entity.getYaw(delta) + SpecHelper.cameraYawOffset(delta));
    }

    public static Vec3d eye(Entity entity, Vec3d vec) {
        if (!CompositeHelper.cockpitActive()) {
            return vec;
        } else {
            float delta = ACTIVE_PICK.get().delta;
            Vec3d vec2 = entity.getLerpedPos(delta).add(0.0, entity.getStandingEyeHeight(), 0.0);
            return vec2.lerp(CompositeHelper.cockpitPosition(delta), SpecHelper.boarding(delta));
        }
    }

    @Environment(EnvType.CLIENT)
    private record CameraDelta(Entity camera, float delta) {
    }
}
