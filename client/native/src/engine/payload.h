#pragma once

#include <jni.h>

#include <cstdint>
#include <string>
#include <vector>

namespace zelesta::engine {

enum PayloadType { kPayloadClass = 0, kPayloadHashes = 1, kPayloadBrain = 2, kPayloadConfig = 3 };

struct PayloadEntry {
    int type;
    std::uint8_t id[8];
    std::uint32_t length;
    std::uint64_t offset;
};

// assets/zelesta/payload.dat. Key and expected jvm.dll hash come from the launcher (handshake.cpp).
struct Payload {
    bool open = false;
    bool hasKey = false;
    bool authenticatedEntries = false;  // version 4: the index entry is authenticated along with its block
    std::uint8_t key[32] = {};
    std::size_t dataOffset = 0;
    std::size_t totalSize = 0;
    std::vector<PayloadEntry> entries;
};

extern Payload g_payload;
extern bool g_hasJvmHash;
extern std::uint8_t g_jvmHash[32];

jlong JNICALL openPayload(JNIEnv* env, jclass, jbyteArray data, jbyteArray unused);
jint JNICALL payloadEntryCount(JNIEnv*, jclass, jlong handle);
jint JNICALL payloadEntryType(JNIEnv*, jclass, jlong handle, jint index);
jbyteArray JNICALL readPayloadEntry(JNIEnv* env, jclass, jlong handle, jint index, jbyteArray data);
void JNICALL closePayload(JNIEnv*, jclass, jlong handle);
jboolean JNICALL definePayloadClasses(JNIEnv* env, jclass, jlong handle, jbyteArray data, jobject loader);

// Name of the class in a class file, e.g. "java/lang/Object".
bool readClassName(const std::uint8_t* data, std::size_t size, std::string& name);

}  // namespace zelesta::engine
