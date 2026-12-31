#pragma once

#include <jni.h>

namespace zelesta::engine {

bool registerPreLaunch(JNIEnv* env);
bool registerStringVeil(JNIEnv* env);

}  // namespace zelesta::engine
