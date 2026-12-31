package zelesta.hud.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.hud.GlassHotbarModule;
import zelesta.hud.module.impl.hud.GlassScoreboardModule;
import zelesta.hud.module.impl.hud.TitlesModule;
import zelesta.hud.module.impl.visual.Crosshair;
import zelesta.topka.features.module.impl.utils.Panic;

@Environment(EnvType.CLIENT)
@Mixin({InGameHud.class})
public abstract class HudInGameMixin {
    @Shadow
    private Text title;
    @Shadow
    private int titleRemainTicks;
    @Shadow
    private int titleFadeInTicks;
    @Shadow
    private int titleStayTicks;
    @Shadow
    private int titleFadeOutTicks;
    @Unique
    private boolean minee$titleScaled;

    @Inject(
        method = {"renderStatusEffectOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void minee$hideVanillaEffects(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (HudModules.potions() != null && HudModules.potions().hidesVanilla()) {
            ci.cancel();
        }
    }

    @WrapWithCondition(
        method = {"renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
        )}
    )
    private boolean minee$customCrosshair(DrawContext context, RenderPipeline renderPipeline, Identifier identifier, int i, int i2, int i3, int i4) {
        Crosshair crosshair = HudModules.crosshair();
        if (crosshair != null && crosshair.isEnabled() && identifier.getPath().equals("hud/crosshair")) {
            crosshair.render(context);
            return false;
        } else {
            return true;
        }
    }

    @Inject(
        method = {"renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void minee$glassHotbar(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (!Panic.isPanicActive()) {
            if (HudModules.hotbar() != null && HudModules.hotbar().isEnabled()) {
                ci.cancel();
            } else {
                GlassHotbarModule glassHotbar = HudModules.glassHotbar();
                if (glassHotbar != null && glassHotbar.isEnabled() && MinecraftClient.getInstance().getCameraEntity() instanceof PlayerEntity player) {
                    glassHotbar.renderBackground(context, player);
                }
            }
        }
    }

    @WrapWithCondition(
        method = {"renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
        )}
    )
    private boolean minee$skipVanillaHotbar(DrawContext context, RenderPipeline renderPipeline, Identifier identifier, int i, int i2, int i3, int i4) {
        if (Panic.isPanicActive()) {
            return true;
        } else {
            GlassHotbarModule glassHotbar = HudModules.glassHotbar();
            if (glassHotbar != null && glassHotbar.isEnabled()) {
                String path = identifier.getPath();
                return !path.startsWith("hud/hotbar") || path.startsWith("hud/hotbar_attack");
            } else {
                return true;
            }
        }
    }

    @Inject(
        method = {"renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void minee$glassScoreboard(DrawContext context, ScoreboardObjective scoreboardObjective, CallbackInfo ci) {
        if (!Panic.isPanicActive()) {
            GlassScoreboardModule glassScoreboard = HudModules.glassScoreboard();
            if (glassScoreboard != null && glassScoreboard.isEnabled()) {
                glassScoreboard.render(context, scoreboardObjective);
                ci.cancel();
            }
        }
    }

    @Inject(
        method = {"renderTitleAndSubtitle(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")}
    )
    private void minee$titleStart(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        TitlesModule titles = HudModules.titles();
        this.minee$titleScaled = titles != null && titles.isEnabled() && this.title != null && this.titleRemainTicks > 0;
        if (this.minee$titleScaled) {
            float f = this.titleRemainTicks - renderTickCounter.getTickProgress(false);
            float f2 = titles.scaleFactor(f, this.titleFadeInTicks, this.titleStayTicks, this.titleFadeOutTicks);
            float f3 = context.getScaledWindowWidth() / 2.0F;
            float f4 = context.getScaledWindowHeight() / 2.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(f3, f4);
            context.getMatrices().scale(f2, f2);
            context.getMatrices().translate(-f3, -f4);
        }
    }

    @Inject(
        method = {"renderTitleAndSubtitle(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("TAIL")}
    )
    private void minee$titleEnd(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (this.minee$titleScaled) {
            context.getMatrices().popMatrix();
        }

        this.minee$titleScaled = false;
    }
}
