#pragma once

#include <jni.h>
#include <windows.h>

#include <string>

namespace zelesta::launcher {

extern JavaVM* g_vm;
extern HMODULE g_module;

// Reports the violation, waits until it was sent, and ends the launcher.
[[noreturn]] void violation(const std::string& category, const std::string& details);

// True once violation() was called.
bool isViolated();

// Agents and attach options on the command line (searched anywhere in it) or set as system properties.
bool hasForbiddenJvmOptions(JavaVM* vm);

jboolean JNICALL initGuard(JNIEnv*, jclass);
jboolean JNICALL checkRuntime(JNIEnv*, jclass);
jboolean JNICALL verifyAuthenticodeNative(JNIEnv* env, jclass, jstring path);
jint JNICALL foldSeed(JNIEnv*, jclass, jint seed);

}  // namespace zelesta::launcher
