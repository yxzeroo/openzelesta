package zelesta.topka.other.utils.player;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import zelesta.engine.PreLaunch;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class ExplosionUtil implements IMinecraft {
    public static final float CRYSTAL_POWER = 6.0F;
    public static final float ANCHOR_POWER = 5.0F;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private ExplosionUtil() {
    }

    public static boolean anchorsExplode(BlockPos pos) {
        return !Boolean.TRUE.equals(mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, pos));
    }

    public static List<Vec3d> samplePoints(Entity entity) {
        Box boundingBox = entity.getBoundingBox();
        double stepX = 1.0 / ((boundingBox.maxX - boundingBox.minX) * 2.0 + 1.0);
        double stepY = 1.0 / ((boundingBox.maxY - boundingBox.minY) * 2.0 + 1.0);
        double stepZ = 1.0 / ((boundingBox.maxZ - boundingBox.minZ) * 2.0 + 1.0);
        double offsetX = (1.0 - Math.floor(1.0 / stepX) * stepX) / 2.0;
        double offsetZ = (1.0 - Math.floor(1.0 / stepZ) * stepZ) / 2.0;
        List<Vec3d> points = new ArrayList<>();

        for (double x = 0.0; x <= 1.0; x += stepX) {
            for (double y = 0.0; y <= 1.0; y += stepY) {
                for (double z = 0.0; z <= 1.0; z += stepZ) {
                    points.add(
                        new Vec3d(
                            MathHelper.lerp(x, boundingBox.minX, boundingBox.maxX) + offsetX,
                            MathHelper.lerp(y, boundingBox.minY, boundingBox.maxY),
                            MathHelper.lerp(z, boundingBox.minZ, boundingBox.maxZ) + offsetZ
                        )
                    );
                }
            }
        }

        return points;
    }

    public static boolean reaches(Vec3d vec, Vec3d vec2, BlockPos pos, Entity entity) {
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(vec, vec2, ShapeType.COLLIDER, FluidHandling.NONE, entity));
        return blockHitResult.getType() == Type.MISS || blockHitResult.getBlockPos().equals(pos);
    }

    public static float exposure(Vec3d vec, Entity entity, BlockPos pos) {
        List<Vec3d> vecs = samplePoints(entity);
        int i = 0;

        for (Vec3d var4e : vecs) {
            i = reaches(var4e, vec, pos, entity) ? i + 1 : i;
        }

        return vecs.isEmpty() ? 0.0F : (float)i / vecs.size();
    }

    public static float damage(Vec3d vec, float f, LivingEntity entity, BlockPos pos) {
        return inRange(vec, f, entity) ? damage(vec, f, entity, exposure(vec, entity, pos)) : 0.0F;
    }

    public static boolean inRange(Vec3d vec, float f, LivingEntity entity) {
        double squaredDistanceTo = entity.squaredDistanceTo(vec);
        double d2 = (double)f * 2.0 * f;
        return squaredDistanceTo <= d2 * 2.0;
    }

    public static float calcExplosionImpact(float f, double d, float f2) {
        return (Float)PreLaunch.invokeNative0(39952, f, d, f2);
    }

    public static float damage(Vec3d vec, float f, LivingEntity entity, float f2) {
        float damageAmount = calcExplosionImpact(f, entity.squaredDistanceTo(vec), f2);
        if (damageAmount <= 0.0F) {
            return 0.0F;
        }

        if (entity instanceof PlayerEntity) {
            damageAmount = scaleByDifficulty(damageAmount);
        }

        float damageLeft = DamageUtil.getDamageLeft(
            entity,
            damageAmount,
            mc.world.getDamageSources().badRespawnPoint(vec),
            entity.getArmor(),
            (float)entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS)
        );
        StatusEffectInstance statusEffect = entity.getStatusEffect(StatusEffects.RESISTANCE);
        if (statusEffect != null) {
            int i = statusEffect.getAmplifier() + 1;
            damageLeft = Math.max((25 - i * 5) * damageLeft / 25.0F, 0.0F);
        }

        return DamageUtil.getInflictedDamage(damageLeft, protectionFactor(entity));
    }

    public static boolean survives(LivingEntity entity, float f) {
        float health = entity.getHealth();
        return f < entity.getAbsorptionAmount() + health;
    }

    private static float scaleByDifficulty(float f) {
        return switch (mc.world.getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(f * 0.5F + 1.0F, f);
            case NORMAL -> f;
            case HARD -> f * 1.5F;
        };
    }

    private static float protectionFactor(LivingEntity entity) {
        EquipmentSlot[] equipmentSlots = EQUIPMENT_SLOTS;
        int length = equipmentSlots.length;
        int i = 0;
        int i2;

        for (i2 = 0; i < length; i++) {
            for (Entry enchantmentEntry : entity.getEquippedStack(equipmentSlots[i]).getEnchantments().getEnchantmentEntries()) {
                if (((RegistryEntry)enchantmentEntry.getKey()).matchesKey(Enchantments.PROTECTION)) {
                    i2 += enchantmentEntry.getIntValue();
                } else if (((RegistryEntry)enchantmentEntry.getKey()).matchesKey(Enchantments.BLAST_PROTECTION)) {
                    i2 += enchantmentEntry.getIntValue() * 2;
                }
            }
        }

        return i2;
    }
}
