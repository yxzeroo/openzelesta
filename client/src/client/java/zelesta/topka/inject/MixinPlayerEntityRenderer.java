package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.render.Emotes;
import zelesta.topka.features.module.impl.render.NameTag;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderer.class})
public class MixinPlayerEntityRenderer {
    @Inject(
        method = {"<init>(Lnet/minecraft/client/render/entity/EntityRendererFactory$Context;Z)V"},
        at = {@At("TAIL")}
    )
    private void onInit(Context context, boolean flag, CallbackInfo ci) {
        PlayerEntityRenderer thisValue = (PlayerEntityRenderer)(Object)this;
    }

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$stampEmote(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float f, CallbackInfo ci) {
        Emotes.stamp(playerEntityRenderState);
    }

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$lowerTPAuraModel(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float f, CallbackInfo ci) {
        playerEntityRenderState.y = Speed.tpAuraRenderY(playerLikeEntity, playerEntityRenderState.y);
    }

    @Inject(
        method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
        at = {@At("TAIL")}
    )
    private void onUpdateRenderState(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float f, CallbackInfo ci) {
        NameTag nameTag = NameTag.get();
        if (nameTag != null && nameTag.isEnabled() && nameTag.player.getValue()) {
            if (!(nameTag.ignoreNaked.getValue() && playerLikeEntity instanceof PlayerEntity player) || NameTag.hasArmor(player)) {
                playerEntityRenderState.playerName = null;
                playerEntityRenderState.displayName = null;
            }
        }
    }
}
