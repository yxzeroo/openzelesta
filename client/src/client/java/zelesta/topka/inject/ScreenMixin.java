package zelesta.topka.inject;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Animations;
import zelesta.topka.other.utils.animation.WindowAnimation;

@Environment(EnvType.CLIENT)
@Mixin({Screen.class})
public abstract class ScreenMixin {
    @Unique
    private static final Map<ClickableWidget, float[]> zelesta$BASE_POS = new WeakHashMap<>();
    @Unique
    private boolean zelesta$scaled;

    @Shadow
    protected abstract List<Element> children();

    @Inject(method = "renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), require = 0)
    private void zelesta$screenScaleHead(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        this.zelesta$scaled = false;
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null
            && MinecraftClient.getInstance().world != null
            && (Object)this instanceof HandledScreen
            && animations.isEnabled()
            && animations.inventory.getValue()) {
            HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
            float f2 = thisValue.getScreenX() + thisValue.getBackgroundWidth() / 2.0F;
            float f3 = thisValue.getScreenY() + thisValue.getBackgroundHeight() / 2.0F;
            WindowAnimation.setCenter(f2, f3);
            float scale = WindowAnimation.scale();
            float slideY = WindowAnimation.slideY();
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(f2, f3 + slideY);
            context.getMatrices().scale(scale, scale);
            context.getMatrices().translate(-f2, -f3);
            this.zelesta$scaled = true;
            this.zelesta$rideWidgets();
        } else {
            this.zelesta$restoreWidgets();
        }
    }

    @Inject(method = "renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"), require = 0)
    private void zelesta$screenScaleTail(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if (this.zelesta$scaled) {
            this.zelesta$scaled = false;
            context.getMatrices().popMatrix();
            this.zelesta$restoreWidgets();
        }
    }

    @Inject(method = "applyBlur(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void zelesta$skipBlur(DrawContext context, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null
            && MinecraftClient.getInstance().world != null
            && (Object)this instanceof HandledScreen
            && animations.isEnabled()
            && animations.inventory.getValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void zelesta$skipVanillaDim(DrawContext context, int i, int i2, int i3, int i4, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null
            && MinecraftClient.getInstance().world != null
            && (Object)this instanceof HandledScreen
            && animations.isEnabled()
            && animations.inventory.getValue()) {
            ci.cancel();
        }
    }

    @Unique
    private void zelesta$rideWidgets() {
        for (Element element : this.children()) {
            if (element instanceof ClickableWidget clickableWidget) {
                float[] ifAbsent = zelesta$BASE_POS.computeIfAbsent(clickableWidget, clickableWidget2 -> new float[]{clickableWidget2.getX(), clickableWidget2.getY(), 0.0F});
                if (ifAbsent[2] == 0.0F) {
                    ifAbsent[2] = 1.0F;
                    float[] floats = WindowAnimation.transform(ifAbsent[0], ifAbsent[1]);
                    clickableWidget.setPosition(Math.round(floats[0]), Math.round(floats[1]));
                }
            }
        }
    }

    @Unique
    private void zelesta$restoreWidgets() {
        for (Element element : this.children()) {
            if (element instanceof ClickableWidget clickableWidget) {
                float[] floats = zelesta$BASE_POS.get(clickableWidget);
                if (floats != null && floats[2] != 0.0F) {
                    clickableWidget.setPosition(Math.round(floats[0]), Math.round(floats[1]));
                    floats[2] = 0.0F;
                }
            }
        }
    }
}
