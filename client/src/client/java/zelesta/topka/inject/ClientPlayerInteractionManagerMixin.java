package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.topka.features.module.impl.combat.AntiTrap;
import zelesta.topka.features.module.impl.combat.PearlFeint;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroDummy;
import zelesta.topka.features.module.impl.player.NoDelay;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.InteractBlockEvent;
import zelesta.topka.other.manager.event_impl.UsingItemEvent;
import zelesta.topka.other.manager.rotation.InteractionRotation;
import zelesta.topka.other.manager.rotation.Rotation;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerMixin implements InteractionRotation {
    @Unique
    private Rotation zelesta$itemUseRotation;

    @Shadow
    public abstract ActionResult interactItem(PlayerEntity player, Hand hand);

    @Override
    public ActionResult zelesta$interactItemWithRotation(PlayerEntity player, Hand hand, Rotation zelestaitemUseRotation) {
        Rotation zelesta$itemUseRotation = this.zelesta$itemUseRotation;
        this.zelesta$itemUseRotation = zelestaitemUseRotation;

        ActionResult actionResult;
        try {
            actionResult = this.interactItem(player, hand);
        } finally {
            this.zelesta$itemUseRotation = zelesta$itemUseRotation;
        }

        return actionResult;
    }

    @ModifyExpressionValue(
        method = {"method_41929(Lnet/minecraft/util/Hand;Lnet/minecraft/entity/player/PlayerEntity;Lorg/apache/commons/lang3/mutable/MutableObject;I)Lnet/minecraft/network/packet/Packet;"},
        at = {@At(
            value = "NEW",
            target = "(Lnet/minecraft/util/Hand;IFF)Lnet/minecraft/network/packet/c2s/play/PlayerInteractItemC2SPacket;"
        )},
        require = 1
    )
    private PlayerInteractItemC2SPacket zelesta$applyItemUseRotation(PlayerInteractItemC2SPacket playerInteractItemC2SPacket) {
        PearlFeint pearlFeint = PearlFeint.get();
        if (pearlFeint != null && pearlFeint.isEnabled()) {
            pearlFeint.observeItemUse(playerInteractItemC2SPacket.getHand());
        }

        Rotation zelestaitemUseRotation = this.zelesta$itemUseRotation;
        if (zelestaitemUseRotation == null) {
            return playerInteractItemC2SPacket;
        } else {
            this.zelesta$itemUseRotation = null;
            return new PlayerInteractItemC2SPacket(playerInteractItemC2SPacket.getHand(), playerInteractItemC2SPacket.getSequence(), zelestaitemUseRotation.yaw, zelestaitemUseRotation.pitch);
        }
    }

    @ModifyExpressionValue(
        method = {"updateBlockBreakingProgress(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z"},
        at = {@At(
            value = "FIELD",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;blockBreakingCooldown:I",
            opcode = 180,
            ordinal = 0
        )},
        require = 1
    )
    private int zelesta$skipBlockBreakDelay(int i) {
        NoDelay noDelay = NoDelay.get();
        return noDelay != null && noDelay.isEnabled() && noDelay.blockBreak.getValue() ? 0 : i;
    }

    @Inject(
        method = {"interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"},
        at = {@At("RETURN")}
    )
    public void interactItemHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue() instanceof Success success && !success.swingSource().equals(SwingSource.CLIENT)) {
            UsingItemEvent event = new UsingItemEvent((byte)0);
            event.hook();
        }
    }

    @Inject(
        method = {"attackEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onAttackEntity(PlayerEntity player, Entity entity, CallbackInfo ci) {
        if (entity instanceof NeuroDummy neuroDummy) {
            neuroDummy.hit(player);
            ci.cancel();
        } else if (AntiTrap.shouldIgnore(entity)) {
            ci.cancel();
        } else {
            AttackEvent event = new AttackEvent(entity);
            event.hook();
            if (event.isCancelled()) {
                ci.cancel();
            }
        }
    }

    @Inject(
        method = {"interactEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onInteractEntity(PlayerEntity player, Entity entity, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (entity instanceof NeuroDummy || AntiTrap.shouldIgnore(entity)) {
            cir.setReturnValue(ActionResult.PASS);
        }
    }

    @Inject(
        method = {"interactEntityAtLocation(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/hit/EntityHitResult;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onInteractEntityAtLocation(
        PlayerEntity player, Entity entity, EntityHitResult entityHitResult, Hand hand, CallbackInfoReturnable<ActionResult> cir
    ) {
        if (entity instanceof NeuroDummy || AntiTrap.shouldIgnore(entity)) {
            cir.setReturnValue(ActionResult.PASS);
        }
    }

    @Inject(method = "stopUsingItem(Lnet/minecraft/entity/player/PlayerEntity;)V", at = @At("HEAD"), cancellable = true)
    public void stopUsingItemHook(CallbackInfo ci) {
        UsingItemEvent event = new UsingItemEvent((byte)2);
        event.hook();
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void gameModeHook(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        UsingItemEvent event = new UsingItemEvent((byte)-1, hand);
        event.hook();
        if (event.isCancelled()) {
            cir.setReturnValue(ActionResult.PASS);
        }
    }

    @Inject(
        method = {"interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void interactBlockHook(ClientPlayerEntity player, Hand hand, BlockHitResult blockHitResult, CallbackInfoReturnable<ActionResult> cir) {
        InteractBlockEvent event = new InteractBlockEvent(player, hand, blockHitResult);
        event.hook();
        if (event.isCancelled()) {
            cir.setReturnValue(ActionResult.PASS);
        }
    }
}
