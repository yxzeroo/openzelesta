#include "registration.h"

#include <string>
#include <vector>

#include "shared/xorstr.h"
#include "bootstrap_purge.h"
#include "class_integrity.h"
#include "entitlements.h"
#include "gameplay.h"
#include "handshake.h"
#include "native_trust.h"
#include "payload.h"
#include "session.h"

namespace zelesta::engine {

namespace {

struct Binding {
    std::string name;
    const char* signature;
    void* function;
};

// The classes were renamed at some point; the first name that exists wins.
bool bind(JNIEnv* env, const std::vector<std::string>& classNames, std::vector<Binding>& bindings) {
    std::vector<JNINativeMethod> methods;
    for (Binding& binding : bindings) {
        methods.push_back({binding.name.data(), const_cast<char*>(binding.signature), binding.function});
    }
    for (const std::string& className : classNames) {
        const jclass type = env->FindClass(className.c_str());
        if (type == nullptr || env->ExceptionCheck()) {
            env->ExceptionClear();
            continue;
        }
        const bool ok = env->RegisterNatives(type, methods.data(), static_cast<jint>(methods.size())) == JNI_OK;
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        env->DeleteLocalRef(type);
        return ok;
    }
    return false;
}

}  // namespace

bool registerPreLaunch(JNIEnv* env) {
    std::vector<Binding> bindings = {
        {XORSTR(56, "confirmNativeTrust"), "(Ljava/lang/Class;)V", confirmNativeTrust},
        {XORSTR(56, "readHandshakeNative"), "()Ljava/lang/String;", readHandshakeNative},
        {XORSTR(56, "verifyClassHash"), "(Ljava/lang/String;[B[B)Z", verifyClassHash},
        {XORSTR(56, "openTicket"), "([B[B[B)[B", openTicket},
        {XORSTR(56, "openPayload"), "([B[B)J", openPayload},
        {XORSTR(56, "payloadEntryCount"), "(J)I", payloadEntryCount},
        {XORSTR(56, "payloadEntryType"), "(JI)I", payloadEntryType},
        {XORSTR(56, "readPayloadEntry"), "(JI[B)[B", readPayloadEntry},
        {XORSTR(56, "closePayload"), "(J)V", closePayload},
        {XORSTR(56, "invokeNative0"), "(I[Ljava/lang/Object;)Ljava/lang/Object;", invokeNative0},
        {XORSTR(56, "invokeNativeF1"), "(IF)F", invokeNativeF1},
        {XORSTR(56, "invokeNativeF2"), "(IFF)F", invokeNativeF2},
        {XORSTR(56, "invokeNativeF3"), "(IFFF)F", invokeNativeF3},
        {XORSTR(56, "invokeNativeF4"), "(IFFFF)F", invokeNativeF4},
        {XORSTR(56, "invokeNativeF5"), "(IFFFFF)F", invokeNativeF5},
        {XORSTR(56, "invokeNativeF6"), "(IFFFFFF)F", invokeNativeF6},
        {XORSTR(56, "openEntitlements"), "([B)Z", openEntitlements},
        {XORSTR(56, "definePayloadClasses"), "(J[BLjava/lang/ClassLoader;)Z", definePayloadClasses},
        {XORSTR(56, "purgeBootstrapJar"), "(Ljava/lang/String;)Z", purgeBootstrapJar},
        {XORSTR(56, "healthProof"), "(J)[B", healthProof},
    };
    return bind(env, {XORSTR(52, "zelesta/topka/bootstrap/ZelestaPreLaunch"), XORSTR(67, "zelesta/engine/PreLaunch")},
                bindings);
}

bool registerStringVeil(JNIEnv* env) {
    std::vector<Binding> bindings = {{XORSTR(32, "foldSeed"), "(I)I", foldSeed}};
    return bind(env, {XORSTR(114, "zelesta/topka/other/StringVeil"), XORSTR(25, "zelesta/engine/security/StringVeil")},
                bindings);
}

}  // namespace zelesta::engine
