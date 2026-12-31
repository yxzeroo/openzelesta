#pragma once

#include <jni.h>

namespace zelesta::engine {

// Gameplay formulas are called by number, so that the Java side does not show what they do. Unknown numbers throw
// IllegalStateException("E402").
float dispatch(int id, float a, float b, float c, float d, float e, float f, bool& unknown);

jobject JNICALL invokeNative0(JNIEnv* env, jclass, jint id, jobjectArray arguments);
jfloat JNICALL invokeNativeF1(JNIEnv* env, jclass, jint id, jfloat a);
jfloat JNICALL invokeNativeF2(JNIEnv* env, jclass, jint id, jfloat a, jfloat b);
jfloat JNICALL invokeNativeF3(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c);
jfloat JNICALL invokeNativeF4(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d);
jfloat JNICALL invokeNativeF5(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d, jfloat e);
jfloat JNICALL invokeNativeF6(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d, jfloat e,
                              jfloat f);

}  // namespace zelesta::engine
