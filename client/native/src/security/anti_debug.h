#pragma once

#include <windows.h>

#include "shared/process_guard.h"

namespace zelesta::security {

// Removes the current directory from the DLL search path and hides the calling thread.
void hardenLoader();

// The big check: debug port / object / flags through direct system calls, patched ntdll and jvm.dll functions, and with
// full = true also hardware breakpoints, parent process, process list, kernel drivers, timing and virtual machines.
void scanForDebuggers(bool full);

// Threads whose start address belongs to no module (injected code) or to an unknown module. Runs every 3 seconds.
void scanForeignThreads();

// False (and reported) when jvm.dll's JVM_DefineClass* functions are patched.
bool checkJvmDefineClass();

}  // namespace zelesta::security
