package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.render.Animations;
import zelesta.topka.features.module.impl.render.CameraClip;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.render.SmoothCamera;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventRotation;

@Environment(EnvType.CLIENT)
@Mixin({Camera.class})
public abstract class CameraMixin {
    @Unique
    private EventRotation night$rotationEvent;
    @Unique
    private float night$originalYaw;
    @Unique
    private float night$originalPitch;
    @Unique
    private boolean night$inverseView;
    @Shadow
    private Entity focusedEntity;
    @Shadow
    private float lastTickProgress;
    @Shadow
    private Vec3d pos;
    @Shadow
    @Final
    private Mutable blockPos;

    @Inject(
        method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
        at = {@At("HEAD")}
    )
    private void onUpdateHead(World world, Entity entity, boolean flag, boolean flag2, float tickProgress, CallbackInfo ci) {
        this.night$inverseView = flag && flag2;
        if (entity != null) {
            this.night$originalYaw = entity.getYaw(tickProgress);
            this.night$originalPitch = entity.getPitch(tickProgress);
            this.night$rotationEvent = new EventRotation(this.night$originalYaw, this.night$originalPitch, tickProgress);
            this.night$rotationEvent.hook();
        } else {
            this.night$rotationEvent = null;
        }
    }

    @ModifyArgs(
        method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setPos(DDD)V"
        )
    )
    private void zelesta$lowerTPAuraView(Args args, World world, Entity entity, boolean flag, boolean flag2, float f) {
        if (flag && entity != null && entity == MinecraftClient.getInstance().player && Speed.isTPAuraActive()) {
            double d = MathHelper.lerp((double)f, entity.lastY, entity.getY());
            double y = args.<Double>get(1);
            double y2 = Speed.tpAuraRenderY(entity, d) + Math.max(0.25, y - d);
            if (y2 < y) {
                Vec3d start = new Vec3d(args.<Double>get(0), y, args.<Double>get(2));
                BlockHitResult blockHitResult = world.raycast(
                    new RaycastContext(start, new Vec3d(start.x, y2, start.z), ShapeType.COLLIDER, FluidHandling.NONE, entity)
                );
                if (blockHitResult.getType() != Type.MISS) {
                    y2 = Math.min(y, blockHitResult.getPos().y + 0.12);
                }

                args.set(1, y2);
            }
        }
    }

    @ModifyVariable(method = "clipToSpace(F)F", at = @At("HEAD"), argsOnly = true)
    private float zelesta$clipDistance(float f) {
        CameraClip cameraClip = CameraClip.get();
        return cameraClip != null && cameraClip.isEnabled() && !cameraClip.noClip.getValue() ? cameraClip.distance.getValue() : f;
    }

    @Inject(method = "clipToSpace(F)F", at = @At("HEAD"), cancellable = true)
    private void onClipToSpace(float returnValue, CallbackInfoReturnable<Float> cir) {
        CameraClip cameraClip = CameraClip.get();
        if (cameraClip != null && cameraClip.isEnabled() && cameraClip.noClip.getValue()) {
            cir.setReturnValue(cameraClip.distance.getValue());
        } else if (Removals.hides("Camera through blocks")) {
            cir.setReturnValue(returnValue);
        } else {
            Animations animations = Client.get() != null && Client.get().moduleManager() != null
                ? Client.get().moduleManager().get(Animations.class)
                : null;
            if (animations != null
                && animations.isEnabled()
                && animations.perspective.getValue()
                && !MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
                float perspective = animations.perspective();
                if (perspective > 0.05F) {
                    cir.setReturnValue(returnValue * perspective);
                    return;
                }
            }

            SmoothCamera smoothCamera = SmoothCamera.get();
            if (smoothCamera != null && smoothCamera.isEnabled() && !MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
                cir.setReturnValue(
                    smoothCamera.getInterpolatedDistance(MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true))
                );
            }
        }
    }

    @Shadow
    public abstract void setRotation(float f, float f2);

    @Shadow
    protected abstract void setPos(double d, double d2, double d3);

    @Unique
    private float zelesta$rideYaw() {
        return this.focusedEntity == MinecraftClient.getInstance().player && SpecHelper.mounted()
            ? SpecHelper.cameraYawOffset(this.lastTickProgress)
            : 0.0F;
    }

    @Redirect(
        method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"
        )
    )
    private void redirectSetRotation(Camera camera, float f, float f2) {
        float f3 = this.zelesta$rideYaw();
        if (this.night$rotationEvent != null
            && (
                this.night$rotationEvent.getYaw() != this.night$originalYaw
                    || this.night$rotationEvent.getPitch() != this.night$originalPitch
            )) {
            if (this.night$inverseView) {
                this.setRotation(this.night$rotationEvent.getYaw() + 180.0F + f3, -this.night$rotationEvent.getPitch());
            } else {
                this.setRotation(this.night$rotationEvent.getYaw() + f3, this.night$rotationEvent.getPitch());
            }
        } else {
            this.setRotation(f + f3, f2);
        }
    }

    @Inject(method = "setPos(Lnet/minecraft/util/math/Vec3d;)V", at = @At("HEAD"), cancellable = true)
    private void posHook(Vec3d pos, CallbackInfo ci) {
        CameraPositionEvent event = new CameraPositionEvent(pos);
        event.hook();
        this.pos = pos = event.getPos();
        this.blockPos.set(pos.x, pos.y, pos.z);
        ci.cancel();
    }
}
