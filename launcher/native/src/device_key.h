#pragma once

#include <jni.h>

namespace zelesta::launcher {

// The device identity is a P-256 key that never leaves Windows: in the TPM when there is one, else in the software key
// store. The server knows its public half.

// Base64 of the DER encoded public key (SubjectPublicKeyInfo); creates the key on first use.
jstring JNICALL getOrCreateDeviceKeyPublic(JNIEnv* env, jclass);

// "tpm", "software", or "unknown" before the key was used.
jstring JNICALL getDeviceKeyProvider(JNIEnv* env, jclass);

// ECDSA signature (r || s) over SHA-256(challenge); 1 to 4096 bytes.
jbyteArray JNICALL signDeviceChallenge(JNIEnv* env, jclass, jbyteArray challenge);

}  // namespace zelesta::launcher
