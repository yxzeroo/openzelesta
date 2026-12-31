package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Animations;

@Environment(EnvType.CLIENT)
@Mixin({PlayerListHud.class})
public abstract class PlayerListHudAnimMixin {
    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"},
        at = {@At("HEAD")},
        require = 0
    )
    private void zelesta$headRender(DrawContext context, int i, Scoreboard scoreboard, ScoreboardObjective scoreboardObjective, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.tab.getValue()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0F, -200.0F * (1.0F - animations.tab()));
        }
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"},
        at = {@At("RETURN")},
        require = 0
    )
    private void zelesta$returnRender(DrawContext context, int i, Scoreboard scoreboard, ScoreboardObjective scoreboardObjective, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.tab.getValue()) {
            context.getMatrices().popMatrix();
        }
    }
}
