#pragma once

#include <jni.h>

namespace zelesta::engine {

struct BoxTypes {
    jclass integerType, floatType, doubleType, longType, booleanType;
    jmethodID integerValueOf, floatValueOf, doubleValueOf, longValueOf, booleanValueOf;
    jmethodID intValue, floatValue, doubleValue, longValue, booleanValue;

    bool complete() const;
};

const BoxTypes& boxTypes(JNIEnv* env);

void throwIllegalState(JNIEnv* env, const char* message);

// Object[] access; a missing argument throws IllegalStateException("E401"), a null one reads as zero.
class BoxedArguments {
public:
    BoxedArguments(JNIEnv* env, jobjectArray values)
        : env_(env), values_(values), count_(env->GetArrayLength(values)) {}

    float floatAt(int index) const;
    double doubleAt(int index) const;
    bool booleanAt(int index) const;

private:
    jobject at(int index) const;

    JNIEnv* env_;
    jobjectArray values_;
    int count_;
};

}  // namespace zelesta::engine
