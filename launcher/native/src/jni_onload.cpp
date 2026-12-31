#include <jni.h>
#include <windows.h>

#include "attest_server.h"
#include "device_key.h"
#include "guard.h"
#include "shared/process_guard.h"
#include "shared/xorstr.h"

BOOL WINAPI DllMain(HINSTANCE module, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        zelesta::launcher::g_module = module;
        DisableThreadLibraryCalls(module);
    }
    return TRUE;
}

extern "C" __declspec(dllexport) jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    using namespace zelesta;
    using namespace zelesta::launcher;

    g_vm = vm;
    // Vendor process DACL hardening, HideThreadFromDebugger, and JVM option checks disabled.

    JNIEnv* env = nullptr;
    if (vm == nullptr || vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    const jclass guard = env->FindClass(XORSTR(70, "zelesta/boot/NativeGuard").c_str());
    if (guard == nullptr) {
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        return JNI_ERR;
    }
    const auto method = [](const char* name, const char* signature, auto function) {
        return JNINativeMethod{const_cast<char*>(name), const_cast<char*>(signature),
                               reinterpret_cast<void*>(function)};
    };
    const JNINativeMethod methods[] = {
        method("initGuard", "()Z", initGuard),
        method("checkRuntime", "()Z", checkRuntime),
        method("getOrCreateDeviceKeyPublic", "()Ljava/lang/String;", getOrCreateDeviceKeyPublic),
        method("getDeviceKeyProvider", "()Ljava/lang/String;", getDeviceKeyProvider),
        method("signDeviceChallenge", "([B)[B", signDeviceChallenge),
        method("registerAttestedChild", "(J[B)Ljava/lang/String;", registerAttestedChild),
        method("verifyAuthenticode", "(Ljava/lang/String;)Z", verifyAuthenticodeNative),
        method("foldSeed", "(I)I", foldSeed),
    };
    const bool ok = env->RegisterNatives(guard, methods, 8) == JNI_OK;
    env->DeleteLocalRef(guard);
    return ok ? JNI_VERSION_1_8 : JNI_ERR;
}
