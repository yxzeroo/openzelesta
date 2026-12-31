package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.client.gui.screen.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.widget.DirectionalLayoutWidget;
import net.minecraft.client.gui.widget.NarratedMultilineTextWidget;
import net.minecraft.client.gui.widget.ThreePartsLayoutWidget;
import net.minecraft.client.gui.widget.Widget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.boot.BootState;
import zelesta.topka.other.screen.BackdropButtons;

@Environment(EnvType.CLIENT)
@Mixin({AccessibilityOnboardingScreen.class})
public abstract class AccessibilityOnboardingScreenMixin {
    @Unique
    private DirectionalLayoutWidget zelesta$body;

    @WrapOperation(
        method = {"init()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/ThreePartsLayoutWidget;addFooter(Lnet/minecraft/client/gui/widget/Widget;)Lnet/minecraft/client/gui/widget/Widget;"
        )},
        require = 1
    )
    private Widget zelesta$groupContinueWithBody(
        ThreePartsLayoutWidget threePartsLayoutWidget, Widget widget, Operation<Widget> original, @Local DirectionalLayoutWidget zelestabody
    ) {
        if (!BackdropButtons.enabled()) {
            return original.call(threePartsLayoutWidget, widget);
        } else {
            this.zelesta$body = zelestabody;
            return zelestabody.add(widget);
        }
    }

    @WrapOperation(
        method = {"refreshWidgetPositions()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/ThreePartsLayoutWidget;refreshPositions()V"
        )},
        require = 1
    )
    private void zelesta$centerBody(ThreePartsLayoutWidget threePartsLayoutWidget, Operation<Void> original) {
        DirectionalLayoutWidget zelestabody = this.zelesta$body;
        if (zelestabody != null) {
            int width = Math.clamp((long)(threePartsLayoutWidget.getWidth() - 32), 32, 374);
            zelestabody.forEachElement(widget -> {
                if (widget instanceof NarratedMultilineTextWidget narratedMultilineTextWidget && narratedMultilineTextWidget.getWidth() != width) {
                    narratedMultilineTextWidget.setWidth(width);
                    narratedMultilineTextWidget.setMaxWidth(width);
                    narratedMultilineTextWidget.updateHeight();
                }
            });
        }

        original.call(threePartsLayoutWidget);
        if (zelestabody != null) {
            zelestabody.setY(Math.max(0, (threePartsLayoutWidget.getHeight() - zelestabody.getHeight()) / 2));
        }
    }

    @WrapWithCondition(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/LogoDrawer;draw(Lnet/minecraft/client/gui/DrawContext;IF)V"
        )},
        require = 1
    )
    private boolean zelesta$hideVanillaLogo(LogoDrawer logoDrawer, DrawContext context, int i, float f) {
        return !BackdropButtons.enabled();
    }

    @Inject(method = "tickNarratorPrompt()V", at = @At("HEAD"), cancellable = true, require = 1)
    private void zelesta$waitForVisiblePrompt(CallbackInfo ci) {
        if (MinecraftClient.getInstance().getOverlay() != null) {
            ci.cancel();
        }
    }

    @Inject(method = "saveAndRun(ZLjava/lang/Runnable;)V", at = @At("TAIL"), require = 1)
    private void zelesta$finishOnboarding(boolean flag, Runnable action, CallbackInfo ci) {
        if (flag) {
            BootState.finishOnboarding(MinecraftClient.getInstance());
        }
    }
}
