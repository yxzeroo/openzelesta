#pragma once

#include <jni.h>

namespace zelesta::neuro {

// Binds the native methods of NeuroNative; called right after the class was defined from the payload.
bool registerNatives(JNIEnv* env, jclass type);

}  // namespace zelesta::neuro
