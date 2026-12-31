package zelesta.hud.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import zelesta.topka.features.module.impl.combat.AttackAura;

@Environment(EnvType.CLIENT)
public final class TargetTracker {
    private static LivingEntity lastTarget;
    private static long lastAttackMillis;

    private TargetTracker() {
    }

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, entityHitResult) -> {
            if (world.isClient() && entity instanceof LivingEntity entity2) {
                lastTarget = entity2;
                lastAttackMillis = System.currentTimeMillis();
            }

            return ActionResult.PASS;
        });
    }

    public static long lastAttackMillis() {
        return lastAttackMillis;
    }

    public static LivingEntity owner(long l, boolean flag) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            lastTarget = null;
            return null;
        }

        if (lastTarget != null
            && (
                lastTarget.isRemoved()
                    || lastTarget.getEntityWorld() != client.world
                    || System.currentTimeMillis() - lastAttackMillis > l
            )) {
            lastTarget = null;
        }

        AttackAura attackAura = AttackAura.get();
        if (attackAura != null && attackAura.isEnabled() && AttackAura.target != null && AttackAura.target.isAlive() && !AttackAura.target.isRemoved()) {
            return AttackAura.target;
        } else if (lastTarget != null) {
            return lastTarget.isInvisibleTo(client.player) ? null : lastTarget;
        } else {
            return flag && client.targetedEntity instanceof LivingEntity entity && entity.isAlive() && !entity.isInvisibleTo(client.player)
                ? entity
                : null;
        }
    }
}
