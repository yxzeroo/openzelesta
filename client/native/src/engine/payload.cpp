#include "payload.h"

#include <windows.h>

#include <cstring>

#include "shared/xorstr.h"
#include "../neuro/brain.h"
#include "../neuro/neuro_natives.h"
#include "../security/hooks.h"
#include "../security/integrity_state.h"
#include "../security/jvm_verify.h"
#include "shared/telemetry.h"
#include "crypto.h"
#include "session.h"

namespace zelesta::engine {

Payload g_payload;
bool g_hasJvmHash = false;
std::uint8_t g_jvmHash[32] = {};

namespace {

constexpr std::size_t kNonce = 12;
constexpr std::size_t kTag = 16;
constexpr std::size_t kEntrySize = 17;
constexpr char kIndexContext[] = "ZCPK4-IDX";
constexpr char kBlockContext[] = "ZCPK4-BLK";

bool g_classesDefined = false;

std::uint32_t readU32(const std::uint8_t* p) {
    return static_cast<std::uint32_t>(p[0]) << 24 | static_cast<std::uint32_t>(p[1]) << 16 |
           static_cast<std::uint32_t>(p[2]) << 8 | p[3];
}

void appendU32(std::vector<std::uint8_t>& out, std::uint32_t value) {
    for (int shift = 24; shift >= 0; shift -= 8) {
        out.push_back(static_cast<std::uint8_t>(value >> shift));
    }
}

// Decrypts nonce || ciphertext || tag of one entry. In version 4 the index entry is authenticated as well.
bool decryptEntry(const PayloadEntry& entry, const std::vector<std::uint8_t>& block, std::vector<std::uint8_t>& out) {
    std::vector<std::uint8_t> aad;
    if (g_payload.authenticatedEntries) {
        aad.insert(aad.end(), kBlockContext, kBlockContext + sizeof(kBlockContext));
        aad.push_back(static_cast<std::uint8_t>(entry.type));
        aad.insert(aad.end(), entry.id, entry.id + sizeof(entry.id));
        appendU32(aad, entry.length);
        appendU32(aad, static_cast<std::uint32_t>(entry.offset));
    }
    out.assign(entry.length, 0);
    return aesGcmDecrypt(g_payload.key, block.data(), block.data() + kNonce, entry.length,
                         block.data() + kNonce + entry.length, aad.data(), aad.size(), out.data());
}

void wipe(std::vector<std::uint8_t>& data) {
    if (!data.empty()) {
        SecureZeroMemory(data.data(), data.size());
    }
}

}  // namespace

// Version 4: "ZCPK" | u8 4 | u32 count | u32 index size | salt[16] | index | blocks
//   index = nonce | AES-256-GCM | tag, key = HKDF-SHA-256(payload key, salt, "ZLS_ZCPK4_INDEX"),
//   authenticated: "ZCPK4-IDX\0" | u32 count | salt
// Version 3: no salt, the index uses the payload key itself and nothing extra is authenticated.
// Index entry: u8 type | id[8] | u32 length | u32 offset. Block: nonce | ciphertext | tag with the payload key.
jlong JNICALL openPayload(JNIEnv* env, jclass, jbyteArray data, jbyteArray) {
    // Classes are restored directly in the mod jar; payload.dat loading is disabled (implementation kept below).
    (void)env;
    (void)data;
    return 0;

    if (g_payload.open) {
        return 0;
    }
    if (!g_session.valid) {
        security::report(XORSTR(99, "PAYLOAD_NO_SESSION"), XORSTR(77, "openPayload without live ticket"));
        return 0;
    }
    if (!g_payload.hasKey) {
        security::report(XORSTR(99, "PAYLOAD_NO_KEY"), XORSTR(77, "openPayload missing key"));
        return 0;
    }
    if (data == nullptr) {
        return 0;
    }
    const auto size = static_cast<std::size_t>(env->GetArrayLength(data));
    std::vector<std::uint8_t> header(29);
    if (size <= header.size()) {
        return 0;
    }
    env->GetByteArrayRegion(data, 0, static_cast<jsize>(header.size()), reinterpret_cast<jbyte*>(header.data()));
    const int version = header[4];
    if (memcmp(header.data(), "ZCPK", 4) != 0 || (version != 3 && version != 4)) {
        return 0;
    }
    const std::uint32_t count = readU32(&header[5]);
    const std::uint32_t indexSize = readU32(&header[9]);
    const std::size_t headerSize = version == 4 ? 29 : 13;
    if (count == 0 || indexSize != static_cast<std::uint64_t>(count) * kEntrySize + kNonce + kTag ||
        headerSize + indexSize > size) {
        return 0;
    }

    std::vector<std::uint8_t> plain(count * kEntrySize);
    std::vector<std::uint8_t> index(indexSize);
    env->GetByteArrayRegion(data, static_cast<jsize>(headerSize), static_cast<jsize>(indexSize),
                            reinterpret_cast<jbyte*>(index.data()));
    std::uint8_t indexKey[32];
    std::vector<std::uint8_t> aad;
    bool ok = true;
    if (version == 4) {
        const std::uint8_t* salt = &header[13];
        ok = hkdfSha256(g_payload.key, salt, 16, XORSTR(87, "ZLS_ZCPK4_INDEX").c_str(), indexKey);
        aad.insert(aad.end(), kIndexContext, kIndexContext + sizeof(kIndexContext));
        appendU32(aad, count);
        aad.insert(aad.end(), salt, salt + 16);
    } else {
        memcpy(indexKey, g_payload.key, sizeof(indexKey));
    }
    ok = ok && aesGcmDecrypt(indexKey, index.data(), index.data() + kNonce, plain.size(),
                             index.data() + kNonce + plain.size(), aad.data(), aad.size(), plain.data());
    SecureZeroMemory(indexKey, sizeof(indexKey));
    if (!ok) {
        closePayload(nullptr, nullptr, 0);
        return 0;
    }

    g_payload.authenticatedEntries = version == 4;
    const std::size_t dataOffset = headerSize + indexSize;
    for (std::uint32_t i = 0; i < count; ++i) {
        const std::uint8_t* raw = &plain[i * kEntrySize];
        PayloadEntry entry = {};
        entry.type = raw[0];
        memcpy(entry.id, raw + 1, sizeof(entry.id));
        entry.length = readU32(raw + 9);
        entry.offset = readU32(raw + 13);
        const std::uint64_t end = dataOffset + entry.offset + kNonce + entry.length + kTag;
        if (entry.type > kPayloadConfig || end > size) {
            closePayload(nullptr, nullptr, 0);
            return 0;
        }
        g_payload.entries.push_back(entry);

        // The network weights never reach Java: they are loaded right here.
        if (entry.type == kPayloadBrain) {
            std::vector<std::uint8_t> block(kNonce + entry.length + kTag);
            env->GetByteArrayRegion(data, static_cast<jsize>(dataOffset + entry.offset),
                                    static_cast<jsize>(block.size()), reinterpret_cast<jbyte*>(block.data()));
            std::vector<std::uint8_t> weights;
            if (decryptEntry(entry, block, weights)) {
                neuro::loadEmbeddedBrain(weights.data(), weights.size());
                wipe(weights);
            } else {
                security::poison("BRAIN_DECRYPT_FAILED");
            }
        }
    }

    g_payload.dataOffset = dataOffset;
    g_payload.totalSize = size;
    g_payload.open = true;
    return 1;
}

jint JNICALL payloadEntryCount(JNIEnv*, jclass, jlong) {
    return g_payload.open ? static_cast<jint>(g_payload.entries.size()) : 0;
}

jint JNICALL payloadEntryType(JNIEnv*, jclass, jlong, jint index) {
    if (!g_payload.open || index < 0 || index >= static_cast<jint>(g_payload.entries.size())) {
        return -1;
    }
    return g_payload.entries[index].type;
}

// Java may only read the hash list and the configuration.
jbyteArray JNICALL readPayloadEntry(JNIEnv* env, jclass, jlong, jint index, jbyteArray data) {
    if (!g_payload.open || data == nullptr || index < 0 || index >= static_cast<jint>(g_payload.entries.size())) {
        return nullptr;
    }
    const PayloadEntry& entry = g_payload.entries[index];
    if (entry.type != kPayloadHashes && entry.type != kPayloadConfig) {
        security::report(XORSTR(99, "PAYLOAD_TYPE_REJECTED"), XORSTR(77, "Disallowed JVM payload entry read attempt"));
        return nullptr;
    }

    const auto size = static_cast<std::size_t>(env->GetArrayLength(data));
    const std::size_t start = g_payload.dataOffset + static_cast<std::size_t>(entry.offset);
    std::vector<std::uint8_t> block(kNonce + entry.length + kTag);
    if (start + block.size() > size) {
        return nullptr;
    }
    env->GetByteArrayRegion(data, static_cast<jsize>(start), static_cast<jsize>(block.size()),
                            reinterpret_cast<jbyte*>(block.data()));
    std::vector<std::uint8_t> plain;
    if (!decryptEntry(entry, block, plain)) {
        return nullptr;
    }
    const jbyteArray result = env->NewByteArray(static_cast<jsize>(plain.size()));
    if (result != nullptr) {
        env->SetByteArrayRegion(result, 0, static_cast<jsize>(plain.size()),
                                reinterpret_cast<const jbyte*>(plain.data()));
    }
    wipe(plain);
    wipe(block);
    return result;
}

void JNICALL closePayload(JNIEnv*, jclass, jlong) {
    SecureZeroMemory(g_payload.key, sizeof(g_payload.key));
    g_payload.hasKey = false;
    g_payload.authenticatedEntries = false;
    g_payload.entries.clear();
    g_payload.entries.shrink_to_fit();
    g_payload.dataOffset = 0;
    g_payload.totalSize = 0;
    g_payload.open = false;
}

bool readClassName(const std::uint8_t* data, std::size_t size, std::string& name) {
    if (size < 10 || readU32(data) != 0xCAFEBABE) {
        return false;
    }
    const auto u16 = [data](std::size_t i) { return static_cast<std::size_t>(data[i] << 8 | data[i + 1]); };
    const std::size_t count = u16(8);
    if (count < 2) {
        return false;
    }
    std::vector<std::string> texts(count);
    std::vector<std::uint32_t> classes(count);
    std::size_t at = 10;
    for (std::size_t i = 1; i < count; ++i) {
        if (at >= size) {
            return false;
        }
        const int tag = data[at++];
        switch (tag) {
            case 1: {  // Utf8
                if (at + 2 > size || at + 2 + u16(at) > size) {
                    return false;
                }
                const std::size_t length = u16(at);
                texts[i].assign(reinterpret_cast<const char*>(data) + at + 2, length);
                at += 2 + length;
                break;
            }
            case 5:  // Long and Double take two slots
            case 6:
                at += 8;
                ++i;
                break;
            case 7:  // Class
                if (at + 2 > size) {
                    return false;
                }
                classes[i] = static_cast<std::uint32_t>(u16(at));
                at += 2;
                break;
            case 8:
            case 16:
            case 19:
            case 20:
                at += 2;
                break;
            case 15:
                at += 3;
                break;
            default:
                at += 4;
                break;
        }
        if (at > size) {
            return false;
        }
    }
    if (at + 4 > size) {
        return false;
    }
    const std::size_t self = u16(at + 2);
    if (self == 0 || self >= count || classes[self] == 0 || classes[self] >= count || texts[classes[self]].empty()) {
        return false;
    }
    name = texts[classes[self]];
    return true;
}

namespace {

[[noreturn]] void hookDetected(const std::string& details) {
    security::poison();
    security::report(XORSTR(99, "JVM_HOOK_DETECTED"), details);
    security::terminateNow();
}

jclass defineClass(JNIEnv* env, const std::string& name, jobject loader, const std::vector<std::uint8_t>& bytes) {
    const auto* data = reinterpret_cast<const jbyte*>(bytes.data());
    const auto size = static_cast<jsize>(bytes.size());
    jclass type = env->DefineClass(nullptr, loader, data, size);
    if (type == nullptr || env->ExceptionCheck()) {
        env->ExceptionClear();
        type = env->DefineClass(name.c_str(), loader, data, size);
        if (type == nullptr || env->ExceptionCheck()) {
            env->ExceptionClear();
            return nullptr;
        }
    }
    return type;
}

}  // namespace

// Defines every class of the payload in the given loader. A class can need another one that comes later in the file, so
// failed ones are tried again as long as a pass makes progress.
jboolean JNICALL definePayloadClasses(JNIEnv* env, jclass, jlong, jbyteArray data, jobject loader) {
    // Classes are restored directly in the mod jar; payload.dat class defining is disabled (implementation kept below).
    (void)env;
    (void)data;
    (void)loader;
    return JNI_TRUE;

    if (!g_payload.open || data == nullptr || loader == nullptr || g_classesDefined) {
        return JNI_FALSE;
    }
    if (!security::verifyJvm(g_hasJvmHash ? g_jvmHash : nullptr)) {
        return JNI_FALSE;
    }
    if (security::isJniTableHooked(env->functions)) {
        hookDetected(XORSTR(77, "JNIEnv DefineClass slot hijacked"));
    }
    const HMODULE jvm = GetModuleHandleW(XORSTR(41, L"jvm.dll").c_str());
    if (jvm == nullptr) {
        return JNI_FALSE;
    }
    const auto* defineWithSource = reinterpret_cast<const unsigned char*>(
        GetProcAddress(jvm, XORSTR(94, "JVM_DefineClassWithSource").c_str()));
    if (defineWithSource == nullptr) {
        return JNI_FALSE;
    }
    if (security::isPatchedProlog(defineWithSource)) {
        hookDetected(XORSTR(77, "JVM_DefineClassWithSource inline hook"));
    }

    std::vector<std::uint8_t> file(static_cast<std::size_t>(env->GetArrayLength(data)));
    env->GetByteArrayRegion(data, 0, static_cast<jsize>(file.size()), reinterpret_cast<jbyte*>(file.data()));

    // The original first defines native0/hidden/Hidden0 here, a helper class of the native-obfuscator it was built
    // with. This source has those methods back in Java, so the helper is not needed.

    std::vector<std::size_t> pending;
    for (std::size_t i = 0; i < g_payload.entries.size(); ++i) {
        if (g_payload.entries[i].type == kPayloadClass) {
            pending.push_back(i);
        }
    }
    if (pending.empty()) {
        return JNI_FALSE;
    }

    const std::string brainClass = XORSTR(52, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroNative");
    while (!pending.empty()) {
        std::vector<std::size_t> failed;
        for (const std::size_t i : pending) {
            const PayloadEntry& entry = g_payload.entries[i];
            const std::size_t start = g_payload.dataOffset + static_cast<std::size_t>(entry.offset);
            const std::size_t size = kNonce + entry.length + kTag;
            std::vector<std::uint8_t> bytes;
            std::string name;
            if (start + size > file.size()) {
                failed.push_back(i);
                continue;
            }
            std::vector<std::uint8_t> block(file.begin() + start, file.begin() + start + size);
            if (!decryptEntry(entry, block, bytes) || !readClassName(bytes.data(), bytes.size(), name)) {
                failed.push_back(i);
                continue;
            }
            if (security::isJniTableHooked(env->functions) || security::isPatchedProlog(defineWithSource)) {
                hookDetected(XORSTR(77, "JNIEnv or JVM_DefineClassWithSource hooked during class load"));
            }
            const jclass type = defineClass(env, name, loader, bytes);
            wipe(bytes);
            if (type == nullptr) {
                failed.push_back(i);
                continue;
            }
            if (name == brainClass && !neuro::registerNatives(env, type)) {
                security::report(XORSTR(99, "PAYLOAD_DEFINE_FAIL"), XORSTR(66, "Native brain registration rejected"));
                return JNI_FALSE;
            }
            env->DeleteLocalRef(type);
        }
        if (failed.size() == pending.size()) {
            security::report(XORSTR(99, "PAYLOAD_DEFINE_FAIL"),
                             XORSTR(77, "Failed to define payload classes natively (fail-closed)"));
            return JNI_FALSE;
        }
        pending.swap(failed);
    }
    wipe(file);
    g_classesDefined = true;
    return JNI_TRUE;
}

}  // namespace zelesta::engine
