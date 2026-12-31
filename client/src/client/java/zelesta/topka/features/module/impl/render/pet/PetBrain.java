package zelesta.topka.features.module.impl.render.pet;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import zelesta.topka.features.module.impl.render.AnimatedPet;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public abstract class PetBrain implements IMinecraft {
    private static final double BODY_RADIUS = 0.32;
    private static final double GRAVITY = 0.08;
    private static final double AIR_DRAG = 0.98;
    private static final double JUMP_VELOCITY = 0.3;
    private static final double MIN_STEP_JUMP_VELOCITY = 0.5;
    private static final double HEAD_CLEARANCE = 0.6;
    private static final double EPSILON = 1.0E-4;
    private static final double DROP_STEERING = 0.08;
    private static final double STEP_PROBE_DISTANCE = 0.72;
    private static final double STEP_PROBE_SPACING = 0.16;
    private static final double GROUND_SCAN_UP = 1.0;
    private static final double STUCK_TELEPORT_DISTANCE = 3.0;
    private static final double STEP_SCAN_UP = 2.0;
    private static final double JUMP_MARGIN = 0.3;
    private static final double MAX_STEP_JUMP_VELOCITY = 0.75;
    private static final double JUMP_VELOCITY_STEP = 0.02;
    private static final double FOOT_RADIUS = 0.24;
    private static final double ARRIVED_DISTANCE = 0.8;
    private static final int STUCK_TICKS = 12;
    private static final int DETOUR_TICKS = 24;
    private static final double DETOUR_ANGLE = 70.0;
    private static final int MAX_DETOURS = 2;
    private static final float PIXEL = 0.0625F;
    private static final float MAX_SWING_STEP = 1.25F;
    private static final long PREY_MEMORY_MS = 4000L;
    private static final double CHASE_SPEED_FACTOR = 1.8;
    private static final double LEAP_VELOCITY = 0.42;
    private static final double LEAP_SPEED = 0.3;
    private static final double LEAP_RANGE = 1.4;
    private static final double LATCH_RANGE = 0.35;
    private static final double PREY_RANGE_MARGIN = 4.0;
    private static final long STRIKE_INTERVAL_MS = 190L;
    protected final Random random = new Random();
    private final List<PetChannels> channels = new ArrayList<>();
    protected final PetChannels bodyYaw = this.channel(true);
    protected final PetChannels headYaw = this.channel(false);
    protected final PetChannels headPitch = this.channel(false);
    protected final PetChannels limbSwing = this.channel(false);
    protected final PetChannels limbSwingAmount = this.channel(false);
    private final PetChannels petChannels = this.channel(false);
    private final PetChannels latch = this.channel(false);
    private final PetChannels latchPitch = this.channel(false);
    private LivingEntity prey;
    private AttackPhase attackPhase = AttackPhase.NONE;
    private long preyExpiresAt;
    private long phaseStartedAt;
    private long phaseEndsAt;
    private long nextStrikeAt;
    private boolean strikePending;
    private Vec3d attachPoint = Vec3d.ZERO;
    protected Vec3d pos;
    protected Vec3d prevPos;
    protected Vec3d motion = Vec3d.ZERO;
    protected Vec3d smoothVel = Vec3d.ZERO;
    protected double velY;
    protected int age;
    protected boolean onGround;
    private int stuckTicks;
    private int detourTicks;
    private int detourCount;
    private double detourSide = 1.0;
    private int lastStepIndex;
    private boolean stepPending;
    protected long nextRollAt;

    protected PetChannels channel(boolean angular) {
        PetChannels petPose = new PetChannels(angular);
        this.channels.add(petPose);
        return petPose;
    }

    protected abstract void behave(AnimatedPet animatedPet, Vec3d vec, long l);

    protected abstract LatchShape latchShape();

    protected void onTeleport() {
    }

    protected void onEngage() {
    }

    public void engage(LivingEntity prey) {
        if (this.pos != null) {
            long currentTimeMillis = System.currentTimeMillis();
            boolean flag3 = this.attackPhase == AttackPhase.NONE || this.prey != prey;
            this.prey = prey;
            this.preyExpiresAt = currentTimeMillis + 4000L;
            if (flag3) {
                this.setPhase(AttackPhase.CHASE, currentTimeMillis, Long.MAX_VALUE);
                this.onEngage();
            }
        }
    }

    public boolean isEngaged() {
        return this.attackPhase != AttackPhase.NONE;
    }

    public AttackPhase getAttackPhase() {
        return this.attackPhase;
    }

    public LivingEntity getPrey() {
        return this.prey;
    }

    public Vec3d getAttachPoint() {
        return this.attachPoint;
    }

    public boolean consumeStrike() {
        boolean strikePending = this.strikePending;
        this.strikePending = false;
        return strikePending;
    }

    public float getLeap(float delta) {
        return this.petChannels.get(delta);
    }

    public float getLatch(float delta) {
        return this.latch.get(delta);
    }

    public float getLatchPitch(float delta) {
        return this.latchPitch.get(delta);
    }

    protected boolean updateAttack(AnimatedPet animatedPet, Vec3d vec, long nextStrikeAt) {
        if (this.attackPhase != AttackPhase.NONE && this.shouldDisengage(animatedPet, vec, nextStrikeAt)) {
            this.prey = null;
            this.attackPhase = AttackPhase.NONE;
            this.settle(nextStrikeAt);
        }

        boolean flag3 = this.attackPhase != AttackPhase.NONE;
        this.petChannels.approach(!this.onGround && this.attackPhase != AttackPhase.LATCH ? 1.0F : 0.0F, 0.35F);
        this.latch.approach(this.attackPhase == AttackPhase.LATCH ? 1.0F : 0.0F, 0.45F);
        if (!flag3) {
            this.latchPitch.approach(0.0F, 0.3F);
            return false;
        } else {
            Vec3d entityPos = this.prey.getEntityPos();
            switch (this.attackPhase) {
                case CHASE:
                    this.tickChase(animatedPet, entityPos, nextStrikeAt);
                    break;
                case LEAP:
                    this.tickLeap(entityPos, nextStrikeAt);
                    break;
                case LATCH:
                    this.tickLatch(animatedPet, entityPos, nextStrikeAt);
                    break;
                case DROP:
                    this.tickDrop(entityPos, nextStrikeAt);
            }

            return true;
        }
    }

    private boolean shouldDisengage(AnimatedPet animatedPet, Vec3d vec, long l) {
        return this.prey == null
            || !this.prey.isAlive()
            || this.prey.isRemoved()
            || l >= this.preyExpiresAt
            || this.prey.getEntityPos().distanceTo(vec) > animatedPet.biteRange.getValue().floatValue() + 4.0;
    }

    private void setPhase(AttackPhase attackPhase, long phaseStartedAt, long phaseEndsAt) {
        this.attackPhase = attackPhase;
        this.phaseStartedAt = phaseStartedAt;
        this.phaseEndsAt = phaseEndsAt;
    }

    private double distanceToPreyEdge(Vec3d vec) {
        double d = Math.hypot(vec.x - this.pos.x, vec.z - this.pos.z);
        return d - this.prey.getWidth() * 0.5;
    }

    private void tickChase(AnimatedPet animatedPet, Vec3d vec, long phaseStartedAt) {
        this.steer(this.heading(vec, this.moveSpeed(animatedPet, 8.0) * CHASE_SPEED_FACTOR), 0.3);
        this.faceTowards(vec);
        if (this.onGround && this.distanceToPreyEdge(vec) < LEAP_RANGE * animatedPet.scale.getValue().floatValue()) {
            this.velY = LEAP_VELOCITY;
            this.onGround = false;
            this.smoothVel = this.heading(vec, 0.3);
            this.setPhase(AttackPhase.LEAP, phaseStartedAt, phaseStartedAt + 1200L);
        }
    }

    private void tickLeap(Vec3d vec, long nextStrikeAt) {
        this.steer(this.heading(vec, 0.3), 0.3);
        this.faceTowards(vec);
        if (this.distanceToPreyEdge(vec) < LATCH_RANGE) {
            this.setPhase(AttackPhase.LATCH, nextStrikeAt, nextStrikeAt + 700L + this.random.nextLong(500L));
            this.nextStrikeAt = nextStrikeAt;
        } else {
            if (this.onGround && nextStrikeAt - this.phaseStartedAt > 200L || nextStrikeAt >= this.phaseEndsAt) {
                this.setPhase(AttackPhase.CHASE, nextStrikeAt, Long.MAX_VALUE);
            }
        }
    }

    private void tickLatch(AnimatedPet animatedPet, Vec3d vec, long phaseStartedAt) {
        LatchShape latchShape = this.latchShape();
        float scale = animatedPet.scale.getValue();
        Vec3d vec2 = new Vec3d(vec.x - this.pos.x, 0.0, vec.z - this.pos.z);
        Vec3d vec3 = vec2.lengthSquared() < 1.0E-4
            ? new Vec3d(-Math.sin(Math.toRadians(this.bodyYaw.get())), 0.0, Math.cos(Math.toRadians(this.bodyYaw.get())))
            : vec2.normalize();
        double d = this.prey.getHeight() * latchShape.heightFraction();
        this.attachPoint = new Vec3d(
            vec.x - vec3.x * this.prey.getWidth() * 0.5, vec.y + d, vec.z - vec3.z * this.prey.getWidth() * 0.5
        );
        double d2 = latchShape.hangLength() * PIXEL * scale;
        double d3 = MathHelper.clamp((d - 0.03) / d2, -1.0, 1.0);
        float f2 = MathHelper.clamp((float)Math.asin(d3) - latchShape.hangAngle(), 0.0F, latchShape.maxPitch());
        this.latchPitch.approach(f2, 0.35F);
        double y = Math.max(vec.y, this.attachPoint.y - latchShape.pivotUp() * PIXEL * scale);
        Vec3d vec4 = new Vec3d(
            this.attachPoint.x - vec3.x * latchShape.pivotForward() * 0.0625 * scale,
            y,
            this.attachPoint.z - vec3.z * latchShape.pivotForward() * 0.0625 * scale
        );
        this.pos = lerpVec(this.pos, vec4, 0.55);
        this.smoothVel = Vec3d.ZERO;
        this.motion = Vec3d.ZERO;
        this.velY = 0.0;
        this.onGround = false;
        this.bodyYaw.approachAngle(yawOf(vec3), 0.5F);
        this.headYaw.approach(0.0F, 0.4F);
        this.headPitch.approach(0.0F, 0.4F);
        if (phaseStartedAt >= this.nextStrikeAt) {
            this.nextStrikeAt = phaseStartedAt + STRIKE_INTERVAL_MS;
            this.strikePending = true;
        }

        if (phaseStartedAt >= this.phaseEndsAt) {
            this.smoothVel = new Vec3d(-vec3.x * 0.18, 0.0, -vec3.z * 0.18);
            this.velY = 0.18;
            this.setPhase(AttackPhase.DROP, phaseStartedAt, phaseStartedAt + 650L);
        }
    }

    private void tickDrop(Vec3d vec, long phaseStartedAt) {
        this.steer(Vec3d.ZERO, 0.08);
        this.faceTowards(vec);
        if (this.onGround && phaseStartedAt >= this.phaseEndsAt) {
            this.setPhase(AttackPhase.CHASE, phaseStartedAt, Long.MAX_VALUE);
        }
    }

    protected double fixedHeight() {
        return Double.NaN;
    }

    public void reset() {
        this.pos = null;
        this.prevPos = null;
        this.motion = Vec3d.ZERO;
        this.smoothVel = Vec3d.ZERO;
        this.velY = 0.0;
        this.onGround = false;
        this.stuckTicks = 0;
        this.detourTicks = 0;
        this.detourCount = 0;
        this.lastStepIndex = 0;
        this.prey = null;
        this.attackPhase = AttackPhase.NONE;
        this.channels.forEach(petPose -> petPose.snap(0.0F));
        this.bodyYaw.snap(mc.player == null ? 0.0F : mc.player.getYaw());
        this.nextRollAt = System.currentTimeMillis() + 1500L;
    }

    public final void tick() {
        AnimatedPet animatedPet = AnimatedPet.get();
        if (mc.player != null && mc.world != null && animatedPet != null) {
            this.age++;
            this.channels.forEach(PetChannels::begin);
            long currentTimeMillis = System.currentTimeMillis();
            Vec3d entityPos = mc.player.getEntityPos();
            if (this.pos == null) {
                this.placeBehindPlayer(entityPos);
                this.nextRollAt = currentTimeMillis + 1500L;
            }

            this.prevPos = this.pos;
            if (this.pos.distanceTo(entityPos) > animatedPet.maxDistance.getValue().floatValue()) {
                this.placeBehindPlayer(entityPos);
                this.onTeleport();
                this.nextRollAt = currentTimeMillis + 2000L;
            }

            this.behave(animatedPet, entityPos, currentTimeMillis);
            this.limbTick();
            this.motion = new Vec3d(this.motion.x * 0.86, 0.0, this.motion.z * 0.86);
        }
    }

    public Vec3d getPos() {
        return this.pos == null ? Vec3d.ZERO : this.pos;
    }

    public Vec3d getPos(float f) {
        if (this.pos == null) {
            return Vec3d.ZERO;
        } else {
            Vec3d vec = this.prevPos == null ? this.pos : this.prevPos;
            return new Vec3d(
                MathHelper.lerp((double)f, vec.x, this.pos.x),
                MathHelper.lerp((double)f, vec.y, this.pos.y),
                MathHelper.lerp((double)f, vec.z, this.pos.z)
            );
        }
    }

    public Vec3d getSmoothVel() {
        return this.smoothVel;
    }

    public boolean isSpawned() {
        return this.pos != null;
    }

    public float getBodyYaw() {
        return this.bodyYaw.get();
    }

    public float getBodyYaw(float delta) {
        return this.bodyYaw.get(delta);
    }

    public float getHeadYaw(float delta) {
        return this.headYaw.get(delta);
    }

    public float getHeadPitch(float delta) {
        return this.headPitch.get(delta);
    }

    public float getLimbSwing(float delta) {
        return this.limbSwing.get(delta);
    }

    public float getLimbSwingAmount(float delta) {
        return this.limbSwingAmount.get(delta);
    }

    protected boolean idleRollDue(AnimatedPet animatedPet, long l) {
        if (l < this.nextRollAt) {
            return false;
        } else {
            this.nextRollAt = l + (long)(animatedPet.idleInterval.getValue() * 1000.0F) + this.random.nextLong(4000L);
            return true;
        }
    }

    protected void settle(long l) {
        this.nextRollAt = l + 2500L + this.random.nextLong(4000L);
    }

    protected void holdHead(float f, float f2) {
        this.headPitch.approach(f, f2);
        this.headYaw.approach(0.0F, f2);
    }

    protected void startJump() {
        this.jump(0.3);
    }

    private void jump(double velY) {
        if (this.onGround) {
            this.velY = velY;
            this.onGround = false;
        }
    }

    protected boolean grounded() {
        return this.onGround;
    }

    protected void steer(Vec3d vec, double d) {
        this.steer(vec, d, false);
    }

    protected void steer(Vec3d vec, double d, boolean flag3) {
        this.smoothVel = lerpVec(this.smoothVel, vec, d);
        this.motion = new Vec3d(this.smoothVel.x, 0.0, this.smoothVel.z);
        this.moveHorizontal(flag3);
        this.moveVertical(flag3);
    }

    protected Vec3d heading(Vec3d vec, double d) {
        Vec3d vec2 = new Vec3d(vec.x - this.pos.x, 0.0, vec.z - this.pos.z);
        if (vec2.lengthSquared() < 1.0E-6) {
            return Vec3d.ZERO;
        } else {
            Vec3d vec3 = vec2.normalize();
            return new Vec3d(vec3.x * d, 0.0, vec3.z * d);
        }
    }

    protected Vec3d followVelocity(AnimatedPet animatedPet, Vec3d vec) {
        Vec3d vec2 = this.followAnchor(vec);
        double distanceTo = this.pos.distanceTo(vec2);
        double d2 = MathHelper.clamp((distanceTo - 0.4) / 1.1, 0.0, 1.0);
        Vec3d vec3 = this.heading(vec2, this.moveSpeed(animatedPet, distanceTo) * d2);
        if (distanceTo < ARRIVED_DISTANCE) {
            this.detourCount = 0;
        }

        if (this.detourTicks > 0) {
            this.detourTicks--;
            return rotateHorizontal(vec3, this.detourSide * DETOUR_ANGLE);
        } else {
            boolean flag3 = vec3.lengthSquared() > 0.0025 && this.motion.horizontalLength() < 0.02;
            this.stuckTicks = flag3 ? this.stuckTicks + 1 : 0;
            if (this.stuckTicks > STUCK_TICKS) {
                this.stuckTicks = 0;
                this.detourTicks = DETOUR_TICKS;
                this.detourSide = -this.detourSide;
                this.detourCount++;
                if (this.detourCount > 2 && this.pos.distanceTo(vec) > STUCK_TELEPORT_DISTANCE) {
                    this.placeBehindPlayer(vec);
                    this.detourCount = 0;
                    this.detourTicks = 0;
                }
            }

            return vec3;
        }
    }

    private static Vec3d rotateHorizontal(Vec3d vec, double d) {
        double radians = Math.toRadians(d);
        double d2 = Math.cos(radians);
        double d3 = Math.sin(radians);
        return new Vec3d(vec.x * d2 - vec.z * d3, 0.0, vec.x * d3 + vec.z * d2);
    }

    protected float strideLength() {
        return 3.6F;
    }

    public boolean consumeStep() {
        boolean stepPending = this.stepPending;
        this.stepPending = false;
        return stepPending;
    }

    protected void limbTick() {
        float horizontalLength = (float)this.motion.horizontalLength();
        this.limbSwingAmount.approach(Math.min(1.0F, horizontalLength * 4.0F), 0.3F);
        this.limbSwing.set(this.limbSwing.get() + Math.min(horizontalLength * this.strideLength(), MAX_SWING_STEP));
        int lastStepIndex = (int)Math.floor(this.limbSwing.get() / (float) Math.PI);
        if (lastStepIndex != this.lastStepIndex) {
            this.lastStepIndex = lastStepIndex;
            this.stepPending = this.onGround && this.limbSwingAmount.get() > 0.2F;
        }
    }

    protected void moveHorizontal(boolean flag3) {
        double x = this.motion.x;
        double z = this.motion.z;
        boolean solid = this.isSolid(this.pos.x, this.pos.y + 0.2, this.pos.z);
        if (!flag3 && !solid && !this.fitsAt(this.pos.x + x, this.pos.y, this.pos.z + z)) {
            double d = this.stepUpHeight(x, z);
            if (d > this.pos.y + 1.0E-4) {
                this.jump(jumpVelocityFor(d - this.pos.y + 0.3));
                x = 0.0;
                z = 0.0;
                this.motion = Vec3d.ZERO;
            } else if (this.fitsAt(this.pos.x + x, this.pos.y, this.pos.z)) {
                z = 0.0;
                this.motion = new Vec3d(this.motion.x, 0.0, 0.0);
            } else if (this.fitsAt(this.pos.x, this.pos.y, this.pos.z + z)) {
                x = 0.0;
                this.motion = new Vec3d(0.0, 0.0, this.motion.z);
            } else {
                x = 0.0;
                z = 0.0;
                this.motion = Vec3d.ZERO;
            }
        }

        this.pos = new Vec3d(this.pos.x + x, this.pos.y, this.pos.z + z);
    }

    private double stepUpHeight(double d, double d2) {
        double d3 = Math.hypot(d, d2);
        if (d3 < 1.0E-6) {
            return -999.0;
        } else {
            double d4 = -999.0;

            for (double d5 = 0.4; d5 <= STEP_PROBE_DISTANCE; d5 += STEP_PROBE_SPACING) {
                double d6 = this.surfaceBelow(this.pos.x + d / d3 * d5, this.pos.y, this.pos.z + d2 / d3 * d5, 2.0);
                d4 = Math.max(d4, d6);
            }

            return d4;
        }
    }

    protected void moveVertical(boolean flag3) {
        AnimatedPet animatedPet = AnimatedPet.get();
        double d = this.groundHeight(this.pos.x, this.pos.y, this.pos.z);
        double end = (d > -900.0 ? d : mc.player.getY()) + animatedPet.hoverHeight.getValue().floatValue();
        double fixedHeight = this.fixedHeight();
        if (!Double.isNaN(fixedHeight)) {
            end = fixedHeight;
        }

        if (flag3) {
            this.pos = new Vec3d(this.pos.x, MathHelper.lerp(0.25, this.pos.y, end), this.pos.z);
            this.velY = 0.0;
            this.onGround = true;
        } else {
            this.velY = (this.velY - 0.08) * 0.98;
            double y = this.pos.y + this.velY;
            if (this.velY > 0.0 && this.isSolid(this.pos.x, y + HEAD_CLEARANCE, this.pos.z)) {
                this.velY = 0.0;
                y = this.pos.y;
            }

            this.onGround = y <= end;
            if (this.onGround) {
                y = end;
                this.velY = 0.0;
            }

            this.pos = new Vec3d(this.pos.x, y, this.pos.z);
        }
    }

    protected void faceMotion() {
        if (this.motion.horizontalLength() > 0.01) {
            this.bodyYaw.approachAngle(yawOf(this.motion), 0.18F);
        }

        this.trackHead();
    }

    protected void faceMotionOrPlayer() {
        if (this.motion.horizontalLength() > 0.015) {
            this.bodyYaw.approachAngle(yawOf(this.motion), 0.16F);
        } else if (mc.player != null) {
            Vec3d vec = mc.player.getEntityPos().subtract(this.pos);
            if (vec.horizontalLength() > 0.5) {
                this.bodyYaw.approachAngle(yawOf(vec), 0.05F);
            }
        }

        this.trackHead();
    }

    protected void faceTowards(Vec3d vec) {
        Vec3d vec2 = vec.subtract(this.pos);
        if (vec2.horizontalLength() > 0.05) {
            this.bodyYaw.approachAngle(yawOf(vec2), 0.3F);
        }

        this.trackHead();
    }

    protected void trackHead() {
        if (mc.player != null) {
            Vec3d vec = mc.options.getPerspective().isFirstPerson() ? mc.player.getEyePos() : mc.gameRenderer.getCamera().getCameraPos();
            Vec3d vec2 = this.pos.add(0.0, 0.55, 0.0);
            double d = vec.x - vec2.x;
            double d2 = vec.y - vec2.y;
            double d3 = vec.z - vec2.z;
            float degrees = (float)Math.toDegrees(Math.atan2(-d, d3));
            float value2 = (float)(-Math.toDegrees(Math.atan2(d2, Math.sqrt(d * d + d3 * d3))));
            float value3 = MathHelper.wrapDegrees(this.bodyYaw.get() - degrees);
            value3 = MathHelper.clamp(value3, -this.headYawLimit(), this.headYawLimit());
            value2 = MathHelper.clamp(value2, -30.0F, 30.0F);
            this.headYaw.approach(value3, 0.18F);
            this.headPitch.approach(value2, 0.18F);
        }
    }

    protected float headYawLimit() {
        return 70.0F;
    }

    protected static float yawOf(Vec3d vec) {
        return (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
    }

    protected Vec3d followAnchor(Vec3d vec) {
        float radians = (float)Math.toRadians(mc.player.getYaw());
        double d = Math.sin(this.age * 0.008) * 0.9;
        double d2 = 0.9 + Math.sin(this.age * 0.005) * 0.3;
        double d3 = -Math.sin(radians) * d2 + Math.cos(radians) * d;
        double d4 = Math.cos(radians) * d2 + Math.sin(radians) * d;
        return new Vec3d(vec.x + d3, vec.y, vec.z + d4);
    }

    protected Vec3d behindPlayer(Vec3d vec, double d) {
        float radians = (float)Math.toRadians(mc.player.getYaw() + 140.0F);
        return new Vec3d(vec.x + Math.cos(radians) * d, vec.y, vec.z + Math.sin(radians) * d);
    }

    protected Vec3d openSpotNear(Vec3d vec, double d) {
        for (int i = 0; i < 10; i++) {
            float f = this.random.nextFloat() * 360.0F;
            double d2 = d * (0.7 + this.random.nextDouble() * 0.5);
            double x = vec.x + Math.cos(Math.toRadians(f)) * d2;
            double z = vec.z + Math.sin(Math.toRadians(f)) * d2;
            if (this.fitsAt(x, vec.y, z)) {
                return new Vec3d(x, vec.y, z);
            }
        }

        float f2 = this.random.nextFloat() * 360.0F;
        return new Vec3d(vec.x + Math.cos(Math.toRadians(f2)) * d, vec.y, vec.z + Math.sin(Math.toRadians(f2)) * d);
    }

    protected double moveSpeed(AnimatedPet animatedPet, double d) {
        double d2 = d > 7.0 ? 0.46 : 0.34;
        return d2 * animatedPet.speed.getValue().floatValue();
    }

    protected static Vec3d lerpVec(Vec3d vec, Vec3d vec2, double d) {
        return new Vec3d(vec.x + (vec2.x - vec.x) * d, vec.y + (vec2.y - vec.y) * d, vec.z + (vec2.z - vec.z) * d);
    }

    private void placeBehindPlayer(Vec3d vec) {
        Vec3d vec2 = this.behindPlayer(vec, 1.2);
        this.pos = this.fitsAt(vec2.x, vec2.y, vec2.z) ? vec2 : vec;
        this.prevPos = this.pos;
        this.motion = Vec3d.ZERO;
        this.smoothVel = Vec3d.ZERO;
        this.velY = 0.0;
        this.onGround = false;
    }

    private boolean fitsAt(double d, double d2, double d3) {
        return mc.world == null
            ? true
            : !this.isSolid(d, d2 + 0.1, d3)
                && !this.isSolid(d, d2 + 0.55, d3)
                && !this.isSolid(d + 0.32, d2 + 0.1, d3 + 0.32)
                && !this.isSolid(d - 0.32, d2 + 0.1, d3 - 0.32)
                && !this.isSolid(d + 0.32, d2 + 0.1, d3 - 0.32)
                && !this.isSolid(d - 0.32, d2 + 0.1, d3 + 0.32);
    }

    protected boolean isSolid(double x, double y, double z) {
        if (mc.world == null) {
            return false;
        } else {
            BlockPos pos = BlockPos.ofFloored(x, y, z);
            VoxelShape collisionShape = mc.world.getBlockState(pos).getCollisionShape(mc.world, pos);
            return !collisionShape.isEmpty() && y < pos.getY() + collisionShape.getMax(Axis.Y) - 1.0E-4;
        }
    }

    private static double jumpVelocityFor(double d) {
        double d2 = 0.5;

        while (jumpHeight(d2) < d && d2 < MAX_STEP_JUMP_VELOCITY) {
            d2 += 0.02;
        }

        return d2;
    }

    private static double jumpHeight(double d) {
        double d2 = 0.0;

        for (double d3 = (d - 0.08) * 0.98; d3 > 0.0; d3 = (d3 - 0.08) * 0.98) {
            d2 += d3;
        }

        return d2;
    }

    private double groundHeight(double d, double d2, double d3) {
        double d4 = this.surfaceBelow(d, d2, d3, 1.0);
        d4 = Math.max(d4, this.surfaceBelow(d + 0.24, d2, d3 + 0.24, 1.0));
        d4 = Math.max(d4, this.surfaceBelow(d - 0.24, d2, d3 - 0.24, 1.0));
        d4 = Math.max(d4, this.surfaceBelow(d + 0.24, d2, d3 - 0.24, 1.0));
        return Math.max(d4, this.surfaceBelow(d - 0.24, d2, d3 + 0.24, 1.0));
    }

    private double surfaceBelow(double x, double d, double z, double d2) {
        if (mc.world == null) {
            return -999.0;
        } else {
            for (double d3 = -d2 - 0.25; d3 <= 4.0; d3 += 0.25) {
                BlockPos pos = BlockPos.ofFloored(x, d - d3 - 0.1, z);
                VoxelShape collisionShape = mc.world.getBlockState(pos).getCollisionShape(mc.world, pos);
                if (!collisionShape.isEmpty()) {
                    double d4 = pos.getY() + collisionShape.getMax(Axis.Y);
                    if (d4 <= d + d2 + 0.06 && !this.isSolid(x, d4 + 0.1, z) && !this.isSolid(x, d4 + 0.55, z)) {
                        return d4;
                    }
                }
            }

            return -999.0;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum AttackPhase {
        NONE,
        CHASE,
        LEAP,
        LATCH,
        DROP;
    }

    @Environment(EnvType.CLIENT)
    public record LatchShape(float pivotUp, float pivotForward, float hangLength, float hangAngle, float maxPitch, float heightFraction) {
    }
}
