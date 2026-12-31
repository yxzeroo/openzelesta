#pragma once

#include <jni.h>

namespace zelesta::engine {

// Reads the launcher's first line from standard input, once:
//   <pipe or port> <link key> [<payload key>|-] [<sha-256 of jvm.dll>|-] [<attestation token>]
// Keeps the payload key and the hash in native memory, proves that the parent process is the launcher, and returns
// "<pipe or port> <link key>" to Java.
jstring JNICALL readHandshakeNative(JNIEnv* env, jclass);

}  // namespace zelesta::engine
