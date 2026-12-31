#include "neuro_natives.h"

#include <string>
#include <vector>

#include "shared/xorstr.h"
#include "brain.h"

namespace zelesta::neuro {

namespace {

void throwIllegalArgument(JNIEnv* env, const char* message) {
    const jclass type = env->FindClass("java/lang/IllegalArgumentException");
    if (type != nullptr) {
        env->ThrowNew(type, message);
    }
}

std::vector<float> readFloats(JNIEnv* env, jfloatArray array) {
    std::vector<float> out(static_cast<std::size_t>(env->GetArrayLength(array)));
    if (!out.empty()) {
        env->GetFloatArrayRegion(array, 0, static_cast<jsize>(out.size()), out.data());
    }
    return out;
}

std::vector<std::vector<float>> readRows(JNIEnv* env, jobjectArray array, int count) {
    std::vector<std::vector<float>> out(static_cast<std::size_t>(count));
    for (int i = 0; i < count; ++i) {
        const auto row = static_cast<jfloatArray>(env->GetObjectArrayElement(array, i));
        out[i] = readFloats(env, row);
        env->DeleteLocalRef(row);
    }
    return out;
}

void writeFloats(JNIEnv* env, jfloatArray array, const std::vector<float>& values) {
    env->SetFloatArrayRegion(array, 0, static_cast<jsize>(values.size()), values.data());
}

void writeRows(JNIEnv* env, jobjectArray array, const std::vector<std::vector<float>>& rows, int count) {
    for (int i = 0; i < count; ++i) {
        const auto row = static_cast<jfloatArray>(env->GetObjectArrayElement(array, i));
        writeFloats(env, row, rows[i]);
        env->DeleteLocalRef(row);
    }
}

bool hasLength(JNIEnv* env, jarray array, int length) {
    return array != nullptr && env->GetArrayLength(array) == length;
}

bool isMatrix(JNIEnv* env, jobjectArray array, int rows, int columns) {
    if (!hasLength(env, array, rows)) {
        return false;
    }
    for (int i = 0; i < rows; ++i) {
        const auto row = static_cast<jarray>(env->GetObjectArrayElement(array, i));
        const bool ok = hasLength(env, row, columns);
        env->DeleteLocalRef(row);
        if (!ok) {
            return false;
        }
    }
    return true;
}

bool readShape(JNIEnv* env, jintArray array, Shape& shape) {
    if (!hasLength(env, array, 5)) {
        return false;
    }
    jint values[5];
    env->GetIntArrayRegion(array, 0, 5, values);
    shape = {static_cast<int>(values[0]), static_cast<int>(values[1]), static_cast<int>(values[2]),
             static_cast<int>(values[3]), static_cast<int>(values[4])};
    return true;
}

jboolean JNICALL isBrainAttached(JNIEnv*, jclass) { return g_brain.attached ? JNI_TRUE : JNI_FALSE; }

// The embedded network as a Java object, but without its weights: the parameter array is empty.
jobject JNICALL getEmbeddedBrain(JNIEnv* env, jclass) {
    if (env == nullptr || !g_brain.attached) {
        return nullptr;
    }
    const auto create = [env](const std::string& className, const char* signature, auto... arguments) -> jobject {
        const jclass type = env->FindClass(className.c_str());
        if (type == nullptr) {
            return nullptr;
        }
        const jmethodID constructor = env->GetMethodID(type, "<init>", signature);
        return constructor == nullptr ? nullptr : env->NewObject(type, constructor, arguments...);
    };
    const auto array = [env](const std::vector<float>& values) {
        const jfloatArray out = env->NewFloatArray(static_cast<jsize>(values.size()));
        env->SetFloatArrayRegion(out, 0, static_cast<jsize>(values.size()), values.data());
        return out;
    };

    const Shape& s = g_brain.embeddedShape;
    const jobject shape =
        create(XORSTR(56, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroNetwork$Shape"), "(IIIII)V",
               s.features, s.embed, s.hidden, s.heads, s.window);
    if (shape == nullptr) {
        return nullptr;
    }
    const jobject scaler = create(XORSTR(56, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroScaler"),
                                  "([F[F)V", array(g_brain.mean), array(g_brain.std));
    if (scaler == nullptr) {
        return nullptr;
    }
    const jclass floatArray = env->FindClass("[F");
    if (floatArray == nullptr) {
        return nullptr;
    }
    const jobjectArray parameters = env->NewObjectArray(0, floatArray, nullptr);
    if (parameters == nullptr) {
        return nullptr;
    }
    const Style& t = g_brain.style;
    const jobject style =
        create(XORSTR(56, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain$Style"), "(FFFFFFFI)V",
               t.yawPeak, t.pitchPeak, t.yawAccel, t.pitchAccel, t.yawGain, t.pitchGain, t.noiseCorrelation,
               t.maxAttackDelay);
    if (style == nullptr) {
        return nullptr;
    }
    const Meta& m = g_brain.meta;
    const jobject meta = create(XORSTR(56, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain$Meta"),
                                "(IJJIIJJIFFFFFF)V", m.generation, static_cast<jlong>(m.epochs),
                                static_cast<jlong>(m.steps), m.frames, m.records, static_cast<jlong>(m.trainedAt),
                                static_cast<jlong>(m.trainMillis), m.parameterCount, m.fit, m.error, m.aimError,
                                m.timingAccuracy, m.onTarget, m.humanOnTarget);
    if (meta == nullptr) {
        return nullptr;
    }
    const std::string signature = XORSTR(56,
                                         "(ILzelesta/topka/features/module/impl/combat/aura/neuro/NeuroNetwork$Shape;"
                                         "Lzelesta/topka/features/module/impl/combat/aura/neuro/NeuroScaler;[[F"
                                         "Lzelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain$Style;"
                                         "Lzelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain$Meta;)V");
    return create(XORSTR(56, "zelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain"), signature.c_str(),
                  g_brain.version, shape, scaler, parameters, style, meta);
}

jboolean JNICALL attachBrain(JNIEnv* env, jclass, jintArray shapeArray, jobjectArray parameters) {
    Shape shape = {};
    if (readShape(env, shapeArray, shape) && shape.valid() && hasLength(env, parameters, kParameterTensors)) {
        int sizes[kParameterTensors];
        shape.tensorSizes(sizes);
        bool fits = true;
        for (int i = 0; i < kParameterTensors && fits; ++i) {
            const auto tensor = static_cast<jarray>(env->GetObjectArrayElement(parameters, i));
            fits = hasLength(env, tensor, sizes[i]);
            env->DeleteLocalRef(tensor);
        }
        if (fits) {
            std::vector<std::vector<float>> tensors = readRows(env, parameters, kParameterTensors);
            if (attachWeights(shape, tensors)) {
                return JNI_TRUE;
            }
        }
    }
    throwIllegalArgument(env, "invalid neuro brain");
    return JNI_FALSE;
}

// One frame of inference. All state lives in the arrays and is written back; returns the new number of remembered
// frames.
jint JNICALL stepNative(JNIEnv* env, jclass, jintArray shapeArray, jfloatArray features, jobjectArray history,
                  jfloatArray recurrent, jfloatArray state, jobjectArray keys, jobjectArray values, jint count,
                  jfloatArray output, jfloatArray trunk) {
    Shape shape = {};
    if (!readShape(env, shapeArray, shape) || !g_brain.attached || !(g_brain.shape == shape) || !shape.valid() ||
        count < 0 || count > shape.window || !hasLength(env, features, shape.features) ||
        !isMatrix(env, history, kConvolutionTaps - 1, shape.embed) || !hasLength(env, recurrent, shape.hidden) ||
        !hasLength(env, state, shape.hidden) || !isMatrix(env, keys, shape.window, shape.hidden) ||
        !isMatrix(env, values, shape.window, shape.hidden) || !hasLength(env, output, kOutputs) ||
        !hasLength(env, trunk, shape.hidden)) {
        throwIllegalArgument(env, "invalid neuro shape");
        return count;
    }

    StepState s = {};
    s.features = readFloats(env, features);
    s.history = readRows(env, history, kConvolutionTaps - 1);
    s.recurrent = readFloats(env, recurrent);
    s.state = readFloats(env, state);
    s.keys = readRows(env, keys, shape.window);
    s.values = readRows(env, values, shape.window);
    s.count = count;
    step(shape, g_brain.weights.views(), s);

    writeRows(env, history, s.history, kConvolutionTaps - 1);
    writeFloats(env, recurrent, s.recurrent);
    writeFloats(env, state, s.state);
    writeRows(env, keys, s.keys, s.count);
    writeRows(env, values, s.values, s.count);
    writeFloats(env, output, s.output);
    writeFloats(env, trunk, s.trunk);
    return s.count;
}

}  // namespace

bool registerNatives(JNIEnv* env, jclass type) {
    std::string names[] = {XORSTR(72, "isBrainAttached"), XORSTR(86, "getEmbeddedBrain"), XORSTR(39, "attachBrain"),
                           XORSTR(121, "step")};
    std::string embedded = XORSTR(97, "()Lzelesta/topka/features/module/impl/combat/aura/neuro/NeuroBrain;");
    const JNINativeMethod methods[] = {
        {names[0].data(), const_cast<char*>("()Z"), isBrainAttached},
        {names[1].data(), embedded.data(), getEmbeddedBrain},
        {names[2].data(), const_cast<char*>("([I[[F)Z"), attachBrain},
        {names[3].data(), const_cast<char*>("([I[F[[F[F[F[[F[[FI[F[F)I"), stepNative},
    };
    return env->RegisterNatives(type, methods, 4) == JNI_OK && !env->ExceptionCheck();
}

}  // namespace zelesta::neuro
