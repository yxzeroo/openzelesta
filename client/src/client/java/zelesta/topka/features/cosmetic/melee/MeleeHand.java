package zelesta.topka.features.cosmetic.melee;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class MeleeHand {
    public static final MeleeHand MAIN = new MeleeHand();
    public static final MeleeHand OFF_HAND = new MeleeHand();
    private static final float ATTACK_BLEND_SECONDS = 0.2F;
    private static final float INSPECT_BLEND_SECONDS = 0.2F;
    private static final float RUN_BLEND_SECONDS = 0.2F;
    private static final float RUN_END_BLEND_SECONDS = 0.3F;
    private static final float RUN_CYCLE_DISTANCE = 2.0F;
    private final MeleeAnimator meleeAnimator = new MeleeAnimator();
    private final MeleeAnimator actionAnimator = new MeleeAnimator();
    private final MeleeAnimator movementAnimator = new MeleeAnimator();
    private MeleeModel meleeModel;
    private String skinKey;
    private boolean rendered;
    private MeleeSkin.Variant variant = MeleeSkin.Variant.DEFAULT;
    private float[] actionPose = new float[0];
    private float[] movementPose = new float[0];
    private float[] previousActionPose = new float[0];
    private float[] previousMovementPose = new float[0];
    private float[] pose = new float[0];
    private boolean[] hidden = new boolean[0];
    private float actionBlendLeft;
    private float actionBlendDuration;
    private float movementBlendLeft;
    private float movementBlendDuration;
    private boolean drawn;
    private boolean running;
    private boolean runLooping;
    private float runStartDistance;
    private int lastAge = Integer.MIN_VALUE;
    private float previousDistance;
    private float currentDistance;
    private int comboIndex;
    private long lastFrameNanos;
    private Item item;
    private int heldSlot = -1;

    private MeleeHand() {
    }

    public static void resetAll() {
        MAIN.reset();
        OFF_HAND.reset();
    }

    public void reset() {
        this.meleeModel = null;
        this.skinKey = null;
        this.meleeAnimator.clear();
        this.actionAnimator.clear();
        this.movementAnimator.clear();
        this.drawn = false;
        this.running = false;
        this.runLooping = false;
        this.comboIndex = 0;
        this.item = null;
        this.heldSlot = -1;
        this.actionBlendLeft = 0.0F;
        this.movementBlendLeft = 0.0F;
        this.lastFrameNanos = 0L;
        this.lastAge = Integer.MIN_VALUE;
    }

    public void stop() {
        if (this.meleeModel != null) {
            this.reset();
        }
    }

    private void resetActions() {
        this.drawn = false;
        this.running = false;
        this.runLooping = false;
        this.actionAnimator.clear();
        this.movementAnimator.clear();
        this.actionBlendLeft = 0.0F;
        this.movementBlendLeft = 0.0F;
    }

    public float[] pose() {
        return this.pose;
    }

    public boolean[] hidden() {
        return this.hidden;
    }

    public boolean consumeRendered() {
        boolean rendered = this.rendered;
        this.rendered = false;
        return rendered;
    }

    public MeleeModel prepare(AbstractClientPlayerEntity player, Hand hand) {
        MeleeSkin meleeSkin = CosmeticManager.equipped(CosmeticSlot.MELEE);
        if (meleeSkin != null && player != null) {
            MeleeModel meleeModel = MeleeModels.get(meleeSkin);
            if (meleeModel == null) {
                return null;
            } else {
                this.rendered = true;
                if (meleeModel != this.meleeModel || !meleeSkin.key().equals(this.skinKey)) {
                    this.bind(meleeSkin, meleeModel);
                } else if (this.updateHeldItem(player, hand)) {
                    this.resetActions();
                }

                this.advance(player, this.frameDeltaSeconds());
                this.computePose();
                return this.meleeModel;
            }
        } else {
            return null;
        }
    }

    public void onAttack(boolean flag5) {
        if (this.meleeModel != null && this.drawn) {
            if (flag5) {
                String variantClipName = this.variantClipName("melee_" + (this.comboIndex + 1));
                this.comboIndex = (this.comboIndex + 1) % 2;
                this.playAction(variantClipName, 0.2F);
            } else {
                this.playAction(this.variantClipName("melee_3"), 0.2F);
            }
        }
    }

    public void onInspect() {
        if (this.meleeModel != null && this.drawn) {
            String variantClipName = this.variantClipName("inspect_1");
            boolean flag5 = this.meleeModel.hasClip(variantClipName) && ThreadLocalRandom.current().nextBoolean();
            this.playAction(flag5 ? variantClipName : this.variantClipName("inspect"), 0.2F);
        }
    }

    private boolean updateHeldItem(AbstractClientPlayerEntity player, Hand hand) {
        Item item = player.getStackInHand(hand).getItem();
        int heldSlot = hand == Hand.MAIN_HAND ? player.getInventory().getSelectedSlot() : -1;
        if (item == this.item && heldSlot == this.heldSlot) {
            return false;
        } else {
            this.item = item;
            this.heldSlot = heldSlot;
            return true;
        }
    }

    private void bind(MeleeSkin meleeSkin, MeleeModel meleeModel) {
        this.item = null;
        this.heldSlot = -1;
        this.meleeModel = meleeModel;
        this.skinKey = meleeSkin.key();
        int boneCount = meleeModel.boneCount();
        int i = boneCount * 9;
        this.actionPose = new float[i];
        this.movementPose = new float[i];
        this.previousActionPose = new float[i];
        this.previousMovementPose = new float[i];
        this.pose = new float[i];
        this.hidden = new boolean[boneCount];
        List<MeleeSkin.Variant> variants = meleeSkin.variants;
        this.variant = variants.isEmpty() ? MeleeSkin.Variant.DEFAULT : variants.get(ThreadLocalRandom.current().nextInt(variants.size()));
        meleeModel.markBranches(this.variant.hiddenBones(), this.hidden);
        this.resetActions();
        this.meleeAnimator.play(meleeModel.clip(this.variantClipName("static_idle")), MeleeAnimator.Type.LOOP);
        this.lastFrameNanos = 0L;
    }

    private String variantClipName(String text2) {
        String suffix = this.variant.suffix();
        if (this.meleeModel != null && !suffix.isEmpty()) {
            String text3 = text2 + suffix;
            return this.meleeModel.hasClip(text3) ? text3 : text2;
        } else {
            return text2;
        }
    }

    private float frameDeltaSeconds() {
        long nanoTime = System.nanoTime();
        if (this.lastFrameNanos != 0L && !MinecraftClient.getInstance().isPaused()) {
            float f = (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
            this.lastFrameNanos = nanoTime;
            return Math.max(0.0F, Math.min(f, 0.25F));
        } else {
            this.lastFrameNanos = nanoTime;
            return 0.0F;
        }
    }

    private void advance(AbstractClientPlayerEntity player, float f) {
        this.meleeAnimator.advance(f);
        this.actionAnimator.advance(f);
        this.movementAnimator.advance(f);
        this.actionBlendLeft = Math.max(0.0F, this.actionBlendLeft - f);
        this.movementBlendLeft = Math.max(0.0F, this.movementBlendLeft - f);
        if (!this.drawn) {
            String variantClipName = this.variantClipName("draw_1");
            boolean flag5 = this.meleeModel.hasClip(variantClipName) && ThreadLocalRandom.current().nextBoolean();
            this.playAction(flag5 ? variantClipName : this.variantClipName("draw"), 0.0F);
            this.drawn = true;
        }

        this.updateRunning(player);
    }

    private void updateRunning(AbstractClientPlayerEntity player) {
        boolean flag5 = player.isSprinting() && this.actionAnimator.isStopped();
        if (!this.running) {
            if (flag5 && this.meleeModel.hasClip(this.variantClipName("run_start"))) {
                this.running = true;
                this.runLooping = false;
                this.playMovement(this.variantClipName("run_start"), MeleeAnimator.Type.ONCE_HOLD, 0.2F);
            }
        } else if (!flag5) {
            this.running = false;
            this.runLooping = false;
            this.playMovement(this.variantClipName("run_end"), MeleeAnimator.Type.ONCE_HOLD, RUN_END_BLEND_SECONDS);
        } else {
            if (!this.runLooping && this.movementAnimator.isHolding()) {
                this.runLooping = true;
                this.runStartDistance = this.walkedDistance(player);
                this.playMovement(this.variantClipName("run"), MeleeAnimator.Type.LOOP, 0.2F);
            }

            if (this.runLooping && player.isOnGround()) {
                float f = (this.walkedDistance(player) - this.runStartDistance) % 2.0F;
                if (f < 0.0F) {
                    f += 2.0F;
                }

                this.movementAnimator.setProgress(f / 2.0F);
            }
        }
    }

    private float walkedDistance(AbstractClientPlayerEntity player) {
        if (player.age != this.lastAge) {
            this.previousDistance = player.age == this.lastAge + 1 ? this.currentDistance : player.distanceTraveled;
            this.currentDistance = player.distanceTraveled;
            this.lastAge = player.age;
        }

        return MathHelper.lerp(MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false), this.previousDistance, this.currentDistance);
    }

    private void playAction(String text2, float actionBlendDuration) {
        MeleeKeyframes meleeKeyframes = this.meleeModel.clip(text2);
        if (meleeKeyframes != null) {
            this.startBlend(this.actionPose, this.previousActionPose, actionBlendDuration, true);
            this.actionAnimator.play(meleeKeyframes, MeleeAnimator.Type.ONCE_STOP);
        }
    }

    private void playMovement(String text2, MeleeAnimator.Type type, float actionBlendDuration) {
        MeleeKeyframes meleeKeyframes = this.meleeModel.clip(text2);
        if (meleeKeyframes == null) {
            this.movementAnimator.clear();
        } else {
            this.startBlend(this.movementPose, this.previousMovementPose, actionBlendDuration, false);
            this.movementAnimator.play(meleeKeyframes, type);
        }
    }

    private void startBlend(float[] floats, float[] floats2, float actionBlendDuration, boolean flag5) {
        float actionBlendLeft = 0.0F;
        if (actionBlendDuration > 0.0F) {
            System.arraycopy(floats, 0, floats2, 0, floats.length);
            actionBlendLeft = actionBlendDuration;
        }

        if (flag5) {
            this.actionBlendDuration = actionBlendDuration;
            this.actionBlendLeft = actionBlendLeft;
        } else {
            this.movementBlendDuration = actionBlendDuration;
            this.movementBlendLeft = actionBlendLeft;
        }
    }

    private void computePose() {
        setIdentityPose(this.actionPose);
        this.meleeAnimator.evaluate(this.actionPose);
        if (this.actionAnimator.isActive()) {
            this.actionAnimator.evaluate(this.actionPose);
        }

        blendPose(this.actionPose, this.previousActionPose, this.actionBlendLeft, this.actionBlendDuration);
        setIdentityPose(this.movementPose);
        if (this.movementAnimator.isActive()) {
            this.movementAnimator.evaluate(this.movementPose);
        }

        blendPose(this.movementPose, this.previousMovementPose, this.movementBlendLeft, this.movementBlendDuration);

        for (int b = 0; b < this.pose.length; b += 9) {
            for (int j = 0; j < 3; j++) {
                int i = b + j;
                int i2 = b + 3 + j;
                int i3 = b + 6 + j;
                this.pose[i] = this.actionPose[i] + this.movementPose[i];
                this.pose[i2] = this.actionPose[i2] + this.movementPose[i2];
                this.pose[i3] = this.actionPose[i3] * this.movementPose[i3];
            }
        }
    }

    private static void blendPose(float[] floats, float[] floats2, float f, float f2) {
        if (!(f2 <= 0.0F) && !(f <= 0.0F)) {
            float f3 = 1.0F - f / f2;

            for (int i = 0; i < floats.length; i++) {
                floats[i] = floats2[i] + (floats[i] - floats2[i]) * f3;
            }
        }
    }

    private static void setIdentityPose(float[] identityPose) {
        Arrays.fill(identityPose, 0.0F);

        for (int b = 0; b < identityPose.length; b += 9) {
            identityPose[b + 6] = 1.0F;
            identityPose[b + 7] = 1.0F;
            identityPose[b + 8] = 1.0F;
        }
    }
}
