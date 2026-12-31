#pragma once

#include <windows.h>

namespace zelesta::security {

// Waits 25-70 seconds so that the crash cannot be tied to the check that caused it, then terminates.
DWORD WINAPI terminationThread(LPVOID);

}  // namespace zelesta::security
