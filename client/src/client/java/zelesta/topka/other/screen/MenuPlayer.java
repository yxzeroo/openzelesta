package zelesta.topka.other.screen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.other.utils.render.MainMenuShaderRenderer;

@Environment(EnvType.CLIENT)
public final class MenuPlayer {
    private static final float MODEL_SCALE = 0.07F;
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final float GRAVITY = 30.0F;
    private static final float MIN_IDLE_SECONDS = 3.5F;
    private static final float MAX_HOP_DISTANCE = 2.0F;
    private static final float WALK_SPEED = 3.2F;
    private static final float RUN_SPEED = 5.5F;
    private static final float WALK_ACCEL_SECONDS = 0.2F;
    private static final float MAX_LIE_SECONDS = 1.9F;
    private static final float SPRING_STEP_SECONDS = 0.008333334F;
    private static final float JOINT_STIFFNESS = 420.0F;
    private static final float JOINT_DAMPING = 0.42F;
    private static final float BOUNCE_STIFFNESS = 380.0F;
    private static final float BOUNCE_DAMPING = 0.3F;
    private static final float TURN_STIFFNESS = 120.0F;
    private static final float TURN_DAMPING = 0.55F;
    private static final float HEAD_STIFFNESS = 90.0F;
    private static final float HEAD_DAMPING = 0.45F;
    private static final float LEAN_STIFFNESS = 160.0F;
    private static final float LEAN_DAMPING = 0.22F;
    private static final float MAX_FOOT_ACCELERATION = 40.0F;
    private static final float MAX_SOFT_DROP_HEIGHT = 0.9F;
    private static final float HARD_IMPACT_SPEED = 12.0F;
    private static final float MAX_SOFT_DROP_HANG = 0.5F;
    private static final float THREAT_SCAN_RADIUS = 6.5F;
    private static final float LYING_WALL_MARGIN = 1.5F;
    private static final float LANDING_PREP_SECONDS = 0.22F;
    private static final float TOPPLE_ACCELERATION = 24.0F;
    private static final float PENDULUM_LENGTH = 1.2F;
    private static final float SPIN_DECAY_RATE = 1.5F;
    private static final float KNEEL_SECONDS = 0.18F;
    private static final float REST_BLEND_RATE = 5.0F;
    private static final float MIN_REBOUND_SPEED = 1.5F;
    private static final float MIN_DRAG_HEIGHT = 2.35F;
    private static final float VELOCITY_SMOOTHING_RATE = 20.0F;
    private static final float MIN_TOPPLE_BOUNCE_SPEED = 1.2F;
    private static final float CARTWHEEL_ROOM = 2.2F;
    private static final float MAX_SWING_ANGLE = (float)Math.toRadians(40.0);
    private static final float MAX_SWING_ACCELERATION = 60.0F;
    private static final float MAX_SPIN_SPEED = 2.0F;
    private static final float THREAT_DISTANCE = 3.5F;
    private static final float THREAT_APPROACH_SPEED = 2.5F;
    private static final float MAX_LEAN_KICK = 2.0F;
    private static final float WALL_RESTITUTION = 0.3F;
    private static final float LANDING_JOLT = 0.35F;
    private static final float PRESS_HOLD_SECONDS = 0.25F;
    private static final float HIP_HEIGHT = 0.84000003F;
    private static final float HEAD_CLEARANCE = 1.4F;
    private static final float HANG_LIFT_THRESHOLD = 1.2F;
    private static final float WALL_MARGIN = 0.6F;
    private static final float DEPTH_FOLLOW_RATE = 10.0F;
    private static final float HANG_OFFSET_DECAY = 8.0F;
    private static final float DRAG_START_DISTANCE = 0.25F;
    private static final float DEPTH_FOLLOW_DELAY = 0.25F;
    private static final float MAX_THROW_SPEED = 14.0F;
    private static final int LEFT_ARM_SPREAD = 0;
    private static final int RIGHT_ARM_SPREAD = 1;
    private static final int LEFT_ARM_SWING = 2;
    private static final int RIGHT_ARM_SWING = 3;
    private static final int LEFT_LEG_SWING = 4;
    private static final int RIGHT_LEG_SWING = 5;
    private static final int LEG_SPREAD = 6;
    private static final int BODY_PITCH = 7;
    private static final int RIGHT_LEG_KICK = 8;
    private static final int LEFT_ELBOW = 9;
    private static final int RIGHT_ELBOW = 10;
    private static final int LEFT_KNEE = 11;
    private static final int RIGHT_KNEE = 12;
    private static final int TORSO_PITCH = 13;
    private static final int TORSO_ROLL = 14;
    private static final int TORSO_YAW = 15;
    private static final int JOINT_COUNT = 16;
    private static final int PART_COUNT = 12;
    private static final float WIDE_SHOULDER_OFFSET = 6.0F;
    private static final float SLIM_SHOULDER_OFFSET = 5.5F;
    private static final Vector3f HIP_OFFSET = new Vector3f(0.0F, HIP_HEIGHT, 0.0F);
    private static final Vector3f[] HULL_POINTS = buildHullPoints();
    private static final float[][] PART_BOXES = new float[][]{
        {4.0F, 0.0F, 8.0F, 4.0F},
        new float[0],
        {4.0F, -0.5F, 6.0F, 2.0F},
        {2.0F, -4.5F, 2.0F, 2.0F},
        {2.0F, -4.5F, 2.0F, 2.0F},
        {2.0F, -6.5F, 0.0F, 2.0F},
        {2.0F, -6.5F, 0.0F, 2.0F},
        {4.0F, 0.0F, 6.5F, 2.0F},
        {2.0F, -6.0F, 0.5F, 2.0F},
        {2.0F, -6.0F, 0.5F, 2.0F},
        {2.0F, -6.0F, 0.5F, 2.0F},
        {2.0F, -6.0F, 0.5F, 2.0F}
    };
    private final Random random = new Random();
    private final MenuLetters menuLetters;
    private final Quaternionf smoothedBodyRotation = new Quaternionf();
    private final Quaternionf knockedRotation = new Quaternionf();
    private final Quaternionf impactRotation = new Quaternionf();
    private final Quaternionf lyingRotation = new Quaternionf();
    private final float[] gestureAngles = new float[16];
    private final boolean[] gestureJoints = new boolean[16];
    private final Vector3f destination = new Vector3f();
    private final Vector3f feet = new Vector3f();
    private final Vector3f lookTarget = new Vector3f();
    private final Vector3f planPosition = new Vector3f();
    private final Vector3f bodyPosition = new Vector3f();
    private final Vector3f bodyVelocity = new Vector3f();
    private final Vector3f previousBodyPosition = new Vector3f();
    private final Vector3f dragTarget = new Vector3f();
    private final Vector3f dragStart = new Vector3f();
    private final Vector3f grabOffset = new Vector3f();
    private final Vector3f hangOffset = new Vector3f();
    private final Quaternionf[] partRotations = new Quaternionf[12];
    private final Quaternionf[] worldRotations = new Quaternionf[12];
    private final Vector3f[] partPositions = new Vector3f[12];
    private final Matrix3f rotationMatrix = new Matrix3f();
    private final Vector3f rotationColumn = new Vector3f();
    private final float[] jointAngles = new float[16];
    private final float[] targetJointAngles = new float[16];
    private final Deque<Move> moveQueue = new ArrayDeque<>();
    private Type type = Type.NORMAL;
    private Move move;
    private boolean onLetters;
    private boolean lettersWereSettled = true;
    private Activity activity;
    private float moveElapsed;
    private float idleSeconds;
    private float idleDelay = 3.0F;
    private float clock;
    private float maxX;
    private float minX;
    private float frontZ;
    private float flipAngle;
    private float twistAngle;
    private float rollAngle;
    private float heading;
    private float headYaw;
    private float headPitch;
    private float hipOffset;
    private float targetHeading;
    private float targetHipOffset;
    private float headingSway;
    private float targetHeadYaw;
    private float targetHeadPitch;
    private boolean headTracking;
    private float dragSeconds;
    private float dragDepth;
    private float rotationBlend;
    private float lyingYaw;
    private float pendingImpact;
    private boolean pressPending;
    private float pressSeconds;
    private final Vector3f pressPoint = new Vector3f();
    private final float[] jointVelocities = new float[16];
    private final Vector3f previousFeet = new Vector3f();
    private final Vector3f feetVelocity = new Vector3f();
    private final Vector3f feetAcceleration = new Vector3f();
    private float hipVelocity;
    private float headingVelocity;
    private float headYawVelocity;
    private float headPitchVelocity;
    private float leanRoll;
    private float leanRollVelocity;
    private float leanPitch;
    private float leanPitchVelocity;
    private float nextGlanceAt = 3.0F;
    private float glanceYaw;
    private float glancePitch;
    private float glanceUntil;
    private boolean hangingUpsideDown;
    private float hangBlend;
    private float swingAngle;
    private float swingVelocity;
    private float previousDragX;
    private float dragVelocityX;
    private float spinVelocity;
    private LyingSide lyingSide = LyingSide.BACK;
    private float toppleProgress;
    private float toppleSpeed;
    private float toppleAngle;
    private boolean toppled;
    private float reboundHeight;
    private float reboundVelocity;
    private float slideVelocity;
    private float lyingSeconds;
    private float restBlend;
    private float getUpSeconds = -1.0F;
    private boolean landedUpright;
    private float fallAcceleration = 24.0F;
    private float reboundRestitution;
    private float lieDuration;
    private float getUpDuration;
    private boolean kipUp;
    private float lyingHeadYaw;
    private float lyingHeadPitch;
    private float hurtFlash;
    private float stateSeconds;
    private boolean slimSkin;
    private float alarm;
    private final Vector3f threatPosition = new Vector3f();
    private final Vector3f threatVelocity = new Vector3f();

    public MenuPlayer(MenuLetters menuLetters) {
        this.menuLetters = menuLetters;

        for (int i = 0; i < 12; i++) {
            this.partRotations[i] = new Quaternionf();
            this.worldRotations[i] = new Quaternionf();
            this.partPositions[i] = new Vector3f();
        }
    }

    public void place(Vector3f vector3f, float maxX, float minX, float frontZ) {
        this.destination.set(vector3f);
        this.feet.set(vector3f);
        this.maxX = maxX;
        this.minX = minX;
        this.frontZ = frontZ;
        this.type = Type.NORMAL;
        this.moveQueue.clear();
        this.move = null;
        this.onLetters = false;
        this.hangingUpsideDown = false;
        this.hangBlend = 0.0F;
        this.rotationBlend = 0.0F;
        this.flipAngle = 0.0F;
        this.twistAngle = 0.0F;
        this.rollAngle = 0.0F;
        this.idleSeconds = 0.0F;
        this.idleDelay = Math.min(this.idleDelay, 3.0F);
    }

    public Vector3f feet() {
        return this.feet;
    }

    public float planeZ() {
        return this.type == Type.NORMAL ? this.feet.z : this.bodyPosition.z;
    }

    public boolean held() {
        return this.type == Type.HELD || this.pressPending;
    }

    public float takeImpact() {
        float pendingImpact = this.pendingImpact;
        this.pendingImpact = 0.0F;
        return pendingImpact;
    }

    public boolean grab(Vector3f vector3f) {
        if (!this.isOverBody(vector3f)) {
            return false;
        } else if (this.type == Type.NORMAL) {
            this.pressPending = true;
            this.pressSeconds = 0.0F;
            this.pressPoint.set(vector3f);
            this.dragTarget.set(vector3f);
            return true;
        } else {
            this.grabBody(vector3f);
            return true;
        }
    }

    private void grabBody(Vector3f vector3f) {
        this.pressPending = false;
        Quaternionf bodyRotation = this.bodyRotation();
        Vector3f vector3f19 = bodyRotation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        boolean hangingUpsideDown = this.type != Type.NORMAL && vector3f19.y < -0.2F;
        if (this.type == Type.NORMAL) {
            this.bodyPosition.set(this.feet).add(0.0F, this.hipOffset, 0.0F).add(HIP_OFFSET);
            this.dragDepth = this.feet.z;
        } else {
            this.dragDepth = this.bodyPosition.z;
        }

        Vector3f vector3f20 = bodyRotation.transform(this.footOffset()).add(this.bodyPosition);
        this.smoothedBodyRotation.set(bodyRotation);
        this.rotationBlend = 1.0F;
        this.type = Type.HELD;
        this.moveQueue.clear();
        this.move = null;
        this.onLetters = false;
        this.flipAngle = 0.0F;
        this.twistAngle = 0.0F;
        this.heading = 0.0F;
        this.headingVelocity = 0.0F;
        this.hangingUpsideDown = hangingUpsideDown;
        this.hangBlend = hangingUpsideDown ? 1.0F : 0.0F;
        this.swingAngle = hangingUpsideDown ? MathHelper.clamp((float)MathHelper.atan2(vector3f19.x, -vector3f19.y), -MAX_SWING_ANGLE, MAX_SWING_ANGLE) : 0.0F;
        this.swingVelocity = 0.0F;
        this.rollAngle = hangingUpsideDown ? (float) Math.PI + this.swingAngle : 0.0F;
        this.dragSeconds = 0.0F;
        this.dragTarget.set(vector3f);
        this.dragStart.set(vector3f);
        this.grabOffset.set(this.bodyPosition).sub(vector3f);
        if (hangingUpsideDown) {
            this.hangOffset.set(vector3f20).sub(vector3f);
        } else {
            this.hangOffset.zero();
        }

        this.previousDragX = vector3f.x + this.hangOffset.x;
        this.dragVelocityX = 0.0F;
        this.previousBodyPosition.set(this.bodyPosition);
        this.bodyVelocity.zero();
    }

    public void drag(Vector3f vector3f) {
        if (this.pressPending) {
            this.dragTarget.set(vector3f);
            if (vector3f.distance(this.pressPoint) >= 0.25F) {
                this.grabBody(this.pressPoint);
                this.dragTarget.set(vector3f);
            }
        } else if (this.type == Type.HELD) {
            this.dragTarget
                .set(
                    MathHelper.clamp(
                        vector3f.x,
                        this.menuLetters.screenLeft(this.dragDepth) + 0.6F,
                        this.menuLetters.screenRight(this.dragDepth) - 0.6F
                    ),
                    Math.min(vector3f.y, this.menuLetters.screenTop(this.dragDepth) - 0.6F),
                    this.dragDepth
                );
        }
    }

    public void release() {
        if (this.pressPending) {
            this.pressPending = false;
            this.reactToPoke();
        } else if (this.type == Type.HELD) {
            float f = this.bodyVelocity.length();
            if (f > 14.0F) {
                this.bodyVelocity.mul(14.0F / f);
            }

            this.bodyVelocity.z = 0.0F;
            float f2 = this.bodyPosition.y - HIP_HEIGHT - this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z);
            if (this.hangBlend < 0.5F && f2 < 0.9F && this.bodyVelocity.length() < 4.0F) {
                this.landOnFeet(f2);
            } else {
                this.type = Type.FALL;
                this.stateSeconds = 0.0F;
                this.spinVelocity = MathHelper.clamp(this.swingVelocity * 0.4F * this.hangBlend, -2.0F, 2.0F);
            }
        }
    }

    private void landOnFeet(float internal) {
        this.smoothedBodyRotation.set(this.bodyRotation());
        this.rotationBlend = 1.0F;
        this.type = Type.NORMAL;
        this.rollAngle = 0.0F;
        this.feet.set(this.bodyPosition).sub(HIP_OFFSET);
        this.clearPlan(false);
        Vector3f vector3f = new Vector3f(this.feet.x, this.surfaceAt(this.feet.x, this.feet.z), this.feet.z);
        float duration = Math.max((float)Math.sqrt(2.0F * Math.max(internal, 0.0F) / 30.0F), 0.1F);
        this.queueJump(vector3f, duration, 0.0F, 0.0F, 0.0F, 0.0F, this.heading, false);
        this.queuePose(Pose.LAND, 0.3F, this.heading);
        this.queueWalk(this.destination, 3.2F);
        this.startNextMove();
    }

    private void reactToPoke() {
        if (this.type == Type.NORMAL && !this.onLetters) {
            if (this.move != null && this.move.kind() == Kind.WALK) {
                this.hopThenResumeWalk();
            } else if (this.move == null || this.move.kind() != Kind.JUMP) {
                List<Activity> type2s = new ArrayList<>(List.of(Activity.BACKFLIP, Activity.FRONTFLIP, Activity.TWIST));
                if (this.feet.distance(this.destination) < 0.05F && this.roomToRight() >= 2.2F) {
                    type2s.add(Activity.CARTWHEEL);
                }

                this.startActivity(type2s.get(this.random.nextInt(type2s.size())), new Vector3f[0]);
            }
        }
    }

    private void hopThenResumeWalk() {
        Move move = this.move;
        Vector3f vector3f = new Vector3f(move.to());
        Vector3f vector3f19 = new Vector3f(vector3f).sub(this.feet);
        vector3f19.y = 0.0F;
        float f = vector3f19.length();
        List<Move> datas = new ArrayList<>(this.moveQueue);
        this.clearPlan(false);
        Vector3f vector3f20;
        float heading;
        if (f < 0.6F) {
            vector3f20 = new Vector3f(this.feet);
            heading = this.heading;
        } else {
            vector3f19.div(f);
            vector3f20 = new Vector3f(this.feet).fma(Math.min(2.0F, f), vector3f19);
            vector3f20.y = this.surfaceAt(vector3f20.x, vector3f20.z);
            heading = (float)MathHelper.atan2(vector3f19.x, vector3f19.z);
        }

        this.queueJump(vector3f20, 0.75F, 1.4F, 1.0F, 0.0F, 0.0F, heading, false);
        this.queuePose(Pose.LAND, 0.18F, heading);
        this.queueWalk(vector3f, move.speed());
        this.moveQueue.addAll(datas);
        this.startNextMove();
    }

    private boolean isOverBody(Vector3f vector3f) {
        if (this.type == Type.KNOCKED) {
            return Math.abs(vector3f.x - this.bodyPosition.x) < 1.3F && Math.abs(vector3f.y - this.bodyPosition.y) < 0.8F;
        } else {
            Vector3f vector3f19 = this.type == Type.NORMAL
                ? new Vector3f(this.feet).add(0.0F, 1.0F + this.hipOffset, 0.0F)
                : this.bodyPosition;
            return Math.abs(vector3f.x - vector3f19.x) < 0.6F && Math.abs(vector3f.y - vector3f19.y) < 1.25F;
        }
    }

    public void update(float f, Vector3f vector3f, Vector3f[] vector3fs) {
        this.clock += f;
        if (this.pressPending) {
            this.pressSeconds += f;
            if (this.pressSeconds >= 0.25F) {
                Vector3f vector3f19 = new Vector3f(this.dragTarget);
                this.grabBody(this.pressPoint);
                this.dragTarget.set(vector3f19);
            }
        }

        this.rotationBlend = this.rotationBlend < 0.001F ? 0.0F : this.rotationBlend * (float)Math.exp(-10.0F * f);
        this.hurtFlash = Math.max(0.0F, this.hurtFlash - f / 0.5F);
        this.lookTarget.set(vector3f);
        this.targetHeading = 0.0F;
        this.targetHipOffset = 0.0F;
        this.headingSway = 0.0F;
        this.targetHeadYaw = 0.0F;
        this.targetHeadPitch = 0.0F;
        this.headTracking = this.type == Type.NORMAL;
        this.setBreathingPose();
        switch (this.type) {
            case NORMAL:
                this.updateStanding(f, vector3fs);
                break;
            case HELD:
                this.updateDragged(f);
                break;
            case FALL:
                this.updateFalling(f);
                break;
            case KNOCKED:
                this.updateKnockedDown(f);
        }

        this.flinchFromLetters(f);
        this.poseSkeleton(f);
        if (this.type == Type.HELD) {
            this.followDrag();
        }

        if (this.type == Type.KNOCKED) {
            this.bodyPosition.y += this.groundPenetration();
        }

        if (this.type != Type.NORMAL) {
            this.hipOffset = 0.0F;
            this.hipVelocity = 0.0F;
            this.feet.set(this.bodyPosition).sub(HIP_OFFSET);
            if (f > 0.0F) {
                this.bodyVelocity
                    .lerp(
                        new Vector3f(this.bodyPosition).sub(this.previousBodyPosition).div(f),
                        this.type == Type.HELD ? 1.0F - (float)Math.exp(-20.0F * f) : 1.0F
                    );
            }

            this.previousBodyPosition.set(this.bodyPosition);
        }
    }

    private void flinchFromLetters(float f) {
        Vector3f vector3f = this.type == Type.NORMAL
            ? new Vector3f(this.feet).add(0.0F, 1.0F + this.hipOffset, 0.0F)
            : new Vector3f(this.bodyPosition);
        float f2 = 0.0F;
        if (this.menuLetters.threat(vector3f, 6.5F, this.threatPosition, this.threatVelocity)) {
            Vector3f vector3f19 = new Vector3f(vector3f).sub(this.threatPosition);
            float f3 = vector3f19.length();
            float f4 = f3 > 0.01F ? this.threatVelocity.dot(vector3f19) / f3 : 0.0F;
            if (f3 < 3.5F && f4 > 2.5F) {
                f2 = 1.0F;
            }

            if (this.type == Type.NORMAL) {
                this.lookTarget.set(this.threatPosition);
            }
        }

        this.alarm = MainMenuScreen.approach(this.alarm, f2, f, f2 > this.alarm ? 14.0F : 2.5F);
        if (this.type == Type.NORMAL && !(this.alarm < 0.01F)) {
            boolean flag10 = this.move == null || this.move.kind() == Kind.POSE;
            float delta = this.alarm;
            this.targetJointAngles[0] = MathHelper.lerp(delta, this.targetJointAngles[0], -0.35F);
            this.targetJointAngles[1] = MathHelper.lerp(delta, this.targetJointAngles[1], 0.35F);
            this.targetJointAngles[2] = MathHelper.lerp(delta, this.targetJointAngles[2], -2.3F);
            this.targetJointAngles[3] = MathHelper.lerp(delta, this.targetJointAngles[3], -2.1F);
            this.targetJointAngles[9] = MathHelper.lerp(delta, this.targetJointAngles[9], 1.9F);
            this.targetJointAngles[10] = MathHelper.lerp(delta, this.targetJointAngles[10], 2.0F);
            this.targetJointAngles[13] = MathHelper.lerp(delta, this.targetJointAngles[13], 0.35F);
            this.targetHeadPitch += 0.3F * delta;
            if (flag10) {
                this.targetJointAngles[11] = MathHelper.lerp(delta, this.targetJointAngles[11], 0.8F);
                this.targetJointAngles[12] = MathHelper.lerp(delta, this.targetJointAngles[12], 0.7F);
                this.targetJointAngles[4] = MathHelper.lerp(delta, this.targetJointAngles[4], -0.4F);
                this.targetJointAngles[5] = MathHelper.lerp(delta, this.targetJointAngles[5], -0.35F);
                this.targetHipOffset = MathHelper.lerp(delta, this.targetHipOffset, -0.14F);
            }
        }
    }

    private void setBreathingPose() {
        float f = MathHelper.sin(this.clock * 1.6F);
        this.targetJointAngles[0] = -0.07F - f * 0.025F;
        this.targetJointAngles[1] = -this.targetJointAngles[0];

        for (int i = 2; i < this.targetJointAngles.length; i++) {
            this.targetJointAngles[i] = 0.0F;
        }

        this.targetJointAngles[9] = 0.15F;
        this.targetJointAngles[10] = 0.15F;
        this.targetJointAngles[11] = 0.05F;
        this.targetJointAngles[12] = 0.05F;
        this.targetJointAngles[13] = f * 0.02F;
    }

    private float randomBetween(float f, float f2) {
        return f + this.random.nextFloat() * (f2 - f);
    }

    private float randomSigned(float f, float f2) {
        return this.randomBetween(f, f2) * (this.random.nextBoolean() ? 1.0F : -1.0F);
    }

    private void updateStanding(float f, Vector3f[] vector3fs) {
        boolean lettersWereSettled = vector3fs.length > 0;
        if (this.onLetters && !lettersWereSettled) {
            this.returnHome();
        }

        if (lettersWereSettled && !this.lettersWereSettled && this.move == null && f > 0.0F) {
            this.clearPlan(false);
            this.queuePose(Pose.CHEER, 1.8F, 0.0F);
            this.startNextMove();
        }

        this.lettersWereSettled = lettersWereSettled;
        if (this.move == null) {
            this.idleSeconds += f;
            if (this.idleSeconds >= this.idleDelay) {
                this.chooseActivity(vector3fs);
            }
        } else {
            this.moveElapsed += f;

            while (this.move != null && this.moveElapsed >= this.move.duration()) {
                this.moveElapsed = this.moveElapsed - this.move.duration();
                this.feet.set(this.move.to());
                if (this.move.kind() == Kind.JUMP) {
                    this.jolt(MathHelper.clamp(0.35F + this.move.height() * 0.25F, 0.35F, 0.8F));
                }

                this.move = this.moveQueue.poll();
                if (this.move == null) {
                    this.becomeIdle();
                }
            }
        }

        this.animateMove();
    }

    private void updateDragged(float f) {
        this.dragSeconds += f;
        if (this.dragSeconds >= 0.25F || this.dragTarget.distance(this.dragStart) >= 0.25F) {
            this.dragDepth = MainMenuScreen.approach(this.dragDepth, this.destination.z, f, 10.0F);
        }

        this.dragTarget.z = this.dragDepth;
        this.hangOffset.mul((float)Math.exp(-8.0F * f));
        if (!this.hangingUpsideDown && this.dragTarget.y - this.dragStart.y > 1.2F) {
            this.hangingUpsideDown = true;
            this.swingAngle = 0.0F;
            this.swingVelocity = 0.0F;
        }

        this.hangBlend = MainMenuScreen.approach(this.hangBlend, this.hangingUpsideDown ? 1.0F : 0.0F, f, 9.0F);
        Vector3f draggedFootPoint = this.draggedFootPoint();
        if (f > 0.0F) {
            float f2 = (draggedFootPoint.x - this.previousDragX) / f;
            float dragVelocityX = this.dragVelocityX + (f2 - this.dragVelocityX) * (1.0F - (float)Math.exp(-25.0F * f));
            float f4 = MathHelper.clamp((dragVelocityX - this.dragVelocityX) / f, -60.0F, MAX_SWING_ACCELERATION);
            this.dragVelocityX = dragVelocityX;
            if (this.hangingUpsideDown) {
                this.swingVelocity = this.swingVelocity
                    + (-16.666666F * MathHelper.sin(this.swingAngle) - 2.2F * this.swingVelocity - f4 / 1.2F * MathHelper.cos(this.swingAngle))
                        * f;
                this.swingAngle = this.swingAngle + this.swingVelocity * f;
                if (Math.abs(this.swingAngle) > MAX_SWING_ANGLE) {
                    float f5 = Math.signum(this.swingAngle);
                    this.swingAngle = f5 * MAX_SWING_ANGLE;
                    if (this.swingVelocity * f5 > 0.0F) {
                        this.swingVelocity = -this.swingVelocity * 0.3F;
                    }
                }
            }
        }

        this.previousDragX = draggedFootPoint.x;
        this.rollAngle = approachAngle(this.rollAngle, this.hangBlend * ((float) Math.PI + this.swingAngle), f, 14.0F);
        float f6 = 1.0F - this.hangBlend;
        float value = this.clock * 14.0F;
        float f7 = Math.min(Math.abs(this.swingVelocity) * 0.15F, 0.5F);
        this.targetJointAngles[2] = MathHelper.sin(value) * 1.1F * f6 + MathHelper.sin(this.clock * 6.0F) * f7 * this.hangBlend;
        this.targetJointAngles[3] = -MathHelper.sin(value) * 1.1F * f6 - MathHelper.sin(this.clock * 6.0F) * f7 * this.hangBlend;
        this.targetJointAngles[4] = -MathHelper.sin(value) * 0.8F * f6;
        this.targetJointAngles[5] = MathHelper.sin(value) * 0.8F * f6 - 0.4F * this.hangBlend;
        this.targetJointAngles[0] = MathHelper.lerp(this.hangBlend, -0.45F, -2.9415927F - this.swingAngle);
        this.targetJointAngles[1] = MathHelper.lerp(this.hangBlend, 0.45F, 2.9415927F - this.swingAngle);
        this.targetJointAngles[8] = 0.3F * this.hangBlend;
        this.targetJointAngles[11] = 0.0F;
        this.targetJointAngles[12] = 0.0F;
        this.targetJointAngles[9] = 0.0F;
        this.targetJointAngles[10] = 0.0F;
        this.targetHeadYaw = MathHelper.sin(this.clock * 2.5F) * 0.3F;
    }

    private float surfaceAt(float f, float f2) {
        return this.menuLetters.surfaceAt(f, f2);
    }

    private Vector3f draggedFootPoint() {
        float f = this.dragTarget.x + this.hangOffset.x;
        return new Vector3f(
            f, Math.max(this.dragTarget.y + this.hangOffset.y, this.surfaceAt(f, this.dragDepth) + MIN_DRAG_HEIGHT), this.dragDepth
        );
    }

    private Vector3f footOffset() {
        Vector3f vector3f = this.partRotations[5].transform(new Vector3f(0.0F, -6.0F, 0.0F));
        Vector3f vector3f19 = new Quaternionf(this.partRotations[5]).mul(this.partRotations[10]).transform(new Vector3f(0.0F, -4.0F, 0.0F));
        return new Vector3f(-2.0F, 0.0F, 0.0F).add(vector3f).add(vector3f19).mul(0.07F);
    }

    private void followDrag() {
        Vector3f vector3f = new Vector3f(this.dragTarget).add(this.grabOffset);
        vector3f.y = MathHelper.clamp(
            vector3f.y,
            this.surfaceAt(vector3f.x, this.dragDepth) + HIP_HEIGHT,
            this.menuLetters.screenTop(this.dragDepth) - 1.4F - 0.6F
        );
        vector3f.z = this.dragDepth;
        if (this.hangBlend < 0.01F) {
            this.bodyPosition.set(vector3f);
        } else {
            Vector3f vector3f19 = this.draggedFootPoint().sub(this.bodyRotation().transform(this.footOffset()));
            this.bodyPosition.set(vector3f).lerp(vector3f19, this.hangBlend);
        }
    }

    private static float hipClearance(Quaternionf quaternionf) {
        float f = 0.0F;
        Vector3f vector3f = new Vector3f();

        for (Vector3f vector3f19 : HULL_POINTS) {
            f = Math.min(f, quaternionf.transform(vector3f.set(vector3f19)).y);
        }

        return -f * 0.07F;
    }

    private void updateFalling(float f) {
        this.bodyVelocity.y -= 30.0F * f;
        this.bodyPosition.fma(f, this.bodyVelocity);
        this.dragDepth = MainMenuScreen.approach(this.dragDepth, this.destination.z, f, 10.0F);
        this.bodyPosition.z = this.dragDepth;
        float min = this.menuLetters.screenLeft(this.dragDepth) + 0.6F;
        float max = this.menuLetters.screenRight(this.dragDepth) - 0.6F;
        if (this.bodyPosition.x < min || this.bodyPosition.x > max) {
            this.bodyPosition.x = MathHelper.clamp(this.bodyPosition.x, min, max);
            this.bodyVelocity.x = -this.bodyVelocity.x * 0.3F;
        }

        this.spinVelocity = this.spinVelocity * (float)Math.exp(-1.5F * f);
        this.rollAngle = this.rollAngle + this.spinVelocity * f;
        this.stateSeconds += f;
        float f2 = wrapRadians(this.rollAngle);
        float y = this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z) + hipClearance(this.bodyRotation());
        float f3 = Math.max(this.bodyPosition.y - y, 0.0F) / Math.max(-this.bodyVelocity.y, 0.5F);
        float delta = smoothstep(1.0F - f3 / 0.22F);
        float f4 = Math.min(this.stateSeconds * 4.0F, 1.0F);
        float delta2 = this.hangBlend > 0.5F ? Math.max(0.0F, 1.0F - this.stateSeconds * 5.0F) : 0.0F;
        float value = this.clock * 13.0F;
        float start = MathHelper.lerp(
            delta2, -2.0F + MathHelper.sin(value) * 0.9F * f4, -2.7415926F - wrapRadians(this.rollAngle - (float) Math.PI)
        );
        float start2 = MathHelper.lerp(
            delta2,
            2.0F + MathHelper.sin(value + (float) Math.PI) * 0.9F * f4,
            2.7415926F - wrapRadians(this.rollAngle - (float) Math.PI)
        );
        this.targetJointAngles[0] = MathHelper.lerp(delta, start, -f2 - 0.35F);
        this.targetJointAngles[1] = MathHelper.lerp(delta, start2, -f2 + 0.35F);
        this.targetJointAngles[2] = MathHelper.lerp(delta, MathHelper.cos(value) * 1.1F * f4, -0.4F);
        this.targetJointAngles[3] = MathHelper.lerp(delta, MathHelper.cos(value + (float) Math.PI) * 1.1F * f4, -0.4F);
        float start3 = MathHelper.sin(value * 0.9F) * 0.8F * f4 * (1.0F - delta2);
        this.targetJointAngles[4] = MathHelper.lerp(delta, start3, -0.3F);
        this.targetJointAngles[5] = MathHelper.lerp(delta, -start3, -0.2F);
        this.targetJointAngles[8] = 0.35F * this.hangBlend * delta2;
        this.targetJointAngles[6] = 0.15F * f4;
        this.targetJointAngles[9] = MathHelper.lerp(delta, 0.5F + MathHelper.cos(value) * 0.45F * f4, 0.35F);
        this.targetJointAngles[10] = MathHelper.lerp(delta, 0.5F - MathHelper.cos(value) * 0.45F * f4, 0.35F);
        this.targetJointAngles[11] = MathHelper.lerp(delta, Math.max(0.0F, MathHelper.sin(value * 0.9F + 1.4F)) * 1.4F * f4, 0.7F);
        this.targetJointAngles[12] = MathHelper.lerp(delta, Math.max(0.0F, -MathHelper.sin(value * 0.9F + 1.4F)) * 1.4F * f4, 0.5F);
        this.targetJointAngles[13] = MathHelper.lerp(delta, MathHelper.sin(value * 0.37F) * 0.35F * f4, 0.35F);
        this.targetJointAngles[14] = MathHelper.clamp(this.spinVelocity * 0.12F, -0.35F, 0.35F) + MathHelper.sin(value * 0.29F) * 0.15F * f4;
        this.targetJointAngles[15] = MathHelper.sin(value * 0.23F) * 0.25F * f4;
        this.targetHeadYaw = MathHelper.sin(this.clock * 7.0F) * 0.3F * f4 * (1.0F - delta);
        this.targetHeadPitch = 0.45F * delta;
        if (!(this.bodyPosition.y > y)) {
            this.bodyPosition.y = y;
            this.hitGround();
        }
    }

    private void hitGround() {
        float pendingImpact = Math.max(-this.bodyVelocity.y, 0.0F);
        this.pendingImpact = pendingImpact;
        this.jolt(Math.min(pendingImpact / 12.0F, 1.0F));
        this.impactRotation.set(this.bodyRotation());
        Vector3f vector3f = this.impactRotation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        float f2 = Math.abs(this.bodyVelocity.x) > 0.3F ? Math.signum(this.bodyVelocity.x) : (this.random.nextBoolean() ? 1.0F : -1.0F);
        this.landedUpright = vector3f.y > 0.8F && pendingImpact < 12.0F && Math.abs(this.bodyVelocity.x) < 5.0F;
        this.hurtFlash = this.landedUpright && !(pendingImpact > 6.5F) ? 0.0F : 1.0F;
        if (this.landedUpright) {
            this.lyingYaw = 0.0F;
            this.lyingRotation.identity();
        } else {
            this.lyingSide = LyingSide.values()[this.random.nextInt(LyingSide.values().length)];
            float signed = this.randomSigned(0.0F, 0.4F);
            switch (this.lyingSide) {
                case BACK:
                    this.lyingYaw = -f2 * (float) (Math.PI / 2) + signed;
                    this.lyingRotation.rotationY(this.lyingYaw).rotateX((float) (-Math.PI / 2));
                    break;
                case BELLY:
                    this.lyingYaw = f2 * (float) (Math.PI / 2) + signed;
                    this.lyingRotation.rotationY(this.lyingYaw).rotateX((float) (Math.PI / 2));
            }

            this.randomizeLyingPose();
        }

        this.fallAcceleration = 24.0F * this.randomBetween(0.7F, 1.35F);
        this.reboundRestitution = this.randomBetween(0.18F, 0.42F);
        this.lieDuration = this.randomBetween(0.7F, 1.9F);
        this.kipUp = this.lyingSide == LyingSide.BACK && this.random.nextInt(3) == 0;
        this.getUpDuration = this.kipUp ? 0.35F : this.randomBetween(0.4F, 0.75F);
        float f4 = Math.min(Math.abs(this.impactRotation.dot(this.lyingRotation)), 1.0F);
        this.toppleAngle = Math.max(2.0F * (float)Math.acos(f4), 0.05F);
        this.toppleProgress = 0.0F;
        this.toppleSpeed = Math.abs(this.spinVelocity) * 0.3F / this.toppleAngle;
        this.toppled = false;
        this.knockedRotation.set(this.impactRotation);
        this.rotationBlend = 0.0F;
        this.reboundHeight = 0.0F;
        this.reboundVelocity = this.landedUpright ? 0.0F : Math.min(pendingImpact * this.randomBetween(0.14F, 0.26F), 3.5F);
        this.slideVelocity = this.bodyVelocity.x * this.randomBetween(0.25F, 0.55F);
        this.lyingSeconds = 0.0F;
        this.restBlend = 0.0F;
        this.getUpSeconds = -1.0F;
        this.bodyVelocity.zero();
        this.spinVelocity = 0.0F;
        this.hangBlend = 0.0F;
        this.hangingUpsideDown = false;
        this.type = Type.KNOCKED;
        this.stateSeconds = 0.0F;
    }

    private void updateKnockedDown(float f) {
        this.stateSeconds += f;
        float f2 = this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z);
        if (this.landedUpright) {
            float delta = smoothstep(this.stateSeconds / 0.18F);
            this.knockedRotation.set(this.impactRotation).slerp(this.lyingRotation, delta);
            this.bodyPosition.y = f2 + MathHelper.lerp(delta, hipClearance(this.impactRotation), 0.72F);
            this.targetJointAngles[0] = -0.8F;
            this.targetJointAngles[1] = 0.8F;
            this.targetJointAngles[7] = 0.2F;
            this.targetJointAngles[11] = 1.0F;
            this.targetJointAngles[12] = 0.8F;
            this.targetJointAngles[4] = -0.5F;
            this.targetJointAngles[5] = -0.4F;
            this.targetJointAngles[13] = 0.35F;
            this.targetJointAngles[9] = 0.6F;
            this.targetJointAngles[10] = 0.6F;
            if (this.stateSeconds >= 0.18F) {
                this.standUp(Pose.LAND, 0.22F);
            }
        } else if (this.getUpSeconds >= 0.0F) {
            this.getUpSeconds += f;
            float f3 = Math.min(this.getUpSeconds / this.getUpDuration, 1.0F);
            float delta2 = smoothstep(f3);
            this.knockedRotation.set(this.lyingRotation).slerp(new Quaternionf().rotationY(this.lyingYaw), delta2);
            float f4 = MathHelper.sin((float) Math.PI * f3);
            this.bodyPosition.y = f2
                + MathHelper.lerp(delta2, hipClearance(this.lyingRotation), HIP_HEIGHT)
                + (this.kipUp ? f4 * 0.45F : 0.0F);
            switch (this.lyingSide) {
                case BACK:
                    this.targetJointAngles[0] = this.kipUp ? -2.6F * f4 : -0.8F * f4;
                    this.targetJointAngles[1] = this.kipUp ? 2.6F * f4 : 0.8F * f4;
                    this.targetJointAngles[4] = -1.4F * f4;
                    this.targetJointAngles[5] = -1.1F * f4;
                    this.targetJointAngles[11] = 1.6F * f4;
                    this.targetJointAngles[12] = 1.4F * f4;
                    this.targetJointAngles[13] = 0.9F * f4;
                    break;
                case BELLY:
                    this.targetJointAngles[2] = -1.4F * f4;
                    this.targetJointAngles[3] = -1.4F * f4;
                    this.targetJointAngles[9] = 1.5F * (1.0F - f3);
                    this.targetJointAngles[10] = 1.5F * (1.0F - f3);
                    this.targetJointAngles[11] = 1.4F * f4;
                    this.targetJointAngles[12] = 1.2F * f4;
                    this.targetJointAngles[13] = -0.45F * (1.0F - f3) + 0.4F * f4;
            }

            float delta3 = 1.0F - smoothstep(f3 * 2.5F);

            for (int i = 0; i < 16; i++) {
                if (this.gestureJoints[i]) {
                    this.targetJointAngles[i] = MathHelper.lerp(delta3, this.targetJointAngles[i], this.gestureAngles[i]);
                }
            }

            this.targetHeadYaw = this.lyingHeadYaw * delta3;
            this.targetHeadPitch = this.lyingHeadPitch * delta3;
            if (f3 >= 1.0F) {
                this.jolt(0.3F);
                this.standUp(Pose.DIZZY, 0.8F);
            }
        } else {
            if (!this.toppled) {
                this.toppleSpeed = this.toppleSpeed + this.fallAcceleration / this.toppleAngle * f;
                this.toppleProgress = this.toppleProgress + this.toppleSpeed * f;
                if (this.toppleProgress >= 1.0F) {
                    this.toppleProgress = 1.0F;
                    float f5 = this.toppleSpeed * this.toppleAngle;
                    if (f5 > 1.2F) {
                        this.pendingImpact = Math.max(this.pendingImpact, f5 * 1.2F);
                        this.jolt(Math.min(f5 / 6.0F, 0.8F));
                        this.toppleSpeed = -this.toppleSpeed * 0.25F;
                    } else {
                        this.toppleSpeed = 0.0F;
                        this.toppled = true;
                    }
                }
            }

            this.knockedRotation.set(this.impactRotation).slerp(this.lyingRotation, this.toppleProgress);
            this.reboundVelocity -= 30.0F * f;
            this.reboundHeight = this.reboundHeight + this.reboundVelocity * f;
            if (this.reboundHeight <= 0.0F) {
                this.reboundHeight = 0.0F;
                if (this.reboundVelocity < -1.5F) {
                    this.pendingImpact = Math.max(this.pendingImpact, -this.reboundVelocity);
                    this.jolt(Math.min(-this.reboundVelocity / 6.0F, 0.5F));
                    this.reboundVelocity = -this.reboundVelocity * this.reboundRestitution;
                } else {
                    this.reboundVelocity = 0.0F;
                }
            }

            this.bodyPosition.x = MathHelper.clamp(
                this.bodyPosition.x + this.slideVelocity * f,
                this.menuLetters.screenLeft(this.bodyPosition.z) + 1.5F,
                this.menuLetters.screenRight(this.bodyPosition.z) - 1.5F
            );
            this.slideVelocity = this.slideVelocity * (float)Math.exp(-6.0F * f);
            this.bodyPosition.y = this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z)
                + (this.toppled ? 0.0F : hipClearance(this.knockedRotation))
                + this.reboundHeight;
            if (this.toppled && this.reboundHeight == 0.0F) {
                this.lyingSeconds += f;
                if (this.lyingSeconds >= this.lieDuration) {
                    this.getUpSeconds = 0.0F;
                }
            }

            this.restBlend = MainMenuScreen.approach(this.restBlend, this.toppled ? 1.0F : 0.0F, f, 5.0F);
            this.applyLyingPose(this.restBlend);
        }
    }

    private void randomizeLyingPose() {
        Arrays.fill(this.gestureAngles, 0.0F);
        Arrays.fill(this.gestureJoints, true);
        this.gestureJoints[7] = false;
        this.gestureJoints[8] = false;
        switch (this.lyingSide) {
            case BACK:
                this.gestureAngles[0] = -this.randomBetween(0.3F, 2.4F);
                this.gestureAngles[1] = this.randomBetween(0.3F, 2.4F);
                this.gestureAngles[2] = -this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[3] = -this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[9] = this.randomBetween(0.0F, 0.5F);
                this.gestureAngles[10] = this.randomBetween(0.0F, 0.5F);
                this.gestureAngles[4] = -this.randomBetween(0.0F, 0.7F);
                this.gestureAngles[5] = -this.randomBetween(0.0F, 0.4F);
                this.gestureAngles[11] = -this.gestureAngles[4] * this.randomBetween(0.0F, 1.8F);
                this.gestureAngles[12] = -this.gestureAngles[5] * this.randomBetween(0.0F, 1.8F);
                this.gestureAngles[13] = this.randomBetween(0.0F, 0.15F);
                break;
            case BELLY:
                this.gestureAngles[0] = -this.randomBetween(0.2F, 2.8F);
                this.gestureAngles[1] = this.randomBetween(0.2F, 2.8F);
                this.gestureAngles[2] = this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[3] = this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[9] = this.randomBetween(0.0F, 0.15F);
                this.gestureAngles[10] = this.randomBetween(0.0F, 0.15F);
                this.gestureAngles[4] = this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[5] = this.randomBetween(0.0F, 0.3F);
                this.gestureAngles[11] = this.randomBetween(0.0F, 1.4F);
                this.gestureAngles[12] = this.randomBetween(0.0F, 1.4F);
                this.gestureAngles[13] = -this.randomBetween(0.0F, 0.3F);
        }

        this.gestureAngles[6] = this.randomBetween(0.05F, 0.45F);
        this.gestureAngles[14] = this.randomSigned(0.0F, 0.3F);
        this.gestureAngles[15] = this.randomSigned(0.0F, 0.1F);
        this.lyingHeadYaw = this.randomSigned(0.1F, 0.5F);
        this.lyingHeadPitch = this.lyingSide == LyingSide.BACK ? this.randomBetween(0.0F, 0.35F) : -this.randomBetween(0.0F, 0.35F);
    }

    private void applyLyingPose(float f) {
        float f2 = 1.0F - f;
        float value = this.clock * 11.0F;

        for (int i = 0; i < 16; i++) {
            if (this.gestureJoints[i]) {
                this.targetJointAngles[i] = this.gestureAngles[i] * f;
            }
        }

        this.targetJointAngles[0] += -2.2F * f2;
        this.targetJointAngles[1] += 2.2F * f2;
        this.targetJointAngles[9] += (0.6F + MathHelper.sin(value) * 0.5F) * f2;
        this.targetJointAngles[10] += (0.6F - MathHelper.sin(value) * 0.5F) * f2;
        this.targetJointAngles[11] += Math.max(0.0F, MathHelper.sin(value * 0.8F)) * 1.2F * f2;
        this.targetJointAngles[12] += Math.max(0.0F, -MathHelper.sin(value * 0.8F)) * 1.2F * f2;
        this.targetJointAngles[13] += MathHelper.sin(this.clock * 2.2F) * 0.035F * f + 0.3F * f2;
        float f3 = MathHelper.clamp(1.0F - this.lyingSeconds / 0.5F, 0.0F, 1.0F) * f;
        this.targetJointAngles[4] += MathHelper.sin(this.clock * 14.0F) * 0.12F * f3;
        this.targetJointAngles[5] -= MathHelper.sin(this.clock * 14.0F) * 0.12F * f3;
        this.targetJointAngles[11] += Math.max(0.0F, MathHelper.sin(this.clock * 9.0F)) * 0.3F * f3;
        this.targetHeadYaw = this.lyingHeadYaw * f + MathHelper.sin(this.clock * 5.0F) * 0.2F * f2;
        this.targetHeadPitch = this.lyingHeadPitch * f;
    }

    private void standUp(Pose pose, float duration) {
        this.smoothedBodyRotation.set(this.bodyRotation());
        this.rotationBlend = 1.0F;
        this.type = Type.NORMAL;
        this.heading = this.lyingYaw;
        this.headingVelocity = 0.0F;
        this.rollAngle = 0.0F;
        float f2 = this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z);
        this.feet.set(this.bodyPosition.x, f2, this.bodyPosition.z);
        this.hipOffset = this.bodyPosition.y - HIP_HEIGHT - f2;
        this.clearPlan(false);
        if (duration > 0.0F) {
            this.queuePose(pose, duration, 0.0F);
        }

        this.queueWalk(new Vector3f(this.destination.x, this.destination.y, this.feet.z), 5.5F);
        this.queueWalk(this.destination, 5.5F);
        this.startNextMove();
    }

    private void animateMove() {
        if (this.move == null) {
            this.feet.set(this.destination);
            this.flipAngle = 0.0F;
            this.twistAngle = 0.0F;
            this.rollAngle = 0.0F;
            this.idlePose();
        } else {
            Move move = this.move;
            float duration = move.duration();
            float f = Math.min(this.moveElapsed, duration);
            float delta = duration > 0.0F ? f / duration : 1.0F;
            this.targetHeading = move.facing();
            this.flipAngle = 0.0F;
            this.twistAngle = 0.0F;
            this.rollAngle = 0.0F;
            switch (move.kind()) {
                case POSE:
                    this.feet.set(move.from());
                    this.animatePose(move.pose(), f, duration, delta);
                    break;
                case WALK:
                    this.animateWalk(move, f);
                    break;
                case JUMP:
                    float delta2 = move.dive() ? 1.0F - (1.0F - delta) * (1.0F - delta) : delta;
                    this.feet
                        .set(
                            MathHelper.lerp(delta2, move.from().x, move.to().x),
                            MathHelper.lerp(delta, move.from().y, move.to().y) + 4.0F * move.height() * delta * (1.0F - delta),
                            MathHelper.lerp(delta2, move.from().z, move.to().z)
                        );
                    float f2 = MathHelper.sin((float) Math.PI * delta);
                    float f3 = smoothstep(delta);
                    this.flipAngle = move.flip() * (float) (Math.PI * 2) * f3;
                    this.twistAngle = move.twist() * (float) (Math.PI * 2) * f3;
                    this.rollAngle = move.roll() * (float) (Math.PI * 2) * f3;
                    if (move.flip() != 0.0F) {
                        this.targetJointAngles[4] = -1.75F * f2;
                        this.targetJointAngles[5] = -1.7F * f2;
                        this.targetJointAngles[11] = 2.2F * f2;
                        this.targetJointAngles[12] = 2.1F * f2;
                        this.targetJointAngles[2] = -1.2F * f2;
                        this.targetJointAngles[3] = -1.2F * f2;
                        this.targetJointAngles[9] = 1.3F * f2;
                        this.targetJointAngles[10] = 1.3F * f2;
                        this.targetJointAngles[0] = -0.07F - 0.2F * f2;
                        this.targetJointAngles[1] = 0.07F + 0.2F * f2;
                        this.targetJointAngles[13] = 0.55F * f2;
                    } else if (move.roll() != 0.0F) {
                        this.targetJointAngles[0] = -2.75F;
                        this.targetJointAngles[1] = 2.75F;
                        this.targetJointAngles[6] = 0.1F + 0.5F * f2;
                        this.targetJointAngles[14] = -Math.signum(move.roll()) * 0.25F * f2;
                    } else if (move.twist() != 0.0F) {
                        this.targetJointAngles[0] = -0.03F;
                        this.targetJointAngles[1] = 0.03F;
                        this.targetJointAngles[2] = -0.35F * f2;
                        this.targetJointAngles[3] = -0.35F * f2;
                        this.targetJointAngles[9] = 1.7F * f2;
                        this.targetJointAngles[10] = 1.7F * f2;
                        this.targetJointAngles[11] = 0.3F * f2;
                        this.targetJointAngles[12] = 0.3F * f2;
                        this.targetJointAngles[15] = -Math.signum(move.twist()) * 0.35F * MathHelper.sin((float) (Math.PI * 2) * delta);
                    } else {
                        this.targetJointAngles[0] = -0.07F - 2.4F * f2;
                        this.targetJointAngles[1] = -this.targetJointAngles[0];
                        this.targetJointAngles[9] = 0.3F + 0.4F * f2;
                        this.targetJointAngles[10] = 0.3F + 0.4F * f2;
                        this.targetJointAngles[4] = 0.55F * f2 - 0.5F * f2 * f2;
                        this.targetJointAngles[5] = -0.4F * f2 - 0.4F * f2 * f2;
                        this.targetJointAngles[11] = 1.2F * f2;
                        this.targetJointAngles[12] = 0.9F * f2;
                        this.targetJointAngles[13] = -0.15F * f2 + 0.2F * (1.0F - delta) * (1.0F - delta);
                    }
            }
        }
    }

    private void animateWalk(Move data, float f) {
        float f2 = data.from().distance(data.to());
        float f3 = Math.min(data.speed(), f2 / 0.2F);
        float f4 = f3 / 0.2F;
        float duration = data.duration();
        float f5;
        if (f < 0.2F) {
            f5 = 0.5F * f4 * f * f;
        } else if (f > duration - 0.2F) {
            float f6 = duration - f;
            f5 = f2 - 0.5F * f4 * f6 * f6;
        } else {
            f5 = f3 * (f - 0.1F);
        }

        float f7 = f2 > 0.0F ? MathHelper.clamp(f5 / f2, 0.0F, 1.0F) : 1.0F;
        this.feet.set(data.from()).lerp(data.to(), f7);
        this.feet.y = this.surfaceAt(this.feet.x, this.feet.z);
        float f8 = MathHelper.clamp(Math.min(f, duration - f) / 0.2F, 0.0F, 1.0F);
        float delta = MathHelper.clamp((data.speed() - 3.2F) / 2.3F, 0.0F, 1.0F);
        float value = f5 * MathHelper.lerp(delta, 3.3F, 2.8F);
        float f9 = MathHelper.sin(value) * MathHelper.lerp(delta, 0.9F, 1.15F) * f8;
        this.targetJointAngles[4] = f9;
        this.targetJointAngles[5] = -f9;
        this.targetJointAngles[2] = -f9 * MathHelper.lerp(delta, 0.8F, 1.2F);
        this.targetJointAngles[3] = f9 * MathHelper.lerp(delta, 0.8F, 1.2F);
        this.targetJointAngles[0] = -0.07F - 0.12F * delta * f8;
        this.targetJointAngles[1] = -this.targetJointAngles[0];
        this.targetJointAngles[7] = MathHelper.lerp(delta, 0.16F, 0.32F) * f8;
        float f10 = MathHelper.lerp(delta, 1.0F, 1.6F);
        this.targetJointAngles[11] = f8 * (0.15F + Math.max(0.0F, MathHelper.sin(value + 2.0F)) * f10);
        this.targetJointAngles[12] = f8 * (0.15F + Math.max(0.0F, MathHelper.sin(value + 2.0F + (float) Math.PI)) * f10);
        this.targetJointAngles[9] = 0.15F + MathHelper.lerp(delta, 0.45F, 1.5F) * f8;
        this.targetJointAngles[10] = this.targetJointAngles[9];
        this.targetJointAngles[13] = MathHelper.lerp(delta, 0.04F, 0.14F) * f8;
        this.targetJointAngles[15] = MathHelper.sin(value) * MathHelper.lerp(delta, 0.18F, 0.3F) * f8;
        this.targetJointAngles[14] = MathHelper.cos(value) * 0.05F * f8;
        this.targetHipOffset = Math.abs(MathHelper.sin(value)) * MathHelper.lerp(delta, 0.05F, 0.1F) * f8;
        this.targetHeading = (float)MathHelper.atan2(data.to().x - data.from().x, data.to().z - data.from().z);
    }

    private void animatePose(Pose pose, float f, float f2, float f3) {
        float delta = fadeInOut(f, f2, 0.3F);
        switch (pose) {
            case STAND:
            case TURN:
            default:
                break;
            case CROUCH:
                this.crouchPose(1.0F);
                break;
            case LAND:
                float f4 = 1.0F - f3;
                this.crouchPose(f4);
                this.targetJointAngles[0] = -0.07F - 0.6F * f4;
                this.targetJointAngles[1] = -this.targetJointAngles[0];
                break;
            case BALANCE:
                float f5 = MathHelper.sin(this.clock * 8.0F) * 0.22F;
                this.targetJointAngles[0] = -1.4F + f5;
                this.targetJointAngles[1] = 1.4F + f5;
                this.targetJointAngles[9] = 0.25F - f5 * 0.5F;
                this.targetJointAngles[10] = 0.25F + f5 * 0.5F;
                this.targetJointAngles[11] = 0.3F;
                this.targetJointAngles[12] = 0.3F;
                this.targetJointAngles[4] = -0.15F;
                this.targetJointAngles[5] = -0.15F;
                this.targetJointAngles[14] = -f5 * 0.6F;
                this.headingSway = MathHelper.sin(this.clock * 4.0F) * 0.08F;
                this.targetHipOffset = -0.05F;
                break;
            case WAVE:
                float delta2 = fadeInOut(f, f2, 0.35F);
                this.targetJointAngles[0] = MathHelper.lerp(delta2, this.targetJointAngles[0], -2.5F + MathHelper.sin(f * 10.0F) * 0.15F);
                this.targetJointAngles[9] = (0.5F + MathHelper.sin(f * 10.0F + 0.8F) * 0.45F) * delta2;
                this.targetJointAngles[14] = 0.08F * delta2;
                this.targetJointAngles[12] = 0.15F * delta2;
                break;
            case DANCE:
                float value = f * 7.5F;
                this.targetJointAngles[0] = -1.3F - MathHelper.sin(value);
                this.targetJointAngles[1] = 1.3F - MathHelper.sin(value);
                this.targetJointAngles[9] = 1.0F + MathHelper.sin(value) * 0.5F;
                this.targetJointAngles[10] = 1.0F - MathHelper.sin(value) * 0.5F;
                this.targetJointAngles[4] = MathHelper.sin(value) * 0.35F;
                this.targetJointAngles[5] = -this.targetJointAngles[4];
                this.targetJointAngles[11] = Math.abs(MathHelper.sin(value)) * 0.7F;
                this.targetJointAngles[12] = Math.abs(MathHelper.cos(value)) * 0.7F;
                this.targetJointAngles[14] = MathHelper.sin(value * 0.5F) * 0.3F;
                this.targetJointAngles[13] = Math.abs(MathHelper.sin(value)) * 0.12F;
                this.headingSway = MathHelper.sin(value * 0.5F) * 0.35F;
                this.targetHipOffset = Math.abs(MathHelper.sin(value)) * 0.08F - 0.04F;
                break;
            case SIT:
                float f6 = fadeInOut(f, f2, 0.45F);
                float f7 = MathHelper.sin(f * 2.2F) * 0.08F * f6;
                this.targetHipOffset = -0.66F * f6;
                this.targetJointAngles[4] = -1.25F * f6 + f7;
                this.targetJointAngles[5] = -1.15F * f6 - f7;
                this.targetJointAngles[11] = 1.5F * f6;
                this.targetJointAngles[12] = 1.2F * f6 + f7;
                this.targetJointAngles[2] = -0.7F * f6;
                this.targetJointAngles[3] = -0.6F * f6;
                this.targetJointAngles[9] = 0.6F * f6;
                this.targetJointAngles[10] = 0.5F * f6;
                this.targetJointAngles[0] -= 0.1F * f6;
                this.targetJointAngles[1] += 0.1F * f6;
                this.targetJointAngles[7] = -0.08F * f6;
                this.targetJointAngles[13] = (0.25F + MathHelper.sin(f * 1.3F) * 0.05F) * f6;
                this.targetHeadYaw = MathHelper.sin(f * 0.7F) * 0.2F * f6;
                break;
            case STRETCH:
                float delta3 = fadeInOut(f, f2, 0.6F);
                this.targetJointAngles[0] = MathHelper.lerp(delta3, this.targetJointAngles[0], -2.95F);
                this.targetJointAngles[1] = MathHelper.lerp(delta3, this.targetJointAngles[1], 2.95F);
                this.targetJointAngles[9] = 0.0F;
                this.targetJointAngles[10] = 0.0F;
                this.targetJointAngles[13] = -0.35F * delta3;
                this.targetJointAngles[14] = MathHelper.sin(f * 1.6F) * 0.2F * delta3;
                this.targetJointAngles[7] = -0.06F * delta3;
                this.targetHipOffset = 0.03F * delta3;
                this.targetHeadPitch = -0.25F * delta3;
                break;
            case KARATE:
                this.karatePose(f, delta);
                break;
            case CHEER:
                float f8 = MathHelper.sin(f * 14.0F) * 0.25F;
                float f9 = Math.abs(MathHelper.sin(f * 8.0F));
                this.targetJointAngles[0] = MathHelper.lerp(delta, this.targetJointAngles[0], -2.6F + f8);
                this.targetJointAngles[1] = MathHelper.lerp(delta, this.targetJointAngles[1], 2.6F + f8);
                this.targetJointAngles[9] = 0.4F + f8;
                this.targetJointAngles[10] = 0.4F - f8;
                this.targetJointAngles[11] = (1.0F - f9) * 0.6F * delta;
                this.targetJointAngles[12] = (1.0F - f9) * 0.6F * delta;
                this.targetJointAngles[4] = -(1.0F - f9) * 0.3F * delta;
                this.targetJointAngles[5] = -(1.0F - f9) * 0.3F * delta;
                this.targetJointAngles[13] = -0.15F * delta;
                this.targetHipOffset = f9 * 0.14F * delta;
                break;
            case LOOK:
                this.targetHeadYaw = MathHelper.sin(f * 2.2F) * 0.7F * delta;
                this.targetJointAngles[15] = MathHelper.sin(f * 2.2F - 0.4F) * 0.35F * delta;
                this.targetJointAngles[11] = 0.1F;
                break;
            case DIZZY:
                float f10 = 1.0F - f3;
                this.targetHeadYaw = MathHelper.sin(f * 16.0F) * 0.45F * f10;
                this.targetHeadPitch = MathHelper.sin(f * 9.0F) * 0.12F * f10;
                this.headingSway = MathHelper.sin(f * 5.0F) * 0.18F * f10;
                this.targetJointAngles[0] = -0.07F - 0.5F * f10;
                this.targetJointAngles[1] = 0.07F + 0.5F * f10;
                this.targetJointAngles[9] = 0.6F * f10;
                this.targetJointAngles[10] = 0.6F * f10;
                this.targetJointAngles[11] = (0.35F + MathHelper.sin(f * 5.0F) * 0.25F) * f10;
                this.targetJointAngles[12] = (0.35F - MathHelper.sin(f * 5.0F) * 0.25F) * f10;
                this.targetJointAngles[14] = MathHelper.sin(f * 5.0F + 1.0F) * 0.3F * f10;
                this.targetJointAngles[13] = 0.2F * f10;
                this.targetJointAngles[7] = MathHelper.sin(f * 4.0F) * 0.08F * f10;
        }
    }

    private void crouchPose(float f) {
        this.targetHipOffset = -0.13F * f;
        this.targetJointAngles[4] = -0.6F * f;
        this.targetJointAngles[5] = -0.55F * f;
        this.targetJointAngles[11] = 1.2F * f;
        this.targetJointAngles[12] = 1.1F * f;
        this.targetJointAngles[2] = 0.75F * f;
        this.targetJointAngles[3] = 0.75F * f;
        this.targetJointAngles[9] = 0.2F;
        this.targetJointAngles[10] = 0.2F;
        this.targetJointAngles[7] = 0.12F * f;
        this.targetJointAngles[13] = 0.3F * f;
    }

    private void karatePose(float f, float delta) {
        float f2 = 0.45F;
        int i = (int)(f / f2) % 4;
        float f3 = f % f2 / f2;
        float delta2 = smoothstep(Math.min(f3 * 3.5F, 1.0F)) * smoothstep(Math.min((1.0F - f3) * 2.2F, 1.0F)) * delta;
        this.targetJointAngles[2] = -1.0F * delta;
        this.targetJointAngles[3] = -1.0F * delta;
        this.targetJointAngles[0] = MathHelper.lerp(delta, this.targetJointAngles[0], -0.25F);
        this.targetJointAngles[1] = MathHelper.lerp(delta, this.targetJointAngles[1], 0.25F);
        this.targetJointAngles[4] = 0.15F * delta;
        this.targetJointAngles[5] = -0.25F * delta;
        this.targetJointAngles[11] = 0.35F * delta;
        this.targetJointAngles[12] = 0.35F * delta;
        this.targetJointAngles[9] = 1.7F * delta;
        this.targetJointAngles[10] = 1.7F * delta;
        float f4 = MathHelper.sin((float) Math.PI * Math.min(f3 * 2.0F, 1.0F)) * delta;
        switch (i) {
            case 0:
                this.targetJointAngles[2] = MathHelper.lerp(delta2, this.targetJointAngles[2], -1.6F);
                this.targetJointAngles[9] = MathHelper.lerp(delta2, this.targetJointAngles[9], 0.0F);
                this.targetJointAngles[15] = 0.35F * delta2;
                break;
            case 1:
                this.targetJointAngles[3] = MathHelper.lerp(delta2, this.targetJointAngles[3], -1.6F);
                this.targetJointAngles[10] = MathHelper.lerp(delta2, this.targetJointAngles[10], 0.0F);
                this.targetJointAngles[15] = -0.35F * delta2;
                break;
            case 2:
                this.targetJointAngles[4] = MathHelper.lerp(Math.max(delta2, f4), this.targetJointAngles[4], -1.45F);
                this.targetJointAngles[11] = 1.6F * f4 * (1.0F - delta2) + 0.1F;
                this.targetJointAngles[13] = -0.2F * delta2;
                this.targetJointAngles[7] = -0.1F * delta2;
                break;
            default:
                this.targetJointAngles[5] = MathHelper.lerp(Math.max(delta2, f4), this.targetJointAngles[5], -1.45F);
                this.targetJointAngles[12] = 1.6F * f4 * (1.0F - delta2) + 0.1F;
                this.targetJointAngles[13] = -0.2F * delta2;
                this.targetJointAngles[7] = -0.1F * delta2;
        }
    }

    private void idlePose() {
        float f = MathHelper.sin(this.clock * 0.55F);
        this.headingSway = f * 0.06F;
        this.targetJointAngles[4] = Math.max(f, 0.0F) * 0.08F;
        this.targetJointAngles[5] = Math.max(-f, 0.0F) * 0.08F;
        this.targetJointAngles[6] = 0.04F;
        this.targetJointAngles[11] = 0.05F + Math.max(f, 0.0F) * 0.25F;
        this.targetJointAngles[12] = 0.05F + Math.max(-f, 0.0F) * 0.25F;
        this.targetJointAngles[14] = -f * 0.06F;
        this.targetJointAngles[15] = MathHelper.sin(this.clock * 0.37F) * 0.06F;
        this.targetJointAngles[7] = MathHelper.sin(this.clock * 0.9F) * 0.025F;
        this.targetHipOffset = -Math.abs(f) * 0.015F;
        if (this.clock >= this.nextGlanceAt) {
            this.glanceYaw = (this.random.nextFloat() * 2.0F - 1.0F) * 0.7F;
            this.glancePitch = (this.random.nextFloat() - 0.6F) * 0.35F;
            this.glanceUntil = this.clock + 0.6F + this.random.nextFloat() * 0.8F;
            this.nextGlanceAt = this.glanceUntil + 2.5F + this.random.nextFloat() * 4.0F;
        }

        if (this.clock < this.glanceUntil) {
            this.targetHeadYaw = this.glanceYaw;
            this.targetHeadPitch = this.glancePitch;
        }
    }

    private void jolt(float f) {
        this.hipVelocity -= 2.4F * f;
        this.leanPitchVelocity = this.leanPitchVelocity + (this.random.nextFloat() - 0.3F) * 5.0F * f;
        this.leanRollVelocity = this.leanRollVelocity + (this.random.nextFloat() * 2.0F - 1.0F) * 6.0F * f;
        this.headPitchVelocity += 6.0F * f;
        this.jointVelocities[0] -= 7.0F * f;
        this.jointVelocities[1] += 7.0F * f;
        this.jointVelocities[2] += (this.random.nextFloat() * 2.0F - 1.0F) * 5.0F * f;
        this.jointVelocities[3] += (this.random.nextFloat() * 2.0F - 1.0F) * 5.0F * f;
        this.jointVelocities[13] += this.randomBetween(-0.4F, 1.0F) * 12.0F * f;
        this.jointVelocities[14] += this.randomSigned(0.3F, 1.0F) * 9.0F * f;
        this.jointVelocities[15] += this.randomSigned(0.0F, 1.0F) * 6.0F * f;
        this.jointVelocities[11] += this.randomBetween(0.3F, 1.0F) * 10.0F * f;
        this.jointVelocities[12] += this.randomBetween(0.3F, 1.0F) * 10.0F * f;
        this.jointVelocities[9] += this.randomSigned(0.2F, 1.0F) * 8.0F * f;
        this.jointVelocities[10] += this.randomSigned(0.2F, 1.0F) * 8.0F * f;
    }

    private static float springAcceleration(float f, float f2, float f3, float f4) {
        return f3 * f - 2.0F * f4 * (float)Math.sqrt(f3) * f2;
    }

    private void applyInertia(float f) {
        if (!(f <= 0.0F)) {
            if (this.type != Type.NORMAL) {
                this.previousFeet.set(this.feet);
                this.feetVelocity.zero();
                this.feetAcceleration.zero();
            } else {
                Vector3f vector3f = new Vector3f(this.feet).sub(this.previousFeet).div(f);
                this.previousFeet.set(this.feet);
                if (vector3f.lengthSquared() > 400.0F) {
                    vector3f.zero();
                }

                Vector3f vector3f19 = new Vector3f(this.feetVelocity).lerp(vector3f, 1.0F - (float)Math.exp(-18.0F * f));
                this.feetAcceleration.set(vector3f19).sub(this.feetVelocity).div(f);
                float f2 = this.feetAcceleration.length();
                if (f2 > 40.0F) {
                    this.feetAcceleration.mul(40.0F / f2);
                }

                this.feetVelocity.set(vector3f19);
                boolean flag10 = this.move != null && this.move.kind() == Kind.JUMP;
                if (!flag10) {
                    float f3 = this.feetAcceleration.x * MathHelper.sin(this.heading) + this.feetAcceleration.z * MathHelper.cos(this.heading);
                    float f4 = this.feetAcceleration.x * MathHelper.cos(this.heading) - this.feetAcceleration.z * MathHelper.sin(this.heading);
                    this.targetJointAngles[7] += MathHelper.clamp(-f3 * 0.012F, -0.2F, 0.2F);
                    this.targetJointAngles[0] += MathHelper.clamp(f4 * 0.02F, -0.4F, 0.4F);
                    this.targetJointAngles[1] += MathHelper.clamp(f4 * 0.02F, -0.4F, 0.4F);
                    this.leanRollVelocity = this.leanRollVelocity + MathHelper.clamp(f4 * 0.05F, -2.0F, 2.0F) * f * 10.0F;
                    this.leanPitchVelocity = this.leanPitchVelocity - MathHelper.clamp(f3 * 0.04F, -2.0F, 2.0F) * f * 10.0F;
                }
            }
        }
    }

    private void integrateSprings(float f, float f2, float f3, float f4) {
        int i = Math.max(1, (int)Math.ceil(f / SPRING_STEP_SECONDS));
        float f5 = f / i;

        for (int j = 0; j < i; j++) {
            for (int k = 0; k < this.jointAngles.length; k++) {
                this.jointVelocities[k] += springAcceleration(this.targetJointAngles[k] - this.jointAngles[k], this.jointVelocities[k], JOINT_STIFFNESS, 0.42F) * f5;
                this.jointAngles[k] += this.jointVelocities[k] * f5;
            }

            this.hipVelocity = this.hipVelocity + springAcceleration(this.targetHipOffset - this.hipOffset, this.hipVelocity, BOUNCE_STIFFNESS, 0.3F) * f5;
            this.hipOffset = this.hipOffset + this.hipVelocity * f5;
            this.headingVelocity = this.headingVelocity + springAcceleration(wrapRadians(f2 - this.heading), this.headingVelocity, TURN_STIFFNESS, 0.55F) * f5;
            this.heading = this.heading + this.headingVelocity * f5;
            this.headYawVelocity = this.headYawVelocity + springAcceleration(f3 - this.headYaw, this.headYawVelocity, 90.0F, 0.45F) * f5;
            this.headYaw = this.headYaw + this.headYawVelocity * f5;
            this.headPitchVelocity = this.headPitchVelocity + springAcceleration(f4 - this.headPitch, this.headPitchVelocity, 90.0F, 0.45F) * f5;
            this.headPitch = this.headPitch + this.headPitchVelocity * f5;
            this.leanRollVelocity = this.leanRollVelocity + springAcceleration(-this.leanRoll, this.leanRollVelocity, 160.0F, 0.22F) * f5;
            this.leanRoll = this.leanRoll + this.leanRollVelocity * f5;
            this.leanPitchVelocity = this.leanPitchVelocity + springAcceleration(-this.leanPitch, this.leanPitchVelocity, 160.0F, 0.22F) * f5;
            this.leanPitch = this.leanPitch + this.leanPitchVelocity * f5;
        }

        this.limitJoint(13, -0.7F, 1.2F);
        this.limitJoint(14, -0.6F, 0.6F);
        this.limitJoint(15, -0.7F, 0.7F);
        this.limitJoint(11, -0.1F, 2.5F);
        this.limitJoint(12, -0.1F, 2.5F);
        this.limitJoint(9, -0.3F, 2.6F);
        this.limitJoint(10, -0.3F, 2.6F);
        this.limitJoint(4, -2.6F, 1.6F);
        this.limitJoint(5, -2.6F, 1.6F);
        this.limitJoint(6, -0.3F, 1.2F);
        this.limitJoint(8, -0.8F, 1.4F);
        this.leanRoll = MathHelper.clamp(this.leanRoll, -0.25F, 0.25F);
        this.leanPitch = MathHelper.clamp(this.leanPitch, -0.25F, 0.25F);
    }

    private void limitJoint(int i, float min, float max) {
        float value = this.jointAngles[i];
        if (value < min || value > max) {
            this.jointAngles[i] = MathHelper.clamp(value, min, max);
            if ((value - this.jointAngles[i]) * this.jointVelocities[i] > 0.0F) {
                this.jointVelocities[i] = 0.0F;
            }
        }
    }

    private void poseSkeleton(float f) {
        this.applyInertia(f);
        float targetHeadYaw = this.targetHeadYaw;
        float targetHeadPitch = this.targetHeadPitch;
        if (this.headTracking && (this.move == null || !this.move.spinning())) {
            Vector3f vector3f = new Vector3f(this.feet).add(0.0F, 1.6800001F + this.hipOffset, 0.0F);
            Vector3f vector3f19 = new Vector3f(this.lookTarget).sub(vector3f);
            float f4 = wrapRadians((float)MathHelper.atan2(vector3f19.x, vector3f19.z) - this.heading);
            float f5 = (float)(-Math.atan2(vector3f19.y, Math.hypot(vector3f19.x, vector3f19.z)));
            targetHeadYaw += MathHelper.clamp(f4 * 0.3F, -0.35F, 0.35F);
            targetHeadPitch += MathHelper.clamp(f5 * 0.3F, -0.25F, 0.25F);
        }

        this.integrateSprings(f, this.targetHeading + this.headingSway, targetHeadYaw, targetHeadPitch);
        float f6 = this.jointAngles[13];
        float f7 = this.jointAngles[14];
        float f8 = this.jointAngles[15];
        this.partRotations[0].rotationY(this.headYaw).rotateX(this.headPitch);
        this.partRotations[1].set(this.partRotations[0]);
        this.partRotations[7].rotationY(f8 * 0.4F).rotateX(f6 * 0.4F).rotateZ(f7 * 0.4F);
        this.partRotations[2].rotationY(f8 * 0.6F).rotateX(f6 * 0.6F).rotateZ(f7 * 0.6F);
        this.partRotations[3].rotationZ(this.jointAngles[0]).rotateX(this.jointAngles[2]);
        this.partRotations[4].rotationZ(this.jointAngles[1]).rotateX(this.jointAngles[3]);
        this.partRotations[8].rotationX(-this.jointAngles[9]);
        this.partRotations[9].rotationX(-this.jointAngles[10]);
        this.partRotations[5].rotationX(this.jointAngles[4]).rotateZ(-this.jointAngles[6]);
        this.partRotations[6].rotationX(this.jointAngles[5]).rotateZ(this.jointAngles[6] + this.jointAngles[8]);
        this.partRotations[10].rotationX(this.jointAngles[11]);
        this.partRotations[11].rotationX(this.jointAngles[12]);
    }

    private Quaternionf bodyRotation() {
        Quaternionf quaternionf = this.type == Type.KNOCKED
            ? new Quaternionf(this.knockedRotation)
            : new Quaternionf()
                .rotationZ(this.rollAngle)
                .rotateY(this.heading + this.twistAngle)
                .rotateX(this.flipAngle + this.jointAngles[7] + this.leanPitch)
                .rotateZ(this.leanRoll);
        return this.rotationBlend > 0.0F ? quaternionf.slerp(this.smoothedBodyRotation, this.rotationBlend) : quaternionf;
    }

    private static Vector3f[] buildHullPoints() {
        List<Vector3f> vector3fs = new ArrayList<>();

        for (int b = -1; b <= 1; b += 2) {
            for (int b2 = -1; b2 <= 1; b2 += 2) {
                vector3fs.add(new Vector3f(4 * b, VELOCITY_SMOOTHING_RATE, 4 * b2));
                vector3fs.add(new Vector3f(4 * b, 12.0F, 4 * b2));
                vector3fs.add(new Vector3f(4 * b, 0.0F, 2 * b2));
                vector3fs.add(new Vector3f(4 * b, -12.0F, 2 * b2));
                vector3fs.add(new Vector3f(8 * b, 10.0F, 2 * b2));
                vector3fs.add(new Vector3f(8 * b, -2.0F, 2 * b2));
            }
        }

        return vector3fs.toArray(new Vector3f[0]);
    }

    public void upload(MainMenuShaderRenderer mainMenuShaderRenderer, boolean slimSkin) {
        this.slimSkin = slimSkin;
        Vector3f vector3f = new Vector3f(this.feet).add(0.0F, this.hipOffset, 0.0F).add(HIP_OFFSET);
        this.computePartTransforms(vector3f);

        for (int i = 0; i < 12; i++) {
            int i2 = 89 + i * 4;
            this.worldRotations[i].get(this.rotationMatrix);

            for (int j = 0; j < 3; j++) {
                this.rotationMatrix.getColumn(j, this.rotationColumn);
                mainMenuShaderRenderer.set(i2 + j, this.rotationColumn.x, this.rotationColumn.y, this.rotationColumn.z, 0.0F);
            }

            mainMenuShaderRenderer.set(i2 + 3, this.partPositions[i].x, this.partPositions[i].y, this.partPositions[i].z, 0.07F);
        }

        mainMenuShaderRenderer.set(137, 1.0F, slimSkin ? 1.0F : 0.0F, this.hurtFlash, 0.0F);
        mainMenuShaderRenderer.set(138, vector3f.x, vector3f.y, vector3f.z, 2.6F);
    }

    private float groundPenetration() {
        this.computePartTransforms(this.bodyPosition);
        float f = this.surfaceAt(this.bodyPosition.x, this.bodyPosition.z);
        float f2 = 0.0F;
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 12; i++) {
            if (i != 1) {
                float[] floats = PART_BOXES[i];
                float f3 = (i == 3 || i == 4 || i == 8 || i == 9) && this.slimSkin ? 1.5F : floats[0];

                for (int j = 0; j < 8; j++) {
                    vector3f.set((j & 1) == 0 ? -f3 : f3, (j & 2) == 0 ? floats[1] : floats[2], (j & 4) == 0 ? -floats[3] : floats[3]);
                    this.worldRotations[i].transform(vector3f.mul(0.07F)).add(this.partPositions[i]);
                    f2 = Math.max(f2, f - vector3f.y);
                }
            }
        }

        return f2;
    }

    private void computePartTransforms(Vector3f vector3f) {
        Quaternionf bodyRotation = this.bodyRotation();
        float f = this.slimSkin ? 5.5F : 6.0F;
        this.placePart(7, bodyRotation, vector3f, bodyRotation, 0.0F, 0.0F);
        this.placePart(2, this.worldRotations[7], this.partPositions[7], this.worldRotations[7], 0.0F, 6.0F);
        this.placePart(0, this.worldRotations[2], this.partPositions[2], this.worldRotations[2], 0.0F, 6.0F);
        this.placePart(1, this.worldRotations[2], this.partPositions[2], this.worldRotations[2], 0.0F, 6.0F);
        this.placePart(3, this.worldRotations[2], this.partPositions[2], this.worldRotations[2], -f, 4.0F);
        this.placePart(4, this.worldRotations[2], this.partPositions[2], this.worldRotations[2], f, 4.0F);
        this.placePart(8, this.worldRotations[3], this.partPositions[3], this.worldRotations[3], 0.0F, -4.0F);
        this.placePart(9, this.worldRotations[4], this.partPositions[4], this.worldRotations[4], 0.0F, -4.0F);
        this.placePart(5, bodyRotation, vector3f, bodyRotation, -2.0F, 0.0F);
        this.placePart(6, bodyRotation, vector3f, bodyRotation, 2.0F, 0.0F);
        this.placePart(10, this.worldRotations[5], this.partPositions[5], this.worldRotations[5], 0.0F, -6.0F);
        this.placePart(11, this.worldRotations[6], this.partPositions[6], this.worldRotations[6], 0.0F, -6.0F);
    }

    private void placePart(int i, Quaternionf quaternionf, Vector3f vector3f, Quaternionf quaternionf6, float f, float f2) {
        this.worldRotations[i].set(quaternionf).mul(this.partRotations[i]);
        quaternionf6.transform(this.partPositions[i].set(f, f2, 0.0F).mul(0.07F)).add(vector3f);
    }

    private void chooseActivity(Vector3f[] vector3fs) {
        List<Activity> type2s = new ArrayList<>();

        for (Activity type : Activity.values()) {
            if (type != this.activity
                && (type != Activity.HOP || vector3fs.length != 0)
                && (type != Activity.CARTWHEEL || !(this.roomToRight() < 2.2F))
                && (type != Activity.RUN || !(this.roomToRight() < 1.2F) || !(this.roomToLeft() < 0.8F))) {
                type2s.add(type);
                if (type == Activity.HOP) {
                    type2s.add(type);
                }
            }
        }

        this.startActivity(type2s.get(this.random.nextInt(type2s.size())), vector3fs);
    }

    private void startActivity(Activity activity, Vector3f[] vector3fs) {
        this.activity = activity;
        this.clearPlan(activity == Activity.HOP);
        Vector3f vector3f = new Vector3f(this.feet);
        switch (activity) {
            case WAVE:
                this.queuePose(Pose.WAVE, 2.6F, 0.0F);
                break;
            case DANCE:
                this.queuePose(Pose.DANCE, 4.2F, 0.0F);
                break;
            case RUN:
                float f = Math.min(3.5F, this.roomToRight());
                float f2 = Math.min(2.0F, this.roomToLeft());
                this.queueWalk(
                    f >= 1.2F ? new Vector3f(this.destination).add(f, 0.0F, 0.0F) : new Vector3f(this.destination).sub(f2, 0.0F, 0.0F),
                    3.2F
                );
                this.queuePose(Pose.LOOK, 1.4F, 0.0F);
                break;
            case HOP:
                this.hopAcrossLetters(vector3fs);
                break;
            case BACKFLIP:
            case FRONTFLIP:
                float facing = this.random.nextInt(3) == 0
                    ? 0.0F
                    : (this.random.nextBoolean() ? (float) (Math.PI / 2) : (float) (-Math.PI / 2));
                if (facing != 0.0F) {
                    this.queuePose(Pose.TURN, 0.35F, facing);
                }

                this.queuePose(Pose.CROUCH, 0.18F, facing);
                this.queueJump(vector3f, 0.85F, 1.55F, activity == Activity.BACKFLIP ? -1.0F : 1.0F, 0.0F, 0.0F, facing, false);
                this.queuePose(Pose.LAND, 0.3F, facing);
                break;
            case TWIST:
                this.queuePose(Pose.CROUCH, 0.18F, 0.0F);
                this.queueJump(vector3f, 0.7F, 1.2F, 0.0F, this.random.nextBoolean() ? 1.0F : -1.0F, 0.0F, 0.0F, false);
                this.queuePose(Pose.LAND, 0.28F, 0.0F);
                break;
            case CARTWHEEL:
                this.queuePose(Pose.CROUCH, 0.15F, 0.0F);
                this.queueJump(new Vector3f(this.destination).add(1.9F, 0.0F, 0.0F), 0.9F, 0.6F, 0.0F, 0.0F, -1.0F, 0.0F, false);
                this.queuePose(Pose.LAND, 0.25F, 0.0F);
                this.queueJump(new Vector3f(this.destination), 0.9F, 0.6F, 0.0F, 0.0F, 1.0F, 0.0F, false);
                this.queuePose(Pose.LAND, 0.3F, 0.0F);
                break;
            case SIT:
                this.queuePose(Pose.SIT, 5.0F + this.random.nextFloat() * 3.0F, 0.0F);
                break;
            case STRETCH:
                this.queuePose(Pose.STRETCH, 2.8F, 0.0F);
                break;
            case KARATE:
                this.queuePose(Pose.KARATE, 3.6F, 0.0F);
        }

        this.queueWalk(this.destination, 3.2F);
        this.startNextMove();
    }

    private void hopAcrossLetters(Vector3f[] vector3fs) {
        int i = vector3fs.length - 1;
        int i2 = 1 + this.random.nextInt(Math.min(vector3fs.length, 6));
        this.queuePose(Pose.CROUCH, 0.18F, 0.0F);
        this.queueJump(vector3fs[i], 0.62F, jumpHeight(this.planPosition, vector3fs[i]), 0.0F, 0.0F, 0.0F, 0.0F, false);
        this.queuePose(Pose.LAND, 0.2F, 0.0F);

        for (int j = 1; j < i2; j++) {
            this.queueJump(vector3fs[i - j], 0.45F, 0.6F, 0.0F, 0.0F, 0.0F, 0.0F, false);
            this.queuePose(Pose.BALANCE, 0.22F + this.random.nextFloat() * 0.2F, 0.0F);
        }

        Vector3f vector3f = new Vector3f(this.planPosition);
        switch (this.random.nextInt(4)) {
            case 0:
                this.queuePose(Pose.CROUCH, 0.15F, 0.0F);
                this.queueJump(vector3f, 0.8F, 1.35F, -1.0F, 0.0F, 0.0F, 0.0F, false);
                this.queuePose(Pose.LAND, 0.28F, 0.0F);
                break;
            case 1:
                this.queuePose(Pose.CROUCH, 0.15F, 0.0F);
                this.queueJump(vector3f, 0.65F, 1.0F, 0.0F, this.random.nextBoolean() ? 1.0F : -1.0F, 0.0F, 0.0F, false);
                this.queuePose(Pose.LAND, 0.25F, 0.0F);
                break;
            case 2:
                this.queuePose(Pose.CHEER, 1.4F, 0.0F);
                break;
            default:
                this.queuePose(Pose.BALANCE, 0.5F, 0.0F);
        }

        for (int k = i2 - 2; k >= 0; k--) {
            this.queueJump(vector3fs[i - k], 0.45F, 0.6F, 0.0F, 0.0F, 0.0F, 0.0F, false);
            this.queuePose(Pose.BALANCE, 0.18F + this.random.nextFloat() * 0.15F, 0.0F);
        }

        this.queuePose(Pose.CROUCH, 0.12F, 0.0F);
        if (this.random.nextInt(3) == 0) {
            this.queueJump(this.destination, 0.8F, 1.3F, -1.0F, 0.0F, 0.0F, 0.0F, false);
        } else {
            this.queueJump(this.destination, 0.58F, 0.8F, 0.0F, 0.0F, 0.0F, 0.0F, false);
        }

        this.queuePose(Pose.LAND, 0.3F, 0.0F);
    }

    private void returnHome() {
        boolean flag10 = this.feet.y > this.destination.y + 0.25F || this.move != null && this.move.kind() == Kind.JUMP;
        this.clearPlan(false);
        if (flag10) {
            this.queueJump(new Vector3f(this.feet.x, this.destination.y, this.frontZ), 0.55F, 0.35F, 0.0F, 0.0F, 0.0F, 0.0F, true);
            this.queuePose(Pose.LAND, 0.3F, 0.0F);
            this.queueWalk(new Vector3f(this.destination.x, this.destination.y, this.frontZ), 5.5F);
        }

        this.queueWalk(this.destination, 5.5F);
        this.startNextMove();
    }

    private void becomeIdle() {
        this.onLetters = false;
        this.idleSeconds = 0.0F;
        this.idleDelay = 3.5F + this.random.nextFloat() * 4.0F;
        this.moveElapsed = 0.0F;
    }

    private void clearPlan(boolean onLetters) {
        this.moveQueue.clear();
        this.move = null;
        this.moveElapsed = 0.0F;
        this.onLetters = onLetters;
        this.planPosition.set(this.feet);
    }

    private void startNextMove() {
        this.move = this.moveQueue.poll();
        this.moveElapsed = 0.0F;
        if (this.move == null) {
            this.becomeIdle();
        }
    }

    private void queuePose(Pose pose, float duration, float facing) {
        this.moveQueue
            .add(
                new Move(
                    Kind.POSE,
                    pose,
                    new Vector3f(this.planPosition),
                    new Vector3f(this.planPosition),
                    duration,
                    0.0F,
                    0.0F,
                    0.0F,
                    0.0F,
                    0.0F,
                    facing,
                    false
                )
            );
    }

    private void queueWalk(Vector3f vector3f, float speed) {
        float f = this.planPosition.distance(vector3f);
        if (!(f < 0.05F)) {
            float f2 = Math.min(speed, f / 0.2F);
            this.moveQueue
                .add(
                    new Move(
                        Kind.WALK,
                        Pose.STAND,
                        new Vector3f(this.planPosition),
                        new Vector3f(vector3f),
                        f / f2 + 0.2F,
                        0.0F,
                        speed,
                        0.0F,
                        0.0F,
                        0.0F,
                        0.0F,
                        false
                    )
                );
            this.planPosition.set(vector3f);
        }
    }

    private void queueJump(Vector3f vector3f, float duration, float height, float flip, float twist, float roll, float facing, boolean dive) {
        this.moveQueue
            .add(
                new Move(
                    Kind.JUMP,
                    Pose.STAND,
                    new Vector3f(this.planPosition),
                    new Vector3f(vector3f),
                    duration,
                    height,
                    0.0F,
                    flip,
                    twist,
                    roll,
                    facing,
                    dive
                )
            );
        this.planPosition.set(vector3f);
    }

    private static float jumpHeight(Vector3f vector3f, Vector3f vector3f19) {
        return 0.5F + Math.max(vector3f19.y - vector3f.y, 0.0F) * 0.5F;
    }

    private float roomToRight() {
        return this.maxX - this.destination.x;
    }

    private float roomToLeft() {
        return this.destination.x - this.minX;
    }

    private static float fadeInOut(float f, float f2, float f3) {
        return smoothstep(Math.min(f / f3, 1.0F)) * smoothstep(Math.min((f2 - f) / f3, 1.0F));
    }

    private static float wrapRadians(float f) {
        return MathHelper.wrapDegrees((float)Math.toDegrees(f)) * (float) (Math.PI / 180.0);
    }

    private static float approachAngle(float f, float f2, float f3, float f4) {
        return f + wrapRadians(f2 - f) * (1.0F - (float)Math.exp(-f4 * f3));
    }

    private static float smoothstep(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }

    @Environment(EnvType.CLIENT)
    private record Move(
        Kind kind,
        Pose pose,
        Vector3f from,
        Vector3f to,
        float duration,
        float height,
        float speed,
        float flip,
        float twist,
        float roll,
        float facing,
        boolean dive
    ) {
        boolean spinning() {
            return this.kind == Kind.JUMP && (this.flip != 0.0F || this.twist != 0.0F || this.roll != 0.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Kind {
        POSE,
        WALK,
        JUMP;
    }

    @Environment(EnvType.CLIENT)
    private static enum Pose {
        STAND,
        TURN,
        CROUCH,
        LAND,
        BALANCE,
        WAVE,
        DANCE,
        SIT,
        STRETCH,
        KARATE,
        CHEER,
        LOOK,
        DIZZY;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        NORMAL,
        HELD,
        FALL,
        KNOCKED;
    }

    @Environment(EnvType.CLIENT)
    private static enum Activity {
        WAVE,
        DANCE,
        RUN,
        HOP,
        BACKFLIP,
        FRONTFLIP,
        TWIST,
        CARTWHEEL,
        SIT,
        STRETCH,
        KARATE;
    }

    @Environment(EnvType.CLIENT)
    private static enum LyingSide {
        BACK,
        BELLY;
    }
}
