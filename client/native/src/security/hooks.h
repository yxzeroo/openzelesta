#pragma once

#include <jni.h>

#include "shared/process_guard.h"

namespace zelesta::security {

// True when the JNI function table's DefineClass no longer points into jvm.dll, or its code is patched.
bool isJniTableHooked(const JNINativeInterface_* functions);

// True when one of jvm.dll's exported JVM_DefineClass* functions is patched.
bool isJvmDefineClassPatched();

}  // namespace zelesta::security
