#include "jni_boxes.h"

namespace zelesta::engine {

namespace {

jclass globalClass(JNIEnv* env, const char* name) {
    return static_cast<jclass>(env->NewGlobalRef(env->FindClass(name)));
}

BoxTypes load(JNIEnv* env) {
    BoxTypes t = {};
    if ((t.integerType = globalClass(env, "java/lang/Integer")) != nullptr) {
        t.integerValueOf = env->GetStaticMethodID(t.integerType, "valueOf", "(I)Ljava/lang/Integer;");
        t.intValue = env->GetMethodID(t.integerType, "intValue", "()I");
    }
    if ((t.floatType = globalClass(env, "java/lang/Float")) != nullptr) {
        t.floatValueOf = env->GetStaticMethodID(t.floatType, "valueOf", "(F)Ljava/lang/Float;");
        t.floatValue = env->GetMethodID(t.floatType, "floatValue", "()F");
    }
    if ((t.doubleType = globalClass(env, "java/lang/Double")) != nullptr) {
        t.doubleValueOf = env->GetStaticMethodID(t.doubleType, "valueOf", "(D)Ljava/lang/Double;");
        t.doubleValue = env->GetMethodID(t.doubleType, "doubleValue", "()D");
    }
    if ((t.longType = globalClass(env, "java/lang/Long")) != nullptr) {
        t.longValueOf = env->GetStaticMethodID(t.longType, "valueOf", "(J)Ljava/lang/Long;");
        t.longValue = env->GetMethodID(t.longType, "longValue", "()J");
    }
    if ((t.booleanType = globalClass(env, "java/lang/Boolean")) != nullptr) {
        t.booleanValueOf = env->GetStaticMethodID(t.booleanType, "valueOf", "(Z)Ljava/lang/Boolean;");
        t.booleanValue = env->GetMethodID(t.booleanType, "booleanValue", "()Z");
    }
    return t;
}

}  // namespace

bool BoxTypes::complete() const {
    return integerType && integerValueOf && intValue && floatType && floatValueOf && floatValue && doubleType &&
           doubleValueOf && doubleValue && longType && longValueOf && longValue && booleanType && booleanValueOf &&
           booleanValue;
}

const BoxTypes& boxTypes(JNIEnv* env) {
    static const BoxTypes types = load(env);
    return types;
}

void throwIllegalState(JNIEnv* env, const char* message) {
    const jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) {
        env->ThrowNew(type, message);
    }
}

jobject BoxedArguments::at(int index) const {
    if (index >= count_) {
        throwIllegalState(env_, "E401");
        return nullptr;
    }
    const jobject value = env_->GetObjectArrayElement(values_, index);
    return value == nullptr || env_->ExceptionCheck() ? nullptr : value;
}

float BoxedArguments::floatAt(int index) const {
    const jobject value = at(index);
    return value == nullptr ? 0.0F : env_->CallFloatMethod(value, boxTypes(env_).floatValue);
}

double BoxedArguments::doubleAt(int index) const {
    const jobject value = at(index);
    return value == nullptr ? 0.0 : env_->CallDoubleMethod(value, boxTypes(env_).doubleValue);
}

bool BoxedArguments::booleanAt(int index) const {
    const jobject value = at(index);
    return value != nullptr && env_->CallBooleanMethod(value, boxTypes(env_).booleanValue) == JNI_TRUE;
}

}  // namespace zelesta::engine
