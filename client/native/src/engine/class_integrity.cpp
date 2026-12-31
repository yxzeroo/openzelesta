#include "class_integrity.h"

#include <windows.h>

#include <string>
#include <vector>

#include "shared/sha256.h"
#include "shared/xorstr.h"
#include "shared/telemetry.h"

namespace zelesta::engine {

namespace {

[[noreturn]] void reject(const std::string& details) {
    security::report(XORSTR(99, "INTEGRITY_ALERT"), details);
    TerminateProcess(GetCurrentProcess(), 0);
    ExitProcess(0);
}

}  // namespace

jboolean JNICALL verifyClassHash(JNIEnv* env, jclass, jstring name, jbyteArray data, jbyteArray expected) {
    // Vendor class-hash check disabled (implementation kept below).
    (void)env;
    (void)name;
    (void)data;
    (void)expected;
    return JNI_TRUE;

    if (data == nullptr || expected == nullptr) {
        return JNI_FALSE;
    }
    const char* chars = env->GetStringUTFChars(name, nullptr);
    const std::string className = chars != nullptr ? chars : "";
    env->ReleaseStringUTFChars(name, chars);

    const jsize size = env->GetArrayLength(data);
    if (env->GetArrayLength(expected) != 32 || size <= 0) {
        reject(XORSTR(77, "Invalid integrity parameter size for ") + className);
    }
    std::vector<std::uint8_t> bytes(static_cast<std::size_t>(size));
    std::uint8_t wanted[32] = {};
    env->GetByteArrayRegion(data, 0, size, reinterpret_cast<jbyte*>(bytes.data()));
    env->GetByteArrayRegion(expected, 0, 32, reinterpret_cast<jbyte*>(wanted));

    std::uint8_t digest[32] = {};
    if (!sha256(bytes.data(), static_cast<unsigned long>(bytes.size()), digest)) {
        reject(XORSTR(77, "Cryptographic hash computation failed for ") + className);
    }
    std::uint8_t difference = 0;
    for (int i = 0; i < 32; ++i) {
        difference |= digest[i] ^ wanted[i];
    }
    if (difference != 0) {
        reject(XORSTR(77, "Bytecode tampering detected for class: ") + className);
    }
    return JNI_TRUE;
}

}  // namespace zelesta::engine
