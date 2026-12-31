package zelesta.topka.inject;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import zelesta.topka.other.screen.MenuFrame;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public abstract class MenuFrameMouseMixin {
    @WrapOperation(
        method = {"onMouseButton(JLnet/minecraft/client/input/MouseInput;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z"
        )},
        require = 1
    )
    private boolean zelesta$frameClick(Screen screen, Click click, boolean flag, Operation<Boolean> original) {
        return !MenuFrame.active(screen)
            ? original.call(screen, click, flag)
            : MenuFrame.leave(click, flag) || original.call(screen, MenuFrame.local(click), flag);
    }

    @WrapOperation(
        method = {"onMouseButton(JLnet/minecraft/client/input/MouseInput;I)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseReleased(Lnet/minecraft/client/gui/Click;)Z"
        )},
        require = 1
    )
    private boolean zelesta$frameRelease(Screen screen, Click click, Operation<Boolean> original) {
        return original.call(screen, MenuFrame.active(screen) ? MenuFrame.local(click) : click);
    }

    @WrapOperation(
        method = {"tick()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseDragged(Lnet/minecraft/client/gui/Click;DD)Z"
        )},
        require = 1
    )
    private boolean zelesta$frameDrag(Screen screen, Click click, double d, double d2, Operation<Boolean> original) {
        return original.call(screen, MenuFrame.active(screen) ? MenuFrame.local(click) : click, d, d2);
    }

    @WrapOperation(
        method = {"tick()V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseMoved(DD)V"
        )},
        require = 1
    )
    private void zelesta$frameMove(Screen screen, double d, double d2, Operation<Void> original) {
        boolean active = MenuFrame.active(screen);
        original.call(screen, active ? MenuFrame.localX(d) : d, active ? MenuFrame.localY(d2) : d2);
    }

    @WrapOperation(
        method = {"onMouseScroll(JDD)V"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;mouseScrolled(DDDD)Z"
        )},
        require = 1
    )
    private boolean zelesta$frameScroll(Screen screen, double d, double d2, double d3, double d4, Operation<Boolean> original) {
        boolean active = MenuFrame.active(screen);
        return original.call(screen, active ? MenuFrame.localX(d) : d, active ? MenuFrame.localY(d2) : d2, d3, d4);
    }
}
