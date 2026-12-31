package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.AntiTrap;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.features.module.impl.combat.TriggerBot;
import zelesta.topka.features.module.impl.movement.NoClip;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.player.NoPush;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.rotation.Rotation;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayerEntity.class})
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayerEntity {
    @Unique
    private Rotation zelesta$grimSilentRotation;
    @Shadow
    private int ticksToNextAutoJump;
    @Shadow
    public float renderPitch;
    @Shadow
    public float renderYaw;
    @Shadow
    public float lastRenderPitch;
    @Shadow
    public float lastRenderYaw;

    @Inject(
        method = {"tick()V"},
        at = {@At("HEAD")}
    )
    private void onTickHead(CallbackInfo ci) {
        new EventUpdate().hook();
    }

    @Inject(method = "canStartSprinting()Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void holdSprintForAura(CallbackInfoReturnable<Boolean> cir) {
        if (AttackAura.get().isSprintPaused() || TriggerBot.get().isSprintPaused() || AutoTotem.get().holdsSprint()) {
            cir.setReturnValue(false);
        }
    }

    @ModifyExpressionValue(
        method = {"canStartSprinting()Z", "shouldStopSprinting()Z"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/input/Input;hasForwardMovement()Z"
        )},
        require = 2
    )
    private boolean allowTPAuraSprint(boolean flag) {
        ClientPlayerEntity thisValue = (ClientPlayerEntity)(Object)this;
        return flag
            || (Speed.isTPAuraActive() || Speed.holdsNcpSprint())
                && thisValue.input.playerInput.sprint()
                && thisValue.input.getMovementInput().lengthSquared() > 0.0F;
    }

    @Inject(method = "tickMovement()V", at = @At("HEAD"), require = 1)
    private void clearTPAuraAutoJump(CallbackInfo ci) {
        if (Speed.isTPAuraActive()) {
            this.ticksToNextAutoJump = 0;
        }
    }

    @Shadow
    @Override
    public abstract boolean isUsingItem();

    public ClientPlayerEntityMixin(ClientWorld world, GameProfile profile) {
        super(world, profile);
    }

    @Inject(method = "getActiveItemSpeedMultiplier()F", at = @At("RETURN"), cancellable = true, require = 1)
    private void zelesta$itemUseSpeedMultiplier(CallbackInfoReturnable<Float> cir) {
        if (this.isUsingItem() && !this.hasVehicle()) {
            UsingItemEvent event = new UsingItemEvent((byte)1);
            event.hook();
            if (event.isCancelled() && event.getSpeedMultiplier() != cir.getReturnValueF()) {
                cir.setReturnValue(event.getSpeedMultiplier());
            }
        }
    }

    @Inject(
        method = {"tickMovementInput()V"},
        at = {@At("TAIL")}
    )
    private void fixCameraRenderAngles(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.player == (Object)this) {
            Camera camera = client.gameRenderer.getCamera();
            this.renderPitch = this.lastRenderPitch + (camera.getPitch() - this.lastRenderPitch) * 0.5F;
            this.renderYaw = this.lastRenderYaw + (camera.getYaw() - this.lastRenderYaw) * 0.5F;
        }
    }

    @Inject(method = "sendMovementPackets()V", at = @At("HEAD"), cancellable = true)
    private void preMotion(CallbackInfo ci) {
        this.zelesta$grimSilentRotation = null;
        AttackAura.get().refreshHvHRotationAfterMovement();
        MotionEvent event = new MotionEvent(this.getX(), this.getY(), this.getZ(), this.getYaw(1.0F), this.getPitch(1.0F), this.isOnGround());
        event.hook();
        if (event.isCancelled()) {
            ci.cancel();
        } else {
            this.zelesta$grimSilentRotation = AttackAura.get().grimSilentMovementRotation();
        }
    }

    @ModifyExpressionValue(
        method = {"sendMovementPackets()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getYaw()F"
        )},
        require = 4
    )
    private float grimSilentYaw(float f) {
        return this.zelesta$grimSilentRotation == null ? f : this.zelesta$grimSilentRotation.yaw;
    }

    @ModifyExpressionValue(
        method = {"sendMovementPackets()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;getPitch()F"
        )},
        require = 4
    )
    private float grimSilentPitch(float f) {
        return this.zelesta$grimSilentRotation == null ? f : this.zelesta$grimSilentRotation.pitch;
    }

    @Inject(
        method = {"sendMovementPackets()V"},
        at = {@At("TAIL")}
    )
    private void postMotion(CallbackInfo ci) {
        this.zelesta$grimSilentRotation = null;
    }

    @Inject(method = "pushOutOfBlocks(DD)V", at = @At("HEAD"), cancellable = true)
    public void pushOutOfBlocks(double d, double d2, CallbackInfo ci) {
        NoPush noPush = Client.get().moduleManager().get(NoPush.class);
        if (noPush != null && noPush.block.getValue() && noPush.isEnabled()) {
            ci.cancel();
        }

        NoClip noClip = NoClip.get();
        if (noClip != null && noClip.passesWalls()) {
            ci.cancel();
        }
    }

    @Shadow
    protected abstract void autoJump(float f, float f2);

    @Inject(
        method = {"move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"
        )},
        cancellable = true
    )
    public void onMoveHook(MovementType type, Vec3d movement, CallbackInfo ci) {
        MoveEvent event = new MoveEvent(type, movement);
        event.hook();
        double getX = this.getX();
        double getZ = this.getZ();
        super.move(type, event.getMovement());
        if (!Speed.isTPAuraActive()) {
            this.autoJump((float)(this.getX() - getX), (float)(this.getZ() - getZ));
        }

        ci.cancel();
    }

    @WrapOperation(
        method = {"getCrosshairTarget(Lnet/minecraft/entity/Entity;DDF)Lnet/minecraft/util/hit/HitResult;"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/projectile/ProjectileUtil;raycast(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Box;Ljava/util/function/Predicate;D)Lnet/minecraft/util/hit/EntityHitResult;"
        )}
    )
    private static EntityHitResult wrapCrosshairRaycast(
        Entity entity, Vec3d vec, Vec3d vec2, Box box, Predicate<Entity> predicate, double d, Operation<EntityHitResult> original
    ) {
        Predicate<Entity> predicate2 = entity2 -> predicate.test(entity2) && !AntiTrap.shouldIgnore(entity2);
        return original.call(entity, vec, vec2, box, predicate2, d);
    }
}
