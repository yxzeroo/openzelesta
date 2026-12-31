package zelesta.topka.other.manager.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

@Environment(EnvType.CLIENT)
public interface InteractionRotation {
    ActionResult zelesta$interactItemWithRotation(PlayerEntity player, Hand hand, Rotation rotation);
}
