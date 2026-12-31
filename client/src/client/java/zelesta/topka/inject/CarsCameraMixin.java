package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
@Mixin({Camera.class})
public abstract class CarsCameraMixin {
    @Shadow
    private Entity focusedEntity;
    @Shadow
    private boolean thirdPerson;
    @Shadow
    private float lastTickProgress;

    @ModifyArgs(
        method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setPos(DDD)V"
        )
    )
    private void zelesta$cars_mountFocus(Args args) {
        if (!this.thirdPerson && this.focusedEntity == MinecraftClient.getInstance().player && CompositeHelper.cockpitActive()) {
            Vec3d cockpitPosition = CompositeHelper.cockpitPosition(this.lastTickProgress);
            args.set(0, cockpitPosition.x);
            args.set(1, cockpitPosition.y);
            args.set(2, cockpitPosition.z);
        } else if (!this.thirdPerson
            && this.focusedEntity == MinecraftClient.getInstance().player
            && SpecHelper.visible()
            && !SpecHelper.mounted()
            && SpecHelper.boarding(this.lastTickProgress) > 0.0F) {
            Vec3d seatEye = CompositeHelper.seatEye(this.lastTickProgress);
            float boarding = SpecHelper.boarding(this.lastTickProgress);
            args.set(0, args.<Double>get(0) + (seatEye.x - args.<Double>get(0)) * boarding);
            args.set(1, args.<Double>get(1) + (seatEye.y - args.<Double>get(1)) * boarding);
            args.set(2, args.<Double>get(2) + (seatEye.z - args.<Double>get(2)) * boarding);
        } else if (this.thirdPerson
            && this.focusedEntity == MinecraftClient.getInstance().player
            && SpecHelper.visible()
            && (SpecHelper.mounted() || SpecHelper.boarding(this.lastTickProgress) > 0.0F)) {
            Vec3d cameraOffset = CompositeHelper.cameraOffset(this.lastTickProgress);
            args.set(0, args.<Double>get(0) + cameraOffset.x);
            args.set(1, args.<Double>get(1) + cameraOffset.y);
            args.set(2, args.<Double>get(2) + cameraOffset.z);
        }
    }

    @ModifyArg(
        method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"
        ),
        index = 0
    )
    private float zelesta$cars_mountDistance(float f) {
        if (this.thirdPerson && this.focusedEntity == MinecraftClient.getInstance().player && SpecHelper.visible()) {
            float boarding = SpecHelper.boarding(this.lastTickProgress);
            float f3 = Math.max(f, RealisticCars.get().cameraDistance() * SpecHelper.spec().cameraScale() * SpecHelper.scale(SpecHelper.spec()));
            return f + (f3 - f) * boarding;
        } else {
            return f;
        }
    }
}
