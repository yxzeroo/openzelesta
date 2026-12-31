package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public interface HeldItemRendererAccessor {
    @Invoker("applyEatOrDrinkTransformation")
    void zelesta$applyEatOrDrinkTransformation(MatrixStack matrices, float f, Arm arm, ItemStack stack, PlayerEntity player);
}
