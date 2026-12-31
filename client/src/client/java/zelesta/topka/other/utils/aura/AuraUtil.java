package zelesta.topka.other.utils.aura;

import java.util.function.Predicate;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class AuraUtil implements IMinecraft {
    private static int attackCount = 0;

    public static void attackEntity(Entity target) {
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        attackCount++;
    }

    public static boolean hasMovementRestrictions() {
        return mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
            || mc.player.hasStatusEffect(StatusEffects.LEVITATION)
            || isPlayerInBlock(Blocks.COBWEB)
            || mc.player.isSubmergedInWater()
            || mc.player.isInLava()
            || mc.player.isClimbing()
            || !canChangeIntoPose(EntityPose.STANDING) && mc.player.isInSneakingPose()
            || mc.player.getAbilities().flying;
    }

    public static boolean canChangeIntoPose(EntityPose entityPose) {
        return mc.player
            .getEntityWorld()
            .isSpaceEmpty(mc.player, mc.player.getDimensions(entityPose).getBoxAt(mc.player.getEntityPos()).contract(1.0E-7));
    }

    public static boolean isPlayerInBlock(Block block) {
        return isBoxInBlock(mc.player.getBoundingBox().expand(-0.001), block);
    }

    public static boolean isBoxInBlock(Box box, Block block) {
        return isBox(box, pos -> mc.world.getBlockState(pos).getBlock().equals(block));
    }

    public static boolean isBox(Box box, Predicate<BlockPos> predicate) {
        return BlockPos.stream(box).anyMatch(predicate);
    }
}
