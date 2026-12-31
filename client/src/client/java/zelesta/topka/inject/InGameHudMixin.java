package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.bar.Bar;
import net.minecraft.client.gui.hud.bar.ExperienceBar;
import net.minecraft.client.gui.hud.bar.LocatorBar;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.topka.features.module.impl.render.Animations;
import zelesta.topka.features.module.impl.render.CrossHair;
import zelesta.topka.features.module.impl.render.Removals;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.other.decor.DecorationManager;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventDisplayOverlay;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.screen.clickgui.ThemeTransition;
import zelesta.topka.other.utils.render.Render2D;

@Environment(EnvType.CLIENT)
@Mixin({InGameHud.class})
public abstract class InGameHudMixin {
    @Unique
    private boolean zelesta$shiftedHeldItemTooltip;

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")}
    )
    public void zelesta$renderWorldLayer(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (this.zelesta$shouldRender()) {
            context.createNewRootLayer();
            Render2D.beginOverlay();
            context.getMatrices().pushMatrix();
            new EventDisplay(context, renderTickCounter.getTickProgress(false)).hook();
            Client.get().render2D().flushAll();
            context.getMatrices().popMatrix();
            Render2D.endOverlay();
            context.createNewRootLayer();
        }
    }

    @Unique
    private boolean zelesta$shouldRender() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return false;
        } else {
            Screen currentScreen = client.currentScreen;
            return !this.isLoadingScreen(currentScreen);
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("TAIL")}
    )
    public void onRender(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (this.zelesta$shouldRender()) {
            context.createNewRootLayer();
            Render2D.beginOverlay();
            context.getMatrices().pushMatrix();
            Client.get().componentManager().get(DecorationManager.class).post(context.getMatrices());
            new EventDisplayOverlay(context, renderTickCounter.getTickProgress(false)).hook();
            if (!(client.currentScreen instanceof ClickGuiScreen)) {
                ThemeTransition.render();
            }

            Client.get().render2D().flushAll();
            context.getMatrices().popMatrix();
            Render2D.endOverlay();
        }
    }

    @Inject(
        method = {"renderStatusEffectOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onRenderStatusEffectOverlay(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(
        method = {"renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void removeVanillaCrosshair(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (MinecraftClient.getInstance().currentScreen != null) {
            ci.cancel();
        } else {
            CrossHair crossHair = CrossHair.getInstance();
            if (crossHair != null && crossHair.isEnabled()) {
                crossHair.renderCrosshair(context, renderTickCounter.getTickProgress(false));
                ci.cancel();
            }
        }
    }

    @Inject(
        method = {"renderVignetteOverlay(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/Entity;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onRenderVignetteOverlay(DrawContext context, Entity entity, CallbackInfo ci) {
        if (Removals.hides("Vignette")) {
            ci.cancel();
        }
    }

    @Unique
    private boolean isLoadingScreen(Screen screen) {
        if (screen == null) {
            return false;
        }

        String name = screen.getClass().getSimpleName().toLowerCase();
        String fullName = screen.getClass().getName().toLowerCase();
        return name.contains("loading")
            || name.contains("progress")
            || name.contains("connecting")
            || name.contains("downloading")
            || name.contains("terrain")
            || name.contains("generating")
            || name.contains("saving")
            || name.contains("reload")
            || name.contains("resource")
            || name.contains("pack")
            || fullName.contains("mojang");
    }

    @Inject(method = "renderNauseaOverlay(Lnet/minecraft/client/gui/DrawContext;F)V", at = @At("HEAD"), cancellable = true)
    private void onRenderNauseaOverlay(DrawContext context, float f, CallbackInfo ci) {
        if (Removals.hides("Nausea")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPortalOverlay(Lnet/minecraft/client/gui/DrawContext;F)V", at = @At("HEAD"), cancellable = true)
    private void onRenderPortalOverlay(DrawContext context, float f, CallbackInfo ci) {
        if (Removals.hides("Portal overlay")) {
            ci.cancel();
        }
    }

    @Inject(
        method = {"renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onRenderScoreboard(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (!Panic.isPanicActive()) {
            if (Removals.hides("Scoreboard")) {
                ci.cancel();
            } else {
                HudModule hudModule = HudModules.byId("scoreboard");
                if (hudModule != null && hudModule.isEnabled()) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "renderStatusBars(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true)
    private void zelesta$cancelVanillaStatusBars(DrawContext context, CallbackInfo ci) {
        if (zelesta$hasCustomHotbar()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldShowExperienceBar()Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$cancelExperienceBar(CallbackInfoReturnable<Boolean> cir) {
        if (zelesta$hideVanillaExperienceBar()) {
            cir.setReturnValue(false);
        }
    }

    @WrapWithCondition(
        method = {"renderMainHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/bar/Bar;renderBar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"
        )},
        require = 1
    )
    private boolean zelesta$skipVanillaExperienceBar(Bar bar, DrawContext context, RenderTickCounter renderTickCounter) {
        return !zelesta$hiddenBar(bar);
    }

    @WrapWithCondition(
        method = {"renderMainHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/bar/Bar;renderAddons(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"
        )},
        require = 1
    )
    private boolean zelesta$skipVanillaBarAddons(Bar bar, DrawContext context, RenderTickCounter renderTickCounter) {
        return !zelesta$hiddenBar(bar);
    }

    @WrapWithCondition(
        method = {"renderMainHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/bar/Bar;drawExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;I)V"
        )},
        require = 1
    )
    private boolean zelesta$skipVanillaExperienceLevel(DrawContext context, TextRenderer textRenderer, int i) {
        return !zelesta$hideVanillaExperienceBar();
    }

    @Unique
    private static boolean zelesta$hiddenBar(Bar bar) {
        return bar instanceof ExperienceBar && zelesta$hideVanillaExperienceBar()
            || bar instanceof LocatorBar && zelesta$hasCustomHotbar();
    }

    @Unique
    private static boolean zelesta$hideVanillaExperienceBar() {
        return zelesta$hasCustomHotbar() || Removals.hides("Experience bar");
    }

    @Unique
    private static boolean zelesta$hasCustomHotbar() {
        return Panic.isPanicActive()
            ? false
            : HudModules.hotbar() != null && HudModules.hotbar().isEnabled()
                || HudModules.glassHotbar() != null && HudModules.glassHotbar().isEnabled();
    }

    @Inject(
        method = {"renderBossBarHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void onRenderBossBar(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        if (Removals.hides("Bossbar")) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(
        method = {"renderCrosshair(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", "renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;",
            ordinal = 0,
            slice = "attackIndicator"
        )},
        slice = {@Slice(
            id = "attackIndicator",
            from = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/client/option/GameOptions;getAttackIndicator()Lnet/minecraft/client/option/SimpleOption;"
            )
        )},
        require = 2
    )
    private Object zelesta$hideAttackIndicator(Object object) {
        return object instanceof AttackIndicator && Removals.hides("Attack indicator") ? AttackIndicator.OFF : object;
    }

    @Inject(
        method = {"renderPlayerList(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        cancellable = true,
        require = 0
    )
    private void zelesta$renderPlayerList(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.tab.getValue()) {
            if (!client.options.playerListKey.isPressed() && !(animations.tab() > 0.001F)) {
                client.inGameHud.getPlayerListHud().setVisible(false);
            } else {
                client.inGameHud.getPlayerListHud().setVisible(true);
                context.createNewRootLayer();
                if (client.world != null) {
                    Scoreboard scoreboard = client.world.getScoreboard();
                    ScoreboardObjective objectiveForSlot = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
                    client.inGameHud.getPlayerListHud().render(context, context.getScaledWindowWidth(), scoreboard, objectiveForSlot);
                }
            }

            ci.cancel();
        }
    }

    @Inject(
        method = {"renderMainHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("HEAD")},
        require = 0
    )
    private void zelesta$hotbarHead(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.hotbar.getValue()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0F, -16.0F * animations.chat());
        }
    }

    @Inject(
        method = {"renderMainHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = {@At("RETURN")},
        require = 0
    )
    private void zelesta$hotbarReturn(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.hotbar.getValue()) {
            context.getMatrices().popMatrix();
        }
    }

    @ModifyArg(
        method = {"renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V",
            ordinal = 1
        ),
        index = 2,
        require = 0
    )
    private int zelesta$hotbarSelectionSlot(int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.slot.getValue() && client.player != null) {
            int selectedSlot = client.player.getInventory().getSelectedSlot();
            return Math.round(i - selectedSlot * 20 + animations.slot() * 20.0F);
        } else {
            return i;
        }
    }

    @Inject(method = "renderHeldItemTooltip(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), require = 0)
    private void zelesta$heldItemTooltipHead(DrawContext context, CallbackInfo ci) {
        this.zelesta$shiftedHeldItemTooltip = zelesta$hasCustomHotbar();
        if (this.zelesta$shiftedHeldItemTooltip) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0F, -24.0F);
        }
    }

    @Inject(method = "renderHeldItemTooltip(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("RETURN"), require = 0)
    private void zelesta$heldItemTooltipReturn(DrawContext context, CallbackInfo ci) {
        if (this.zelesta$shiftedHeldItemTooltip) {
            context.getMatrices().popMatrix();
            this.zelesta$shiftedHeldItemTooltip = false;
        }
    }
}
