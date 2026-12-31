package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import zelesta.topka.other.utils.animation.WindowAnimation;

@Environment(EnvType.CLIENT)
@Mixin({CreativeInventoryScreen.class})
public abstract class CreativeInventoryScreenMixin {
    @Redirect(
        method = {"drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/InventoryScreen;drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V"
        ),
        require = 0
    )
    private void zelesta$movePlayerPreview(
        DrawContext context, int x1, int y1, int x2, int y2, int size, float scale, float mouseX, float mouseY, LivingEntity entity
    ) {
        if (!WindowAnimation.active()) {
            InventoryScreen.drawEntity(context, x1, y1, x2, y2, size, scale, mouseX, mouseY, entity);
        } else {
            float[] floats = WindowAnimation.transform(x1, y1);
            float[] floats2 = WindowAnimation.transform(x2, y2);
            InventoryScreen.drawEntity(
                context, Math.round(floats[0]), Math.round(floats[1]), Math.round(floats2[0]), Math.round(floats2[1]), size, scale, mouseX, mouseY, entity
            );
        }
    }
}
