package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientChunkLoadProgress;
import net.minecraft.client.world.ClientWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin({ClientChunkLoadProgress.class})
public class ClientChunkLoadProgressMixin {
    @Unique
    private static final Logger ZELESTA$LOG = LoggerFactory.getLogger("client/ChunkLoadFailsafe");
    @Unique
    private static final long FAILSAFE_MS = 45000L;
    @Unique
    private long zelesta$firstDoneCheck;
    @Unique
    private boolean zelesta$worldStarted;
    @Unique
    private boolean zelesta$failsafeLogged;

    @Inject(
        method = {"startWorldLoading(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/render/WorldRenderer;)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$resetFailsafe(ClientPlayerEntity player, ClientWorld clientWorld, WorldRenderer worldRenderer, CallbackInfo ci) {
        this.zelesta$worldStarted = true;
        this.zelesta$firstDoneCheck = System.currentTimeMillis();
        this.zelesta$failsafeLogged = false;
        ZELESTA$LOG.info("World loading started (world={}, player={})", clientWorld != null, player != null);
    }

    @Inject(
        method = {"initialChunksComing()V"},
        at = {@At("HEAD")}
    )
    private void zelesta$logInitialChunks(CallbackInfo ci) {
        long l = this.zelesta$firstDoneCheck > 0L ? System.currentTimeMillis() - this.zelesta$firstDoneCheck : -1L;
        ZELESTA$LOG.info("Initial chunks coming signal received ({} ms after start)", l);
    }

    @Inject(method = "isDone()Z", at = @At("RETURN"), cancellable = true)
    private void zelesta$loadingScreenFailsafe(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            if (this.zelesta$worldStarted) {
                long l = this.zelesta$firstDoneCheck > 0L ? System.currentTimeMillis() - this.zelesta$firstDoneCheck : -1L;
                ZELESTA$LOG.info("World loading finished normally ({} ms)", l);
            }

            this.zelesta$worldStarted = false;
            this.zelesta$firstDoneCheck = 0L;
            this.zelesta$failsafeLogged = false;
        } else if (this.zelesta$worldStarted) {
            long currentTimeMillis = System.currentTimeMillis();
            if (this.zelesta$firstDoneCheck == 0L) {
                this.zelesta$firstDoneCheck = currentTimeMillis;
            } else {
                if (currentTimeMillis - this.zelesta$firstDoneCheck >= 45000L) {
                    if (!this.zelesta$failsafeLogged) {
                        this.zelesta$failsafeLogged = true;
                        ClientChunkLoadProgress thisValue = (ClientChunkLoadProgress)(Object)this;
                        ZELESTA$LOG.warn(
                            "Loading screen stuck for over {} ms (hasProgress={}, progress={}), forcing it closed",
                            new Object[]{45000L, thisValue.hasProgress(), thisValue.getLoadProgress()}
                        );
                    }

                    cir.setReturnValue(true);
                }
            }
        }
    }
}
