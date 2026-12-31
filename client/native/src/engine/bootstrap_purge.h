#pragma once

#include <jni.h>

namespace zelesta::engine {

// Renames the bootstrap jar to a random name, overwrites it and deletes it (at the next reboot when it is still in use).
jboolean JNICALL purgeBootstrapJar(JNIEnv* env, jclass, jstring path);

}  // namespace zelesta::engine
