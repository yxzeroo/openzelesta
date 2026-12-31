package zelesta.topka.features.cosmetic.patpat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAttachmentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.cosmetic.CosmeticSounds;

@Environment(EnvType.CLIENT)
public final class PatPatFeature {
    public static final long DURATION_MILLIS = 240L;
    public static final float PAT_WEIGHT = 0.425F;
    public static final float HAND_SCALE = 0.85F;
    public static final float HEIGHT_OFFSET = 0.11F;
    private static final double MAX_REACH = 3.5;
    private static final double MIN_REACH = 0.5;
    private static final double HITBOX_MARGIN = 0.25;
    private static final long REPEAT_DELAY_MILLIS = 200L;
    private static final float NAME_TAG_OFFSET = 0.5F;
    private static long lastPatTime;

    private PatPatFeature() {
    }

    public static boolean isEnabled() {
        return CosmeticManager.patPatEnabled();
    }

    public static boolean hidesNameTag(int i) {
        return PatPatManager.INSTANCE.isPatted(i);
    }

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (isEnabled() && client.currentScreen == null && player != null && client.world != null) {
            int patPatKey = CosmeticManager.patPatKey();
            if (patPatKey != -1 && isBindPressed(client, patPatKey)) {
                LivingEntity entity = aimedEntity(client, player);
                long currentTimeMillis = System.currentTimeMillis();
                if (entity != null && currentTimeMillis - lastPatTime >= REPEAT_DELAY_MILLIS) {
                    lastPatTime = currentTimeMillis;
                    pat(player, entity);
                }
            }
        }
    }

    public static void reset() {
        PatPatManager.INSTANCE.clear();
        lastPatTime = 0L;
    }

    private static boolean isBindPressed(MinecraftClient client, int code) {
        return code >= 0 && code <= 7
            ? GLFW.glfwGetMouseButton(client.getWindow().getHandle(), code) == 1
            : InputUtil.isKeyPressed(client.getWindow(), code);
    }

    private static void pat(ClientPlayerEntity player, LivingEntity entity) {
        if (!player.isSpectator()) {
            PatPatManager.INSTANCE.pat(entity);
            Vec3d entityPos = entity.getEntityPos();
            CosmeticSounds.play(
                "pat.pat", 1.0F, ThreadLocalRandom.current().nextFloat(0.92F, 1.12F), entityPos.x, entityPos.y + entity.getHeight(), entityPos.z
            );
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private static LivingEntity aimedEntity(MinecraftClient client, ClientPlayerEntity entity) {
        if (!entity.isDead() && entity.getMainHandStack().isEmpty()) {
            double value = Math.max(Math.min(MAX_REACH, entity.getEntityInteractionRange()), MIN_REACH);
            Vec3d eyePos = entity.getEyePos();
            Vec3d rotationVec = entity.getRotationVec(1.0F);
            Vec3d end = eyePos.add(rotationVec.multiply(value));
            BlockHitResult blockHitResult = client.world.raycast(new RaycastContext(eyePos, end, ShapeType.COLLIDER, FluidHandling.NONE, entity));
            if (blockHitResult.getType() != Type.MISS) {
                end = blockHitResult.getPos();
            }

            Box expand = entity.getBoundingBox().stretch(rotationVec.multiply(value)).expand(HITBOX_MARGIN);
            EntityHitResult entityHitResult = ProjectileUtil.raycast(
                entity, eyePos, end, expand, entity2 -> canPat(entity, entity2), eyePos.squaredDistanceTo(end)
            );
            return entityHitResult != null && entityHitResult.getEntity() instanceof LivingEntity entity3 ? entity3 : null;
        } else {
            return null;
        }
    }

    private static boolean canPat(ClientPlayerEntity player, Entity entity) {
        return entity != player
            && entity instanceof LivingEntity entity2
            && entity2.isAlive()
            && entity2.canHit()
            && !entity2.isInvisible()
            && !entity2.isSpectator();
    }

    public static float nameTagHeight(LivingEntity entity, float f) {
        Vec3d pointNullable = entity.getAttachments().getPointNullable(EntityAttachmentType.NAME_TAG, 0, entity.getYaw(f));
        return pointNullable != null ? (float)pointNullable.y : entity.getHeight() + NAME_TAG_OFFSET;
    }
}
