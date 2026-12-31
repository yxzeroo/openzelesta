package zelesta.hud.render.gpu;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

@Environment(EnvType.CLIENT)
public final class HudItemBlit {
    public static float selection = -1.0F;

    private HudItemBlit() {
    }

    public static void render(DrawContext context, ItemStack item, int x, int y, float f) {
        float selection2 = selection;
        selection = Math.clamp(f, 0.0F, 1.0F);

        try {
            context.drawItem(item, x, y);
        } finally {
            selection = selection2;
        }
    }

    public static int blitColor(float f) {
        int i = Math.round(Math.clamp(f, 0.0F, 1.0F) * 255.0F);
        return i << 24 | i << 16 | i << 8 | i;
    }

    /** Implemented on ItemGuiElementRenderState by a mixin; negative when the item is not drawn by the HUD. */
    @Environment(EnvType.CLIENT)
    public interface AlphaCarrier {
        float minee$alpha();
    }
}
