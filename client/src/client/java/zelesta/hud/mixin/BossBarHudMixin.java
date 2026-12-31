package zelesta.hud.mixin;

import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.hud.GlassBossbarModule;

@Environment(EnvType.CLIENT)
@Mixin({BossBarHud.class})
public abstract class BossBarHudMixin {
    @Shadow
    @Final
    Map<UUID, ClientBossBar> bossBars;
    @Unique
    private float minee$shift;

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true)
    private void minee$glassBossbar(DrawContext context, CallbackInfo ci) {
        GlassBossbarModule glassBossbar = HudModules.glassBossbar();
        if (glassBossbar != null && glassBossbar.isEnabled()) {
            glassBossbar.render(context, this.bossBars.values());
            ci.cancel();
        } else {
            this.minee$shift = HudModules.island() != null && !this.bossBars.isEmpty()
                ? Math.max(0.0F, HudModules.island().reservedTop(context.getScaledWindowWidth()) - 7.0F)
                : 0.0F;
            if (this.minee$shift > 0.0F) {
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(0.0F, this.minee$shift);
            }
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;)V"},
        at = {@At("RETURN")}
    )
    private void minee$restoreBossbar(DrawContext context, CallbackInfo ci) {
        if (this.minee$shift > 0.0F) {
            context.getMatrices().popMatrix();
            this.minee$shift = 0.0F;
        }
    }
}
