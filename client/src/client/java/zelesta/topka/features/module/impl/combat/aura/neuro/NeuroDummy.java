package zelesta.topka.features.module.impl.combat.aura.neuro;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class NeuroDummy extends OtherClientPlayerEntity implements IMinecraft {
    private static final int PATH_PERIOD_TICKS = 160;
    private static final double WALK_SPEED = 0.26;
    private static final double GROUND_ACCELERATION = 0.35;
    private static final double AIR_ACCELERATION = 0.05;
    private static final double JUMP_VELOCITY = 0.42;
    private static final double GRAVITY = 0.08;
    private static final int MIN_JUMP_INTERVAL = 18;
    private static final int JUMP_INTERVAL_JITTER = 25;
    private static final float MAX_TURN_STEP = 24.0F;
    private static final int SWING_INTERVAL = 11;
    private static NeuroDummy neuroDummy;
    private final Vec3d origin;
    private int nextJumpAge = 20;
    private int knockbackTicks;

    private NeuroDummy(ClientWorld clientWorld, Vec3d vec3d, float yaw) {
        super(clientWorld, new GameProfile(UUID.randomUUID(), "NeuroDummy"));
        this.origin = vec3d;
        this.noClip = false;
        this.setId(-this.getId());
        this.setInvulnerable(true);
        this.refreshPositionAndAngles(vec3d, yaw, 0.0F);
        this.setHeadYaw(yaw);
        this.setBodyYaw(yaw);
    }

    public static NeuroDummy get() {
        if (neuroDummy == null) {
            return null;
        }

        if (neuroDummy.isRemoved()) {
            return null;
        }

        return neuroDummy.getEntityWorld() == mc.world ? neuroDummy : null;
    }

    public static boolean spawn() {
        if (mc.world == null) {
            return false;
        }

        if (mc.player == null) {
            return false;
        }

        if (!mc.player.isAlive()) {
            return false;
        }

        if (mc.player.isSpectator()) {
            return false;
        }

        float yaw = mc.player.getYaw();
        return spawn(mc.player.getEntityPos().add(Vec3d.fromPolar(0.0F, yaw).multiply(2.5)));
    }

    public static boolean spawn(Vec3d vec3d) {
        if (mc.world == null) {
            return false;
        }

        if (mc.player == null) {
            return false;
        }

        if (!mc.player.isAlive()) {
            return false;
        }

        if (mc.player.isSpectator()) {
            return false;
        }

        float yaw = mc.player.getYaw();
        NeuroDummy entity = new NeuroDummy(mc.world, vec3d, yaw);
        if (!mc.world.isSpaceEmpty(entity)) {
            return false;
        }

        mc.world.addEntity(entity);
        neuroDummy = entity;
        return true;
    }

    public static void remove() {
        if (neuroDummy != null) {
            neuroDummy.discard();
            neuroDummy = null;
        }
    }

    public void hit(PlayerEntity player) {
        if (this != get() || player.isSpectator() || !player.canInteractWithEntity(this, 0.0)) {
            return;
        }

        NeuroRecorder.onDummyHit(this);
        boolean flag;
        boolean isCriticalHit;
        boolean flag3;
        if (player.getAttackCooldownProgress(0.5F) > 0.9F) {
            flag = true;
            isCriticalHit = player.isCriticalHit(this);
            flag3 = flag && player.isSprinting();
        } else {
            flag = false;
            isCriticalHit = false;
            flag3 = false;
        }

        player.resetTicksSince();
        if (this.hurtTime > 0) {
            return;
        }

        this.maxHurtTime = 10;
        this.hurtTime = this.maxHurtTime;
        float f = flag ? 0.4F : 0.2F;
        float f2 = flag3 ? 0.5F : 0.0F;
        double value = player.getYaw() * (float)(Math.PI / 180.0);
        this.applyKnockback(f + f2, MathHelper.sin(value), -MathHelper.cos(value));
        if (flag3) {
            player.setVelocity(player.getVelocity().multiply(0.6, 1.0, 0.6));
            player.setSprinting(false);
            player.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 1.0F);
        }

        if (isCriticalHit) {
            player.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            player.addCritParticles(this);
        } else if (!flag3) {
            player.playSound(flag ? SoundEvents.ENTITY_PLAYER_ATTACK_STRONG : SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, 1.0F, 1.0F);
        }
    }

    private void applyKnockback(double d, double d2, double d3) {
        Vec3d vec = new Vec3d(d2, 0.0, d3).normalize().multiply(d);
        Vec3d velocity = this.getVelocity();
        double x = velocity.x;
        double x2 = vec.x;
        this.setVelocity(x * 0.5 - x2, this.isOnGround() ? Math.min(0.4, velocity.y * 0.5 + d) : velocity.y, velocity.z * 0.5 - vec.z);
        this.knockbackTicks = 8;
    }

    @Override
    public void tickMovement() {
        this.tickHandSwing();
        Vec3d velocity = this.getVelocity();
        Vec3d pathPosition = this.getPathPosition(this.age + 8);
        Vec3d vec = new Vec3d(pathPosition.x - this.getX(), 0.0, pathPosition.z - this.getZ());
        Vec3d vec2 = vec.lengthSquared() < 0.0025 ? Vec3d.ZERO : vec.normalize().multiply(WALK_SPEED);
        boolean onGround = this.isOnGround();
        double d;
        if (this.knockbackTicks <= 0) {
            d = onGround ? GROUND_ACCELERATION : AIR_ACCELERATION;
        } else {
            d = 0.0;
        }

        double x = velocity.x;
        double x2 = vec2.x;
        double x3 = velocity.x;
        double z = velocity.z;
        double z2 = vec2.z;
        double z3 = velocity.z;
        double y = velocity.y;
        if (onGround && this.knockbackTicks == 0 && this.age >= this.nextJumpAge) {
            this.nextJumpAge = this.age + MIN_JUMP_INTERVAL + this.random.nextInt(JUMP_INTERVAL_JITTER);
            y = JUMP_VELOCITY;
        }

        if (this.knockbackTicks > 0) {
            this.knockbackTicks--;
        }

        this.setVelocity((x2 - x3) * d + x, y, (z2 - z3) * d + z);
        this.move(MovementType.SELF, this.getVelocity());
        Vec3d velocity2 = this.getVelocity();
        double d2 = this.isOnGround() ? 0.546 : 0.91;
        if (this.knockbackTicks == 0 && this.isOnGround()) {
            d2 = 1.0;
        }

        this.setVelocity(velocity2.x * d2, (velocity2.y - GRAVITY) * 0.98, velocity2.z * d2);
        if (this.isOnGround() && this.getVelocity().y < 0.0) {
            this.setVelocity(this.getVelocity().x, 0.0, this.getVelocity().z);
        }

        float yaw = this.getYaw();
        if (mc.player != null && this.squaredDistanceTo(mc.player) < 576.0) {
            yaw = (float)Math.toDegrees(Math.atan2(-(mc.player.getX() - this.getX()), mc.player.getZ() - this.getZ()));
        }

        float yaw2 = this.getYaw();
        float yaw3 = MathHelper.clamp(MathHelper.wrapDegrees(yaw - this.getYaw()), -24.0F, MAX_TURN_STEP) + yaw2;
        this.setYaw(yaw3);
        this.setHeadYaw(yaw3);
        this.setBodyYaw(yaw3);
        if (mc.player != null && this.squaredDistanceTo(mc.player) < 10.240000000000002) {
            int age = this.age;
            if (age == age / 11 * 11) {
                this.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    private Vec3d getPathPosition(int i) {
        double x = this.origin.x;
        double d = (i - (i / PATH_PERIOD_TICKS * 5 << 5)) * 0.039269908169872414;
        double d2 = Math.sin(d);
        double y = this.getY();
        double z = this.origin.z;
        double d3 = Math.sin(d * 2.0);
        return new Vec3d(x + d2 * 4.0, y, z + d3 * 2.0);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void pushAwayFrom(Entity entity) {
    }

    @Override
    public void takeKnockback(double strength, double x, double z) {
    }
}
