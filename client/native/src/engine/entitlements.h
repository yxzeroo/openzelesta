#pragma once

#include <jni.h>

#include <cstdint>

namespace zelesta::engine {

// Numbers the server sends along with the licence. Without them the built-in defaults apply.
enum class TuningValue {
    SmoothTurnDistance,   // 70
    TurnLimitScale,       // 1.1
    TurnReferenceScale,   // 1.3
    TurnSlack,            // 0.5
    AccelerationScale,    // 1.2
    JerkScale,            // 0.85
    JerkSlack,            // 1.25
};

// The server's value, or the default; a thousandth of the default once tampering was noticed.
float tuned(TuningValue value);

bool entitlementsLoaded();

jboolean JNICALL openEntitlements(JNIEnv* env, jclass, jbyteArray data);

}  // namespace zelesta::engine
