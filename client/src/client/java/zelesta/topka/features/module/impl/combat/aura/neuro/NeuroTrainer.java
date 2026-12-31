package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class NeuroTrainer {
    private static final int BATCH_SIZE = 32;
    private static final float STANDARD_MODE_MINUTES = 10.0F;
    private static final float LARGE_MODE_MINUTES = 30.0F;
    private static final int MIN_SHARD_SIZE = 2;
    private static final int MAX_THREADS = 12;
    private static final int MIN_TRAIN_WINDOWS = 24;
    private static final int MIN_EPOCHS = 3;
    private static final int MAX_EPOCHS = 100000;
    private static final int PATIENCE_EPOCHS = 6;
    private static final int MIN_PATIENCE_STEPS = 1500;
    private static final int WARMUP_STEPS = 150;
    private static final float MIN_RATE_FRACTION = 0.05F;
    private static final float FINE_TUNE_RATE_FACTOR = 0.35F;
    private static final float ADAM_BETA1 = 0.9F;
    private static final float ADAM_BETA2 = 0.98F;
    private static final float ADAM_EPSILON = 1.0E-8F;
    private static final float WEIGHT_DECAY = 0.01F;
    private static final float INPUT_NOISE = 0.05F;
    private static final float GRADIENT_CLIP = 1.0F;
    private static final float AVERAGE_DECAY = 0.995F;
    private static final float AIM_LOSS_WEIGHT = 2.0F;
    private static final float AIM_LOSS_DELTA = 0.25F;
    private static final float ATTACK_LOSS_WEIGHT = 0.5F;
    private static final float MIN_IMPROVEMENT = 0.001F;
    private static final float DATASET_PROGRESS = 0.04F;
    private static final float TEST_PROGRESS = 0.95F;
    private static final int SIMULATION_BLOCKS = 80;
    private static final float SIMULATION_SENSITIVITY = 0.5F;
    private static final float ATTACK_COOLDOWN = 0.8F;
    private static final double ATTACK_REACH = 3.6;
    static final long STACK_BYTES = 16777216L;

    private NeuroTrainer() {
    }

    public static NeuroBrain train(List<NeuroRecord> neuroRecords, NeuroBrain neuroBrain, Request data2, PublishFunction publishFunction, BooleanSupplier booleanSupplier) {
        long currentTimeMillis = System.currentTimeMillis();
        long nanoTime = System.nanoTime();
        publishFunction.publish("dataset", "stacking " + neuroRecords.size() + " records", "", 0.0F);
        NeuroDataset neuroDataset = NeuroDataset.build(
            neuroRecords,
            nanoTime,
            i -> publishFunction.publish(
                "dataset",
                String.format(Locale.ROOT, "record %d/%d | %s", i + 1, neuroRecords.size(), neuroRecords.get(i).name()),
                "",
                0.04F * i / neuroRecords.size()
            )
        );
        if (neuroDataset.train.size() >= MIN_TRAIN_WINDOWS && !neuroDataset.validation.isEmpty()) {
            NeuroNetwork.Shape shape = data2.mode().shape();
            boolean flag = neuroBrain != null && neuroBrain.version() == 6 && neuroBrain.shape().equals(shape);
            NeuroScaler scaler = flag ? neuroBrain.scaler() : neuroDataset.fitScaler();
            neuroDataset.scale(scaler);
            float[][] floats = flag ? deepCopy(neuroBrain.parameters()) : NeuroNetwork.initialize(shape, new Random(nanoTime));
            float f = data2.mode().rate * (flag ? FINE_TUNE_RATE_FACTOR : 1.0F);
            int i2 = Math.clamp((long)(Runtime.getRuntime().availableProcessors() - 1), 1, Math.min(12, 16));
            Worker[] helpers = new Worker[i2];

            for (int j = 0; j < i2; j++) {
                helpers[j] = new Worker(shape, nanoTime + 10L + j);
            }

            ExecutorService executorService = Executors.newFixedThreadPool(i2, NeuroTrainer::createWorkerThread);
            float[][] zerosLike2 = zerosLike(floats);
            float[][] zerosLike3 = zerosLike(floats);
            float[][] zerosLike4 = zerosLike(floats);
            float[][] deepCopy2 = deepCopy(floats);
            float[][] parameters = deepCopy(floats);
            long l = data2.mode().minutes * 60000L;
            int i3 = (neuroDataset.train.size() + 32 - 1) / 32;
            int[] ints = new int[neuroDataset.train.size()];
            for (int i4 = 0; i4 < ints.length; i4++) {
                ints[i4] = i4;
            }

            Random random = new Random(nanoTime + 1L);
            long l2 = 0L;
            int i5 = 0;
            int i6 = 100000;

            Evaluation data;
            try {
                data = evaluate(executorService, helpers, deepCopy2, neuroDataset.validation);
                long l3 = 0L;
                long l4 = Math.max(6L * i3, 1500L);
                long now = System.currentTimeMillis();

                for (int k = 1; k <= i6; k++) {
                    shuffle(ints, random);
                    double d = 0.0;
                    double d2 = 0.0;

                    for (int b = 0; b < ints.length; b += 32) {
                        if (booleanSupplier.getAsBoolean()) {
                            throw new CancellationException("training cancelled");
                        }

                        int i7 = Math.min(ints.length, b + 32);
                        double[] doubles = runBatch(executorService, helpers, floats, neuroDataset.train, ints, b, i7, true);
                        d += doubles[0];
                        d2 += doubles[1];
                        collectGradients(helpers, zerosLike2);
                        l2++;
                        float f2 = i5 == 0 ? 0.0F : (float)l2 / (float)((long)i6 * i3);
                        float f3 = f
                            * Math.min(1.0F, (float)l2 / 150.0F)
                            * (0.05F + 0.475F * (1.0F + (float)Math.cos(Math.PI * Math.min(1.0F, f2))));
                        applyAdamStep(shape, floats, zerosLike2, zerosLike3, zerosLike4, (float)Math.max(1.0E-6, doubles[1]), f3, l2);
                        blendAverage(deepCopy2, floats, l2 < 150L ? 0.0F : AVERAGE_DECAY);
                        if ((l2 & 7L) == 0L) {
                            long l5 = System.currentTimeMillis() - now;
                            long l6 = l2 - l3;
                            publishFunction.publish(
                                "training",
                                String.format(
                                    Locale.ROOT,
                                    "epoch %d | step %,d | last improvement %,d steps ago | %s elapsed",
                                    k,
                                    l2,
                                    l6,
                                    formatDuration(l5)
                                ),
                                String.format(
                                    Locale.ROOT,
                                    "loss %.3f | val %.3f | step error %.2f° | lr %.1e",
                                    d / Math.max(1.0E-6, d2),
                                    data.loss(),
                                    data.stepError(),
                                    f3
                                ),
                                0.04F
                                    + 0.90999997F
                                        * Math.min(
                                            1.0F,
                                            Math.max(
                                                (float)l5 / (float)l, Math.max((float)l6 / (float)l4, (float)k / i6)
                                            )
                                        )
                            );
                        }
                    }

                    i5++;
                    if (k == 1) {
                        long l7 = Math.max(1L, System.currentTimeMillis() - now);
                        i6 = Math.clamp(l / l7, 3, 100000);
                    }

                    Evaluation data3 = evaluate(executorService, helpers, deepCopy2, neuroDataset.validation);
                    if (data3.loss() < data.loss() - Math.abs(data.loss()) * 0.001F) {
                        data = data3;
                        copyInto(parameters, deepCopy2);
                        l3 = l2;
                    } else if (i5 >= 3 && l2 - l3 >= l4) {
                        break;
                    }
                }
            } finally {
                executorService.shutdownNow();
            }

            NeuroBrain.Style style = neuroDataset.style(data.noiseCorrelation());
            publishFunction.publish("closed loop test", "letting the brain aim on unseen fights", "", TEST_PROGRESS);
            NeuroBrain neuroBrain2 = new NeuroBrain(6, shape, scaler, parameters, style, null);
            SimulationResult data32 = simulate(neuroBrain2, neuroDataset.validationBlocks, nanoTime + 2L);
            int generation = flag ? neuroBrain.meta().generation() + 1 : 1;
            float fit = Math.clamp(1.0F - data.stepError() / Math.max(0.001F, data.baselineError()), 0.0F, 1.0F);
            NeuroBrain.Meta meta = new NeuroBrain.Meta(
                generation,
                (flag ? neuroBrain.meta().epochs() : 0L) + i5,
                (flag ? neuroBrain.meta().steps() : 0L) + l2,
                neuroDataset.frames,
                neuroRecords.size(),
                System.currentTimeMillis(),
                System.currentTimeMillis() - currentTimeMillis,
                shape.parameterCount(),
                fit,
                data.stepError(),
                data.aimError(),
                data.timingAccuracy(),
                data32.onTarget(),
                data32.humanOnTarget()
            );
            publishFunction.publish("finishing", "done", "", 1.0F);
            return new NeuroBrain(6, shape, scaler, parameters, style, meta);
        } else {
            throw new IllegalArgumentException(
                String.format(
                    Locale.ROOT,
                    "not enough continuous combat: only %d training windows. Record at least 2 more minutes of active fighting",
                    neuroDataset.train.size()
                )
            );
        }
    }

    public static String formatDuration(long l) {
        long l2 = l / 1000L;
        if (l2 >= 3600L) {
            return String.format(Locale.ROOT, "%dh %02dm %02ds", l2 / 3600L, l2 / 60L % 60L, l2 % 60L);
        } else {
            return l2 >= 60L ? String.format(Locale.ROOT, "%dm %02ds", l2 / 60L, l2 % 60L) : l2 + "s";
        }
    }

    private static Evaluation evaluate(ExecutorService executorService, Worker[] helpers, float[][] floats, List<NeuroDataset.Sequence> helpers2) {
        int[] ints = new int[helpers2.size()];
        for (int i = 0; i < ints.length; i++) {
            ints[i] = i;
        }

        for (Worker helper : helpers) {
            helper.clearMetrics();
        }

        double d = 0.0;
        double d2 = 0.0;

        for (int b = 0; b < ints.length; b += 32) {
            double[] doubles = runBatch(executorService, helpers, floats, helpers2, ints, b, Math.min(ints.length, b + 32), false);
            d += doubles[0];
            d2 += doubles[1];
        }

        double[] doubles2 = new double[9];

        for (Worker helper2 : helpers) {
            for (int j = 0; j < doubles2.length; j++) {
                doubles2[j] += helper2.metrics[j];
            }
        }

        return new Evaluation(
            (float)(d / Math.max(1.0E-6, d2)),
            (float)(doubles2[0] / Math.max(1.0, doubles2[1])),
            (float)(doubles2[2] / Math.max(1.0, doubles2[1])),
            (float)(doubles2[3] / Math.max(1.0, doubles2[4])),
            (float)(doubles2[5] / Math.max(1.0, doubles2[6])),
            (float)Math.clamp(doubles2[7] / Math.max(1.0E-6, doubles2[8]), 0.0, 0.9)
        );
    }

    private static double[] runBatch(
        ExecutorService executorService, Worker[] helpers, float[][] floats, List<NeuroDataset.Sequence> helpers2, int[] ints, int i, int i2, boolean flag
    ) {
        int i3 = i2 - i;
        int i4 = Math.max(2, (i3 + helpers.length - 1) / helpers.length);
        List<Callable<double[]>> callables = new ArrayList<>(helpers.length);

        for (int j = 0; j < helpers.length; j++) {
            int i5 = i + j * i4;
            int i6 = Math.min(i2, i5 + i4);
            if (i5 >= i6) {
                break;
            }

            Worker helper = helpers[j];
            callables.add(() -> helper.runShard(floats, helpers2, ints, i5, i6, flag));
        }

        double[] doubles = new double[2];

        try {
            for (Future<double[]> future : executorService.invokeAll(callables)) {
                double[] doubles2 = future.get();
                doubles[0] += doubles2[0];
                doubles[1] += doubles2[1];
            }

            return doubles;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CancellationException("training interrupted");
        } catch (ExecutionException exception2) {
            throw new IllegalStateException(exception2.getCause());
        }
    }

    private static SimulationResult simulate(NeuroBrain neuroBrain, List<List<NeuroFrame>> neuroFrames, long l) {
        NeuroPolicy neuroPolicy = new NeuroPolicy(neuroBrain);
        NeuroMotor neuroMotor = new NeuroMotor(new Random(l));
        NeuroFeatures neuroFeatures = new NeuroFeatures();
        float gridStep = NeuroLimits.gridStep(0.5F);
        long l2 = 0L;
        long l3 = 0L;
        long l4 = 0L;
        int i = Math.max(1, neuroFrames.size() / SIMULATION_BLOCKS);

        for (int j = 0; j < neuroFrames.size(); j += i) {
            List<NeuroFrame> neuroFrames2 = (List)neuroFrames.get(j);
            neuroPolicy.reset();
            neuroMotor.reset();
            neuroFeatures.reset();
            float yaw = neuroFrames2.get(0).yaw();
            float pitch = neuroFrames2.get(0).pitch();

            for (int k = 0; k + 1 < neuroFrames2.size(); k++) {
                NeuroFrame neuroFrame = neuroFrames2.get(k).withRotation(yaw, pitch);
                NeuroFrame neuroFrame2 = neuroFrames2.get(k + 1);
                neuroFeatures.observe(neuroFrame);
                neuroPolicy.observe(neuroFeatures.policyInputs());
                float[] floats = NeuroFeatures.aimAngles(neuroFrame, neuroPolicy.aimHeight());
                boolean flag = neuroFrame.cooldown() >= ATTACK_COOLDOWN && NeuroDataset.reach(neuroFrame) <= ATTACK_REACH;
                float[] floats2 = neuroMotor.choose(
                    neuroPolicy,
                    yaw,
                    pitch,
                    neuroFeatures.errorYaw(),
                    neuroFeatures.errorPitch(),
                    NeuroFeatures.wrap(floats[0] - yaw),
                    floats[1] - pitch,
                    neuroBrain.style(),
                    gridStep,
                    flag,
                    (yaw2, pitch2) -> NeuroFeatures.rayHit(neuroFrame2.withRotation(yaw2, pitch2)) != null
                );
                yaw += floats2[0];
                pitch = Math.clamp(pitch + floats2[1], -90.0F, 90.0F);
                l4++;
                if (NeuroFeatures.rayHit(neuroFrame2.withRotation(yaw, pitch)) != null) {
                    l2++;
                }

                if (NeuroFeatures.rayHit(neuroFrame2) != null) {
                    l3++;
                }
            }
        }

        return new SimulationResult((float)l2 / (float)Math.max(1L, l4), (float)l3 / (float)Math.max(1L, l4));
    }

    private static void applyAdamStep(
        NeuroNetwork.Shape shape, float[][] floats, float[][] floats2, float[][] floats3, float[][] floats4, float f, float f2, long l
    ) {
        double d = 0.0;

        for (float[] floats5 : floats2) {
            for (int i = 0; i < floats5.length; i++) {
                floats5[i] /= f;
                d += floats5[i] * floats5[i];
            }
        }

        float f3 = (float)Math.sqrt(d);
        float f4 = f3 > 1.0F ? 1.0F / f3 : 1.0F;
        float f5 = 1.0F - (float)Math.pow(0.9F, l);
        float f6 = 1.0F - (float)Math.pow(0.98F, l);

        for (int j = 0; j < floats.length; j++) {
            float f7 = shape.decays(j) ? WEIGHT_DECAY : 0.0F;
            float[] floats6 = floats[j];
            float[] floats7 = floats2[j];
            float[] floats8 = floats3[j];
            float[] floats9 = floats4[j];

            for (int k = 0; k < floats6.length; k++) {
                float f8 = floats7[k] * f4;
                floats8[k] = 0.9F * floats8[k] + 0.100000024F * f8;
                floats9[k] = 0.98F * floats9[k] + 0.01999998F * f8 * f8;
                floats6[k] -= f2 * (floats8[k] / f5 / ((float)Math.sqrt(floats9[k] / f6) + ADAM_EPSILON) + f7 * floats6[k]);
                floats7[k] = 0.0F;
            }
        }
    }

    private static void collectGradients(Worker[] helpers, float[][] floats) {
        for (Worker helper : helpers) {
            for (int i = 0; i < floats.length; i++) {
                float[] floats2 = helper.gradients[i];
                float[] floats3 = floats[i];

                for (int j = 0; j < floats2.length; j++) {
                    floats3[j] += floats2[j];
                    floats2[j] = 0.0F;
                }
            }
        }
    }

    private static void blendAverage(float[][] floats, float[][] floats2, float f) {
        for (int i = 0; i < floats.length; i++) {
            for (int j = 0; j < floats[i].length; j++) {
                floats[i][j] = f * floats[i][j] + (1.0F - f) * floats2[i][j];
            }
        }
    }

    private static float[][] zerosLike(float[][] floats) {
        float[][] floats2 = new float[floats.length][];

        for (int i = 0; i < floats.length; i++) {
            floats2[i] = new float[floats[i].length];
        }

        return floats2;
    }

    private static float[][] deepCopy(float[][] floats) {
        float[][] floats2 = new float[floats.length][];

        for (int i = 0; i < floats.length; i++) {
            floats2[i] = floats[i].clone();
        }

        return floats2;
    }

    private static void copyInto(float[][] floats, float[][] floats2) {
        for (int i = 0; i < floats2.length; i++) {
            System.arraycopy(floats2[i], 0, floats[i], 0, floats2[i].length);
        }
    }

    private static void shuffle(int[] ints, Random random) {
        for (int i = ints.length - 1; i > 0; i--) {
            int i2 = random.nextInt(i + 1);
            int i3 = ints[i];
            ints[i] = ints[i2];
            ints[i2] = i3;
        }
    }

    private static Thread createWorkerThread(Runnable action) {
        Thread thread = new Thread(null, action, "zelesta-neuro-trainer", STACK_BYTES);
        thread.setDaemon(true);
        thread.setPriority(1);
        return thread;
    }

    @Environment(EnvType.CLIENT)
    private record Evaluation(float loss, float stepError, float baselineError, float aimError, float timingAccuracy, float noiseCorrelation) {
    }

    @Environment(EnvType.CLIENT)
    public record Request(Mode mode) {
    }

    @Environment(EnvType.CLIENT)
    private record SimulationResult(float onTarget, float humanOnTarget) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Worker {
        static final int METRICS = 9;
        private final NeuroNetwork.Shape shape;
        private final NeuroGraph neuroGraph = new NeuroGraph(true);
        private final NeuroGraph evaluationGraph = new NeuroGraph(false);
        final float[][] gradients;
        final double[] metrics = new double[9];
        private final List<NeuroGraph.Node> losses = new ArrayList<>();
        private final Random random;
        private float[] targetSteps = new float[0];
        private float[] stepWeights = new float[0];
        private float[] targetAims = new float[0];
        private float[] aimWeights = new float[0];
        private float[] targetAttacks = new float[0];
        private float[] attackWeights = new float[0];
        private float[] previousYawErrors = new float[0];

        Worker(NeuroNetwork.Shape shape, long l) {
            this.random = new Random(l);
            this.shape = shape;
            int[][] dimensions = shape.dimensions();
            this.gradients = new float[dimensions.length][];

            for (int i = 0; i < dimensions.length; i++) {
                this.gradients[i] = new float[dimensions[i][0] * dimensions[i][1]];
            }
        }

        void clearMetrics() {
            Arrays.fill(this.metrics, 0.0);
        }

        double[] runShard(float[][] floats, List<NeuroDataset.Sequence> helpers, int[] ints, int i, int i2, boolean flag) {
            int rows = i2 - i;
            this.ensureCapacity(rows);
            NeuroGraph neuroGraph = flag ? this.neuroGraph : this.evaluationGraph;
            neuroGraph.clear();
            this.losses.clear();
            NeuroGraph.Node[] helpers2 = NeuroNetwork.bind(neuroGraph, this.shape, floats, flag ? this.gradients : null);
            NeuroNetwork.RecurrentState helper = NeuroNetwork.start(neuroGraph, this.shape, rows);
            int i4 = 0;

            for (int j = 0; j < rows; j++) {
                i4 = Math.max(i4, helpers.get(ints[i + j]).length);
            }

            Arrays.fill(this.previousYawErrors, 0, rows, Float.NaN);
            double d = 0.0;

            for (int k = 0; k < i4; k++) {
                NeuroGraph.Node helper2 = neuroGraph.input(rows, 54);

                for (int l = 0; l < rows; l++) {
                    NeuroDataset.Sequence helper3 = helpers.get(ints[i + l]);
                    if (k < helper3.length) {
                        System.arraycopy(helper3.inputs, k * 54, helper2.outputs, l * 54, 54);
                        if (flag) {
                            this.addInputNoise(helper2.outputs, l * 54);
                        }
                    } else {
                        Arrays.fill(helper2.outputs, l * 54, (l + 1) * 54, 0.0F);
                    }
                }

                NeuroGraph.Node output = NeuroNetwork.step(neuroGraph, this.shape, helpers2, helper2, helper).output();
                if (k >= 8) {
                    for (int m = 0; m < rows; m++) {
                        NeuroDataset.Sequence helper4 = helpers.get(ints[i + m]);
                        boolean flag2 = k < helper4.length;
                        this.targetSteps[m * 2] = flag2 ? helper4.steps[k * 2] : 0.0F;
                        this.targetSteps[m * 2 + 1] = flag2 ? helper4.steps[k * 2 + 1] : 0.0F;
                        this.stepWeights[m] = flag2 ? helper4.stepWeights[k] : 0.0F;
                        this.targetAims[m * 2] = flag2 ? helper4.aims[k * 2] : 0.0F;
                        this.targetAims[m * 2 + 1] = flag2 ? helper4.aims[k * 2 + 1] : 0.0F;
                        this.aimWeights[m] = flag2 ? helper4.aimMask[k] : 0.0F;
                        this.targetAttacks[m] = flag2 ? helper4.attacks[k] : 0.0F;
                        this.attackWeights[m] = flag2 ? helper4.attackMask[k] : 0.0F;
                        d += this.stepWeights[m];
                    }

                    this.losses.add(neuroGraph.mixtureLoss(output, 3, this.targetSteps, this.stepWeights, 0, 1.0F));
                    this.losses.add(neuroGraph.regressionLoss(output, 15, 2, this.targetAims, this.aimWeights, 0, 2.0F, AIM_LOSS_DELTA));
                    this.losses.add(neuroGraph.binaryLoss(output, 17, this.targetAttacks, this.attackWeights, 0, 0.5F));
                    if (!flag) {
                        this.accumulateMetrics(output, rows);
                    }
                }
            }

            if (flag) {
                neuroGraph.backward(this.losses);
            }

            double d2 = 0.0;

            for (NeuroGraph.Node loss : this.losses) {
                d2 += loss.outputs[0];
            }

            return new double[]{d2, d};
        }

        private void accumulateMetrics(NeuroGraph.Node helper, int i) {
            for (int j = 0; j < i; j++) {
                if (!(this.stepWeights[j] > 0.0F)) {
                    this.previousYawErrors[j] = Float.NaN;
                } else {
                    int i2 = 0;

                    for (int k = 1; k < 3; k++) {
                        if (helper.get(j, k) > helper.get(j, i2)) {
                            i2 = k;
                        }
                    }

                    for (int l = 0; l < 2; l++) {
                        float f = helper.get(j, 3 + 2 * i2 + l);
                        float f2 = this.targetSteps[j * 2 + l];
                        this.metrics[0] += Math.abs(NeuroFeatures.unsquash(f) - NeuroFeatures.unsquash(f2)) * 0.5;
                        this.metrics[2] += Math.abs(NeuroFeatures.unsquash(f2)) * 0.5;
                    }

                    this.metrics[1]++;
                    float f3 = this.targetSteps[j * 2] - helper.get(j, 3 + 2 * i2);
                    if (!Float.isNaN(this.previousYawErrors[j])) {
                        this.metrics[7] += f3 * this.previousYawErrors[j];
                        this.metrics[8] += f3 * f3;
                    }

                    this.previousYawErrors[j] = f3;
                }

                if (this.aimWeights[j] > 0.0F) {
                    this.metrics[3] += Math.hypot(helper.get(j, 15) - this.targetAims[j * 2], helper.get(j, 16) - this.targetAims[j * 2 + 1]);
                    this.metrics[4]++;
                }

                if (this.attackWeights[j] > 0.0F) {
                    boolean flag = helper.get(j, 17) > 0.0F;
                    if (flag == this.targetAttacks[j] > 0.5F) {
                        this.metrics[5]++;
                    }

                    this.metrics[6]++;
                }
            }
        }

        private void addInputNoise(float[] floats, int i) {
            for (int j = 0; j < 54; j++) {
                floats[i + j] += 0.05F * (float)this.random.nextGaussian();
            }
        }

        private void ensureCapacity(int i) {
            if (this.stepWeights.length < i) {
                this.targetSteps = new float[i * 2];
                this.stepWeights = new float[i];
                this.targetAims = new float[i * 2];
                this.aimWeights = new float[i];
                this.targetAttacks = new float[i];
                this.attackWeights = new float[i];
                this.previousYawErrors = new float[i];
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Mode {
        FAST(48, 64, 4, 12, 5, 0.003F),
        STANDARD(64, 96, 4, 16, 12, 0.002F),
        LARGE(96, 160, 8, 20, 25, 0.0012F);

        final int embed;
        final int hidden;
        final int heads;
        final int window;
        public final int minutes;
        final float rate;

        private Mode(int embed, int hidden, int heads, int window, int minutes, float rate) {
            this.embed = embed;
            this.hidden = hidden;
            this.heads = heads;
            this.window = window;
            this.minutes = minutes;
            this.rate = rate;
        }

        public static Mode forFrames(int i) {
            float f = i / 1200.0F;
            if (f < STANDARD_MODE_MINUTES) {
                return FAST;
            } else {
                return f < LARGE_MODE_MINUTES ? STANDARD : LARGE;
            }
        }

        NeuroNetwork.Shape shape() {
            return new NeuroNetwork.Shape(54, this.embed, this.hidden, this.heads, this.window);
        }
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    public interface PublishFunction {
        void publish(String text, String text2, String text3, float f);
    }
}
