#pragma once

#include <jni.h>

namespace zelesta::engine {

extern JavaVM* g_vm;

// Set once every native method was registered from inside this library.
extern bool g_trusted;

// Sets the class' static flags nativeTrustAnchor and, with a valid ticket and entitlements, nativeModuleGate.
// Modules check both before they do anything. Throws IllegalStateException("E404") when the second is refused.
void JNICALL confirmNativeTrust(JNIEnv* env, jclass, jclass type);

// Clears both flags again in every class that asked for them.
void revokeModuleGates();

// Seed scrambling for StringVeil: strings only decrypt correctly while the library is trusted.
jint JNICALL foldSeed(JNIEnv*, jclass, jint seed);

}  // namespace zelesta::engine
