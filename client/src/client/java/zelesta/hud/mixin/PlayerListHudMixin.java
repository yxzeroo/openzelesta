package zelesta.hud.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.hud.module.HudModules;
import zelesta.hud.module.impl.hud.GlassTabModule;

@Environment(EnvType.CLIENT)
@Mixin({PlayerListHud.class})
public abstract class PlayerListHudMixin {
    @Shadow
    @Nullable
    private Text header;
    @Shadow
    @Nullable
    private Text footer;
    @Unique
    private int minee$panel;

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"},
        at = {@At("HEAD")}
    )
    private void minee$startPanels(DrawContext context, int i, Scoreboard scoreboard, @Nullable ScoreboardObjective scoreboardObjective, CallbackInfo ci) {
        this.minee$panel = 0;
    }

    @WrapWithCondition(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"
        )}
    )
    private boolean minee$glassPanels(DrawContext context, int i, int i2, int i3, int i4, int i5) {
        GlassTabModule glassTab = HudModules.glassTab();
        if (glassTab != null && glassTab.isEnabled()) {
            if (i5 == Integer.MIN_VALUE) {
                boolean flag = this.header != null;
                boolean flag2 = this.footer != null;
                int i6 = (flag ? 0 : 1) + this.minee$panel++;
                boolean flag3 = i6 == 0 || i6 == 1 && !flag;
                boolean flag4 = i6 == 2 || i6 == 1 && !flag2;
                glassTab.drawPanel(context, i, i2, i3, i4, flag3, flag4);
            }

            return false;
        } else {
            return true;
        }
    }
}
