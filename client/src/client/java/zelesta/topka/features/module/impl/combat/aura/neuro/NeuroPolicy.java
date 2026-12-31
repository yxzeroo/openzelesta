package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.Arrays;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class NeuroPolicy {
    private static final float MIN_AIM_HEIGHT = 0.5F;
    private static final float MAX_AIM_HEIGHT = 0.95F;
    private static final float MAX_AIM_LATERAL = 0.35F;
    private final NeuroBrain neuroBrain;
    private final NeuroNetwork.Shape shape;
    private final NeuroGraph neuroGraph = new NeuroGraph(false);
    private final float[][] embeddingHistory;
    private final float[] recurrentState;
    private final float[] hiddenState;
    private final float[][] attentionKeys;
    private final float[][] attentionValues;
    private final float[] rawOutputs = new float[18];
    private final float[] hiddenOutputs;
    private final float[] mixtureWeights = new float[3];
    private final float[] scaledFeatures;
    private final int[] shapeDimensions;
    private boolean nativeAvailable = NeuroNative.LOADED;
    private int historyLength;

    public NeuroPolicy(NeuroBrain neuroBrain) {
        this.neuroBrain = neuroBrain;
        this.shape = neuroBrain.shape();
        this.embeddingHistory = new float[3][this.shape.embed()];
        this.recurrentState = new float[this.shape.hidden()];
        this.hiddenState = new float[this.shape.hidden()];
        this.attentionKeys = new float[this.shape.window()][this.shape.hidden()];
        this.attentionValues = new float[this.shape.window()][this.shape.hidden()];
        this.hiddenOutputs = new float[this.shape.hidden()];
        this.scaledFeatures = new float[this.shape.features()];
        this.shapeDimensions = new int[]{this.shape.features(), this.shape.embed(), this.shape.hidden(), this.shape.heads(), this.shape.window()};
    }

    public void reset() {
        for (float[] floats : this.embeddingHistory) {
            Arrays.fill(floats, 0.0F);
        }

        Arrays.fill(this.recurrentState, 0.0F);
        Arrays.fill(this.hiddenState, 0.0F);
        this.historyLength = 0;
    }

    public void observe(float[] floats) {
        if (this.nativeAvailable) {
            try {
                this.stepNative(floats);
            } catch (IllegalArgumentException | UnsatisfiedLinkError throwable) {
                this.nativeAvailable = false;
                this.stepInterpreted(floats);
            }
        } else {
            this.stepInterpreted(floats);
        }

        float negativeInfinity = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < 3; i++) {
            negativeInfinity = Math.max(negativeInfinity, this.rawOutputs[i]);
        }

        float f = 0.0F;

        for (int j = 0; j < 3; j++) {
            this.mixtureWeights[j] = (float)Math.exp(this.rawOutputs[j] - negativeInfinity);
            f += this.mixtureWeights[j];
        }

        for (int k = 0; k < 3; k++) {
            this.mixtureWeights[k] /= f;
        }
    }

    private void stepNative(float[] floats) {
        this.neuroBrain.scaler().applyInto(floats, 0, this.scaledFeatures, 0);
        this.historyLength = NeuroNative.step(
            this.shapeDimensions,
            this.scaledFeatures,
            this.embeddingHistory,
            this.recurrentState,
            this.hiddenState,
            this.attentionKeys,
            this.attentionValues,
            this.historyLength,
            this.rawOutputs,
            this.hiddenOutputs
        );
    }

    private void stepInterpreted(float[] floats) {
        NeuroGraph neuroGraph = this.neuroGraph;
        neuroGraph.clear();
        NeuroGraph.Node[] helpers = NeuroNetwork.bind(neuroGraph, this.shape, this.neuroBrain.parameters(), null);
        NeuroNetwork.RecurrentState helper = new NeuroNetwork.RecurrentState(this.shape.window());

        for (int i = 0; i < this.embeddingHistory.length; i++) {
            helper.history[i] = neuroGraph.constant(this.embeddingHistory[i], 1, this.shape.embed());
        }

        helper.recurrent = neuroGraph.constant(this.recurrentState, 1, this.shape.hidden());
        helper.state = neuroGraph.constant(this.hiddenState, 1, this.shape.hidden());

        for (int j = 0; j < this.historyLength; j++) {
            helper.push(
                neuroGraph.constant(this.attentionKeys[j], 1, this.shape.hidden()), neuroGraph.constant(this.attentionValues[j], 1, this.shape.hidden())
            );
        }

        NeuroGraph.Node helper2 = neuroGraph.input(1, this.shape.features());
        this.neuroBrain.scaler().applyInto(floats, 0, helper2.outputs, 0);
        NeuroNetwork.StepResult data = NeuroNetwork.step(neuroGraph, this.shape, helpers, helper2, helper);

        for (int k = 0; k < this.embeddingHistory.length; k++) {
            System.arraycopy(helper.history[k].outputs, 0, this.embeddingHistory[k], 0, this.shape.embed());
        }

        System.arraycopy(helper.recurrent.outputs, 0, this.recurrentState, 0, this.shape.hidden());
        System.arraycopy(helper.state.outputs, 0, this.hiddenState, 0, this.shape.hidden());
        this.historyLength = helper.historyLength;

        for (int l = 0; l < this.historyLength; l++) {
            System.arraycopy(helper.keys[l].outputs, 0, this.attentionKeys[l], 0, this.shape.hidden());
            System.arraycopy(helper.values[l].outputs, 0, this.attentionValues[l], 0, this.shape.hidden());
        }

        System.arraycopy(data.output().outputs, 0, this.rawOutputs, 0, 18);
    }

    public float aimHeight() {
        return Math.clamp(this.rawOutputs[16], MIN_AIM_HEIGHT, MAX_AIM_HEIGHT);
    }

    public float aimLateral() {
        return Math.clamp(this.rawOutputs[15], -0.35F, MAX_AIM_LATERAL);
    }

    public float attackProbability() {
        return NeuroGraph.sigmoid(this.rawOutputs[17]);
    }

    float mean(int i, int i2) {
        return this.rawOutputs[3 + 2 * i + i2];
    }

    float logStd(int i, int i2) {
        return Math.clamp(this.rawOutputs[9 + 2 * i + i2], -5.0F, 1.5F);
    }

    int sampleComponent(Random random) {
        float f = random.nextFloat();

        for (int i = 0; i < 2; i++) {
            f -= this.mixtureWeights[i];
            if (f < 0.0F) {
                return i;
            }
        }

        return 2;
    }

    float step(int i, int i2, float f) {
        return NeuroFeatures.unsquash(this.mean(i, i2) + (float)Math.exp(this.logStd(i, i2)) * f);
    }
}
