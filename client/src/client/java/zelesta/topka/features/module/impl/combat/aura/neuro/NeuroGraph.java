package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class NeuroGraph {
    private static final float RMS_EPSILON = 1.0E-5F;
    private static final float HALF_LOG_TWO_PI = 0.9189385F;
    static final float MIN_LOG_STD = -5.0F;
    static final float MAX_LOG_STD = 1.5F;
    private final boolean trackGradients;
    private final List<Node> nodePool = new ArrayList<>();
    private final List<float[]> bufferPool = new ArrayList<>();
    private int nodeCount;
    private int bufferCount;

    NeuroGraph(boolean trackGradients) {
        this.trackGradients = trackGradients;
    }

    void clear() {
        this.nodeCount = 0;
        this.bufferCount = 0;
    }

    Node input(int rows, int cols) {
        return this.newNode(Type.INPUT, rows, cols, null, null, null);
    }

    Node constant(float[] floats, int rows, int cols) {
        Node helper = this.input(rows, cols);
        System.arraycopy(floats, 0, helper.outputs, 0, rows * cols);
        return helper;
    }

    Node zeros(int rows, int cols) {
        Node helper = this.input(rows, cols);
        Arrays.fill(helper.outputs, 0, rows * cols, 0.0F);
        return helper;
    }

    Node param(float[] outputs, float[] floats2, int rows, int cols) {
        Node allocateNode = this.allocateNode();
        allocateNode.operation = Type.PARAM;
        allocateNode.rows = rows;
        allocateNode.cols = cols;
        allocateNode.firstOperand = allocateNode.secondOperand = allocateNode.thirdOperand = null;
        allocateNode.keys = allocateNode.values = null;
        allocateNode.outputs = outputs;
        allocateNode.tracked = this.trackGradients && floats2 != null;
        allocateNode.grad = allocateNode.tracked ? floats2 : null;
        return allocateNode;
    }

    Node matmul(Node helper, Node secondOperand) {
        Node node = this.newNode(Type.MATMUL, helper.rows, secondOperand.cols, helper, secondOperand, null);
        int cols = helper.cols;
        int cols2 = secondOperand.cols;
        float[] outputs = helper.outputs;
        float[] outputs2 = secondOperand.outputs;
        float[] outputs3 = node.outputs;

        for (int i = 0; i < helper.rows; i++) {
            int i2 = i * cols2;
            Arrays.fill(outputs3, i2, i2 + cols2, 0.0F);
            int i3 = i * cols;

            for (int j = 0; j < cols; j++) {
                float f = outputs[i3 + j];
                if (f != 0.0F) {
                    int i4 = j * cols2;

                    for (int k = 0; k < cols2; k++) {
                        outputs3[i2 + k] += f * outputs2[i4 + k];
                    }
                }
            }
        }

        return node;
    }

    Node addRow(Node helper, Node secondOperand) {
        Node node = this.newNode(Type.ADD_ROW, helper.rows, helper.cols, helper, secondOperand, null);
        int cols = helper.cols;

        for (int i = 0; i < helper.rows; i++) {
            for (int j = 0; j < cols; j++) {
                node.outputs[i * cols + j] = helper.outputs[i * cols + j] + secondOperand.outputs[j];
            }
        }

        return node;
    }

    Node add(Node helper, Node secondOperand) {
        Node node = this.newNode(Type.ADD, helper.rows, helper.cols, helper, secondOperand, null);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = helper.outputs[i] + secondOperand.outputs[i];
        }

        return node;
    }

    Node mul(Node helper, Node secondOperand) {
        Node node = this.newNode(Type.MUL, helper.rows, helper.cols, helper, secondOperand, null);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = helper.outputs[i] * secondOperand.outputs[i];
        }

        return node;
    }

    Node mulRow(Node helper, Node secondOperand, int i) {
        Node node = this.newNode(Type.MUL_ROW, helper.rows, helper.cols, helper, secondOperand, null);
        node.offset = i * helper.cols;
        int cols = helper.cols;

        for (int j = 0; j < helper.rows; j++) {
            for (int k = 0; k < cols; k++) {
                node.outputs[j * cols + k] = helper.outputs[j * cols + k] * secondOperand.outputs[node.offset + k];
            }
        }

        return node;
    }

    Node sigmoid(Node helper) {
        Node node = this.newNode(Type.SIGMOID, helper.rows, helper.cols, helper, null, null);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = sigmoid(helper.outputs[i]);
        }

        return node;
    }

    Node tanh(Node helper) {
        Node node = this.newNode(Type.TANH, helper.rows, helper.cols, helper, null, null);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = (float)Math.tanh(helper.outputs[i]);
        }

        return node;
    }

    Node silu(Node helper) {
        Node node = this.newNode(Type.SILU, helper.rows, helper.cols, helper, null, null);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = helper.outputs[i] * sigmoid(helper.outputs[i]);
        }

        return node;
    }

    Node lerp(Node helper, Node secondOperand, Node thirdOperand) {
        Node node = this.newNode(Type.LERP, helper.rows, helper.cols, helper, secondOperand, thirdOperand);
        int i = 0;

        for (int j = helper.rows * helper.cols; i < j; i++) {
            node.outputs[i] = helper.outputs[i] + thirdOperand.outputs[i] * (secondOperand.outputs[i] - helper.outputs[i]);
        }

        return node;
    }

    Node rmsNorm(Node helper, Node secondOperand) {
        Node node = this.newNode(Type.RMS_NORM, helper.rows, helper.cols, helper, secondOperand, null);
        node.cache = this.allocateBuffer(helper.rows, false);
        int cols = helper.cols;

        for (int i = 0; i < helper.rows; i++) {
            float f = 0.0F;

            for (int j = 0; j < cols; j++) {
                f += helper.outputs[i * cols + j] * helper.outputs[i * cols + j];
            }

            float f2 = 1.0F / (float)Math.sqrt(f / cols + RMS_EPSILON);
            node.cache[i] = f2;

            for (int k = 0; k < cols; k++) {
                node.outputs[i * cols + k] = helper.outputs[i * cols + k] * f2 * secondOperand.outputs[k];
            }
        }

        return node;
    }

    Node slice(Node helper, int offset, int cols) {
        Node node = this.newNode(Type.SLICE, helper.rows, cols, helper, null, null);
        node.offset = offset;

        for (int j = 0; j < helper.rows; j++) {
            System.arraycopy(helper.outputs, j * helper.cols + offset, node.outputs, j * cols, cols);
        }

        return node;
    }

    Node attention(Node helper, Node[] helpers, Node[] helpers2, int offset, Node secondOperand) {
        Node node = this.newNode(Type.ATTENTION, helper.rows, helper.cols, helper, secondOperand, null);
        node.keys = Arrays.copyOf(helpers, offset);
        node.values = Arrays.copyOf(helpers2, offset);

        for (int i = 0; i < offset; i++) {
            node.tracked = node.tracked | (helpers[i].tracked || helpers2[i].tracked);
        }

        if (node.tracked && node.grad == null) {
            node.grad = this.allocateBuffer(node.rows * node.cols, true);
        }

        int rows = secondOperand.rows;
        int cols = secondOperand.cols;
        int cols2 = helper.cols;
        int i2 = cols2 / rows;
        float f = 1.0F / (float)Math.sqrt(i2);
        node.cache = this.allocateBuffer(helper.rows * rows * offset, false);
        node.offset = offset;
        Arrays.fill(node.outputs, 0, helper.rows * cols2, 0.0F);

        for (int j = 0; j < helper.rows; j++) {
            for (int k = 0; k < rows; k++) {
                int i3 = j * cols2 + k * i2;
                int i4 = (j * rows + k) * offset;
                float negativeInfinity = Float.NEGATIVE_INFINITY;

                for (int l = 0; l < offset; l++) {
                    float[] outputs = helpers[l].outputs;
                    float f2 = 0.0F;

                    for (int m = 0; m < i2; m++) {
                        f2 += helper.outputs[i3 + m] * outputs[i3 + m];
                    }

                    f2 = f2 * f + secondOperand.outputs[k * cols + (offset - 1 - l)];
                    node.cache[i4 + l] = f2;
                    negativeInfinity = Math.max(negativeInfinity, f2);
                }

                float f3 = 0.0F;

                for (int n = 0; n < offset; n++) {
                    float f4 = (float)Math.exp(node.cache[i4 + n] - negativeInfinity);
                    node.cache[i4 + n] = f4;
                    f3 += f4;
                }

                for (int k2 = 0; k2 < offset; k2++) {
                    float f5 = node.cache[i4 + k2] / f3;
                    node.cache[i4 + k2] = f5;
                    float[] outputs2 = helpers2[k2].outputs;

                    for (int l2 = 0; l2 < i2; l2++) {
                        node.outputs[i3 + l2] += f5 * outputs2[i3 + l2];
                    }
                }
            }
        }

        return node;
    }

    Node mixtureLoss(Node helper, int i, float[] floats, float[] floats2, int i2, float f) {
        Node loss = this.loss(helper);
        int cols = helper.cols;
        float[] floats3 = new float[i];
        float[] floats4 = new float[i];
        double d = 0.0;

        for (int j = 0; j < helper.rows; j++) {
            float f2 = floats2[i2 + j] * f;
            if (f2 != 0.0F) {
                int i3 = j * cols;
                float negativeInfinity = Float.NEGATIVE_INFINITY;

                for (int k = 0; k < i; k++) {
                    negativeInfinity = Math.max(negativeInfinity, helper.outputs[i3 + k]);
                }

                float f3 = 0.0F;

                for (int l = 0; l < i; l++) {
                    floats3[l] = (float)Math.exp(helper.outputs[i3 + l] - negativeInfinity);
                    f3 += floats3[l];
                }

                float negativeInfinity2 = Float.NEGATIVE_INFINITY;

                for (int m = 0; m < i; m++) {
                    floats3[m] /= f3;
                    float f4 = (float)Math.log(Math.max(floats3[m], 1.0E-12F));

                    for (int n = 0; n < 2; n++) {
                        float f5 = Math.clamp(helper.outputs[i3 + 3 * i + 2 * m + n], -5.0F, 1.5F);
                        float f6 = (floats[(i2 + j) * 2 + n] - helper.outputs[i3 + i + 2 * m + n])
                            * (float)Math.exp(-f5);
                        f4 += -0.5F * f6 * f6 - f5 - HALF_LOG_TWO_PI;
                    }

                    floats4[m] = f4;
                    negativeInfinity2 = Math.max(negativeInfinity2, f4);
                }

                float f7 = 0.0F;

                for (int j2 = 0; j2 < i; j2++) {
                    f7 += (float)Math.exp(floats4[j2] - negativeInfinity2);
                }

                d -= f2 * (negativeInfinity2 + Math.log(f7));
                if (loss.cache != null) {
                    for (int j3 = 0; j3 < i; j3++) {
                        float f8 = (float)Math.exp(floats4[j3] - negativeInfinity2) / f7;
                        loss.cache[i3 + j3] = f2 * (floats3[j3] - f8);

                        for (int k2 = 0; k2 < 2; k2++) {
                            int i4 = i3 + 3 * i + 2 * j3 + k2;
                            float f9 = helper.outputs[i4];
                            float f10 = Math.clamp(f9, -5.0F, 1.5F);
                            float f11 = (float)Math.exp(-2.0F * f10);
                            float f12 = floats[(i2 + j) * 2 + k2] - helper.outputs[i3 + i + 2 * j3 + k2];
                            loss.cache[i3 + i + 2 * j3 + k2] = -f2 * f8 * f12 * f11;
                            boolean flag2 = f9 < -5.0F || f9 > 1.5F;
                            loss.cache[i4] = flag2 ? 0.0F : -f2 * f8 * (f12 * f12 * f11 - 1.0F);
                        }
                    }
                }
            }
        }

        loss.outputs[0] = (float)d;
        return loss;
    }

    Node regressionLoss(Node helper, int i, int i2, float[] floats, float[] floats2, int i3, float f, float f2) {
        Node loss = this.loss(helper);
        double d = 0.0;

        for (int j = 0; j < helper.rows; j++) {
            float f3 = floats2[i3 + j] * f;
            if (f3 != 0.0F) {
                for (int k = 0; k < i2; k++) {
                    int i4 = j * helper.cols + i + k;
                    float f4 = helper.outputs[i4] - floats[(i3 + j) * i2 + k];
                    float f5 = Math.abs(f4);
                    d += f3 * (f5 <= f2 ? 0.5F * f4 * f4 : f2 * (f5 - 0.5F * f2));
                    if (loss.cache != null) {
                        loss.cache[i4] = f3 * Math.clamp(f4, -f2, f2);
                    }
                }
            }
        }

        loss.outputs[0] = (float)d;
        return loss;
    }

    Node binaryLoss(Node helper, int i, float[] floats, float[] floats2, int i2, float f) {
        Node loss = this.loss(helper);
        double d = 0.0;

        for (int j = 0; j < helper.rows; j++) {
            float f2 = floats2[i2 + j] * f;
            if (f2 != 0.0F) {
                int i3 = j * helper.cols + i;
                float f3 = helper.outputs[i3];
                float f4 = floats[i2 + j];
                d += f2 * (Math.max(f3, 0.0F) - f3 * f4 + Math.log1p(Math.exp(-Math.abs(f3))));
                if (loss.cache != null) {
                    loss.cache[i3] = f2 * (sigmoid(f3) - f4);
                }
            }
        }

        loss.outputs[0] = (float)d;
        return loss;
    }

    void backward(List<Node> helpers) {
        for (Node helper : helpers) {
            if (helper.tracked) {
                helper.grad[0]++;
            }
        }

        for (int i = this.nodeCount - 1; i >= 0; i--) {
            Node helper2 = this.nodePool.get(i);
            if (helper2.tracked && helper2.operation != Type.PARAM && helper2.operation != Type.INPUT) {
                this.backwardNode(helper2);
            }
        }
    }

    private void backwardNode(Node helper) {
        Node a = helper.firstOperand;
        Node secondOperand = helper.secondOperand;
        Node thirdOperand = helper.thirdOperand;
        float[] grad = helper.grad;
        int i = helper.rows * helper.cols;
        switch (helper.operation) {
            case MATMUL:
                int cols = a.cols;
                int cols2 = helper.cols;

                for (int j = 0; j < helper.rows; j++) {
                    int i2 = j * cols2;
                    int i3 = j * cols;

                    for (int k = 0; k < cols; k++) {
                        int i4 = k * cols2;
                        if (a.tracked) {
                            float f = 0.0F;

                            for (int l = 0; l < cols2; l++) {
                                f += grad[i2 + l] * secondOperand.outputs[i4 + l];
                            }

                            a.grad[i3 + k] += f;
                        }

                        if (secondOperand.tracked) {
                            float f2 = a.outputs[i3 + k];
                            if (f2 != 0.0F) {
                                for (int m = 0; m < cols2; m++) {
                                    secondOperand.grad[i4 + m] += f2 * grad[i2 + m];
                                }
                            }
                        }
                    }
                }
                break;
            case ADD_ROW:
                int cols3 = helper.cols;

                for (int n = 0; n < i; n++) {
                    if (a.tracked) {
                        a.grad[n] += grad[n];
                    }

                    if (secondOperand.tracked) {
                        secondOperand.grad[n % cols3] += grad[n];
                    }
                }
                break;
            case ADD:
                for (int i5 = 0; i5 < i; i5++) {
                    if (a.tracked) {
                        a.grad[i5] += grad[i5];
                    }

                    if (secondOperand.tracked) {
                        secondOperand.grad[i5] += grad[i5];
                    }
                }
                break;
            case MUL:
                for (int i6 = 0; i6 < i; i6++) {
                    if (a.tracked) {
                        a.grad[i6] += grad[i6] * secondOperand.outputs[i6];
                    }

                    if (secondOperand.tracked) {
                        secondOperand.grad[i6] += grad[i6] * a.outputs[i6];
                    }
                }
                break;
            case MUL_ROW:
                int cols4 = helper.cols;

                for (int i7 = 0; i7 < i; i7++) {
                    int i8 = helper.offset + i7 % cols4;
                    if (a.tracked) {
                        a.grad[i7] += grad[i7] * secondOperand.outputs[i8];
                    }

                    if (secondOperand.tracked) {
                        secondOperand.grad[i8] += grad[i7] * a.outputs[i7];
                    }
                }
                break;
            case SIGMOID:
                for (int i9 = 0; i9 < i; i9++) {
                    a.grad[i9] += grad[i9] * helper.outputs[i9] * (1.0F - helper.outputs[i9]);
                }
                break;
            case TANH:
                for (int i10 = 0; i10 < i; i10++) {
                    a.grad[i10] += grad[i10] * (1.0F - helper.outputs[i10] * helper.outputs[i10]);
                }
                break;
            case SILU:
                for (int i11 = 0; i11 < i; i11++) {
                    float sigmoid2 = sigmoid(a.outputs[i11]);
                    a.grad[i11] += grad[i11] * (sigmoid2 + a.outputs[i11] * sigmoid2 * (1.0F - sigmoid2));
                }
                break;
            case LERP:
                for (int i12 = 0; i12 < i; i12++) {
                    if (a.tracked) {
                        a.grad[i12] += grad[i12] * (1.0F - thirdOperand.outputs[i12]);
                    }

                    if (secondOperand.tracked) {
                        secondOperand.grad[i12] += grad[i12] * thirdOperand.outputs[i12];
                    }

                    if (thirdOperand.tracked) {
                        thirdOperand.grad[i12] += grad[i12] * (secondOperand.outputs[i12] - a.outputs[i12]);
                    }
                }
                break;
            case RMS_NORM:
                int cols5 = helper.cols;

                for (int i13 = 0; i13 < helper.rows; i13++) {
                    float f4 = helper.cache[i13];
                    float f5 = 0.0F;

                    for (int j2 = 0; j2 < cols5; j2++) {
                        float f6 = a.outputs[i13 * cols5 + j2] * f4;
                        float f7 = grad[i13 * cols5 + j2];
                        if (secondOperand.tracked) {
                            secondOperand.grad[j2] += f7 * f6;
                        }

                        f5 += f7 * secondOperand.outputs[j2] * f6;
                    }

                    if (a.tracked) {
                        f5 /= cols5;

                        for (int j3 = 0; j3 < cols5; j3++) {
                            float f8 = a.outputs[i13 * cols5 + j3] * f4;
                            a.grad[i13 * cols5 + j3] += f4 * (grad[i13 * cols5 + j3] * secondOperand.outputs[j3] - f8 * f5);
                        }
                    }
                }
                break;
            case SLICE:
                for (int i14 = 0; i14 < helper.rows; i14++) {
                    for (int j4 = 0; j4 < helper.cols; j4++) {
                        a.grad[i14 * a.cols + helper.offset + j4] += grad[i14 * helper.cols + j4];
                    }
                }
                break;
            case ATTENTION:
                this.backwardAttention(helper);
                break;
            case LOSS:
                float f9 = grad[0];
                int i15 = a.rows * a.cols;

                for (int i16 = 0; i16 < i15; i16++) {
                    a.grad[i16] += f9 * helper.cache[i16];
                }
        }
    }

    private void backwardAttention(Node helper) {
        Node a = helper.firstOperand;
        Node secondOperand = helper.secondOperand;
        int offset = helper.offset;
        int rows = secondOperand.rows;
        int cols = secondOperand.cols;
        int cols2 = a.cols;
        int i = cols2 / rows;
        float f = 1.0F / (float)Math.sqrt(i);
        float[] grad = helper.grad;
        float[] floats = new float[offset];

        for (int j = 0; j < a.rows; j++) {
            for (int k = 0; k < rows; k++) {
                int i2 = j * cols2 + k * i;
                int i3 = (j * rows + k) * offset;
                float f2 = 0.0F;

                for (int l = 0; l < offset; l++) {
                    float f3 = helper.cache[i3 + l];
                    Node helper2 = helper.values[l];
                    float f4 = 0.0F;

                    for (int m = 0; m < i; m++) {
                        f4 += grad[i2 + m] * helper2.outputs[i2 + m];
                        if (helper2.tracked) {
                            helper2.grad[i2 + m] += f3 * grad[i2 + m];
                        }
                    }

                    floats[l] = f4;
                    f2 += f3 * f4;
                }

                for (int n = 0; n < offset; n++) {
                    float f5 = helper.cache[i3 + n] * (floats[n] - f2);
                    if (secondOperand.tracked) {
                        secondOperand.grad[k * cols + (offset - 1 - n)] += f5;
                    }

                    Node helper3 = helper.keys[n];
                    float f6 = f5 * f;

                    for (int l2 = 0; l2 < i; l2++) {
                        if (a.tracked) {
                            a.grad[i2 + l2] += f6 * helper3.outputs[i2 + l2];
                        }

                        if (helper3.tracked) {
                            helper3.grad[i2 + l2] += f6 * a.outputs[i2 + l2];
                        }
                    }
                }
            }
        }
    }

    private Node loss(Node helper) {
        Node node = this.newNode(Type.LOSS, 1, 1, helper, null, null);
        node.outputs[0] = 0.0F;
        node.cache = node.tracked ? this.allocateBuffer(helper.rows * helper.cols, true) : null;
        return node;
    }

    private Node newNode(Type op, int rows, int cols, Node a, Node secondOperand, Node thirdOperand) {
        Node allocateNode = this.allocateNode();
        allocateNode.operation = op;
        allocateNode.rows = rows;
        allocateNode.cols = cols;
        allocateNode.firstOperand = a;
        allocateNode.secondOperand = secondOperand;
        allocateNode.thirdOperand = thirdOperand;
        allocateNode.keys = allocateNode.values = null;
        allocateNode.cache = null;
        allocateNode.outputs = this.allocateBuffer(rows * cols, false);
        allocateNode.tracked = this.trackGradients && (a != null && a.tracked || secondOperand != null && secondOperand.tracked || thirdOperand != null && thirdOperand.tracked);
        allocateNode.grad = allocateNode.tracked ? this.allocateBuffer(rows * cols, true) : null;
        return allocateNode;
    }

    private Node allocateNode() {
        if (this.nodeCount == this.nodePool.size()) {
            this.nodePool.add(new Node());
        }

        return this.nodePool.get(this.nodeCount++);
    }

    private float[] allocateBuffer(int i, boolean flag2) {
        float[] floats;
        if (this.bufferCount < this.bufferPool.size() && this.bufferPool.get(this.bufferCount).length >= i) {
            floats = this.bufferPool.get(this.bufferCount);
            if (flag2) {
                Arrays.fill(floats, 0, i, 0.0F);
            }
        } else {
            floats = new float[i];
            if (this.bufferCount < this.bufferPool.size()) {
                this.bufferPool.set(this.bufferCount, floats);
            } else {
                this.bufferPool.add(floats);
            }
        }

        this.bufferCount++;
        return floats;
    }

    static float sigmoid(float f) {
        if (f >= 0.0F) {
            return 1.0F / (1.0F + (float)Math.exp(-f));
        } else {
            float f2 = (float)Math.exp(f);
            return f2 / (1.0F + f2);
        }
    }

    @Environment(EnvType.CLIENT)
    static final class Node {
        Type operation;
        int rows;
        int cols;
        float[] outputs;
        float[] grad;
        float[] cache;
        Node firstOperand;
        Node secondOperand;
        Node thirdOperand;
        Node[] keys;
        Node[] values;
        int offset;
        boolean tracked;

        float get(int i, int i2) {
            return this.outputs[i * this.cols + i2];
        }
    }

    @Environment(EnvType.CLIENT)
    static enum Type {
        INPUT,
        PARAM,
        MATMUL,
        ADD_ROW,
        ADD,
        MUL,
        MUL_ROW,
        SIGMOID,
        TANH,
        SILU,
        LERP,
        RMS_NORM,
        SLICE,
        ATTENTION,
        LOSS;
    }
}
