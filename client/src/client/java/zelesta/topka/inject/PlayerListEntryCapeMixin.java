package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo.TextureAssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Capes;

@Environment(EnvType.CLIENT)
@Mixin({AbstractClientPlayerEntity.class})
public abstract class PlayerListEntryCapeMixin {
    @Inject(method = "getSkin()Lnet/minecraft/entity/player/SkinTextures;", at = @At("RETURN"), cancellable = true)
    private void replaceCape(CallbackInfoReturnable<SkinTextures> cir) {
        AbstractClientPlayerEntity thisValue = (AbstractClientPlayerEntity)(Object)this;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && Client.get() != null) {
            boolean flag = thisValue.getUuid().equals(client.player.getUuid());
            boolean friend = Client.get().friendManager().isFriend(thisValue.getName().getString());
            Capes capes = Capes.get();
            if (capes != null) {
                Identifier id = capes.capeFor(flag, friend);
                if (id != null) {
                    TextureAssetInfo cape = new TextureAssetInfo(id);
                    SkinTextures returnValue = cir.getReturnValue();
                    cir.setReturnValue(new SkinTextures(returnValue.body(), cape, cape, returnValue.model(), returnValue.secure()));
                }
            }
        }
    }
}
