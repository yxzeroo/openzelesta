package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
final class NeuroCapture implements IMinecraft {
    private NeuroCapture() {
    }

    static NeuroFrame frame(LivingEntity entity, boolean flag) {
        ClientPlayerEntity player = mc.player;
        PlayerInput input = player.input.playerInput;
        Vec3d velocity = player.getVelocity();
        Vec3d eye = player.getEyePos();
        Box boundingBox = entity.getBoundingBox();
        ItemStack stack = player.getMainHandStack();
        int flags = (player.isOnGround() ? 1 : 0)
            | (player.isSprinting() ? 2 : 0)
            | (input.forward() ? 4 : 0)
            | (input.backward() ? 8 : 0)
            | (input.left() ? 16 : 0)
            | (input.right() ? 32 : 0)
            | (input.jump() ? 64 : 0)
            | (input.sneak() ? 128 : 0)
            | (flag ? 256 : 0)
            | (entity.isOnGround() ? 512 : 0)
            | (entity.isBlocking() ? 1024 : 0)
            | (stack.isOf(Items.MACE) ? 2048 : 0)
            | (stack.getItem() instanceof AxeItem ? 4096 : 0)
            | (entity.isSneaking() ? 8192 : 0)
            | (player.isUsingItem() ? 16384 : 0)
            | (entity.isGliding() ? 32768 : 0)
            | 65536;
        return new NeuroFrame(
            player.age,
            entity.getId(),
            player.getX(),
            player.getY(),
            player.getZ(),
            (float)(eye.y - player.getY()),
            player.getYaw(),
            player.getPitch(),
            (float)velocity.x,
            (float)velocity.y,
            (float)velocity.z,
            (float)player.fallDistance,
            player.getAttackCooldownProgress(0.0F),
            player.hurtTime,
            flags,
            (boundingBox.minX + boundingBox.maxX) * 0.5,
            boundingBox.minY,
            (boundingBox.minZ + boundingBox.maxZ) * 0.5,
            (float)boundingBox.getLengthX(),
            (float)boundingBox.getLengthY(),
            entity.hurtTime,
            entity.getHeadYaw()
        );
    }

    static float sensitivity() {
        return mc.options.getMouseSensitivity().getValue().floatValue();
    }
}
