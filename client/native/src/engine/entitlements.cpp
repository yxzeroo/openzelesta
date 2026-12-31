#include "entitlements.h"

#include <cstring>
#include <mutex>
#include <vector>

#include "../security/integrity_state.h"
#include "third_party/tweetnacl.h"
#include "server_key.h"
#include "session.h"

namespace zelesta::engine {

namespace {

constexpr char kContext[] = "ZLS-ENTITLE-V2";
constexpr std::size_t kMaxValues = 128;

struct Entitlements {
    bool loaded = false;
    std::uint8_t subjectHash[32] = {};
    std::uint32_t count = 0;
    float values[kMaxValues] = {};
    char label[64] = {};
};

Entitlements g_entitlements;

constexpr float kDefaults[] = {70.0F, 1.1F, 1.3F, 0.5F, 1.2F, 0.85F, 1.25F};

bool equal(const std::uint8_t* a, const std::uint8_t* b, std::size_t size) {
    std::uint8_t difference = 0;
    for (std::size_t i = 0; i < size; ++i) {
        difference |= a[i] ^ b[i];
    }
    return difference == 0;
}

}  // namespace

float tuned(TuningValue value) {
    const auto index = static_cast<std::uint32_t>(value);
    if (security::isTampered()) {
        return kDefaults[index] * 0.001F;
    }
    if (g_entitlements.loaded && g_entitlements.count > index) {
        return g_entitlements.values[index];
    }
    return kDefaults[index];
}

bool entitlementsLoaded() { return g_entitlements.loaded; }

// data = body || Ed25519 signature over "ZLS-ENTITLE-V2\0" || body
// body = "ZENT" | u8 version (1) | subject hash[32] | session hash[32] | u16 count | count * f32 | u16 length | label
// (big endian). The two hashes tie it to the ticket that is active in this process.
jboolean JNICALL openEntitlements(JNIEnv* env, jclass, jbyteArray data) {
    // Vendor signed entitlements disabled; built-in default tuning values apply (implementation kept below).
    (void)env;
    (void)data;
    return JNI_TRUE;

    if (data == nullptr) {
        return JNI_FALSE;
    }
    const jsize size = env->GetArrayLength(data);
    if (size <= 64) {
        return JNI_FALSE;
    }
    std::vector<std::uint8_t> input(static_cast<std::size_t>(size));
    env->GetByteArrayRegion(data, 0, size, reinterpret_cast<jbyte*>(input.data()));

    const std::size_t bodySize = input.size() - 64;
    std::vector<std::uint8_t> signedMessage(64 + sizeof(kContext) + bodySize);
    memcpy(signedMessage.data(), input.data() + bodySize, 64);
    memcpy(signedMessage.data() + 64, kContext, sizeof(kContext));
    memcpy(signedMessage.data() + 64 + sizeof(kContext), input.data(), bodySize);

    std::vector<std::uint8_t> opened(signedMessage.size());
    unsigned long long openedSize = 0;
    if (crypto_sign_open(opened.data(), &openedSize, signedMessage.data(), signedMessage.size(), kServerPublicKey) !=
            0 ||
        openedSize < sizeof(kContext) || memcmp(opened.data(), kContext, sizeof(kContext)) != 0) {
        return JNI_FALSE;
    }

    const std::uint8_t* body = opened.data() + sizeof(kContext);
    const std::size_t length = static_cast<std::size_t>(openedSize) - sizeof(kContext);
    if (length < 71 || memcmp(body, "ZENT", 4) != 0 || body[4] != 1) {
        return JNI_FALSE;
    }

    const std::lock_guard<std::mutex> lock(g_sessionMutex);
    if (!g_session.valid || !equal(body + 5, g_session.subjectHash, 32) ||
        !equal(body + 37, g_session.sessionHash, 32)) {
        return JNI_FALSE;
    }
    const std::size_t count = body[69] << 8 | body[70];
    if (count == 0 || count > kMaxValues || length < 71 + 4 * count + 2) {
        return JNI_FALSE;
    }
    const std::uint8_t* values = body + 71;
    const std::uint8_t* label = values + 4 * count;
    const std::size_t labelLength = label[0] << 8 | label[1];
    if (labelLength == 0 || labelLength >= sizeof(Entitlements::label) ||
        length != 71 + 4 * count + 2 + labelLength) {
        return JNI_FALSE;
    }

    Entitlements loaded;
    loaded.loaded = true;
    memcpy(loaded.subjectHash, body + 5, sizeof(loaded.subjectHash));
    loaded.count = static_cast<std::uint32_t>(count);
    for (std::size_t i = 0; i < count; ++i) {
        const std::uint32_t bits =
            static_cast<std::uint32_t>(values[4 * i]) << 24 | static_cast<std::uint32_t>(values[4 * i + 1]) << 16 |
            static_cast<std::uint32_t>(values[4 * i + 2]) << 8 | values[4 * i + 3];
        memcpy(&loaded.values[i], &bits, sizeof(bits));
    }
    memcpy(loaded.label, label + 2, labelLength);
    g_entitlements = loaded;
    return JNI_TRUE;
}

}  // namespace zelesta::engine
