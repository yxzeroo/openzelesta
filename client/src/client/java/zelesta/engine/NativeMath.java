package zelesta.engine;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Pure-Java implementation of the gameplay math formulas from client/native/src/engine/gameplay.cpp
 * using the built-in default tuning values from entitlements.cpp, so the mod runs without zelesta-native.dll.
 */
@Environment(EnvType.CLIENT)
final class NativeMath {
    private static final float SMOOTH_TURN_DISTANCE = 70.0F;
    private static final float TURN_LIMIT_SCALE = 1.1F;
    private static final float TURN_REFERENCE_SCALE = 1.3F;
    private static final float TURN_SLACK = 0.5F;
    private static final float ACCELERATION_SCALE = 1.2F;
    private static final float JERK_SCALE = 0.85F;
    private static final float JERK_SLACK = 1.25F;

    private static final float[] BOOST_LIMITS = {4.0F, 8.0F, 11.0F, 15.0F, 21.0F, 28.0F};
    private static final float[] BOOST_SPEEDS = {2.2F, 2.1F, 2.0F, 1.9F, 1.8F, 1.7F, 1.6F};

    private NativeMath() {
    }

    private static float minimum(float a, float b) {
        return a < b ? a : b;
    }

    private static float maximum(float a, float b) {
        return a > b ? a : b;
    }

    private static float javaMin(float a, float b) {
        if (Float.isNaN(a)) {
            return a;
        }
        return b >= a ? a : b;
    }

    private static float clamp(float value, float low, float high) {
        return value < low ? low : minimum(high, value);
    }

    private static float clamp01(float value) {
        return clamp(value, 0.0F, 1.0F);
    }

    private static float lerp(float from, float to, float t) {
        return (to - from) * t + from;
    }

    private static float angleDelta(float from, float to) {
        return (float)Math.IEEEremainder(to - from, 360.0);
    }

    private static float javaRound(float value) {
        if (Float.isNaN(value)) {
            return 0.0F;
        }
        double rounded = Math.floor((double)value + 0.5);
        if (rounded <= -2147483648.0) {
            return -2147483648.0F;
        }
        if (rounded >= 2147483647.0) {
            return 2147483648.0F;
        }
        return (float)(int)rounded;
    }

    private static float wrapDegrees(float angle) {
        float wrapped = angle % 360.0F;
        if (wrapped >= 180.0F) {
            wrapped -= 360.0F;
        }
        if (wrapped < -180.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }

    private static float smoothstep(float t) {
        return (3.0F - (t + t)) * (t * t);
    }

    private static float smootherstep(float value) {
        float t = clamp01(value);
        float cube = t * t * t;
        return cube * 10.0F - cube * 15.0F * t + cube * 6.0F * t * t;
    }

    private static float approach(float from, float to, float maxStep) {
        return clamp(to - from, -maxStep, maxStep) + from;
    }

    private static float smoothTurnSpeed(float distance, float slow, float fast) {
        float t = clamp01(distance / SMOOTH_TURN_DISTANCE);
        return smoothstep(t) * (fast - slow) + slow;
    }

    private static float randomBetween(float low, float high) {
        return ThreadLocalRandom.current().nextInt(32768) / 32767.0F * (high - low) + low;
    }

    private static float smoothFalloff(float from, float to, float value, float scale) {
        return smoothstep(clamp01((value - from) / (to - from))) * scale;
    }

    private static float lerpByAngle(float angle, float from, float to, float range) {
        return clamp01(angle / range) * (to - from) + from;
    }

    private static float grimStep(float delta, float factor, float limit) {
        float scaled = delta * factor;
        if (limit > Math.abs(scaled)) {
            return clamp(delta, -limit, limit);
        }
        return scaled;
    }

    private static float grimTurn(float from, float to, float maxStep) {
        float delta = angleDelta(from, to);
        return clamp(delta, -maxStep, maxStep) + from;
    }

    private static float grimEase(float from, float to, float minStep, float maxStep) {
        float delta = wrapDegrees(to - from);
        float step = clamp(delta * 0.45F, -maxStep, maxStep);
        if (minStep > Math.abs(step)) {
            return clamp(delta, -minStep, minStep);
        }
        return step;
    }

    private static float sineOffset(float base, float amplitude, float phase) {
        return (float)Math.sin(phase) * amplitude + base;
    }

    private static float limitTurn(float turn, float reference, float limit) {
        float allowed = javaMin(
            limit * TURN_LIMIT_SCALE,
            Math.abs(reference) * TURN_REFERENCE_SCALE + TURN_SLACK
        );
        return reference >= 0.0F ? clamp(turn, -TURN_SLACK, allowed) : clamp(turn, -allowed, TURN_SLACK);
    }

    private static float limitAcceleration(
        float turn, float reference, float limit, float maxAcceleration, float lastTurn, float lastAcceleration
    ) {
        float wanted = limitTurn(turn, reference, limit);
        float maxJerk = JERK_SCALE * maxAcceleration * JERK_SLACK;
        float jerk = clamp(wanted - lastTurn - lastAcceleration, -maxJerk, maxJerk);
        float acceleration = clamp(
            jerk + lastAcceleration, -maxAcceleration * ACCELERATION_SCALE, ACCELERATION_SCALE * maxAcceleration
        );
        return limitTurn(acceleration + lastTurn, reference, limit);
    }

    private static float mouseStep(float sensitivity) {
        float f = sensitivity * 0.6F + 0.2F;
        return f * f * f * 8.0F * 0.15F;
    }

    private static float roundToStep(float value, float step) {
        return (float)(int)Math.floor(value / step + 0.5F) * step;
    }

    private static float decay(float value, float rate, float time) {
        return (float)Math.exp(-rate * time) * value;
    }

    private static float shrink(float value, float amount, float deadZone) {
        if (deadZone >= Math.abs(value)) {
            return 0.0F;
        }
        float moved = value > 0.0F ? value - amount : value + amount;
        if ((value > 0.0F && moved < 0.0F) || (value < 0.0F && moved > 0.0F)) {
            return 0.0F;
        }
        return moved;
    }

    private static float deadZoneClamp(float value, float deadZone, float limit) {
        return deadZone > Math.abs(value) ? 0.0F : clamp(value, -limit, limit);
    }

    private static float smootherLerp(float from, float to, float progress) {
        float t = clamp01(progress);
        float cube = t * t * t;
        return (cube * 10.0F - cube * 15.0F * t + cube * 6.0F * t * t) * (to - from) + from;
    }

    private static float scaleByAngle(float value, float angle, float low, float high) {
        return ((high - low) * clamp01(Math.abs(angle) / 90.0F) + low) * value;
    }

    private static float scaleBySquaredAngle(float value, float range, float low, float high) {
        float t = clamp01(Math.abs(value) / (range > 0.0F ? range : 70.0F));
        return (t * t * (high - low) + low) * value;
    }

    private static float bezier(float p0, float p1, float p2, float p3, float t) {
        float u = 1.0F - t;
        return u * 3.0F * u * t * p1 + u * u * u * p0 + u * 3.0F * t * t * p2 + t * t * t * p3;
    }

    private static float dampSmall(float value, float threshold, float factor) {
        return threshold > Math.abs(value) ? value * factor : value;
    }

    private static float signedLog(float value) {
        return Math.copySign((float)Math.log1p(Math.abs(value)), value);
    }

    private static float signedExp(float value) {
        return Math.copySign((float)Math.expm1(Math.abs(value)), value);
    }

    private static float boostByAngle(float angle) {
        int i = 0;
        while (i < BOOST_LIMITS.length && angle >= BOOST_LIMITS[i]) {
            i++;
        }
        return BOOST_SPEEDS[i];
    }

    private static float polarStep(float from, float to, float speed, float boost) {
        float step = angleDelta(from, to) * (speed * 0.1F + boost * 0.05F);
        return clamp(step, -speed, speed);
    }

    private static float polarDivide(float from, float to, float divisor) {
        return angleDelta(from, to) / (divisor > 0.0F ? divisor : 1.0F) + from;
    }

    private static float springTurn(float from, float to, float progress, float damping) {
        float delta = angleDelta(from, to);
        float t = clamp01(progress);
        float phase = t * 3.1415927F;
        return (1.0F - (float)Math.exp(-damping * t) * (float)Math.cos(phase + phase)) * delta + from;
    }

    private static float tanhBlend(float angle, float low, float high) {
        return (float)Math.tanh(angle / 45.0F) * (high - low) + low;
    }

    private static float signedPower(float value, float scale, float exponent) {
        return (float)Math.pow(Math.abs(value) * scale, exponent) * (value < 0.0F ? -1.0F : 1.0F);
    }

    private static float tremor(float base, float amplitude, float time) {
        return (float)Math.sin(time * 1.57F) * (float)Math.cos(time * 0.73F) * amplitude + base;
    }

    private static float softTurn(float from, float to, float maxStep, float softRange) {
        float delta = angleDelta(from, to);
        float distance = Math.abs(delta);
        float limit = distance > softRange ? maxStep : distance / softRange * maxStep;
        return clamp(delta, -limit, limit) + from;
    }

    private static float steppedTurn(float from, float to, float maxStep, float step) {
        float delta = clamp(angleDelta(from, to), -maxStep, maxStep);
        if (step > 0.0001F) {
            float scaled = delta / step;
            delta = (scaled >= 0.0F ? (float)Math.floor(scaled + 0.5F) : (float)Math.ceil(scaled - 0.5F)) * step;
        }
        return delta + from;
    }

    private static float easeInByAngle(float angle, float low, float high) {
        float t = clamp01(angle / 60.0F);
        return t * t * (high - low) + low;
    }

    private static float easeInScaled(float progress, float low, float high) {
        float t = clamp01(progress);
        return ((high - low) * t + low) * (t * t);
    }

    private static float hashJitter(float base, float seed, float amplitude) {
        float x = (float)Math.sin(seed * 12.9898F) * 43758.547F;
        float fraction = x - (float)Math.floor(x) - 0.5F;
        return (fraction + fraction) * amplitude + base;
    }

    private static float fractionTurn(float from, float to, float factor) {
        float delta = angleDelta(from, to);
        return clamp(factor, 0.01F, 1.0F) * delta + from;
    }

    private static float shardYawSpeed(float charge, float scale, float progress, float cap) {
        float t = clamp01((progress - 0.4F) / 0.6F);
        return minimum((charge * 18.0F + 10.5F) * scale, (t * 17.0F + 15.5F) * cap);
    }

    private static float shardSmooth(float target, float previous, float limit) {
        float moved = clamp(target - previous, -(limit * 0.95F), limit * 0.95F) + previous;
        return clamp(moved, -limit, limit);
    }

    private static float movementYaw(float yaw, float forward, float sideways) {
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
        float wrapped = (yaw + 180.0F) % 360.0F;
        if (wrapped < 0.0F) {
            wrapped += 360.0F;
        }
        return wrapped - 180.0F;
    }

    private static float limitedMouseMove(float wanted, float limit, float step) {
        float cap = Math.abs(limit);
        if (Math.abs(wanted) > cap) {
            wanted = limit;
        }
        float moved = javaRound(wanted / step) * step;
        if (moved != 0.0F || !(cap >= step)) {
            return moved;
        }
        float direction = limit != 0.0F ? Math.copySign(1.0F, limit) : limit;
        return direction * step;
    }

    static float dispatch(int id, float a, float b, float c, float d, float e, float f) {
        return switch (id) {
            case 11383 -> approach(a, b, c);
            case 12043 -> limitTurn(a, b, c);

            case 15753 -> {
                float delta = b - a;
                if (delta > c) {
                    yield a + c;
                }
                yield delta < -c ? a - c : b;
            }
            case 15754 -> a + b - c;
            case 15755 -> (c - a) * b + a;

            case 19247 -> smoothTurnSpeed(a, b, c);
            case 19248 -> randomBetween(a, b);
            case 19249 -> smoothFalloff(a, b, c, d);
            case 19250 -> lerpByAngle(a, b, c, 180.0F);
            case 19251 -> clamp(a, b, c);
            case 19539 -> roundToStep(a, b);

            case 20897 -> grimStep(a, b, c);
            case 20898 -> grimTurn(a, b, c);
            case 20899 -> grimEase(a, b, c, d);
            case 20900 -> lerp(a, b, c);
            case 20901 -> sineOffset(a, b, c);

            case 24167 -> limitAcceleration(a, b, c, d, e, f);
            case 27169 -> mouseStep(a);
            case 27170 -> approach(a, b, c);
            case 27171 -> decay(a, b, c);
            case 27172 -> shrink(a, b, c);
            case 27173 -> deadZoneClamp(a, b, c);

            case 28179 -> smootherstep(a);
            case 28180 -> smootherLerp(a, b, c);
            case 28181 -> scaleByAngle(a, b, c, d);
            case 28182 -> scaleBySquaredAngle(a, b, c, d);
            case 28183 -> bezier(a, b, c, d, e);
            case 28184 -> dampSmall(a, b, c);

            case 28417 -> wrapDegrees(a);
            case 28418 -> signedLog(a);
            case 28419 -> signedExp(a);
            case 28420 -> wrapDegrees(a - b);
            case 28421 -> clamp01(a / (b > 0.0F ? b : 6.0F));
            case 28422 -> clamp01(a / (b > 0.0F ? b : 20.0F));

            case 31297 -> boostByAngle(a);
            case 31298 -> lerp(a, b, c);
            case 31299 -> minimum(c, a + b);

            case 31504 -> polarStep(a, b, c, d);
            case 31505 -> lerpByAngle(a, b, c, 90.0F);
            case 31506 -> polarDivide(a, b, c);
            case 31507 -> maximum(c, a * b);
            case 31508 -> minimum(c, a + b);

            case 31776 -> springTurn(a, b, c, d);
            case 31777 -> tanhBlend(a, b, c);
            case 31778 -> signedPower(a, b, c);
            case 31779 -> tremor(a, b, c);
            case 31780 -> decay(a, b, c);
            case 31781 -> softTurn(a, b, c, d);

            case 32048 -> steppedTurn(a, b, c, d);
            case 32049 -> easeInByAngle(a, b, c);
            case 32050 -> easeInScaled(a, b, c);
            case 32051 -> hashJitter(a, b, c);
            case 32052 -> fractionTurn(a, b, c);

            case 32258 -> minimum(a * 0.25F, 0.04F);
            case 32259 -> a * 30.0F + 60.0F;

            case 32272 -> smoothstep(clamp01(a * 0.125F));
            case 32273 -> clamp((a - 0.2F) / 1.05F, 0.34F, 1.0F);
            case 32274 -> shardYawSpeed(a, b, c, d);
            case 32275 -> minimum((a * 11.5F + 7.5F) * b, c * 21.0F);
            case 32276 -> shardSmooth(a, b, c);
            case 32277 -> clamp((a - 0.45F) / 1.05F, 0.45F, 1.0F);

            case 39681 -> movementYaw(a, b, c);
            case 39682, 39683 -> a == 0.0F || b == 0.0F ? 1.0F : 0.70710677F;
            case 39684 -> a * b * c;
            case 39685 -> b * 0.1F + a;
            case 39686 -> (1.0F - b) * a;

            case 39937 -> javaRound(a / (b * 0.15F)) * (b * 0.15F);
            case 39938 -> limitedMouseMove(a, b, c);
            case 39939 -> javaRound(a / b);

            case 39957 -> c >= a + b ? 1.0F : 0.0F;
            case 39960 -> a * 100.0F >= b ? 1.0F : 0.0F;

            default -> throw new IllegalStateException("E402");
        };
    }

    private static float floatAt(Object[] args, int index) {
        if (index >= args.length) {
            throw new IllegalStateException("E401");
        }
        return args[index] instanceof Number n ? n.floatValue() : 0.0F;
    }

    private static double doubleAt(Object[] args, int index) {
        if (index >= args.length) {
            throw new IllegalStateException("E401");
        }
        return args[index] instanceof Number n ? n.doubleValue() : 0.0;
    }

    private static boolean booleanAt(Object[] args, int index) {
        if (index >= args.length) {
            throw new IllegalStateException("E401");
        }
        return args[index] instanceof Boolean b && b;
    }

    static Float dispatchBoxed(int id, Object[] args) {
        if (args == null) {
            throw new IllegalStateException("E403");
        }
        float result = switch (id) {
            case 39952 -> {
                float exposure = floatAt(args, 2);
                double squaredDistance = doubleAt(args, 1);
                double diameter = (double)floatAt(args, 0) * 2.0;
                double distance = Math.sqrt(squaredDistance) / diameter;
                if (distance > 1.0 || exposure <= 0.0F) {
                    yield 0.0F;
                }
                double impact = (1.0 - distance) * exposure;
                yield (float)((impact * impact + impact) * 0.5 * 7.0 * diameter + 1.0);
            }
            case 39958 -> !booleanAt(args, 0) && doubleAt(args, 1) < -0.8 ? 1.0F : 0.0F;
            case 39961 -> floatAt(args, 0) > 0.0F
                && !booleanAt(args, 1)
                && !booleanAt(args, 2)
                && !booleanAt(args, 3)
                && !booleanAt(args, 4) ? 1.0F : 0.0F;
            case 39962 -> {
                double z = doubleAt(args, 1);
                double x = doubleAt(args, 0);
                float yaw = ((float)(Math.atan2(z, x) * 57.29577951308232) - 90.0F + 180.0F) % 360.0F;
                if (yaw < 0.0F) {
                    yaw += 360.0F;
                }
                yield yaw - 180.0F;
            }
            case 39963 -> {
                double z = doubleAt(args, 2);
                double x = doubleAt(args, 0);
                double y = doubleAt(args, 1);
                double pitch = -Math.atan2(y, Math.hypot(x, z)) * 57.29577951308232;
                yield (float)(pitch < -90.0 ? -90.0 : (pitch < 90.0 ? pitch : 90.0));
            }
            default -> throw new IllegalStateException("E402");
        };
        return result;
    }
}
