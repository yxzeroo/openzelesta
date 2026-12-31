package zelesta.topka.features.module.impl.render.piesek;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.AnimatedPet;
import zelesta.topka.features.module.impl.render.pet.PetBrain;
import zelesta.topka.features.module.impl.render.pet.PetChannels;

@Environment(EnvType.CLIENT)
public class PiesekBrain extends PetBrain {
    private static final long PET_TONGUE_MS = 3000L;
    private static final float CALM_WAG_SPEED = 0.06F;
    private static final float CALM_WAG_AMPLITUDE = 0.05F;
    private static final float HAPPY_WAG_SPEED = 0.36F;
    private static final float HAPPY_WAG_AMPLITUDE = 0.42F;
    private static final LatchShape latchShape = new LatchShape(12.3F, 16.5F, 24.8F, 0.52F, 0.9F, 0.62F);
    private static final PiesekState[] IDLE_STATES = new PiesekState[]{
        PiesekState.FLEE,
        PiesekState.LAY,
        PiesekState.DIG,
        PiesekState.BARK,
        PiesekState.BOW,
        PiesekState.SHAKE,
        PiesekState.SNIFF,
        PiesekState.SIT_HIDE
    };
    private final PetChannels petChannels = this.channel(false);
    private final PetChannels sit = this.channel(false);
    private final PetChannels belly = this.channel(false);
    private final PetChannels bow = this.channel(false);
    private final PetChannels shake = this.channel(false);
    private final PetChannels mouthOpen = this.channel(false);
    private final PetChannels earLoose = this.channel(false);
    private final PetChannels wagPhase = this.channel(false);
    private final PetChannels wagAmplitude = this.channel(false);
    private final PetChannels barkKick = this.channel(false);
    private final PetChannels tongue = this.channel(false);
    private Vec3d wanderTarget = null;
    private Vec3d hidingSpot = null;
    private Vec3d sniffAt = null;
    private float layTarget;
    private float sitTarget;
    private float bellyTarget;
    private float bowTarget;
    private float shakeTarget;
    private float earLooseTarget;
    private float wagSpeed = 0.12F;
    private float wagAmplitudeTarget = 0.28F;
    private long nextHopAt;
    private long nextHappyWagAt;
    private long happyWagEndsAt;
    private long tongueOutUntil;
    private long stateEndsAt;
    private long nextBarkAt;
    private long sniffStartedAt;
    private long sniffDuration;
    private int barksLeft;
    private int idleBarksLeft;
    private long nextIdleBarkAt;
    private boolean carrying;
    private PiesekState piesekState = PiesekState.FOLLOW;
    private LivingEntity aggroAt;
    private PiesekBone piesekBone;
    private boolean tailTapPending;
    private boolean barkPulsePending;
    private boolean poofPending;

    @Override
    public void reset() {
        super.reset();
        this.resetState();
        this.idleBarksLeft = 2;
        this.nextIdleBarkAt = System.currentTimeMillis() + 8000L;
    }

    @Override
    protected void onTeleport() {
        this.resetState();
    }

    @Override
    protected void onEngage() {
        this.resetState();
    }

    @Override
    protected LatchShape latchShape() {
        return latchShape;
    }

    private void resetState() {
        this.piesekState = PiesekState.FOLLOW;
        this.aggroAt = null;
        this.piesekBone = null;
        this.carrying = false;
        this.clearPoseTargets();
    }

    public void requestFetch(PiesekBone piesekBone) {
        this.piesekBone = piesekBone;
        this.carrying = false;
        this.enterState(PiesekState.FETCH_GO, 0L);
    }

    public boolean onPetted() {
        AnimatedPet animatedPet = AnimatedPet.get();
        if (this.isEngaged()) {
            return false;
        } else if (this.piesekState == PiesekState.BELLY) {
            this.stateEndsAt = System.currentTimeMillis() + 6000L;
            return true;
        } else if (this.piesekState != PiesekState.FOLLOW && this.piesekState != PiesekState.LAY) {
            return false;
        } else {
            this.aggroAt = null;
            if (this.random.nextInt(100) < animatedPet.bellyChance.getValue().intValue()) {
                this.wagSpeed = 0.55F;
                this.wagAmplitudeTarget = 0.5F;
                this.enterState(PiesekState.BELLY, 6000L);
                return true;
            } else {
                this.mouthOpen.set(0.7F);
                this.barkPulsePending = true;
                this.tongueOutUntil = System.currentTimeMillis() + 3000L;
                this.wagSpeed = 0.45F;
                this.wagAmplitudeTarget = 0.45F;
                this.piesekState = PiesekState.FOLLOW;
                this.nextRollAt = System.currentTimeMillis() + 2500L;
                return false;
            }
        }
    }

    public boolean isBeingPetted() {
        return this.piesekState == PiesekState.BELLY;
    }

    public void aggroAt(LivingEntity aggroAt) {
        this.aggroAt = aggroAt;
        this.barksLeft = 6 + this.random.nextInt(4);
        this.nextBarkAt = System.currentTimeMillis();
        this.enterState(PiesekState.BARK_ANGRY, 6000L);
    }

    public void forceState(PiesekState piesekState) {
        this.aggroAt = null;
        this.piesekBone = null;
        this.carrying = false;
        if (this.pos != null && mc.player != null) {
            this.startBehavior(piesekState, mc.player.getEntityPos());
        }
    }

    public void sniffAt(Vec3d sniffAt) {
        this.sniffAt = sniffAt;
        this.sniffStartedAt = 0L;
        this.enterState(PiesekState.SNIFF, 8000L);
    }

    public void openMouth(float f) {
        this.mouthOpen.set(Math.max(this.mouthOpen.get(), f));
    }

    public boolean consumeTap() {
        boolean tailTapPending = this.tailTapPending;
        this.tailTapPending = false;
        return tailTapPending;
    }

    public boolean consumeBarkPulse() {
        boolean barkPulsePending = this.barkPulsePending;
        this.barkPulsePending = false;
        return barkPulsePending;
    }

    public boolean consumePoof() {
        boolean poofPending = this.poofPending;
        this.poofPending = false;
        return poofPending;
    }

    public PiesekState getState() {
        return this.piesekState;
    }

    public boolean isCarrying() {
        return this.carrying;
    }

    public PiesekBone getBone() {
        return this.piesekBone;
    }

    public float getLay(float delta) {
        return this.petChannels.get(delta);
    }

    public float getSit(float delta) {
        return this.sit.get(delta);
    }

    public float getBelly(float delta) {
        return this.belly.get(delta);
    }

    public float getBow(float delta) {
        return this.bow.get(delta);
    }

    public float getShake(float delta) {
        return this.shake.get(delta);
    }

    public float getMouthOpen(float delta) {
        return this.mouthOpen.get(delta);
    }

    public float getEarLoose(float delta) {
        return this.earLoose.get(delta);
    }

    public float getWagPhase(float delta) {
        return this.wagPhase.get(delta);
    }

    public float getWagAmp(float delta) {
        return this.wagAmplitude.get(delta);
    }

    public float getBarkKick(float delta) {
        return this.barkKick.get(delta);
    }

    public float getTongue(float delta) {
        return this.tongue.get(delta);
    }

    public Vec3d mouthWorldPos() {
        float radians = (float)Math.toRadians(this.bodyYaw.get());
        Vec3d pos = this.getPos();
        return new Vec3d(pos.x - Math.sin(radians) * 0.55, pos.y + 0.42, pos.z + Math.cos(radians) * 0.55);
    }

    @Override
    protected float headYawLimit() {
        return this.petChannels.get() > 0.5F ? 90.0F : 70.0F;
    }

    @Override
    protected double fixedHeight() {
        return this.piesekState == PiesekState.SIT_HIDE && this.hidingSpot != null && this.pos.distanceTo(this.hidingSpot) < 1.2
            ? this.hidingSpot.y
            : Double.NaN;
    }

    @Override
    protected void behave(AnimatedPet animatedPet, Vec3d vec, long sniffStartedAt) {
        if (this.aggroAt != null && (!this.aggroAt.isAlive() || this.aggroAt.isRemoved())) {
            this.aggroAt = null;
            if (this.piesekState == PiesekState.BARK_ANGRY) {
                this.enterState(PiesekState.FOLLOW, 0L);
            }
        }

        if (this.updateAttack(animatedPet, vec, sniffStartedAt)) {
            this.poseForAttack();
        } else {
            switch (this.piesekState) {
                case FOLLOW:
                    this.tickFollow(animatedPet, vec, sniffStartedAt);
                    break;
                case FLEE:
                    this.tickFlee(animatedPet, sniffStartedAt);
                    break;
                case LAY:
                    this.tickLieDown(sniffStartedAt);
                    break;
                case SIT_HIDE:
                    this.tickHide(animatedPet, vec, sniffStartedAt);
                    break;
                case DIG:
                    this.tickDig(sniffStartedAt);
                    break;
                case BARK:
                    this.tickBark(vec, sniffStartedAt);
                    break;
                case BARK_ANGRY:
                    this.tickAngryBark(sniffStartedAt);
                    break;
                case SNIFF:
                    this.tickSniff(animatedPet, sniffStartedAt);
                    break;
                case FETCH_GO:
                    this.tickFetch(animatedPet, sniffStartedAt);
                    break;
                case FETCH_RETURN:
                    this.tickReturnBone(animatedPet, vec, sniffStartedAt);
                    break;
                case BELLY:
                    this.tickBellyRub(sniffStartedAt);
                    break;
                case BOW:
                    this.tickPlayBow(sniffStartedAt);
                    break;
                case SHAKE:
                    this.tickShake(sniffStartedAt);
            }
        }

        this.petChannels.approach(this.layTarget, 0.14F);
        this.sit.approach(this.sitTarget, 0.14F);
        this.belly.approach(this.bellyTarget, 0.12F);
        this.bow.approach(this.bowTarget, 0.14F);
        this.shake.approach(this.shakeTarget, 0.3F);
        this.earLoose.approach(this.earLooseTarget, 0.12F);
        this.wagAmplitude.approach(this.wagAmplitudeTarget, 0.15F);
        this.tongue.approach(this.isTongueOut(sniffStartedAt) ? 1.0F : 0.0F, 0.18F);
        this.mouthOpen.set(this.mouthOpen.get() * 0.78F);
        this.barkKick.set(this.barkKick.get() * 0.72F);
        if (this.isEngaged()) {
            this.mouthOpen.set(Math.max(this.mouthOpen.get(), this.getAttackPhase() == AttackPhase.LATCH ? 0.45F : 0.95F));
        }

        if (this.barkPulsePending) {
            this.barkKick.set(1.0F);
        }

        this.wagPhase.set(this.wagPhase.get() + this.wagSpeed);
        if (this.wagAmplitude.get() > 0.22F && Math.sin(this.wagPhase.get() - this.wagSpeed) * Math.sin(this.wagPhase.get()) < 0.0) {
            this.tailTapPending = true;
        }
    }

    private boolean isTongueOut(long l) {
        if (l >= this.tongueOutUntil) {
            switch (this.piesekState) {
                case FLEE:
                case FETCH_GO:
                case FETCH_RETURN:
                case BELLY:
                case BOW:
                    break;
                case LAY:
                case SIT_HIDE:
                case DIG:
                case BARK:
                case BARK_ANGRY:
                case SNIFF:
                default:
                    return false;
            }
        }

        return true;
    }

    private void updateIdleWag(long l) {
        if (l >= this.nextHappyWagAt) {
            this.happyWagEndsAt = l + 1500L + this.random.nextLong(2000L);
            this.nextHappyWagAt = this.happyWagEndsAt + 4000L + this.random.nextLong(8000L);
        }

        boolean flag4 = l < this.happyWagEndsAt;
        this.wagSpeed = flag4 ? HAPPY_WAG_SPEED : CALM_WAG_SPEED;
        this.wagAmplitudeTarget = flag4 ? 0.42F : 0.05F;
    }

    private void clearPoseTargets() {
        this.layTarget = 0.0F;
        this.sitTarget = 0.0F;
        this.bellyTarget = 0.0F;
        this.bowTarget = 0.0F;
        this.shakeTarget = 0.0F;
        this.earLooseTarget = 0.0F;
    }

    private void tickFollow(AnimatedPet animatedPet, Vec3d vec, long l) {
        this.clearPoseTargets();
        this.updateIdleWag(l);
        if (this.idleRollDue(animatedPet, l)) {
            this.startRandomBehavior(animatedPet, vec);
            if (this.piesekState != PiesekState.FOLLOW) {
                return;
            }
        }

        this.maybeBark(animatedPet, l);
        if (l >= this.nextHopAt) {
            this.nextHopAt = l + 1000L;
            if (animatedPet.jumping.getValue()
                && this.grounded()
                && this.pos.distanceTo(vec) < 5.0
                && this.random.nextInt(100) < animatedPet.jumpChance.getValue().intValue()) {
                this.startJump();
            }
        }

        this.steer(this.followVelocity(animatedPet, vec), 0.16);
        this.faceMotionOrPlayer();
    }

    private void maybeBark(AnimatedPet animatedPet, long l) {
        if (animatedPet.bark.getValue() && l >= this.nextIdleBarkAt) {
            this.mouthOpen.set(1.0F);
            this.barkPulsePending = true;
            if (--this.idleBarksLeft > 0) {
                this.nextIdleBarkAt = l + 420L;
            } else {
                this.idleBarksLeft = 1 + this.random.nextInt(3);
                this.nextIdleBarkAt = l + 14000L + this.random.nextLong(20000L);
            }
        }
    }

    private void tickFlee(AnimatedPet animatedPet, long l) {
        this.wagSpeed = 0.05F;
        this.wagAmplitudeTarget = 0.12F;
        this.clearPoseTargets();
        if (this.wanderTarget != null && !(this.pos.distanceTo(this.wanderTarget) < 0.7) && l < this.stateEndsAt) {
            this.steer(this.heading(this.wanderTarget, this.moveSpeed(animatedPet, 8.0) * 1.65), 0.22);
            this.faceMotion();
        } else {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.nextRollAt = l + 3000L + this.random.nextLong(4000L);
        }
    }

    private void tickLieDown(long l) {
        this.clearPoseTargets();
        this.layTarget = 1.0F;
        this.earLooseTarget = 0.6F;
        this.wagSpeed = 0.05F;
        this.wagAmplitudeTarget = 0.18F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(25.0F, 0.1F);
        if (l >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void tickHide(AnimatedPet animatedPet, Vec3d vec, long l) {
        this.wagSpeed = 0.03F;
        this.wagAmplitudeTarget = 0.1F;
        this.earLooseTarget = 1.0F;
        this.layTarget = 0.0F;
        if (this.hidingSpot == null) {
            this.enterState(PiesekState.FOLLOW, 0L);
        } else {
            double distanceTo = this.pos.distanceTo(this.hidingSpot);
            if (distanceTo > 0.35) {
                this.sitTarget = 0.0F;
                this.steer(this.heading(this.hidingSpot, this.moveSpeed(animatedPet, distanceTo) * 1.2), 0.2, true);
                this.faceMotion();
            } else {
                this.sitTarget = 1.0F;
                this.steer(Vec3d.ZERO, 0.35, true);
                this.faceTowards(vec);
                if (l >= this.stateEndsAt) {
                    this.poofPending = true;
                    this.sitTarget = 0.0F;
                    this.wanderTarget = this.openSpotNear(vec, 3.0 + this.random.nextDouble() * 2.0);
                    this.piesekState = PiesekState.FLEE;
                    this.stateEndsAt = l + 2600L;
                    this.nextRollAt = l + 6000L + this.random.nextLong(6000L);
                }
            }
        }
    }

    private void tickDig(long l) {
        this.clearPoseTargets();
        this.bowTarget = 0.45F;
        this.earLooseTarget = 0.3F;
        this.wagSpeed = 0.2F;
        this.wagAmplitudeTarget = 0.24F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(52.0F, 0.2F);
        if (l >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void tickBark(Vec3d vec, long l) {
        this.steer(Vec3d.ZERO, 0.3);
        this.clearPoseTargets();
        this.wagSpeed = 0.24F;
        this.wagAmplitudeTarget = 0.34F;
        this.faceTowards(vec);
        if (l >= this.nextBarkAt) {
            this.nextBarkAt = l + 460L + this.random.nextLong(160L);
            this.mouthOpen.set(1.0F);
            this.barkPulsePending = true;
            this.barksLeft--;
        }

        if (this.barksLeft <= 0 || l >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void tickAngryBark(long l) {
        if (this.aggroAt == null) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.nextRollAt = l + 3000L;
        } else {
            this.steer(Vec3d.ZERO, 0.3);
            this.clearPoseTargets();
            this.wagSpeed = 0.5F;
            this.wagAmplitudeTarget = 0.14F;
            this.faceTowards(this.aggroAt.getEntityPos());
            if (l >= this.nextBarkAt) {
                this.nextBarkAt = l + 240L + this.random.nextLong(120L);
                this.mouthOpen.set(1.0F);
                this.barkPulsePending = true;
                this.barksLeft--;
            }

            if (this.barksLeft <= 0 || l >= this.stateEndsAt || this.pos.distanceTo(this.aggroAt.getEntityPos()) > 9.0) {
                this.aggroAt = null;
                this.enterState(PiesekState.FOLLOW, 0L);
                this.nextRollAt = l + 3000L;
            }
        }
    }

    private void tickSniff(AnimatedPet animatedPet, long sniffStartedAt) {
        this.layTarget = 0.0F;
        this.sitTarget = 0.0F;
        if (this.sniffAt == null) {
            this.sniffAt = this.pos.add(0.3, 0.0, 0.0);
        }

        if (sniffStartedAt >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(sniffStartedAt);
        } else {
            double distanceTo = this.pos.distanceTo(this.sniffAt);
            if (distanceTo > 0.75) {
                this.sniffStartedAt = 0L;
                this.earLooseTarget = 0.4F;
                this.wagSpeed = 0.25F;
                this.wagAmplitudeTarget = 0.3F;
                this.steer(this.heading(this.sniffAt, this.moveSpeed(animatedPet, distanceTo) * 1.1), 0.2);
                this.faceMotion();
            } else {
                if (this.sniffStartedAt == 0L) {
                    this.sniffStartedAt = sniffStartedAt;
                    this.sniffDuration = 1000L + this.random.nextLong(2000L);
                }

                this.steer(Vec3d.ZERO, 0.3);
                this.earLooseTarget = 1.0F;
                this.wagSpeed = 0.035F;
                this.wagAmplitudeTarget = 0.2F;
                this.faceTowards(this.sniffAt);
                this.holdHead(58.0F, 0.2F);
                if (sniffStartedAt - this.sniffStartedAt >= this.sniffDuration) {
                    this.enterState(PiesekState.FOLLOW, 0L);
                    this.settle(sniffStartedAt);
                }
            }
        }
    }

    private void poseForAttack() {
        this.clearPoseTargets();
        this.earLooseTarget = 0.5F;
        this.wagSpeed = 0.5F;
        this.wagAmplitudeTarget = 0.3F;
        this.tongueOutUntil = 0L;
    }

    private void tickFetch(AnimatedPet animatedPet, long l) {
        if (this.piesekBone != null && !this.piesekBone.isDone()) {
            this.wagSpeed = 0.35F;
            this.wagAmplitudeTarget = 0.42F;
            this.layTarget = 0.0F;
            this.sitTarget = 0.0F;
            if (this.piesekBone.isFlying()) {
                this.steer(Vec3d.ZERO, 0.25);
                this.faceTowards(this.piesekBone.getPos());
            } else {
                Vec3d pos = this.piesekBone.getPos();
                double distanceTo = this.pos.distanceTo(pos);
                if (this.piesekBone.canBeFetched() && distanceTo < 0.6) {
                    this.piesekBone.hold(this.mouthWorldPos());
                    this.carrying = true;
                    this.piesekState = PiesekState.FETCH_RETURN;
                    this.stateEndsAt = l + 12000L;
                } else {
                    this.steer(this.heading(pos, this.moveSpeed(animatedPet, distanceTo) * 1.45), 0.22);
                    this.faceMotion();
                }
            }
        } else {
            this.piesekBone = null;
            this.carrying = false;
            this.enterState(PiesekState.FOLLOW, 0L);
            this.nextRollAt = l + 2500L;
        }
    }

    private void tickReturnBone(AnimatedPet animatedPet, Vec3d vec, long l) {
        if (this.piesekBone != null && !this.piesekBone.isDone()) {
            this.wagSpeed = 0.4F;
            this.wagAmplitudeTarget = 0.45F;
            if (this.carrying) {
                this.piesekBone.hold(this.mouthWorldPos());
            }

            double distanceTo = this.pos.distanceTo(vec);
            if (distanceTo < 1.15) {
                this.piesekBone.deliver(mc.player.getEyePos());
                this.piesekBone = null;
                this.carrying = false;
                this.mouthOpen.set(0.8F);
                this.barkPulsePending = true;
                this.enterState(PiesekState.FOLLOW, 0L);
                this.nextRollAt = l + 3000L;
            } else {
                this.steer(this.heading(vec, this.moveSpeed(animatedPet, distanceTo) * 1.35), 0.2);
                this.faceMotion();
                if (l >= this.stateEndsAt) {
                    this.piesekBone = null;
                    this.carrying = false;
                    this.enterState(PiesekState.FOLLOW, 0L);
                }
            }
        } else {
            this.piesekBone = null;
            this.carrying = false;
            this.enterState(PiesekState.FOLLOW, 0L);
            this.nextRollAt = l + 2500L;
        }
    }

    private void tickBellyRub(long l) {
        this.clearPoseTargets();
        this.layTarget = 1.0F;
        this.bellyTarget = 1.0F;
        this.earLooseTarget = 1.0F;
        this.wagSpeed = 0.5F;
        this.wagAmplitudeTarget = 0.48F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(10.0F, 0.15F);
        if (l >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void tickPlayBow(long l) {
        this.clearPoseTargets();
        this.bowTarget = 1.0F;
        this.wagSpeed = 0.5F;
        this.wagAmplitudeTarget = 0.5F;
        this.steer(Vec3d.ZERO, 0.3);
        this.faceMotionOrPlayer();
        if (l >= this.stateEndsAt) {
            this.barkPulsePending = true;
            this.mouthOpen.set(1.0F);
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void tickShake(long l) {
        this.clearPoseTargets();
        this.shakeTarget = 1.0F;
        this.earLooseTarget = 0.8F;
        this.wagSpeed = 0.3F;
        this.wagAmplitudeTarget = 0.3F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(8.0F, 0.2F);
        if (l >= this.stateEndsAt) {
            this.enterState(PiesekState.FOLLOW, 0L);
            this.settle(l);
        }
    }

    private void startRandomBehavior(AnimatedPet animatedPet, Vec3d vec) {
        int i = 0;

        for (PiesekState piesekState : IDLE_STATES) {
            i += weightOf(animatedPet, piesekState);
        }

        if (i > 0) {
            int i2 = this.random.nextInt(i);

            for (PiesekState piesekState3 : IDLE_STATES) {
                i2 -= weightOf(animatedPet, piesekState3);
                if (i2 < 0) {
                    this.startBehavior(piesekState3, vec);
                    return;
                }
            }
        }
    }

    private static int weightOf(AnimatedPet animatedPet, PiesekState piesekState) {
        return switch (piesekState) {
            case FLEE -> chanceIfEnabled(animatedPet.flee, animatedPet.fleeChance);
            case LAY -> chanceIfEnabled(animatedPet.lieDown, animatedPet.lieChance);
            case SIT_HIDE -> chanceIfEnabled(animatedPet.hideInBlock, animatedPet.hideChance);
            case DIG -> chanceIfEnabled(animatedPet.dig, animatedPet.digChance);
            case BARK -> chanceIfEnabled(animatedPet.bark, animatedPet.barkChance);
            default -> 0;
            case SNIFF -> chanceIfEnabled(animatedPet.sniff, animatedPet.sniffChance);
            case BOW -> chanceIfEnabled(animatedPet.playBow, animatedPet.playBowChance);
            case SHAKE -> chanceIfEnabled(animatedPet.shake, animatedPet.shakeChance);
        };
    }

    private static int chanceIfEnabled(BooleanSetting booleanSetting, SliderSetting sliderSetting) {
        return booleanSetting.getValue() ? sliderSetting.getValue().intValue() : 0;
    }

    private void startBehavior(PiesekState piesekState, Vec3d vec) {
        long currentTimeMillis = System.currentTimeMillis();
        switch (piesekState) {
            case FLEE:
                this.wanderTarget = this.openSpotNear(
                    vec, AnimatedPet.get().fleeDistance.getValue().floatValue() + this.random.nextDouble() * 2.0
                );
            case LAY:
            case DIG:
            case BARK_ANGRY:
            default:
                break;
            case SIT_HIDE:
                this.hidingSpot = this.pickHidingSpot(vec);
                if (this.hidingSpot == null) {
                    return;
                }

                this.poofPending = true;
                break;
            case BARK:
                this.barksLeft = 3 + this.random.nextInt(3);
                this.nextBarkAt = currentTimeMillis;
                break;
            case SNIFF:
                this.sniffAt = this.openSpotNear(this.pos, 1.5 + this.random.nextDouble() * 1.5);
                this.sniffStartedAt = 0L;
        }

        this.enterState(piesekState, this.durationOf(piesekState));
    }

    private long durationOf(PiesekState piesekState) {
        return switch (piesekState) {
            case FLEE -> 5000L;
            case LAY -> 3500L + this.random.nextLong(4500L);
            case SIT_HIDE -> 6000L;
            case DIG -> 2200L + this.random.nextLong(1800L);
            case BARK -> 4000L;
            default -> 0L;
            case SNIFF -> 8000L;
            case BOW -> 2200L + this.random.nextLong(1200L);
            case SHAKE -> 1400L;
        };
    }

    private Vec3d pickHidingSpot(Vec3d vec) {
        for (int i = 0; i < 12; i++) {
            float f = this.random.nextFloat() * 360.0F;
            double d = 1.5 + this.random.nextDouble() * 2.5;
            double x = vec.x + Math.cos(Math.toRadians(f)) * d;
            double z = vec.z + Math.sin(Math.toRadians(f)) * d;
            BlockPos pos = BlockPos.ofFloored(x, vec.y + 0.5, z);
            if (this.isSolid(x, vec.y + 0.5, z)) {
                return new Vec3d(pos.getX() + 0.5, pos.getY() + 0.15, pos.getZ() + 0.5);
            }
        }

        return null;
    }

    private void enterState(PiesekState piesekState, long l) {
        this.piesekState = piesekState;
        this.stateEndsAt = l > 0L ? System.currentTimeMillis() + l : Long.MAX_VALUE;
        if (piesekState == PiesekState.FOLLOW) {
            this.clearPoseTargets();
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum PiesekState {
        FOLLOW,
        FLEE,
        LAY,
        SIT_HIDE,
        DIG,
        BARK,
        BARK_ANGRY,
        SNIFF,
        FETCH_GO,
        FETCH_RETURN,
        BELLY,
        BOW,
        SHAKE;
    }
}
