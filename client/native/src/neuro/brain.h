#pragma once

#include <cstddef>
#include <cstdint>
#include <vector>

namespace zelesta::neuro {

inline constexpr int kParameterTensors = 23;
inline constexpr int kConvolutionTaps = 4;
inline constexpr int kOutputs = 18;

struct Shape {
    int features;
    int embed;
    int hidden;
    int heads;
    int window;

    bool valid() const;
    bool operator==(const Shape& other) const = default;
    void tensorSizes(int (&sizes)[kParameterTensors]) const;
};

struct Style {
    float yawPeak = 30.0F;
    float pitchPeak = 16.0F;
    float yawAccel = 14.0F;
    float pitchAccel = 8.0F;
    float yawGain = 0.35F;
    float pitchGain = 0.3F;
    float noiseCorrelation = 0.6F;
    int maxAttackDelay = 3;
};

struct Meta {
    int generation = 0;
    std::int64_t epochs = 0;
    std::int64_t steps = 0;
    int frames = 0;
    int records = 0;
    std::int64_t trainedAt = 0;
    std::int64_t trainMillis = 0;
    int parameterCount = 0;
    float fit = 0.0F;
    float error = 0.0F;
    float aimError = 0.0F;
    float timingAccuracy = 0.0F;
    float onTarget = 0.0F;
    float humanOnTarget = 0.0F;
};

// One weight tensor as it lies in memory: every float is xored with a stream made from a random salt and key.
struct MaskedTensor {
    const std::uint32_t* data;
    std::size_t size;
    std::uint32_t salt;
    std::uint32_t key;

    float operator[](std::size_t i) const;
};

std::uint32_t maskWord(std::uint32_t key, std::uint32_t index);

class MaskedWeights {
public:
    bool assign(std::vector<std::vector<float>>& tensors);
    std::vector<MaskedTensor> views() const;

private:
    std::vector<std::vector<std::uint32_t>> tensors_;
    std::uint32_t salt_ = 0;
    std::vector<std::uint32_t> keys_;
};

struct Brain {
    MaskedWeights weights;
    Shape shape = {};
    int version = 0;
    Shape embeddedShape = {};
    std::vector<float> mean;
    std::vector<float> std;
    Style style;
    Meta meta;
    bool attached = false;
};

extern Brain g_brain;

// The network that ships inside the payload (big endian):
//   "NBRN" | version | shape[5] | mean[features] | std[features] | 23 | the 23 tensors | style | meta
// Java's own brain.bin has a length in front of every array and is encrypted; that variant is refused here.
bool loadEmbeddedBrain(const std::uint8_t* data, std::size_t size);

bool attachWeights(const Shape& shape, std::vector<std::vector<float>>& tensors);

// Recurrent state of one aim session; the arrays live on the Java side between two calls.
struct StepState {
    std::vector<float> features;
    std::vector<std::vector<float>> history;  // the last three embeddings
    std::vector<float> recurrent;
    std::vector<float> state;
    std::vector<std::vector<float>> keys;
    std::vector<std::vector<float>> values;
    int count;
    std::vector<float> output;
    std::vector<float> trunk;
};

void step(const Shape& shape, const std::vector<MaskedTensor>& weights, StepState& state);

}  // namespace zelesta::neuro
