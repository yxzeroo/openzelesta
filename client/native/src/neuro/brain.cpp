#include "brain.h"

#include <windows.h>
#include <bcrypt.h>

#include <algorithm>
#include <cmath>
#include <cstring>
#include <limits>

namespace zelesta::neuro {

Brain g_brain;

bool Shape::valid() const {
    for (const int value : {features, embed, hidden, heads, window}) {
        if (value < 1 || value > 4096) {
            return false;
        }
    }
    return hidden % heads == 0;
}

// Same order as NeuroNetwork.Shape.dimensions() in Java.
void Shape::tensorSizes(int (&sizes)[kParameterTensors]) const {
    const int values[kParameterTensors] = {
        features * embed,          //  0 embedding
        embed,                     //  1   bias
        embed,                     //  2   norm
        kConvolutionTaps * embed,  //  3 depthwise convolution over time
        embed,                     //  4   bias
        3 * embed * hidden,        //  5 GRU, input
        3 * hidden * hidden,       //  6 GRU, recurrent
        3 * hidden,                //  7   input bias
        hidden,                    //  8   recurrent bias of the candidate
        2 * embed * hidden,        //  9 slow state: target and gate
        2 * hidden,                // 10   bias
        embed * hidden,            // 11 slow state: output gate
        hidden,                    // 12   bias
        hidden,                    // 13 attention norm
        3 * hidden * hidden,       // 14 query, key, value
        heads * window,            // 15 position bias
        hidden * hidden,           // 16 attention output
        hidden,                    // 17 feed forward norm
        4 * hidden * hidden,       // 18 gated feed forward
        2 * hidden * hidden,       // 19   output
        hidden,                    // 20 output norm
        kOutputs * hidden,         // 21 output
        kOutputs,                  // 22   bias
    };
    std::copy(std::begin(values), std::end(values), std::begin(sizes));
}

std::uint32_t maskWord(std::uint32_t key, std::uint32_t index) {
    std::uint32_t h = key ^ index;
    h = 0x45D9F3BU * (h ^ (h >> 16));
    h = 0x45D9F3BU * (h ^ (h >> 16));
    return h ^ (h >> 16);
}

float MaskedTensor::operator[](std::size_t i) const {
    const std::uint32_t bits = data[i] ^ salt ^ maskWord(key, static_cast<std::uint32_t>(i));
    float value;
    memcpy(&value, &bits, sizeof(value));
    return value;
}

bool MaskedWeights::assign(std::vector<std::vector<float>>& tensors) {
    std::uint32_t salt = 0;
    std::vector<std::uint32_t> keys(tensors.size());
    if (BCryptGenRandom(nullptr, reinterpret_cast<PUCHAR>(&salt), sizeof(salt), BCRYPT_USE_SYSTEM_PREFERRED_RNG) != 0 ||
        (!keys.empty() &&
         BCryptGenRandom(nullptr, reinterpret_cast<PUCHAR>(keys.data()),
                         static_cast<ULONG>(keys.size() * sizeof(std::uint32_t)), BCRYPT_USE_SYSTEM_PREFERRED_RNG) !=
             0) ||
        salt == 0) {
        return false;
    }
    std::vector<std::vector<std::uint32_t>> masked(tensors.size());
    for (std::size_t t = 0; t < tensors.size(); ++t) {
        masked[t].resize(tensors[t].size());
        for (std::size_t i = 0; i < tensors[t].size(); ++i) {
            std::uint32_t bits;
            memcpy(&bits, &tensors[t][i], sizeof(bits));
            masked[t][i] = salt ^ maskWord(keys[t], static_cast<std::uint32_t>(i)) ^ bits;
        }
        if (!tensors[t].empty()) {
            SecureZeroMemory(tensors[t].data(), tensors[t].size() * sizeof(float));
        }
    }
    tensors_ = std::move(masked);
    keys_ = std::move(keys);
    salt_ = salt;
    return true;
}

std::vector<MaskedTensor> MaskedWeights::views() const {
    std::vector<MaskedTensor> out;
    for (std::size_t t = 0; t < tensors_.size(); ++t) {
        out.push_back({tensors_[t].data(), tensors_[t].size(), salt_, keys_[t]});
    }
    return out;
}

namespace {

class Reader {
public:
    Reader(const std::uint8_t* data, std::size_t size) : data_(data), left_(size) {}

    bool u32(std::uint32_t& out) {
        if (left_ < 4) {
            return false;
        }
        out = static_cast<std::uint32_t>(data_[0]) << 24 | static_cast<std::uint32_t>(data_[1]) << 16 |
              static_cast<std::uint32_t>(data_[2]) << 8 | data_[3];
        data_ += 4;
        left_ -= 4;
        return true;
    }

    bool read(int& out) {
        std::uint32_t bits;
        if (!u32(bits)) {
            return false;
        }
        out = static_cast<int>(bits);
        return true;
    }

    bool read(float& out) {
        std::uint32_t bits;
        if (!u32(bits)) {
            return false;
        }
        memcpy(&out, &bits, sizeof(out));
        return true;
    }

    bool read(std::int64_t& out) {
        std::uint32_t high;
        std::uint32_t low;
        if (!u32(high) || !u32(low)) {
            return false;
        }
        out = static_cast<std::int64_t>(static_cast<std::uint64_t>(high) << 32 | low);
        return true;
    }

    bool read(std::vector<float>& out, std::size_t count) {
        if (left_ / 4 < count) {
            return false;
        }
        out.resize(count);
        for (float& value : out) {
            read(value);
        }
        return true;
    }

private:
    const std::uint8_t* data_;
    std::size_t left_;
};

}  // namespace

bool loadEmbeddedBrain(const std::uint8_t* data, std::size_t size) {
    Reader in(data, size);
    std::uint32_t magic = 0;
    if (!in.u32(magic) || magic != 0x4E42524E) {  // "NBRN"
        return false;
    }
    Brain brain;
    Shape& shape = brain.shape;
    if (!in.read(brain.version) || !in.read(shape.features) || !in.read(shape.embed) || !in.read(shape.hidden) ||
        !in.read(shape.heads) || !in.read(shape.window) || !shape.valid()) {
        return false;
    }
    brain.embeddedShape = shape;
    int count = 0;
    if (!in.read(brain.mean, static_cast<std::size_t>(shape.features)) ||
        !in.read(brain.std, static_cast<std::size_t>(shape.features)) || !in.read(count) ||
        count != kParameterTensors) {
        return false;
    }
    int sizes[kParameterTensors];
    shape.tensorSizes(sizes);
    std::vector<std::vector<float>> tensors(kParameterTensors);
    for (int i = 0; i < kParameterTensors; ++i) {
        if (!in.read(tensors[i], static_cast<std::size_t>(sizes[i]))) {
            return false;
        }
    }
    Style& style = brain.style;
    Meta& meta = brain.meta;
    if (!in.read(style.yawPeak) || !in.read(style.pitchPeak) || !in.read(style.yawAccel) ||
        !in.read(style.pitchAccel) || !in.read(style.yawGain) || !in.read(style.pitchGain) ||
        !in.read(style.noiseCorrelation) || !in.read(style.maxAttackDelay) || !in.read(meta.generation) ||
        !in.read(meta.epochs) || !in.read(meta.steps) || !in.read(meta.frames) || !in.read(meta.records) ||
        !in.read(meta.trainedAt) || !in.read(meta.trainMillis) || !in.read(meta.parameterCount) ||
        !in.read(meta.fit) || !in.read(meta.error) || !in.read(meta.aimError) || !in.read(meta.timingAccuracy) ||
        !in.read(meta.onTarget) || !in.read(meta.humanOnTarget)) {
        return false;
    }
    if (!brain.weights.assign(tensors)) {
        return false;
    }
    brain.attached = true;
    g_brain = std::move(brain);
    return true;
}

bool attachWeights(const Shape& shape, std::vector<std::vector<float>>& tensors) {
    MaskedWeights weights;
    if (!weights.assign(tensors)) {
        return false;
    }
    Brain brain;
    brain.weights = std::move(weights);
    brain.shape = shape;
    brain.attached = true;
    g_brain = std::move(brain);
    return true;
}

namespace {

using Vector = std::vector<float>;

float sigmoid(float x) {
    if (x < 0.0F) {
        const float e = static_cast<float>(std::exp(static_cast<double>(x)));
        return e / (e + 1.0F);
    }
    return 1.0F / (static_cast<float>(std::exp(static_cast<double>(-x))) + 1.0F);
}

float silu(float x) { return sigmoid(x) * x; }

// Row vector times matrix.
Vector multiply(const float* x, std::size_t rows, const MaskedTensor& matrix, int columns) {
    Vector out(static_cast<std::size_t>(columns));
    for (std::size_t i = 0; i < rows; ++i) {
        const float value = x[i];
        if (value != 0.0F) {
            for (int k = 0; k < columns; ++k) {
                out[k] += value * matrix[i * columns + k];
            }
        }
    }
    return out;
}

Vector multiply(const Vector& x, const MaskedTensor& matrix, int columns) {
    return multiply(x.data(), x.size(), matrix, columns);
}

void addRow(Vector& x, const MaskedTensor& row) {
    for (std::size_t i = 0; i < x.size(); ++i) {
        x[i] += row[i];
    }
}

Vector rmsNorm(const Vector& x, const MaskedTensor& scale) {
    float sum = 0.0F;
    for (const float value : x) {
        sum += value * value;
    }
    const float factor =
        1.0F / static_cast<float>(std::sqrt(static_cast<double>(sum / static_cast<float>(x.size()) + 0.00001F)));
    Vector out(x.size());
    for (std::size_t i = 0; i < x.size(); ++i) {
        out[i] = factor * x[i] * scale[i];
    }
    return out;
}

// Multi-head attention of the newest query over the remembered keys and values, with a learned bias per age.
Vector attention(const Shape& shape, const float* query, const StepState& s, const MaskedTensor& positionBias) {
    const int width = shape.hidden / shape.heads;
    const float scale = 1.0F / static_cast<float>(std::sqrt(static_cast<double>(static_cast<float>(width))));
    Vector out(static_cast<std::size_t>(shape.hidden));
    Vector scores(static_cast<std::size_t>(s.count));
    for (int head = 0; head < shape.heads; ++head) {
        const int first = head * width;
        float highest = -std::numeric_limits<float>::infinity();
        for (int l = 0; l < s.count; ++l) {
            float score = 0.0F;
            for (int m = 0; m < width; ++m) {
                score += query[first + m] * s.keys[l][first + m];
            }
            score = score * scale + positionBias[head * shape.window + (s.count - 1 - l)];
            scores[l] = score;
            highest = std::max(highest, score);
        }
        float total = 0.0F;
        for (float& score : scores) {
            score = static_cast<float>(std::exp(static_cast<double>(score - highest)));
            total += score;
        }
        for (int l = 0; l < s.count; ++l) {
            const float weight = scores[l] / total;
            for (int m = 0; m < width; ++m) {
                out[first + m] += weight * s.values[l][first + m];
            }
        }
    }
    return out;
}

}  // namespace

// Inference only version of NeuroNetwork.step(): embedding, convolution over the last four frames, GRU, a slowly
// changing state, attention over the last frames, gated feed forward, output.
void step(const Shape& shape, const std::vector<MaskedTensor>& w, StepState& s) {
    const int hidden = shape.hidden;

    Vector embedded = multiply(s.features, w[0], shape.embed);
    addRow(embedded, w[1]);
    embedded = rmsNorm(embedded, w[2]);
    for (float& value : embedded) {
        value = silu(value);
    }

    Vector mixed(embedded.size());
    for (int i = 0; i < shape.embed; ++i) {
        float sum = embedded[i] * w[3][i];
        for (int tap = 1; tap < kConvolutionTaps; ++tap) {
            sum += s.history[tap - 1][i] * w[3][tap * shape.embed + i];
        }
        mixed[i] = silu(sum + w[4][i]);
    }
    std::rotate(s.history.begin(), s.history.end() - 1, s.history.end());
    s.history[0] = embedded;

    Vector input = multiply(mixed, w[5], 3 * hidden);
    addRow(input, w[7]);
    const Vector recurrent = multiply(s.recurrent, w[6], 3 * hidden);
    for (int i = 0; i < hidden; ++i) {
        const float reset = sigmoid(input[i] + recurrent[i]);
        const float update = sigmoid(input[hidden + i] + recurrent[hidden + i]);
        const float candidate = static_cast<float>(
            std::tanh(static_cast<double>(input[2 * hidden + i] + reset * (recurrent[2 * hidden + i] + w[8][i]))));
        s.recurrent[i] = s.recurrent[i] + update * (candidate - s.recurrent[i]);
    }

    Vector slow = multiply(mixed, w[9], 2 * hidden);
    addRow(slow, w[10]);
    for (int i = 0; i < hidden; ++i) {
        s.state[i] = s.state[i] + sigmoid(slow[hidden + i]) * (slow[i] - s.state[i]);
    }
    Vector gate = multiply(mixed, w[11], hidden);
    addRow(gate, w[12]);
    Vector body(static_cast<std::size_t>(hidden));
    for (int i = 0; i < hidden; ++i) {
        body[i] = s.recurrent[i] + s.state[i] * silu(gate[i]);
    }

    const Vector projected = multiply(rmsNorm(body, w[13]), w[14], 3 * hidden);
    if (s.count == shape.window) {
        std::rotate(s.keys.begin(), s.keys.begin() + 1, s.keys.end());
        std::rotate(s.values.begin(), s.values.begin() + 1, s.values.end());
        --s.count;
    }
    s.keys[s.count].assign(projected.begin() + hidden, projected.begin() + 2 * hidden);
    s.values[s.count].assign(projected.begin() + 2 * hidden, projected.end());
    ++s.count;

    const Vector attended = multiply(attention(shape, projected.data(), s, w[15]), w[16], hidden);
    for (int i = 0; i < hidden; ++i) {
        body[i] += attended[i];
    }

    const Vector expanded = multiply(rmsNorm(body, w[17]), w[18], 4 * hidden);
    Vector gated(static_cast<std::size_t>(2 * hidden));
    for (int i = 0; i < 2 * hidden; ++i) {
        gated[i] = silu(expanded[i]) * expanded[2 * hidden + i];
    }
    const Vector fed = multiply(gated, w[19], hidden);
    s.trunk = body;
    for (int i = 0; i < hidden; ++i) {
        s.trunk[i] += fed[i];
    }

    s.output = multiply(rmsNorm(s.trunk, w[20]), w[21], kOutputs);
    addRow(s.output, w[22]);
}

}  // namespace zelesta::neuro
