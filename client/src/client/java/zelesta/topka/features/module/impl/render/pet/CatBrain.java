package zelesta.topka.features.module.impl.render.pet;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.render.AnimatedPet;

@Environment(EnvType.CLIENT)
public class CatBrain extends PetBrain {
    private static final float TAIL_CHASE_SPIN_SPEED = 11.0F;
    private static final LatchShape latchShape = new LatchShape(9.0F, 7.0F, 14.2F, 0.69F, 1.2F, 0.62F);
    private final PetChannels petChannels = this.channel(false);
    private final PetChannels loaf = this.channel(false);
    private final PetChannels stretch = this.channel(false);
    private final PetChannels arch = this.channel(false);
    private final PetChannels crouch = this.channel(false);
    private final PetChannels groom = this.channel(false);
    private final PetChannels bliss = this.channel(false);
    private final PetChannels mouth = this.channel(false);
    private final PetChannels wrap = this.channel(false);
    private final PetChannels puff = this.channel(false);
    private final PetChannels wiggle = this.channel(false);
    private final PetChannels tailWag = this.channel(false);
    private float sitTarget;
    private float loafTarget;
    private float stretchTarget;
    private float archTarget;
    private float crouchTarget;
    private float groomTarget;
    private float blissTarget;
    private float wrapTarget;
    private float puffTarget;
    private float wiggleTarget;
    private State state = State.FOLLOW;
    private Vec3d wanderTarget;
    private Vec3d pounceDirection = Vec3d.ZERO;
    private long stateStartedAt;
    private long stateEndsAt;
    private long pounceEndsAt;
    private long nextMeowCallAt;
    private float spinDirection = 1.0F;
    private boolean meowPending;
    private long nextIdleMeowAt;
    private long nextTailWagAt;
    private long tailWagEndsAt;

    @Override
    public void reset() {
        super.reset();
        this.resetState();
        this.nextIdleMeowAt = System.currentTimeMillis() + 6000L + this.random.nextLong(8000L);
    }

    @Override
    protected void onEngage() {
        this.resetState();
    }

    @Override
    protected LatchShape latchShape() {
        return latchShape;
    }

    @Override
    protected void onTeleport() {
        this.resetState();
    }

    private void resetState() {
        this.state = State.FOLLOW;
        this.wanderTarget = null;
        this.pounceEndsAt = 0L;
        this.clearPoseTargets();
    }

    public void trigger(State state) {
        this.enterState(state, this.durationOf(state));
    }

    public boolean onPetted() {
        if (this.isEngaged()) {
            return false;
        } else if (this.state == State.PURR) {
            this.stateEndsAt = System.currentTimeMillis() + 5000L;
            return true;
        } else if (this.state != State.FOLLOW
            && this.state != State.SIT
            && this.state != State.SLEEP
            && this.state != State.GROOM) {
            return false;
        } else {
            this.enterState(State.PURR, 5000L);
            return true;
        }
    }

    public boolean consumeMeow() {
        boolean meowPending = this.meowPending;
        this.meowPending = false;
        return meowPending;
    }

    public State getState() {
        return this.state;
    }

    public boolean isPurring() {
        return this.state == State.PURR || this.state == State.SLEEP;
    }

    public float getSit(float delta) {
        return this.petChannels.get(delta);
    }

    public float getLoaf(float delta) {
        return this.loaf.get(delta);
    }

    public float getStretch(float delta) {
        return this.stretch.get(delta);
    }

    public float getArch(float delta) {
        return this.arch.get(delta);
    }

    public float getCrouch(float delta) {
        return this.crouch.get(delta);
    }

    public float getGroom(float delta) {
        return this.groom.get(delta);
    }

    public float getBliss(float delta) {
        return this.bliss.get(delta);
    }

    public float getMouth(float delta) {
        return this.mouth.get(delta);
    }

    public float getWrap(float delta) {
        return this.wrap.get(delta);
    }

    public float getPuff(float delta) {
        return this.puff.get(delta);
    }

    public float getWiggle(float delta) {
        return this.wiggle.get(delta);
    }

    public float getTailWag(float delta) {
        return this.tailWag.get(delta);
    }

    @Override
    protected void behave(AnimatedPet animatedPet, Vec3d vec, long l) {
        if (this.updateAttack(animatedPet, vec, l)) {
            this.clearPoseTargets();
            this.puffTarget = 1.0F;
            this.crouchTarget = this.getAttackPhase() == AttackPhase.CHASE ? 0.35F : 0.0F;
            this.mouth.set(Math.max(this.mouth.get(), 0.7F));
        } else {
            this.maybeMeow(animatedPet, l);
            switch (this.state) {
                case FOLLOW:
                    this.tickFollow(animatedPet, vec, l);
                    break;
                case STRETCH:
                    this.tickStretch(l);
                    break;
                case SIT:
                    this.tickSit(vec, l);
                    break;
                case GROOM:
                    this.tickGroom(l);
                    break;
                case SLEEP:
                    this.tickSleep(l);
                    break;
                case CHASE_TAIL:
                    this.tickChaseTail(l);
                    break;
                case POUNCE:
                    this.tickPounce(l);
                    break;
                case MEOW:
                    this.tickMeow(vec, l);
                    break;
                case ZOOM:
                    this.tickZoomies(animatedPet, vec, l);
                    break;
                case PURR:
                    this.tickPurr(vec, l);
            }
        }

        this.petChannels.approach(this.sitTarget, 0.12F);
        this.loaf.approach(this.loafTarget, 0.08F);
        this.stretch.approach(this.stretchTarget, 0.1F);
        this.arch.approach(this.archTarget, 0.14F);
        this.crouch.approach(this.crouchTarget, 0.16F);
        this.groom.approach(this.groomTarget, 0.14F);
        this.bliss.approach(this.blissTarget, 0.14F);
        this.wrap.approach(this.wrapTarget, 0.08F);
        this.puff.approach(this.puffTarget, 0.14F);
        this.wiggle.approach(this.wiggleTarget, 0.2F);
        this.tailWag.approach(this.shouldWagTail(l) ? 1.0F : 0.0F, 0.15F);
        this.mouth.set(this.mouth.get() * 0.8F);
    }

    private boolean shouldWagTail(long l) {
        if (this.state == State.PURR) {
            return true;
        } else {
            boolean flag2 = this.state == State.FOLLOW
                || this.state == State.SIT
                || this.state == State.GROOM
                || this.state == State.MEOW;
            if (flag2 && l >= this.nextTailWagAt) {
                this.tailWagEndsAt = l + 1400L + this.random.nextLong(2200L);
                this.nextTailWagAt = this.tailWagEndsAt + 4000L + this.random.nextLong(8000L);
            }

            return flag2 && l < this.tailWagEndsAt;
        }
    }

    private void maybeMeow(AnimatedPet animatedPet, long l) {
        boolean flag2 = this.state == State.FOLLOW || this.state == State.SIT;
        if (flag2 && l >= this.nextIdleMeowAt && animatedPet.catBehaviors.getValue("Meow")) {
            this.mouth.set(1.0F);
            this.meowPending = true;
            this.nextIdleMeowAt = l + 15000L + this.random.nextLong(25000L);
        }
    }

    private void clearPoseTargets() {
        this.sitTarget = 0.0F;
        this.loafTarget = 0.0F;
        this.stretchTarget = 0.0F;
        this.archTarget = 0.0F;
        this.crouchTarget = 0.0F;
        this.groomTarget = 0.0F;
        this.blissTarget = 0.0F;
        this.wrapTarget = 0.0F;
        this.puffTarget = 0.0F;
        this.wiggleTarget = 0.0F;
    }

    private void tickFollow(AnimatedPet animatedPet, Vec3d vec, long l) {
        this.clearPoseTargets();
        if (this.idleRollDue(animatedPet, l)) {
            this.startRandomBehavior(animatedPet, vec);
            if (this.state != State.FOLLOW) {
                return;
            }
        }

        this.steer(this.followVelocity(animatedPet, vec), 0.14);
        this.faceMotionOrPlayer();
    }

    private void tickStretch(long l) {
        this.clearPoseTargets();
        this.steer(Vec3d.ZERO, 0.3);
        float stateProgress = this.stateProgress(l);
        if (stateProgress < 0.58F) {
            this.stretchTarget = 1.0F;
            if (stateProgress > 0.2F) {
                this.mouth.set(Math.max(this.mouth.get(), 0.9F));
            }
        } else if (stateProgress < 0.85F) {
            this.archTarget = 1.0F;
        }

        this.holdHead(stateProgress < 0.58F ? 14.0F : 0.0F, 0.12F);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickSit(Vec3d vec, long l) {
        this.clearPoseTargets();
        this.sitTarget = 1.0F;
        this.wrapTarget = 1.0F;
        this.steer(Vec3d.ZERO, 0.3);
        this.faceTowards(vec);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickGroom(long l) {
        this.clearPoseTargets();
        this.sitTarget = 1.0F;
        this.groomTarget = 1.0F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(34.0F, 0.12F);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickSleep(long l) {
        this.clearPoseTargets();
        this.loafTarget = 1.0F;
        this.wrapTarget = 1.0F;
        this.blissTarget = 1.0F;
        this.steer(Vec3d.ZERO, 0.3);
        this.holdHead(38.0F, 0.08F);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickChaseTail(long l) {
        this.clearPoseTargets();
        this.wrapTarget = 1.0F;
        this.puffTarget = 0.6F;
        this.steer(Vec3d.ZERO, 0.3);
        this.bodyYaw.set(this.bodyYaw.get() + TAIL_CHASE_SPIN_SPEED * this.spinDirection);
        this.headYaw.approach(55.0F * this.spinDirection, 0.2F);
        this.headPitch.approach(18.0F, 0.2F);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickPounce(long l) {
        this.clearPoseTargets();
        if (this.pounceEndsAt == 0L) {
            this.crouchTarget = 1.0F;
            this.wiggleTarget = 1.0F;
            this.steer(Vec3d.ZERO, 0.3);
            this.faceTowards(this.pos.add(this.pounceDirection));
            if (l >= this.stateEndsAt) {
                this.pounceEndsAt = l + 700L;
                this.smoothVel = new Vec3d(this.pounceDirection.x * 0.36, 0.0, this.pounceDirection.z * 0.36);
                this.startJump();
            }
        } else {
            this.puffTarget = 0.3F;
            this.steer(Vec3d.ZERO, 0.12);
            this.faceMotion();
            this.returnToFollowIf(l >= this.pounceEndsAt, l);
        }
    }

    private void tickMeow(Vec3d vec, long l) {
        this.clearPoseTargets();
        this.steer(Vec3d.ZERO, 0.3);
        this.faceTowards(vec);
        this.holdHead(-14.0F, 0.2F);
        if (l >= this.nextMeowCallAt) {
            this.nextMeowCallAt = l + 1100L + this.random.nextLong(500L);
            this.mouth.set(1.0F);
            this.meowPending = true;
        }

        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickZoomies(AnimatedPet animatedPet, Vec3d vec, long l) {
        this.clearPoseTargets();
        this.puffTarget = 1.0F;
        if (this.wanderTarget == null || this.pos.distanceTo(this.wanderTarget) < 0.8) {
            this.wanderTarget = this.openSpotNear(vec, 3.0 + this.random.nextDouble() * 3.0);
        }

        this.steer(this.heading(this.wanderTarget, this.moveSpeed(animatedPet, 8.0) * 1.7), 0.22);
        this.faceMotion();
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void tickPurr(Vec3d vec, long l) {
        this.clearPoseTargets();
        this.sitTarget = 1.0F;
        this.wrapTarget = 0.6F;
        this.blissTarget = 1.0F;
        this.steer(Vec3d.ZERO, 0.3);
        this.faceTowards(vec);
        this.holdHead(-16.0F, 0.1F);
        this.returnToFollowIf(l >= this.stateEndsAt, l);
    }

    private void startRandomBehavior(AnimatedPet animatedPet, Vec3d vec) {
        List<State> states = new ArrayList<>();
        this.addIfEnabled(states, animatedPet, "Stretch", State.STRETCH);
        this.addIfEnabled(states, animatedPet, "Sit", State.SIT);
        this.addIfEnabled(states, animatedPet, "Groom", State.GROOM);
        this.addIfEnabled(states, animatedPet, "Sleep", State.SLEEP);
        this.addIfEnabled(states, animatedPet, "Chase tail", State.CHASE_TAIL);
        this.addIfEnabled(states, animatedPet, "Pounce", State.POUNCE);
        this.addIfEnabled(states, animatedPet, "Meow", State.MEOW);
        this.addIfEnabled(states, animatedPet, "Zoomies", State.ZOOM);
        if (!states.isEmpty()) {
            State state = states.get(this.random.nextInt(states.size()));
            this.enterState(state, this.durationOf(state));
        }
    }

    private void addIfEnabled(List<State> states, AnimatedPet animatedPet, String text, State state) {
        if (animatedPet.catBehaviors.getValue(text)) {
            states.add(state);
        }
    }

    private long durationOf(State state) {
        return switch (state) {
            case FOLLOW -> 0L;
            case STRETCH -> 3800L;
            case SIT -> 6000L + this.random.nextLong(4000L);
            case GROOM -> 4500L + this.random.nextLong(2500L);
            case SLEEP -> 9000L + this.random.nextLong(5000L);
            case CHASE_TAIL -> 2800L + this.random.nextLong(1200L);
            case POUNCE -> 1400L;
            case MEOW -> 2600L;
            case ZOOM -> 3600L;
            case PURR -> 5000L;
        };
    }

    private void enterState(State state, long l) {
        long currentTimeMillis = System.currentTimeMillis();
        this.state = state;
        this.stateStartedAt = currentTimeMillis;
        this.stateEndsAt = l > 0L ? currentTimeMillis + l : Long.MAX_VALUE;
        this.wanderTarget = null;
        this.pounceEndsAt = 0L;
        if (state == State.CHASE_TAIL) {
            this.spinDirection = this.random.nextBoolean() ? 1.0F : -1.0F;
        }

        if (state == State.POUNCE) {
            float f = this.random.nextFloat() * (float) (Math.PI * 2);
            this.pounceDirection = new Vec3d(Math.cos(f), 0.0, Math.sin(f));
        }

        if (state == State.MEOW) {
            this.nextMeowCallAt = currentTimeMillis;
        }

        if (state == State.FOLLOW) {
            this.clearPoseTargets();
        }
    }

    private float stateProgress(long l) {
        return Math.min(1.0F, (float)(l - this.stateStartedAt) / (float)(this.stateEndsAt - this.stateStartedAt));
    }

    private void returnToFollowIf(boolean flag2, long l) {
        if (flag2) {
            this.enterState(State.FOLLOW, 0L);
            this.settle(l);
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        FOLLOW,
        STRETCH,
        SIT,
        GROOM,
        SLEEP,
        CHASE_TAIL,
        POUNCE,
        MEOW,
        ZOOM,
        PURR;
    }
}
