package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.combat.HitBoxExpander;
import zelesta.topka.features.module.impl.combat.Hitboxes;
import zelesta.topka.features.module.impl.movement.NoClip;
import zelesta.topka.features.module.impl.movement.NoWeb;
import zelesta.topka.features.module.impl.player.NoPush;
import zelesta.topka.features.module.impl.render.Chams;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
@Mixin({Entity.class})
public class EntityMixin {
    @ModifyExpressionValue(
        method = "move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;isLogicalSideForUpdatingMovement()Z", ordinal = 1)
    )
    public boolean fixFalldistanceValue(boolean flag) {
        return (Object)this == MinecraftClient.getInstance().player ? true : flag;
    }

    @ModifyReturnValue(
        method = {"adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;"},
        at = {@At("RETURN")},
        require = 1
    )
    private Vec3d zelesta$walkInsideBlocks(Vec3d vec, Vec3d vec2) {
        if ((Object)this != MinecraftClient.getInstance().player) {
            return vec;
        } else {
            NoClip noClip = NoClip.get();
            return noClip != null && noClip.passesWalls() ? new Vec3d(vec2.x, vec.y, vec2.z) : vec;
        }
    }

    @Inject(method = "getTargetingMargin()F", at = @At("RETURN"), cancellable = true)
    private void client$getTargetingMargin(CallbackInfoReturnable<Float> cir) {
        Entity thisValue = (Entity)(Object)this;
        Hitboxes hitboxes = Hitboxes.get();
        if (hitboxes != null && hitboxes.isEnabled() && hitboxes.isHitboxExpanded() && thisValue instanceof LivingEntity entity && hitboxes.matches(entity)) {
            cir.setReturnValue(cir.getReturnValue() + hitboxes.size.getValue());
        }
    }

    @Inject(method = "getBoundingBox()Lnet/minecraft/util/math/Box;", at = @At("RETURN"), cancellable = true)
    private void client$expandHitBox(CallbackInfoReturnable<Box> cir) {
        if ((Object)this instanceof LivingEntity && (Object)this != MinecraftClient.getInstance().player) {
            HitBoxExpander hitBoxExpander = HitBoxExpander.get();
            if (hitBoxExpander != null && hitBoxExpander.isEnabled() && ((Entity)(Object)this).getEntityWorld().isClient()) {
                cir.setReturnValue(hitBoxExpander.expand((LivingEntity)(Object)this, cir.getReturnValue()));
            }
        }
    }

    @Inject(method = "isGlowing()Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$removeGlow(CallbackInfoReturnable<Boolean> cir) {
        if (((Entity)(Object)this).getEntityWorld().isClient() && Removals.hides("Glow")) {
            Chams chams = Chams.getInstance();
            if (chams == null || !chams.isEnabled() || !Chams.isEspTarget((Entity)(Object)this)) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "isGlowing()Z", at = @At("RETURN"), cancellable = true)
    private void espMarkGlowing(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) {
            Entity thisValue = (Entity)(Object)this;
            Chams chams = Chams.getInstance();
            if (chams != null && chams.isEnabled() && Chams.isEspTarget(thisValue)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "getTeamColorValue()I", at = @At("HEAD"), cancellable = true, require = 0)
    private void espFriendTeamColor(CallbackInfoReturnable<Integer> cir) {
        Entity thisValue = (Entity)(Object)this;
        Chams chams = Chams.getInstance();
        if (chams != null && chams.isEnabled() && Chams.isEspTarget(thisValue)) {
            boolean flag = thisValue instanceof PlayerEntity player && Client.get().friendManager().isFriend(player.getName().getString());
            cir.setReturnValue(flag ? 5635925 : 16777215);
        }
    }

    @Inject(method = "pushAwayFrom(Lnet/minecraft/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void onPushAwayFrom(Entity entity, CallbackInfo ci) {
        Entity thisValue = (Entity)(Object)this;
        MinecraftClient client = MinecraftClient.getInstance();
        boolean flag = thisValue == client.player;
        boolean flag2 = entity == client.player;
        if (flag || flag2) {
            NoPush noPush = NoPush.get();
            if (noPush != null && noPush.isEnabled()) {
                if (flag && noPush.entity.getValue()) {
                    ci.cancel();
                } else if (flag2 && noPush.entity.getValue()) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(
        method = {"adjustMovementForPiston(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void zelesta$noPistonPush(Vec3d vec, CallbackInfoReturnable<Vec3d> cir) {
        if ((Object)this == MinecraftClient.getInstance().player) {
            NoPush noPush = NoPush.get();
            if (noPush != null && noPush.isEnabled() && noPush.block.getValue()) {
                cir.setReturnValue(Vec3d.ZERO);
            }
        }
    }

    @Inject(
        method = {"slowMovement(Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/Vec3d;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void zelesta$onSlowMovement(BlockState state, Vec3d vec, CallbackInfo ci) {
        if ((Object)this == MinecraftClient.getInstance().player) {
            NoPush noPush = NoPush.get();
            if (noPush != null && noPush.isEnabled()) {
                if (state.isOf(Blocks.POWDER_SNOW) && noPush.powderSnow.getValue()) {
                    ci.cancel();
                    return;
                }

                if (state.isOf(Blocks.SWEET_BERRY_BUSH) && noPush.berries.getValue()) {
                    ci.cancel();
                    return;
                }
            }

            NoWeb noWeb = NoWeb.get();
            if (noWeb != null && noWeb.isEnabled() && !noWeb.mode.is("Grim") && state.isOf(Blocks.COBWEB)) {
                ci.cancel();
            }
        }
    }
}
