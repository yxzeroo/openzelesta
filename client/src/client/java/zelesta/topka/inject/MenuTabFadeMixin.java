package zelesta.topka.inject;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.tab.Tab;
import net.minecraft.client.gui.tab.TabManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuOverlay;
import zelesta.topka.other.screen.ViewFade;

@Environment(EnvType.CLIENT)
@Mixin({TabManager.class})
public abstract class MenuTabFadeMixin {
    @Inject(method = "setCurrentTab(Lnet/minecraft/client/gui/tab/Tab;Z)V", at = @At("TAIL"), require = 1)
    private void zelesta$fadeInTab(Tab tab, boolean flag, CallbackInfo ci) {
        if (MenuOverlay.styled()) {
            List<Element> elements = new ArrayList<>();
            tab.forEachChild(elements::add);
            ViewFade.fadeIn(elements);
        }
    }
}
