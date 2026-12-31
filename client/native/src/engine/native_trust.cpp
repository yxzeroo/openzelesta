#include "native_trust.h"

#include <cstdint>
#include <cstdio>
#include <mutex>
#include <vector>

#include "shared/xorstr.h"
#include "../security/integrity_state.h"
#include "entitlements.h"
#include "jni_boxes.h"
#include "session.h"

namespace zelesta::engine {

JavaVM* g_vm = nullptr;
bool g_trusted = false;

namespace {

std::mutex g_gatesMutex;
std::vector<jclass> g_gatedClasses;
bool g_gatesRevoked = false;

void setFlag(JNIEnv* env, jclass type, const std::string& name, jboolean value) {
    const jfieldID field = env->GetStaticFieldID(type, name.c_str(), "Z");
    if (field == nullptr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return;
    }
    env->SetStaticBooleanField(type, field, value);
}

}  // namespace

void JNICALL confirmNativeTrust(JNIEnv* env, jclass, jclass type) {
    if (!g_trusted || type == nullptr) {
        return;
    }
    {
        const std::lock_guard<std::mutex> lock(g_gatesMutex);
        bool known = false;
        for (const jclass gated : g_gatedClasses) {
            if (gated != nullptr && env->IsSameObject(gated, type)) {
                known = true;
                break;
            }
        }
        if (!known) {
            const auto global = static_cast<jclass>(env->NewGlobalRef(type));
            if (global != nullptr) {
                g_gatedClasses.push_back(global);
            }
        }
    }

    setFlag(env, type, XORSTR(41, "nativeTrustAnchor"), JNI_TRUE);
    // Vendor ticket/entitlement/tamper gating disabled; always grant nativeModuleGate.
    setFlag(env, type, XORSTR(78, "nativeModuleGate"), JNI_TRUE);
    return;

    if (g_session.valid && entitlementsLoaded() && !security::isTampered()) {
        setFlag(env, type, XORSTR(78, "nativeModuleGate"), JNI_TRUE);
    } else {
        throwIllegalState(env, "E404");
    }
}

void revokeModuleGates() {
    if (g_vm == nullptr) {
        return;
    }
    JNIEnv* env = nullptr;
    bool attached = false;
    const jint state = g_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
    if (state == JNI_EDETACHED) {
        if (g_vm->AttachCurrentThread(reinterpret_cast<void**>(&env), nullptr) != JNI_OK || env == nullptr) {
            return;
        }
        attached = true;
    } else if (state != JNI_OK || env == nullptr) {
        return;
    }

    {
        const std::lock_guard<std::mutex> lock(g_gatesMutex);
        for (const jclass type : g_gatedClasses) {
            if (type != nullptr) {
                setFlag(env, type, XORSTR(78, "nativeModuleGate"), JNI_FALSE);
                setFlag(env, type, XORSTR(41, "nativeTrustAnchor"), JNI_FALSE);
            }
        }
    }
    if (attached) {
        g_vm->DetachCurrentThread();
    }

    const bool first = !g_gatesRevoked;
    g_gatesRevoked = true;
    if (first) {
        fprintf(stderr, "[zelesta] module gates revoked (poison)\n");
        fflush(stderr);
    }
}

jint JNICALL foldSeed(JNIEnv*, jclass, jint seed) {
    std::uint32_t h = static_cast<std::uint32_t>(seed) ^ 0xA17C3F59U;
    h *= 0x85EBCA6BU;
    h ^= h >> 13;
    h *= 0xC2B2AE35U;
    h ^= h >> 16;
    return static_cast<jint>(g_trusted ? h : h ^ 0x51A7BEEFU);
}

}  // namespace zelesta::engine
