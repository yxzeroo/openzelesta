package zelesta.topka.features.module.impl.movement;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import zelesta.topka.other.manager.event_impl.MoveEvent;

@Environment(EnvType.CLIENT)
final class TPAuraMovement {
    private static final double ACCELERATION = 0.17;
    private static final double AIR_ACCELERATION = 0.1;
    private static final double HURT_ACCELERATION = 0.055;
    private static final double MANUAL_SPEED_FACTOR = 0.86;
    private static final double FIRST_TICK_SPEED_FACTOR = 0.9;
    private static final double CONTACT_MARGIN = 0.08;
    private static final double CONTACT_DISTANCE = 0.03;
    private static final double RANGE_TOLERANCE = 0.002;
    private static final double MAX_LEDGE_HEIGHT = 0.125;
    private static final double GROUND_PROBE_MARGIN = 0.005;
    private static final double PATH_SAMPLE_SPACING = 0.3;
    private static final double MIN_STEP = 0.02;
    private static final int[] DETOUR_ANGLES = new int[]{30, 60, 90, 120};
    private LivingEntity target;
    private Type type = Type.APPROACH;
    private boolean legStarting;
    private boolean steering;
    private boolean reachedRange;
    private int pauseTicks;
    private int detourSide;
    private Vec3d moveDirection = Vec3d.ZERO;
    private Vec3d retreatDirection = Vec3d.ZERO;
    private Vec3d velocity = Vec3d.ZERO;
    private double speedFactor;
    private double approachGap;

    Vec2f steer(ClientPlayerEntity player, LivingEntity entity, double d, float f, float f2) {
        double radians = Math.toRadians(player.getYaw());
        Vec3d vec = new Vec3d(-Math.sin(radians), 0.0, Math.cos(radians));
        Vec3d vec2 = new Vec3d(Math.cos(radians), 0.0, Math.sin(radians));
        if (!(Math.abs(f) > 1.0E-4) && !(Math.abs(f2) > 1.0E-4)) {
            if (entity == null) {
                this.reset();
                return Vec2f.ZERO;
            }

            this.updateLeg(player, entity, d);
            this.steering = true;
            return new Vec2f((float)this.moveDirection.dotProduct(vec2), (float)this.moveDirection.dotProduct(vec));
        }

        if (this.target != null) {
            this.velocity = Vec3d.ZERO;
        }

        this.target = null;
        this.moveDirection = vec.multiply(f).add(vec2.multiply(f2)).normalize();
        this.speedFactor = MANUAL_SPEED_FACTOR;
        this.steering = true;
        return new Vec2f(f2, f);
    }

    private void updateLeg(ClientPlayerEntity player, LivingEntity entity, double d) {
        Vec3d vec = new Vec3d(entity.getX() - player.getX(), 0.0, entity.getZ() - player.getZ());
        double horizontalLength = vec.horizontalLength();
        Vec3d retreatDirection = horizontalLength > 1.0E-4 ? vec.multiply(1.0 / horizontalLength) : new Vec3d(0.0, 0.0, 1.0);
        if (this.target != entity) {
            this.target = entity;
            this.type = Type.APPROACH;
            this.legStarting = true;
            this.pauseTicks = 0;
            this.detourSide = 0;
        }

        if (this.type == Type.FAR_PAUSE) {
            if (this.pauseTicks > 0) {
                this.pauseTicks--;
                this.moveDirection = Vec3d.ZERO;
                return;
            }

            this.type = Type.APPROACH;
        }

        if (this.type == Type.CONTACT) {
            this.type = Type.RETREAT;
        }

        Box boundingBox = player.getBoundingBox();
        Box boundingBox2 = entity.getBoundingBox();
        if (this.type != Type.RETREAT) {
            this.approachGap = horizontalLength - this.contactDistanceAlong(boundingBox, boundingBox2, retreatDirection) - CONTACT_MARGIN;
            if (this.approachGap <= CONTACT_DISTANCE) {
                this.startRetreat(retreatDirection);
                return;
            }
        } else {
            double d2 = horizontalGap(boundingBox, boundingBox2, 0.0, 0.0);
            if (this.reachedRange || d2 >= d - 0.002 || !this.legStarting && player.horizontalCollision) {
                this.startPause();
                return;
            }
        }

        this.speedFactor = this.legStarting ? FIRST_TICK_SPEED_FACTOR : 1.0;
        this.legStarting = false;
        if (this.type == Type.RETREAT) {
            retreatDirection = this.retreatDirection;
        }

        this.moveDirection = retreatDirection;
    }

    private double contactDistanceAlong(Box box, Box box2, Vec3d vec) {
        double lengthX = box.getLengthX();
        double lengthX2 = box2.getLengthX();
        double lengthZ = box.getLengthZ();
        double lengthZ2 = box2.getLengthZ();
        return Math.min((lengthX2 + lengthX) * 0.5 / Math.abs(vec.x), (lengthZ2 + lengthZ) * 0.5 / Math.abs(vec.z));
    }

    private void startRetreat(Vec3d vec) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        double d = current.nextDouble(90.0, 130.0);
        this.retreatDirection = rotateHorizontal(vec, (current.nextBoolean() ? 1.0 : -1.0) * d);
        this.type = Type.CONTACT;
        this.legStarting = true;
        this.reachedRange = false;
        this.detourSide = 0;
        this.moveDirection = Vec3d.ZERO;
    }

    private void startPause() {
        this.type = Type.FAR_PAUSE;
        this.pauseTicks = ThreadLocalRandom.current().nextInt(2);
        this.legStarting = true;
        this.detourSide = 0;
        this.moveDirection = Vec3d.ZERO;
    }

    private static Vec3d rotateHorizontal(Vec3d vec, double d) {
        double radians = Math.toRadians(d);
        double d2 = Math.cos(radians);
        double d3 = Math.sin(radians);
        double x = vec.x;
        double z = vec.z;
        double x2 = vec.x;
        return new Vec3d(x * d2 - d3 * z, 0.0, vec.z * d2 + d3 * x2);
    }

    private static double horizontalGap(Box box, Box box2, double d, double d2) {
        return Math.hypot(
            Math.max(0.0, Math.max(box.minX + d - box2.maxX, box2.minX - box.maxX - d)),
            Math.max(0.0, Math.max(box.minZ + d2 - box2.maxZ, box2.minZ - box.maxZ - d2))
        );
    }

    private double maxDistanceWithinRange(Box box, Box box2, Vec3d vec, double d, double d2) {
        if (horizontalGap(box, box2, vec.x * d, vec.z * d) <= d2) {
            return d;
        }

        double d3 = d;
        double d4 = 0.0;

        while (d3 - d4 > 5.0E-4) {
            double x = vec.x;
            double z = vec.z;
            double d5 = (d4 + d3) * 0.5;
            if (horizontalGap(box, box2, x * d5, z * d5) <= d2) {
                d4 = d5;
            } else {
                d3 = d5;
            }
        }

        return d4;
    }

    private Vec3d avoidObstacles(ClientPlayerEntity player, Vec3d vec, double d, double d2) {
        if (vec.horizontalLengthSquared() == 0.0) {
            return vec;
        }

        if (isSafeStep(player, vec)) {
            return vec;
        }

        boolean flag4 = this.type == Type.RETREAT;
        if (!(!flag4 && this.approachGap < 0.65 && Math.abs(player.getY() - this.target.getY()) > 0.6)) {
            int detourSide = this.detourSide == 0 ? 1 : this.detourSide;
            Vec3d vec2 = this.tryDetour(player, detourSide, d, d2, flag4);
            if (vec2 != Vec3d.ZERO) {
                return vec2;
            }

            Vec3d vec3 = this.tryDetour(player, 0 - detourSide, d, d2, flag4);
            if (vec3 != Vec3d.ZERO) {
                return vec3;
            }
        }

        Vec3d vec4 = shortenStep(player, vec);
        if (vec4 != Vec3d.ZERO) {
            return vec4;
        }

        if (flag4) {
            this.startPause();
        } else {
            this.startRetreat(this.moveDirection);
        }

        return Vec3d.ZERO;
    }

    private Vec3d tryDetour(ClientPlayerEntity player, int detourSide, double d, double d2, boolean flag4) {
        Box boundingBox = player.getBoundingBox();
        Box boundingBox2 = this.target.getBoundingBox();
        double d3 = horizontalGap(boundingBox, boundingBox2, 0.0, 0.0);

        for (int i2 : DETOUR_ANGLES) {
            Vec3d retreatDirection = rotateHorizontal(this.moveDirection, detourSide * i2);
            double value3 = flag4 ? this.maxDistanceWithinRange(boundingBox, boundingBox2, retreatDirection, d, d2) : d;
            Vec3d vec = retreatDirection.multiply(value3);
            if (value3 < 0.02 || flag4 && horizontalGap(boundingBox, boundingBox2, vec.x, vec.z) < d3 || !isSafeStep(player, vec)) {
                continue;
            }

            this.detourSide = detourSide;
            if (!flag4) {
                return vec;
            }

            this.retreatDirection = retreatDirection;
            return vec;
        }

        return Vec3d.ZERO;
    }

    private static Vec3d shortenStep(ClientPlayerEntity player, Vec3d vec) {
        double d = 1.0;
        double value3 = 0.0;

        for (int i = 0; i < 8; i++) {
            double value4 = (value3 + d) * 0.5;
            if (isSafeStep(player, vec.multiply(value4))) {
                value3 = value4;
            } else {
                d = value4;
            }
        }

        return value3 * vec.horizontalLength() < 0.02 ? Vec3d.ZERO : vec.multiply(value3);
    }

    private static boolean isSafeStep(ClientPlayerEntity player, Vec3d vec) {
        Box boundingBox = player.getBoundingBox();
        World entityWorld = player.getEntityWorld();
        double minY = boundingBox.minY;
        if (!canMoveFreely(player, boundingBox, vec)) {
            double y = Math.min(MAX_LEDGE_HEIGHT, (double)player.getStepHeight());
            Vec3d vec2 = new Vec3d(0.0, y, 0.0);
            if (y <= 0.0) {
                return false;
            }

            if (!canMoveFreely(player, boundingBox, vec2)) {
                return false;
            }

            if (!canMoveFreely(player, boundingBox.offset(vec2), vec)) {
                return false;
            }

            minY += y;
        }

        double minY2 = boundingBox.minY;
        Box box = new Box(boundingBox.minX + 0.04, minY2 - MAX_LEDGE_HEIGHT - GROUND_PROBE_MARGIN, boundingBox.minZ + 0.04, boundingBox.maxX + -0.04, minY, boundingBox.maxZ + -0.04);
        double d = Math.ceil(vec.horizontalLength() / PATH_SAMPLE_SPACING);

        for (int i = 1; i <= (int)d; i++) {
            if (!entityWorld.getBlockCollisions(player, box.offset(vec.multiply((double)i / (int)d))).iterator().hasNext()) {
                return false;
            }
        }

        return true;
    }

    private static boolean canMoveFreely(ClientPlayerEntity player, Box box, Vec3d vec) {
        return Entity.adjustMovementForCollisions(player, vec, box, player.getEntityWorld(), List.of()).squaredDistanceTo(vec) <= 1.0E-10;
    }

    boolean canStrike(ClientPlayerEntity player, LivingEntity entity) {
        return this.steering
            && this.target == entity
            && (this.type == Type.APPROACH || this.type == Type.CONTACT)
            && horizontalGap(player.getBoundingBox(), entity.getBoundingBox(), 0.0, 0.0) <= 0.11;
    }

    void pauseLeg() {
        this.steering = false;
        this.moveDirection = Vec3d.ZERO;
        this.velocity = Vec3d.ZERO;
    }

    void move(ClientPlayerEntity player, MoveEvent event, double d, double d2) {
        if (!this.steering) {
            return;
        }

        double step = this.speedFactor * d;
        double speed = step;
        if (this.target != null) {
            if (this.type == Type.RETREAT) {
                speed = this.maxDistanceWithinRange(player.getBoundingBox(), this.target.getBoundingBox(), this.moveDirection, speed, d2);
            } else if (this.type == Type.APPROACH) {
                speed = Math.min(speed, this.approachGap);
            }
        }

        Vec3d wanted = this.moveDirection.multiply(speed);
        Vec3d movement = event.getMovement();
        if (player.hurtTime > 0 || !player.isOnGround() || movement.y > 0.0) {
            this.velocity = this.approachVelocity(new Vec3d(movement.x, 0.0, movement.z), wanted, player.hurtTime > 0 ? HURT_ACCELERATION : AIR_ACCELERATION);
        } else if (this.target != null) {
            this.velocity = this.avoidObstacles(player, wanted, step, d2);
        } else {
            this.velocity = this.approachVelocity(this.velocity, wanted, ACCELERATION);
            double length = this.velocity.horizontalLength();
            if (length > d && length > 1.0E-4) {
                this.velocity = this.velocity.multiply(d / length);
            }
        }

        if (this.type == Type.RETREAT && this.target != null) {
            this.reachedRange = horizontalGap(player.getBoundingBox(), this.target.getBoundingBox(), this.velocity.x, this.velocity.z) >= d2 - 0.002;
        }

        player.setVelocity(this.velocity.x, player.getVelocity().y, this.velocity.z);
        event.setMovement(new Vec3d(this.velocity.x, movement.y, this.velocity.z));
    }

    private Vec3d approachVelocity(Vec3d vec, Vec3d vec2, double d) {
        Vec3d vec3 = vec2.subtract(vec);
        double horizontalLength = vec3.horizontalLength();
        return horizontalLength > d ? vec.add(vec3.multiply(d / horizontalLength)) : vec2;
    }

    void reset() {
        this.target = null;
        this.pauseLeg();
        this.type = Type.APPROACH;
        this.legStarting = false;
        this.reachedRange = false;
        this.pauseTicks = 0;
        this.detourSide = 0;
        this.retreatDirection = Vec3d.ZERO;
        this.speedFactor = 0.0;
        this.approachGap = 0.0;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        APPROACH,
        CONTACT,
        RETREAT,
        FAR_PAUSE;
    }
}
