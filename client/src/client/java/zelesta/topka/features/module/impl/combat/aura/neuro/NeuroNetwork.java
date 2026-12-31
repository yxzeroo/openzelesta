package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.Arrays;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class NeuroNetwork {
    static final int CONV_TAPS = 4;
    static final int MIXTURES = 3;
    static final int MIXTURE_WIDTH = 15;
    static final int AIM_OUTPUT = 15;
    static final int ATTACK_OUTPUT = 17;
    static final int OUTPUTS = 18;
    private static final int EMBED_WEIGHT = 0;
    private static final int EMBED_BIAS = 1;
    private static final int EMBED_NORM = 2;
    private static final int CONV_WEIGHT = 3;
    private static final int CONV_BIAS = 4;
    private static final int GRU_INPUT_WEIGHT = 5;
    private static final int GRU_HIDDEN_WEIGHT = 6;
    private static final int GRU_BIAS = 7;
    private static final int GRU_CANDIDATE_BIAS = 8;
    private static final int MEMORY_WEIGHT = 9;
    private static final int MEMORY_BIAS = 10;
    private static final int GATE_WEIGHT = 11;
    private static final int GATE_BIAS = 12;
    private static final int CONTEXT_NORM = 13;
    private static final int ATTENTION_PROJECTION = 14;
    private static final int ATTENTION_DECAY = 15;
    private static final int ATTENTION_OUTPUT = 16;
    private static final int FEED_FORWARD_NORM = 17;
    private static final int FEED_FORWARD_INPUT = 18;
    private static final int FEED_FORWARD_OUTPUT = 19;
    private static final int HEAD_NORM = 20;
    private static final int HEAD_WEIGHT = 21;
    private static final int HEAD_BIAS = 22;
    static final int PARAMETER_TENSORS = 23;

    private NeuroNetwork() {
    }

    static float[][] initialize(Shape shape, Random random) {
        int[][] dimensions = shape.dimensions();
        float[][] floats = new float[23][];

        for (int i = 0; i < 23; i++) {
            int i2 = dimensions[i][0];
            int i3 = dimensions[i][1];
            float[] floats2 = new float[i2 * i3];
            floats[i] = floats2;
            if (i2 > 1 && i != 3 && i != 15) {
                float f = (float)Math.sqrt(6.0 / (i2 + i3)) * initScale(i);

                for (int j = 0; j < floats2.length; j++) {
                    floats2[j] = (random.nextFloat() * 2.0F - 1.0F) * f;
                }
            }
        }

        Arrays.fill(floats[2], 1.0F);
        Arrays.fill(floats[13], 1.0F);
        Arrays.fill(floats[17], 1.0F);
        Arrays.fill(floats[20], 1.0F);

        for (int k = 0; k < shape.embed(); k++) {
            floats[3][k] = 1.0F;

            for (int l = 1; l < 4; l++) {
                floats[3][l * shape.embed() + k] = (random.nextFloat() * 2.0F - 1.0F) * 0.1F;
            }
        }

        for (int m = 0; m < shape.hidden(); m++) {
            floats[10][shape.hidden() + m] = -2.0F;
        }

        for (int n = 0; n < shape.heads(); n++) {
            for (int j2 = 0; j2 < shape.window(); j2++) {
                floats[15][n * shape.window() + j2] = -0.1F * j2 * (n + 1) / shape.heads();
            }
        }

        for (int i4 = 0; i4 < 3; i4++) {
            floats[22][9 + 2 * i4] = -1.0F;
            floats[22][9 + 2 * i4 + 1] = -1.0F;
        }

        floats[22][16] = 0.9F;
        return floats;
    }

    private static float initScale(int i) {
        return switch (i) {
            case 16, 19 -> 0.5F;
            case 21 -> 0.1F;
            default -> 1.0F;
        };
    }

    static NeuroGraph.Node[] bind(NeuroGraph neuroGraph, Shape shape, float[][] floats, float[][] floats2) {
        int[][] dimensions = shape.dimensions();
        NeuroGraph.Node[] helpers = new NeuroGraph.Node[23];

        for (int i = 0; i < 23; i++) {
            helpers[i] = neuroGraph.param(floats[i], floats2 == null ? null : floats2[i], dimensions[i][0], dimensions[i][1]);
        }

        return helpers;
    }

    static RecurrentState start(NeuroGraph neuroGraph, Shape shape, int i) {
        RecurrentState helper = new RecurrentState(shape.window());

        for (int j = 0; j < helper.history.length; j++) {
            helper.history[j] = neuroGraph.zeros(i, shape.embed());
        }

        helper.recurrent = neuroGraph.zeros(i, shape.hidden());
        helper.state = neuroGraph.zeros(i, shape.hidden());
        return helper;
    }

    static StepResult step(NeuroGraph neuroGraph, Shape shape, NeuroGraph.Node[] helpers, NeuroGraph.Node helper, RecurrentState helper2) {
        int hidden = shape.hidden();
        NeuroGraph.Node silu = neuroGraph.silu(neuroGraph.rmsNorm(neuroGraph.addRow(neuroGraph.matmul(helper, helpers[0]), helpers[1]), helpers[2]));
        NeuroGraph.Node helper4 = neuroGraph.mulRow(silu, helpers[3], 0);

        for (int i = 1; i < 4; i++) {
            helper4 = neuroGraph.add(helper4, neuroGraph.mulRow(helper2.history[i - 1], helpers[3], i));
        }

        helper4 = neuroGraph.silu(neuroGraph.addRow(helper4, helpers[4]));
        System.arraycopy(helper2.history, 0, helper2.history, 1, helper2.history.length - 1);
        helper2.history[0] = silu;
        NeuroGraph.Node helper5 = neuroGraph.addRow(neuroGraph.matmul(helper4, helpers[GRU_INPUT_WEIGHT]), helpers[GRU_BIAS]);
        NeuroGraph.Node helper6 = neuroGraph.matmul(helper2.recurrent, helpers[GRU_HIDDEN_WEIGHT]);
        NeuroGraph.Node sigmoid = neuroGraph.sigmoid(neuroGraph.add(neuroGraph.slice(helper5, 0, hidden), neuroGraph.slice(helper6, 0, hidden)));
        NeuroGraph.Node helper8 = neuroGraph.sigmoid(neuroGraph.add(neuroGraph.slice(helper5, hidden, hidden), neuroGraph.slice(helper6, hidden, hidden)));
        NeuroGraph.Node tanh = neuroGraph.tanh(
            neuroGraph.add(neuroGraph.slice(helper5, 2 * hidden, hidden), neuroGraph.mul(sigmoid, neuroGraph.addRow(neuroGraph.slice(helper6, 2 * hidden, hidden), helpers[GRU_CANDIDATE_BIAS])))
        );
        helper2.recurrent = neuroGraph.lerp(helper2.recurrent, tanh, helper8);
        NeuroGraph.Node helper10 = neuroGraph.addRow(neuroGraph.matmul(helper4, helpers[9]), helpers[10]);
        helper2.state = neuroGraph.lerp(helper2.state, neuroGraph.slice(helper10, 0, hidden), neuroGraph.sigmoid(neuroGraph.slice(helper10, hidden, hidden)));
        NeuroGraph.Node helper11 = neuroGraph.silu(neuroGraph.addRow(neuroGraph.matmul(helper4, helpers[GATE_WEIGHT]), helpers[GATE_BIAS]));
        NeuroGraph.Node helper12 = neuroGraph.add(helper2.recurrent, neuroGraph.mul(helper2.state, helper11));
        NeuroGraph.Node helper13 = neuroGraph.matmul(neuroGraph.rmsNorm(helper12, helpers[13]), helpers[ATTENTION_PROJECTION]);
        helper2.push(neuroGraph.slice(helper13, hidden, hidden), neuroGraph.slice(helper13, 2 * hidden, hidden));
        NeuroGraph.Node helper14 = neuroGraph.attention(neuroGraph.slice(helper13, 0, hidden), helper2.keys, helper2.values, helper2.historyLength, helpers[15]);
        NeuroGraph.Node helper15 = neuroGraph.add(helper12, neuroGraph.matmul(helper14, helpers[16]));
        NeuroGraph.Node helper16 = neuroGraph.matmul(neuroGraph.rmsNorm(helper15, helpers[17]), helpers[18]);
        NeuroGraph.Node helper17 = neuroGraph.mul(neuroGraph.silu(neuroGraph.slice(helper16, 0, 2 * hidden)), neuroGraph.slice(helper16, 2 * hidden, 2 * hidden));
        NeuroGraph.Node trunk = neuroGraph.add(helper15, neuroGraph.matmul(helper17, helpers[19]));
        NeuroGraph.Node output = neuroGraph.addRow(neuroGraph.matmul(neuroGraph.rmsNorm(trunk, helpers[20]), helpers[21]), helpers[22]);
        return new StepResult(output, trunk);
    }

    @Environment(EnvType.CLIENT)
    record StepResult(NeuroGraph.Node output, NeuroGraph.Node trunk) {
    }

    @Environment(EnvType.CLIENT)
    static final class RecurrentState {
        final NeuroGraph.Node[] history = new NeuroGraph.Node[3];
        final NeuroGraph.Node[] keys;
        final NeuroGraph.Node[] values;
        NeuroGraph.Node recurrent;
        NeuroGraph.Node state;
        int historyLength;

        RecurrentState(int i) {
            this.keys = new NeuroGraph.Node[i];
            this.values = new NeuroGraph.Node[i];
        }

        void push(NeuroGraph.Node helper, NeuroGraph.Node helper2) {
            if (this.historyLength == this.keys.length) {
                System.arraycopy(this.keys, 1, this.keys, 0, this.historyLength - 1);
                System.arraycopy(this.values, 1, this.values, 0, this.historyLength - 1);
                this.historyLength--;
            }

            this.keys[this.historyLength] = helper;
            this.values[this.historyLength] = helper2;
            this.historyLength++;
        }
    }

    @Environment(EnvType.CLIENT)
    record Shape(int features, int embed, int hidden, int heads, int window) {
        int[][] dimensions() {
            int hidden = this.hidden;
            return new int[][]{
                {this.features, this.embed},
                {1, this.embed},
                {1, this.embed},
                {4, this.embed},
                {1, this.embed},
                {this.embed, 3 * hidden},
                {hidden, 3 * hidden},
                {1, 3 * hidden},
                {1, hidden},
                {this.embed, 2 * hidden},
                {1, 2 * hidden},
                {this.embed, hidden},
                {1, hidden},
                {1, hidden},
                {hidden, 3 * hidden},
                {this.heads, this.window},
                {hidden, hidden},
                {1, hidden},
                {hidden, 4 * hidden},
                {2 * hidden, hidden},
                {1, hidden},
                {hidden, 18},
                {1, 18}
            };
        }

        boolean decays(int i) {
            int[] ints = this.dimensions()[i];
            return ints[0] > 1 && i != 3 && i != 15;
        }

        int parameterCount() {
            int i = 0;

            for (int[] dimension : this.dimensions()) {
                i += dimension[0] * dimension[1];
            }

            return i;
        }
    }
}
