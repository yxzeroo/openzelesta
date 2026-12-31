#pragma once

#include <jni.h>

namespace zelesta::launcher {

// Creates the pipe name and secret of this run and starts answering attestation requests of started games.
bool startAttestServer();

// Remembers a started game for five minutes and returns the token it has to present: "<pipe name>|<hex HMAC>".
jstring JNICALL registerAttestedChild(JNIEnv* env, jclass, jlong processId, jbyteArray sessionHash);

}  // namespace zelesta::launcher
