package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public class InventoryScreenMixin {
    @Unique
    private static final int BTN_W = 52;
    @Unique
    private static final int BTN_H = 12;
    @Unique
    private static final int BTN_OFFSET_X = 3;
    @Unique
    private static final int BTN_OFFSET_Y = -15;

    @Inject(
        method = {"renderMain(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$renderDropAllButton(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        if ((Object)this instanceof InventoryScreen) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
                int x1 = thisValue.getScreenX() + BTN_OFFSET_X;
                int y1 = thisValue.getScreenY() + BTN_OFFSET_Y;
                boolean flag = i >= x1 && i <= x1 + 52 && i2 >= y1 && i2 <= y1 + 12;
                int color = flag ? -3394765 : -7855582;
                context.fill(x1, y1, x1 + 52, y1 + 12, color);
                String text = "Drop all";
                int width = client.textRenderer.getWidth(text);
                int x = x1 + (52 - width) / 2;
                int y = y1 + (12 - client.textRenderer.fontHeight) / 2 + 1;
                context.drawText(client.textRenderer, text, x, y, -1, false);
            }
        }
    }
}
