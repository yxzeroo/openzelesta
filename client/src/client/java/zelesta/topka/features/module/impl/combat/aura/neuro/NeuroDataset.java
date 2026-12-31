package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class NeuroDataset {
    static final int WINDOW = 48;
    static final int BURN_IN = 8;
    private static final int MIN_SEGMENT_LENGTH = 24;
    private static final int BLOCK_LENGTH = 192;
    private static final int SEQUENCE_STRIDE = 24;
    private static final int VALIDATION_INTERVAL = 6;
    private static final float AUGMENT_CHANCE = 1.0F;
    private static final float PERTURB_CHANCE = 0.06666667F;
    private static final float MAX_FIT_ERROR = 30.0F;
    private static final double MIN_GAIN = 0.05;
    private static final double MAX_GAIN = 0.9;
    private static final float PERTURB_YAW_SIGMA = 8.0F;
    private static final float PERTURB_PITCH_SIGMA = 3.0F;
    private static final float PERTURB_DECAY = 0.7F;
    private static final float MAX_YAW_STEP = 120.0F;
    private static final float MAX_PITCH_STEP = 60.0F;
    private static final float MIN_ATTACK_COOLDOWN = 0.9F;
    private static final double MAX_ATTACK_REACH = 3.6;
    private static final float PRE_ATTACK_WEIGHT = 2.0F;
    private static final int PRE_ATTACK_TICKS = 4;
    private static final float MAX_AIM_HEIGHT = 1.1F;
    private static final float PEAK_PERCENTILE = 0.995F;
    private static final float ATTACK_DELAY_PERCENTILE = 0.9F;
    final List<Sequence> train = new ArrayList<>();
    final List<Sequence> validation = new ArrayList<>();
    final List<List<NeuroFrame>> validationBlocks = new ArrayList<>();
    private final List<Float> yawSteps = new ArrayList<>();
    private final List<Float> pitchSteps = new ArrayList<>();
    private final List<Float> yawAccels = new ArrayList<>();
    private final List<Float> pitchAccels = new ArrayList<>();
    private final List<Float> attackDelays = new ArrayList<>();
    private final NeuroFeatures neuroFeatures = new NeuroFeatures();
    private final Random rng;
    int frames;
    int attacks;
    private int blockCounter;
    private float yawGain;
    private float pitchGain;

    private NeuroDataset(long l) {
        this.rng = new Random(l);
    }

    static NeuroDataset build(List<NeuroRecord> neuroRecords, long l, IntConsumer intConsumer) {
        NeuroDataset neuroDataset = new NeuroDataset(l);
        List<List<NeuroFrame>> neuroFrames = new ArrayList<>();

        for (int i = 0; i < neuroRecords.size(); i++) {
            intConsumer.accept(i);
            List<NeuroFrame> neuroFrames2 = new ArrayList<>();

            for (NeuroFrame frame : neuroRecords.get(i).frames()) {
                if (!neuroFrames2.isEmpty() && !continues(neuroFrames2.get(neuroFrames2.size() - 1), frame)) {
                    neuroDataset.addSegment(neuroFrames2, neuroFrames);
                    neuroFrames2 = new ArrayList();
                }

                neuroFrames2.add(frame);
            }

            neuroDataset.addSegment(neuroFrames2, neuroFrames);
        }

        neuroDataset.fitGains(neuroFrames);

        for (List<NeuroFrame> neuroFrame : neuroFrames) {
            List<NeuroFrame> neuroFrames4 = neuroFrame.stream().map(NeuroFrame::mirrored).toList();

            for (List<NeuroFrame> neuroFrames5 : List.of(neuroFrame, neuroFrames4)) {
                neuroDataset.addSequences(neuroFrames5, null, neuroDataset.train);
                if (neuroDataset.rng.nextFloat() < 1.0F) {
                    neuroDataset.addSequences(neuroFrames5, neuroDataset.generatePerturbations(neuroFrames5.size()), neuroDataset.train);
                }
            }
        }

        for (List<NeuroFrame> validationBlock : neuroDataset.validationBlocks) {
            neuroDataset.addSequences(validationBlock, null, neuroDataset.validation);
        }

        return neuroDataset;
    }

    static boolean continues(NeuroFrame neuroFrame, NeuroFrame neuroFrame2) {
        int i = neuroFrame2.tick() - neuroFrame.tick();
        return i >= 1 && i <= 2 && neuroFrame2.targetId() == neuroFrame.targetId();
    }

    void scale(NeuroScaler neuroScaler) {
        for (List<Sequence> helpers : List.of(this.train, this.validation)) {
            for (Sequence helper : helpers) {
                for (int i = 0; i < helper.length; i++) {
                    int i2 = i * 54;
                    neuroScaler.applyInto(helper.inputs, i2, helper.inputs, i2);
                }
            }
        }
    }

    NeuroScaler fitScaler() {
        int i = 0;

        for (Sequence helper : this.train) {
            i += helper.length;
        }

        float[] floats = new float[i * 54];
        int i2 = 0;

        for (Sequence helper2 : this.train) {
            System.arraycopy(helper2.inputs, 0, floats, i2, helper2.length * 54);
            i2 += helper2.length * 54;
        }

        return NeuroScaler.fit(floats, i, 54);
    }

    NeuroBrain.Style style(float noiseCorrelation) {
        NeuroBrain.Style defaultStyle = NeuroBrain.DEFAULT_STYLE;
        return new NeuroBrain.Style(
            Math.clamp(percentile(this.yawSteps, PEAK_PERCENTILE, defaultStyle.yawPeak()), 4.0F, 60.0F),
            Math.clamp(percentile(this.pitchSteps, PEAK_PERCENTILE, defaultStyle.pitchPeak()), 2.0F, 40.0F),
            Math.clamp(percentile(this.yawAccels, PEAK_PERCENTILE, defaultStyle.yawAccel()), 2.0F, 50.0F),
            Math.clamp(percentile(this.pitchAccels, PEAK_PERCENTILE, defaultStyle.pitchAccel()), 1.0F, 35.0F),
            this.yawGain,
            this.pitchGain,
            noiseCorrelation,
            (int)Math.clamp(Math.ceil(percentile(this.attackDelays, 0.9F, defaultStyle.maxAttackDelay())), 1.0, 5.0)
        );
    }

    private void addSegment(List<NeuroFrame> neuroFrames, List<List<NeuroFrame>> neuroFrames2) {
        if (neuroFrames.size() >= 24) {
            for (NeuroFrame neuroFrame : neuroFrames) {
                this.frames++;
                if (neuroFrame.has(256)) {
                    this.attacks++;
                }
            }

            for (int s = 0; s < neuroFrames.size(); s += BLOCK_LENGTH) {
                List<NeuroFrame> neuroFrames3 = neuroFrames.subList(s, Math.min(neuroFrames.size(), s + BLOCK_LENGTH));
                if (neuroFrames3.size() >= 24) {
                    if (Math.floorMod(this.blockCounter++ * 7 + 3, VALIDATION_INTERVAL) == 0) {
                        this.validationBlocks.add(neuroFrames3);
                    } else {
                        this.collectStyleStats(neuroFrames3);
                        neuroFrames2.add(neuroFrames3);
                    }
                }
            }
        }
    }

    private void fitGains(List<List<NeuroFrame>> neuroFrames) {
        double d = 0.0;
        double d2 = 0.0;
        double d3 = 0.0;
        double d4 = 0.0;

        for (List<NeuroFrame> neuroFrames2 : neuroFrames) {
            this.neuroFeatures.reset();

            for (int i = 0; i + 1 < neuroFrames2.size(); i++) {
                NeuroFrame neuroFrame = neuroFrames2.get(i);
                NeuroFrame neuroFrame2 = neuroFrames2.get(i + 1);
                this.neuroFeatures.observe(neuroFrame);
                this.neuroFeatures.policyInputs();
                float errorYaw = this.neuroFeatures.errorYaw();
                float errorPitch = this.neuroFeatures.errorPitch();
                float f = NeuroFeatures.wrap(neuroFrame2.yaw() - neuroFrame.yaw());
                float f2 = neuroFrame2.pitch() - neuroFrame.pitch();
                if (!(Math.abs(errorYaw) > 30.0F) && !(Math.abs(errorPitch) > 30.0F) && !(Math.abs(f) > 120.0F) && !(Math.abs(f2) > 60.0F)) {
                    d += errorYaw * f;
                    d2 += errorYaw * errorYaw;
                    d3 += errorPitch * f2;
                    d4 += errorPitch * errorPitch;
                }
            }
        }

        NeuroBrain.Style defaultStyle = NeuroBrain.DEFAULT_STYLE;
        this.yawGain = d2 > 0.0 ? (float)Math.clamp(d / d2, 0.05, 0.9) : defaultStyle.yawGain();
        this.pitchGain = d4 > 0.0 ? (float)Math.clamp(d3 / d4, 0.05, 0.9) : defaultStyle.pitchGain();
    }

    private float[][] generatePerturbations(int i) {
        float[][] floats = new float[i][2];
        float f = 0.0F;
        float f2 = 0.0F;

        for (int j = 0; j < i; j++) {
            if (j >= BURN_IN && this.rng.nextFloat() < PERTURB_CHANCE) {
                f += (float)this.rng.nextGaussian() * PERTURB_YAW_SIGMA;
                f2 += (float)this.rng.nextGaussian() * PERTURB_PITCH_SIGMA;
            }

            floats[j][0] = f;
            floats[j][1] = f2;
            f *= 0.7F;
            f2 *= 0.7F;
        }

        return floats;
    }

    private void addSequences(List<NeuroFrame> neuroFrames, float[][] floats, List<Sequence> helpers) {
        int i = neuroFrames.size();
        float[][] floats2 = new float[i][];
        float[][] floats3 = new float[i][];
        this.neuroFeatures.reset();

        for (int j = 0; j < i; j++) {
            NeuroFrame neuroFrame = this.perturbFrame(neuroFrames, floats, j);
            this.neuroFeatures.observe(neuroFrame);
            floats2[j] = this.neuroFeatures.policyInputs();
            floats3[j] = new float[]{this.neuroFeatures.errorYaw(), this.neuroFeatures.errorPitch()};
        }

        for (int b = 0; b + 24 <= i; b += 24) {
            Sequence helper = new Sequence();
            helper.length = Math.min(48, i - b);

            for (int k = 0; k < helper.length; k++) {
                int i2 = b + k;
                System.arraycopy(floats2[i2], 0, helper.inputs, k * 54, 54);
                this.fillTargets(neuroFrames, floats, floats3[i2], i2, helper, k);
            }

            helpers.add(helper);
            if (b + 48 >= i) {
                break;
            }
        }
    }

    private void fillTargets(List<NeuroFrame> neuroFrames, float[][] floats, float[] floats2, int i, Sequence helper, int i2) {
        NeuroFrame neuroFrame = neuroFrames.get(i);
        NeuroFrame neuroFrame2 = i + 1 < neuroFrames.size() ? neuroFrames.get(i + 1) : null;
        if (neuroFrame2 != null) {
            float f = NeuroFeatures.wrap(neuroFrame2.yaw() - neuroFrame.yaw());
            float f2 = neuroFrame2.pitch() - neuroFrame.pitch();
            if (floats != null) {
                f -= 0.3F * floats[i][0];
                f2 -= 0.3F * floats[i][1];
            }

            if (Math.abs(f) <= 120.0F && Math.abs(f2) <= 60.0F) {
                helper.steps[i2 * 2] = NeuroFeatures.squash(f - this.yawGain * floats2[0]);
                helper.steps[i2 * 2 + 1] = NeuroFeatures.squash(f2 - this.pitchGain * floats2[1]);
                helper.stepWeights[i2] = attacksSoon(neuroFrames, i) ? 2.0F : 1.0F;
            }

            if (floats == null) {
                float[] rayHit = NeuroFeatures.rayHit(neuroFrame);
                if (rayHit != null) {
                    helper.aims[i2 * 2] = rayHit[0];
                    helper.aims[i2 * 2 + 1] = Math.clamp(rayHit[1], 0.0F, MAX_AIM_HEIGHT);
                    helper.aimMask[i2] = 1.0F;
                }

                if (rayHit != null && neuroFrame.cooldown() >= 0.9F && reach(neuroFrame) <= 3.6) {
                    helper.attacks[i2] = neuroFrame2.has(256) ? 1.0F : 0.0F;
                    helper.attackMask[i2] = 1.0F;
                }
            }
        }
    }

    private NeuroFrame perturbFrame(List<NeuroFrame> neuroFrames, float[][] floats, int i) {
        NeuroFrame neuroFrame = neuroFrames.get(i);
        return floats == null ? neuroFrame : neuroFrame.withRotation(neuroFrame.yaw() + floats[i][0], Math.clamp(neuroFrame.pitch() + floats[i][1], -90.0F, 90.0F));
    }

    private void collectStyleStats(List<NeuroFrame> neuroFrames) {
        float f = 0.0F;
        float f2 = 0.0F;
        int i = 0;

        for (int j = 0; j + 1 < neuroFrames.size(); j++) {
            NeuroFrame neuroFrame = neuroFrames.get(j);
            NeuroFrame neuroFrame2 = neuroFrames.get(j + 1);
            float f3 = NeuroFeatures.wrap(neuroFrame2.yaw() - neuroFrame.yaw());
            float f4 = neuroFrame2.pitch() - neuroFrame.pitch();
            if (Math.abs(f3) <= 120.0F && Math.abs(f4) <= 60.0F) {
                this.yawSteps.add(Math.abs(f3));
                this.pitchSteps.add(Math.abs(f4));
                if (j > 0) {
                    this.yawAccels.add(Math.abs(f3 - f));
                    this.pitchAccels.add(Math.abs(f4 - f2));
                }
            }

            f = f3;
            f2 = f4;
            boolean flag = NeuroFeatures.rayHit(neuroFrame) != null && neuroFrame.cooldown() >= 0.9F && reach(neuroFrame) <= 3.6;
            if (!flag) {
                i = 0;
            } else if (neuroFrame2.has(256)) {
                this.attackDelays.add((float)i);
                i = 0;
            } else {
                i++;
            }
        }
    }

    private static boolean attacksSoon(List<NeuroFrame> neuroFrames, int i) {
        for (int j = 1; j <= PRE_ATTACK_TICKS && i + j < neuroFrames.size(); j++) {
            if (neuroFrames.get(i + j).has(256)) {
                return true;
            }
        }

        return false;
    }

    static double reach(NeuroFrame neuroFrame) {
        double d = neuroFrame.targetX() - neuroFrame.playerX();
        double d2 = neuroFrame.targetZ() - neuroFrame.playerZ();
        double d3 = neuroFrame.targetY() + neuroFrame.targetHeight() * 0.5 - (neuroFrame.playerY() + neuroFrame.eyeHeight());
        return Math.sqrt(d * d + d3 * d3 + d2 * d2);
    }

    private static float percentile(List<Float> list6, float f, float f2) {
        if (list6.isEmpty()) {
            return f2;
        } else {
            float[] floats = new float[list6.size()];

            for (int i = 0; i < floats.length; i++) {
                floats[i] = list6.get(i);
            }

            Arrays.sort(floats);
            return floats[Math.min(floats.length - 1, (int)(floats.length * f))];
        }
    }

    @Environment(EnvType.CLIENT)
    static final class Sequence {
        final float[] inputs = new float[2592];
        final float[] steps = new float[96];
        final float[] stepWeights = new float[48];
        final float[] aims = new float[96];
        final float[] aimMask = new float[48];
        final float[] attacks = new float[48];
        final float[] attackMask = new float[48];
        int length;
    }
}
