#pragma once

#include <jni.h>

namespace zelesta::engine {

// Compares SHA-256(data) with the expected hash of a class file. A mismatch is reported and ends the game.
jboolean JNICALL verifyClassHash(JNIEnv* env, jclass, jstring name, jbyteArray data, jbyteArray expected);

}  // namespace zelesta::engine
