#include <jni.h>
#include <windows.h>

#include <cstdio>

#include "shared/xorstr.h"
#include "engine/native_trust.h"
#include "engine/registration.h"
#include "neuro/neuro_natives.h"
#include "security/anti_debug.h"
#include "security/hooks.h"
#include "security/integrity_state.h"
#include "security/startup.h"
#include "shared/telemetry.h"
#include "security/text_baseline.h"

HMODULE g_nativeModule = nullptr;

BOOL WINAPI DllMain(HINSTANCE module, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        g_nativeModule = module;
    }
    return TRUE;
}

namespace {

using namespace zelesta;

[[maybe_unused]] [[noreturn]] void startupFailed(const char* reason, const std::string& category,
                                                 const std::string& details) {
    security::poison(reason);
    security::report(category, details);
    security::terminateNow();
}

// Registers NeuroNative directly from the regular classpath when payload.dat is not used.
void registerNeuroNativesFromClasspath(JNIEnv* env) {
    const jclass neuroClass =
        env->FindClass(XORSTR(52, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroNative").c_str());
    if (neuroClass != nullptr && !env->ExceptionCheck()) {
        neuro::registerNatives(env, neuroClass);
        env->DeleteLocalRef(neuroClass);
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
}

}  // namespace

// Everything that has to be in place before Java may call into this library.
extern "C" __declspec(dllexport) jboolean zls_pre_onload(JavaVM* vm) {
    if (vm == nullptr) {
        return JNI_FALSE;
    }
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8) != JNI_OK || env == nullptr) {
        return JNI_FALSE;
    }
    engine::g_vm = vm;

    // Vendor anti-debug, JVMTI/JNI hook checks, .text baselines, process DACL hardening, and watchdog are disabled.
    if (!engine::registerPreLaunch(env) || !engine::registerStringVeil(env)) {
        return JNI_FALSE;
    }
    registerNeuroNativesFromClasspath(env);
    engine::g_trusted = true;
    return JNI_TRUE;
}

// The original also registered the natives of the obfuscator's native0.Loader here (see README).
extern "C" __declspec(dllexport) jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    JNIEnv* env = nullptr;
    vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
    if (!zls_pre_onload(vm)) {
        return JNI_ERR;
    }
    return JNI_VERSION_1_8;
}
