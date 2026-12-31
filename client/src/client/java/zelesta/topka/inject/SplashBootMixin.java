package zelesta.topka.inject;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.boot.BootScreen;
import zelesta.topka.other.boot.BootState;

@Environment(EnvType.CLIENT)
@Mixin({SplashOverlay.class})
public class SplashBootMixin {
    @Shadow
    @Final
    private MinecraftClient client;
    @Shadow
    @Final
    private boolean reloading;
    @Shadow
    private long reloadCompleteTime;
    @Shadow
    private float progress;
    @Unique
    private boolean zelesta$coldStart;
    @Shadow
    private long reloadStartTime;

    @Redirect(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
        ),
        require = 1
    )
    private void zelesta$skipFill(DrawContext context, int i, int i2, int i3, int i4, int i5) {
    }

    @Redirect(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V"
        ),
        require = 1
    )
    private void zelesta$skipLogo(
        DrawContext context,
        RenderPipeline renderPipeline,
        Identifier identifier,
        int i,
        int i2,
        float f,
        float f2,
        int i3,
        int i4,
        int i5,
        int i6,
        int i7,
        int i8,
        int i9
    ) {
    }

    @Redirect(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/SplashOverlay;renderProgressBar(Lnet/minecraft/client/gui/DrawContext;IIIIF)V"
        ),
        require = 1
    )
    private void zelesta$skipBar(SplashOverlay splashOverlay, DrawContext context, int i, int i2, int i3, int i4, float f) {
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"), require = 1)
    private void zelesta$bootScreen(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        long measuringTimeMs = Util.getMeasuringTimeMs();
        float f2 = 1.0F;
        if (!BootState.greeted()) {
            this.zelesta$coldStart = true;
        }

        if (this.zelesta$coldStart && !BootState.waitingForOnboarding(this.client)) {
            if (!this.client.getWindow().isMinimized()) {
                context.createNewRootLayer();
                BootScreen.loading(context, f2, this.progress, true);
                BootState.playWelcome(this.client);
                if (this.reloadCompleteTime >= 0L
                    && BootState.introOn()
                    && this.client.getOverlay() == (Object)this
                    && BootState.canBeginIntro(this.client)) {
                    this.client.setOverlay(BootState.beginIntro(this.client));
                }
            }
        } else {
            if (this.reloadCompleteTime > -1L) {
                f2 = 1.0F - Math.min(1.0F, (float)(measuringTimeMs - this.reloadCompleteTime) / 1000.0F);
            } else if (this.reloading && this.reloadStartTime > -1L) {
                f2 = Math.min(1.0F, (float)(measuringTimeMs - this.reloadStartTime) / 500.0F);
            }

            BootScreen.loading(context, f2, this.reloadCompleteTime < 0L ? this.progress : 1.0F, false);
        }
    }
}
