#include "gameplay.h"

#include <cmath>
#include <cstdint>
#include <cstdlib>

#include "../security/integrity_state.h"
#include "entitlements.h"
#include "jni_boxes.h"

namespace zelesta::engine {

namespace {

using security::isTampered;

// Rotation speeds the last call used; only written, probably read by a debug view once.
volatile float g_lastPolarYaw = 0.0F;
volatile float g_lastSpookyYaw = 0.0F;

// Counts calls after tampering was noticed; drives the wobble below.
std::uint32_t g_tamperedCalls = 0;

float minimum(float a, float b) { return a < b ? a : b; }
float maximum(float a, float b) { return a > b ? a : b; }

// Math.min(float, float) of Java: not a number when either argument is not.
float javaMin(float a, float b) {
    if (std::isnan(a)) {
        return a;
    }
    return b >= a ? a : b;
}

float clamp(float value, float low, float high) { return value < low ? low : minimum(high, value); }
float clamp01(float value) { return clamp(value, 0.0F, 1.0F); }
float lerp(float from, float to, float t) { return (to - from) * t + from; }
float angleDelta(float from, float to) { return std::remainder(to - from, 360.0F); }

// Math.round(float) of Java, as a float.
float javaRound(float value) {
    if (std::isnan(value)) {
        return 0.0F;
    }
    const double rounded = std::floor(static_cast<double>(value) + 0.5);
    if (rounded <= -2147483648.0) {
        return -2147483648.0F;
    }
    if (rounded >= 2147483647.0) {
        return 2147483648.0F;
    }
    return static_cast<float>(static_cast<std::int32_t>(rounded));
}

float wrapDegrees(float angle) {
    float wrapped = std::fmod(angle, 360.0F);
    if (wrapped >= 180.0F) {
        wrapped -= 360.0F;
    }
    if (wrapped < -180.0F) {
        wrapped += 360.0F;
    }
    return wrapped;
}

float smoothstep(float t) { return (3.0F - (t + t)) * (t * t); }

float smootherstep(float value) {
    const float t = clamp01(value);
    const float cube = t * t * t;
    return cube * 10.0F - cube * 15.0F * t + cube * 6.0F * t * t;
}

float copySign(float magnitude, float sign) { return std::copysign(magnitude, sign); }

// When tampering was noticed the aim gets a slow sine error of up to 45 degrees instead of failing visibly.
float tamperWobble(float speed) {
    if (!isTampered()) {
        return 0.0F;
    }
    ++g_tamperedCalls;
    return std::sin(static_cast<float>(g_tamperedCalls) * speed) * 45.0F;
}

// ---- aura/rotation/SmoothRotation ----

float approach(float from, float to, float maxStep) { return clamp(to - from, -maxStep, maxStep) + from; }

float smoothTurnSpeed(float distance, float slow, float fast) {
    const float t = clamp01(distance / tuned(TuningValue::SmoothTurnDistance));
    return smoothstep(t) * (fast - slow) + slow;
}

float randomBetween(float low, float high) {
    return static_cast<float>(std::rand()) / 32767.0F * (high - low) + low;
}

float smoothFalloff(float from, float to, float value, float scale) {
    return smoothstep(clamp01((value - from) / (to - from))) * scale;
}

float lerpByAngle(float angle, float from, float to, float range) {
    return clamp01(angle / range) * (to - from) + from;
}

// ---- aura/rotation/GrimRotation ----

float grimStep(float delta, float factor, float limit) {
    const float scaled = delta * factor;
    const float wobble = tamperWobble(0.17F);
    if (limit > std::fabs(scaled)) {
        return wobble + clamp(delta, -limit, limit);
    }
    return wobble + scaled;
}

float grimTurn(float from, float to, float maxStep) {
    const float delta = angleDelta(from, to);
    const float wobble = tamperWobble(0.19F);
    return clamp(delta, -maxStep, maxStep) + from + wobble;
}

float grimEase(float from, float to, float minStep, float maxStep) {
    const float delta = wrapDegrees(to - from);
    const float step = clamp(delta * 0.45F, -maxStep, maxStep);
    if (minStep > std::fabs(step)) {
        return clamp(delta, -minStep, minStep);
    }
    return step;
}

float sineOffset(float base, float amplitude, float phase) {
    return static_cast<float>(std::sin(static_cast<double>(phase))) * amplitude + base;
}

// ---- aura/neuro/NeuroLimits ----

// Limits a predicted turn to a little more than the player's own last turn in that direction.
float limitTurn(float turn, float reference, float limit) {
    const float allowed = javaMin(limit * tuned(TuningValue::TurnLimitScale),
                                  std::fabs(reference) * tuned(TuningValue::TurnReferenceScale) +
                                      tuned(TuningValue::TurnSlack));
    const float backwards = tuned(TuningValue::TurnSlack);
    return reference >= 0.0F ? clamp(turn, -backwards, allowed) : clamp(turn, -allowed, backwards);
}

float limitAcceleration(float turn, float reference, float limit, float maxAcceleration, float lastTurn,
                        float lastAcceleration) {
    const float wanted = limitTurn(turn, reference, limit);
    const float maxJerk =
        tuned(TuningValue::JerkScale) * maxAcceleration * tuned(TuningValue::JerkSlack);
    const float jerk = clamp(wanted - lastTurn - lastAcceleration, -maxJerk, maxJerk);
    const float acceleration = clamp(jerk + lastAcceleration, -maxAcceleration * tuned(TuningValue::AccelerationScale),
                                     tuned(TuningValue::AccelerationScale) * maxAcceleration);
    return limitTurn(acceleration + lastTurn, reference, limit);
}

// Minecraft's mouse sensitivity: (s * 0.6 + 0.2)^3 * 8 * 0.15 degrees per mouse count.
float mouseStep(float sensitivity) {
    const float f = sensitivity * 0.6F + 0.2F;
    return f * f * f * 8.0F * 0.15F;
}

float roundToStep(float value, float step) {
    return static_cast<float>(static_cast<int>(std::floor(value / step + 0.5F))) * step;
}

float decay(float value, float rate, float time) { return std::exp(-rate * time) * value; }

// Moves value towards zero by amount without crossing it; zero inside the dead zone.
float shrink(float value, float amount, float deadZone) {
    if (deadZone >= std::fabs(value)) {
        return 0.0F;
    }
    const float moved = value > 0.0F ? value - amount : value + amount;
    if ((value > 0.0F && moved < 0.0F) || (value < 0.0F && moved > 0.0F)) {
        return 0.0F;
    }
    return moved;
}

float deadZoneClamp(float value, float deadZone, float limit) {
    return deadZone > std::fabs(value) ? 0.0F : clamp(value, -limit, limit);
}

// ---- aura/rotation/FuntimeRotation ----

float smootherLerp(float from, float to, float progress) {
    const float t = clamp01(progress);
    const float cube = t * t * t;
    return (cube * 10.0F - cube * 15.0F * t + cube * 6.0F * t * t) * (to - from) + from;
}

float scaleByAngle(float value, float angle, float low, float high) {
    return ((high - low) * clamp01(std::fabs(angle) / 90.0F) + low) * value;
}

float scaleBySquaredAngle(float value, float range, float low, float high) {
    const float t = clamp01(std::fabs(value) / (range > 0.0F ? range : 70.0F));
    return (t * t * (high - low) + low) * value;
}

float bezier(float p0, float p1, float p2, float p3, float t) {
    const float u = 1.0F - t;
    return u * 3.0F * u * t * p1 + u * u * u * p0 + u * 3.0F * t * t * p2 + t * t * t * p3;
}

float dampSmall(float value, float threshold, float factor) {
    return threshold > std::fabs(value) ? value * factor : value;
}

// ---- aura/neuro/NeuroFeatures ----

float signedLog(float value) { return copySign(static_cast<float>(std::log1p(static_cast<double>(std::fabs(value)))), value); }
float signedExp(float value) { return copySign(static_cast<float>(std::expm1(static_cast<double>(std::fabs(value)))), value); }

// ---- movement/ElytraBoost ----

float boostByAngle(float angle) {
    static constexpr float limits[] = {4.0F, 8.0F, 11.0F, 15.0F, 21.0F, 28.0F};
    static constexpr float speeds[] = {2.2F, 2.1F, 2.0F, 1.9F, 1.8F, 1.7F, 1.6F};
    int i = 0;
    while (i < 6 && angle >= limits[i]) {
        ++i;
    }
    return speeds[i];
}

// ---- aura/rotation/PolarRotation ----

float polarStep(float from, float to, float speed, float boost) {
    const float step = angleDelta(from, to) * (speed * 0.1F + boost * 0.05F);
    return clamp(step, -speed, speed);
}

float polarDivide(float from, float to, float divisor) {
    const float yaw = angleDelta(from, to) / (divisor > 0.0F ? divisor : 1.0F) + from;
    g_lastPolarYaw = yaw;
    return yaw;
}

// ---- aura/rotation/SpookyTimeRotation ----

float springTurn(float from, float to, float progress, float damping) {
    const float delta = angleDelta(from, to);
    const float t = clamp01(progress);
    const float phase = t * 3.1415927F;
    return (1.0F - std::exp(-damping * t) * std::cos(phase + phase)) * delta + from;
}

float tanhBlend(float angle, float low, float high) { return std::tanh(angle / 45.0F) * (high - low) + low; }

float signedPower(float value, float scale, float exponent) {
    return std::pow(std::fabs(value) * scale, exponent) * (value < 0.0F ? -1.0F : 1.0F);
}

float tremor(float base, float amplitude, float time) {
    return std::sin(time * 1.57F) * std::cos(time * 0.73F) * amplitude + base;
}

float softTurn(float from, float to, float maxStep, float softRange) {
    const float delta = angleDelta(from, to);
    const float distance = std::fabs(delta);
    const float limit = distance > softRange ? maxStep : distance / softRange * maxStep;
    const float yaw = clamp(delta, -limit, limit) + from;
    g_lastSpookyYaw = yaw;
    return yaw;
}

// ---- aura/rotation/ReallyworldRotation ----

float steppedTurn(float from, float to, float maxStep, float step) {
    float delta = clamp(angleDelta(from, to), -maxStep, maxStep);
    if (step > 0.0001F) {
        delta = std::round(delta / step) * step;
    }
    return delta + from;
}

float easeInByAngle(float angle, float low, float high) {
    const float t = clamp01(angle / 60.0F);
    return t * t * (high - low) + low;
}

float easeInScaled(float progress, float low, float high) {
    const float t = clamp01(progress);
    return ((high - low) * t + low) * (t * t);
}

// The usual shader hash: fract(sin(seed * 12.9898) * 43758.547), moved to -1..1.
float hashJitter(float base, float seed, float amplitude) {
    const float x = std::sin(seed * 12.9898F) * 43758.547F;
    const float fraction = x - std::floor(x) - 0.5F;
    return (fraction + fraction) * amplitude + base;
}

float fractionTurn(float from, float to, float factor) {
    const float delta = angleDelta(from, to);
    return clamp(factor, 0.01F, 1.0F) * delta + from;
}

// ---- aura/rotation/ShardRotation ----

float shardYawSpeed(float charge, float scale, float progress, float cap) {
    const float t = clamp01((progress - 0.4F) / 0.6F);
    return minimum((charge * 18.0F + 10.5F) * scale, (t * 17.0F + 15.5F) * cap);
}

float shardSmooth(float target, float previous, float limit) {
    const float moved = clamp(target - previous, -(limit * 0.95F), limit * 0.95F) + previous;
    return clamp(moved, -limit, limit);
}

// ---- player/MoveUtil ----

// Yaw the player actually moves in, from the forward and sideways input.
float movementYaw(float yaw, float forward, float sideways) {
    if (forward == 0.0F && sideways == 0.0F) {
        return yaw;
    }
    if (forward == 0.0F) {
        yaw = sideways <= 0.0F ? yaw + 90.0F : yaw + -90.0F;
    } else {
        if (sideways > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
        } else if (sideways < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
        }
        if (forward < 0.0F) {
            yaw += 180.0F;
        }
    }
    float wrapped = std::fmod(yaw + 180.0F, 360.0F);
    if (wrapped < 0.0F) {
        wrapped += 360.0F;
    }
    return wrapped - 180.0F;
}

// ---- aura/GcdUtil ----

float limitedMouseMove(float wanted, float limit, float step) {
    const float cap = std::fabs(limit);
    if (std::fabs(wanted) > cap) {
        wanted = limit;
    }
    const float moved = javaRound(wanted / step) * step;
    if (moved != 0.0F || !(cap >= step)) {
        return moved;
    }
    const float direction = limit != 0.0F ? copySign(1.0F, limit) : limit;
    return direction * step;
}

}  // namespace

float dispatch(int id, float a, float b, float c, float d, float e, float f, bool& unknown) {
    unknown = false;
    switch (id) {
        case 11383: return approach(a, b, c);
        case 12043: return limitTurn(a, b, c);

        // player/ElytraGlidePredictor
        case 15753: {
            const float delta = b - a;
            if (delta > c) {
                return a + c;
            }
            return delta < -c ? a - c : b;
        }
        case 15754: return a + b - c;
        case 15755: return (c - a) * b + a;

        case 19247: return smoothTurnSpeed(a, b, c);
        case 19248: return randomBetween(a, b);
        case 19249: return smoothFalloff(a, b, c, d);
        case 19250: return lerpByAngle(a, b, c, 180.0F);
        case 19251: return clamp(a, b, c);
        case 19539: return roundToStep(a, b);

        case 20897: return grimStep(a, b, c);
        case 20898: return grimTurn(a, b, c);
        case 20899: return grimEase(a, b, c, d);
        case 20900: return lerp(a, b, c);
        case 20901: return sineOffset(a, b, c);

        case 24167: return limitAcceleration(a, b, c, d, e, f);
        case 27169: return mouseStep(a);
        case 27170: return approach(a, b, c);
        case 27171: return decay(a, b, c);
        case 27172: return shrink(a, b, c);
        case 27173: return deadZoneClamp(a, b, c);

        case 28179: return smootherstep(a);
        case 28180: return smootherLerp(a, b, c);
        case 28181: return scaleByAngle(a, b, c, d);
        case 28182: return scaleBySquaredAngle(a, b, c, d);
        case 28183: return bezier(a, b, c, d, e);
        case 28184: return dampSmall(a, b, c);

        case 28417: return wrapDegrees(a);
        case 28418: return signedLog(a);
        case 28419: return signedExp(a);
        case 28420: return wrapDegrees(a - b);
        case 28421: return clamp01(a / (b > 0.0F ? b : 6.0F));
        case 28422: return clamp01(a / (b > 0.0F ? b : 20.0F));

        case 31297: return boostByAngle(a);
        case 31298: return lerp(a, b, c);
        case 31299: return minimum(c, a + b);

        case 31504: return polarStep(a, b, c, d);
        case 31505: return lerpByAngle(a, b, c, 90.0F);
        case 31506: return polarDivide(a, b, c);
        case 31507: return maximum(c, a * b);
        case 31508: return minimum(c, a + b);

        case 31776: return springTurn(a, b, c, d);
        case 31777: return tanhBlend(a, b, c);
        case 31778: return signedPower(a, b, c);
        case 31779: return tremor(a, b, c);
        case 31780: return decay(a, b, c);
        case 31781: return softTurn(a, b, c, d);

        case 32048: return steppedTurn(a, b, c, d);
        case 32049: return easeInByAngle(a, b, c);
        case 32050: return easeInScaled(a, b, c);
        case 32051: return hashJitter(a, b, c);
        case 32052: return fractionTurn(a, b, c);

        case 32258: return minimum(a * 0.25F, 0.04F);  // HvHRotation
        case 32259: return a * 30.0F + 60.0F;          // SnapRotation

        case 32272: return smoothstep(clamp01(a * 0.125F));
        case 32273: return clamp((a - 0.2F) / 1.05F, 0.34F, 1.0F);
        case 32274: return shardYawSpeed(a, b, c, d);
        case 32275: return minimum((a * 11.5F + 7.5F) * b, c * 21.0F);
        case 32276: return shardSmooth(a, b, c);
        case 32277: return clamp((a - 0.45F) / 1.05F, 0.45F, 1.0F);

        case 39681: return movementYaw(a, b, c);
        case 39682:
        case 39683: return a == 0.0F || b == 0.0F ? 1.0F : 0.70710677F;  // diagonal movement
        case 39684: return a * b * c;
        case 39685: return b * 0.1F + a;
        case 39686: return (1.0F - b) * a;

        case 39937: return javaRound(a / (b * 0.15F)) * (b * 0.15F);
        case 39938: return limitedMouseMove(a, b, c);
        case 39939: return javaRound(a / b);

        case 39957: return c >= a + b ? 1.0F : 0.0F;  // AutoTotem
        case 39960: return a * 100.0F >= b ? 1.0F : 0.0F;  // TriggerBot

        default:
            unknown = true;
            return 0.0F;
    }
}

namespace {

// The formulas that take doubles or booleans arrive as boxed arguments.
float dispatchBoxed(JNIEnv* env, int id, jobjectArray arguments, bool& unknown) {
    const BoxedArguments args(env, arguments);
    unknown = false;
    switch (id) {
        case 39952: {  // ExplosionUtil: vanilla explosion damage from power, squared distance and exposure
            const float exposure = args.floatAt(2);
            const double squaredDistance = args.doubleAt(1);
            const double diameter = static_cast<double>(args.floatAt(0)) * 2.0;
            const double distance = std::sqrt(squaredDistance) / diameter;
            if (distance > 1.0 || exposure <= 0.0F) {
                return 0.0F;
            }
            const double impact = (1.0 - distance) * exposure;
            return static_cast<float>((impact * impact + impact) * 0.5 * 7.0 * diameter + 1.0);
        }
        case 39958:  // AutoTotem: falling and not on the ground
            return !args.booleanAt(0) && args.doubleAt(1) < -0.8 ? 1.0F : 0.0F;
        case 39961:  // TriggerBot
            return args.floatAt(0) > 0.0F && !args.booleanAt(1) && !args.booleanAt(2) && !args.booleanAt(3) &&
                           !args.booleanAt(4)
                       ? 1.0F
                       : 0.0F;
        case 39962: {  // Scaffold: yaw towards a point
            const double z = args.doubleAt(1);
            const double x = args.doubleAt(0);
            float yaw = std::fmod(static_cast<float>(std::atan2(z, x) * 57.29577951308232) - 90.0F + 180.0F, 360.0F);
            if (yaw < 0.0F) {
                yaw += 360.0F;
            }
            return yaw - 180.0F;
        }
        case 39963: {  // Scaffold: pitch towards a point
            const double z = args.doubleAt(2);
            const double x = args.doubleAt(0);
            const double y = args.doubleAt(1);
            const double pitch = -std::atan2(y, std::hypot(x, z)) * 57.29577951308232;
            return static_cast<float>(pitch < -90.0 ? -90.0 : pitch < 90.0 ? pitch : 90.0);
        }
        default:
            unknown = true;
            return 0.0F;
    }
}

float run(JNIEnv* env, int id, float a, float b = 0.0F, float c = 0.0F, float d = 0.0F, float e = 0.0F,
          float f = 0.0F) {
    bool unknown = false;
    const float result = dispatch(id, a, b, c, d, e, f, unknown);
    if (unknown) {
        throwIllegalState(env, "E402");
        return 0.0F;
    }
    return result;
}

}  // namespace

jobject JNICALL invokeNative0(JNIEnv* env, jclass, jint id, jobjectArray arguments) {
    const BoxTypes& types = boxTypes(env);
    if (!types.complete() || arguments == nullptr) {
        throwIllegalState(env, "E403");
        return nullptr;
    }
    bool unknown = false;
    const float result = dispatchBoxed(env, id, arguments, unknown);
    if (unknown) {
        throwIllegalState(env, "E402");
        return nullptr;
    }
    if (env->ExceptionCheck()) {
        return nullptr;
    }
    return env->CallStaticObjectMethod(types.floatType, types.floatValueOf, result);
}

jfloat JNICALL invokeNativeF1(JNIEnv* env, jclass, jint id, jfloat a) { return run(env, id, a); }
jfloat JNICALL invokeNativeF2(JNIEnv* env, jclass, jint id, jfloat a, jfloat b) { return run(env, id, a, b); }
jfloat JNICALL invokeNativeF3(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c) {
    return run(env, id, a, b, c);
}
jfloat JNICALL invokeNativeF4(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d) {
    return run(env, id, a, b, c, d);
}
jfloat JNICALL invokeNativeF5(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d, jfloat e) {
    return run(env, id, a, b, c, d, e);
}
jfloat JNICALL invokeNativeF6(JNIEnv* env, jclass, jint id, jfloat a, jfloat b, jfloat c, jfloat d, jfloat e,
                              jfloat f) {
    return run(env, id, a, b, c, d, e, f);
}

}  // namespace zelesta::engine
