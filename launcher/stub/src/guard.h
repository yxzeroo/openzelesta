#pragma once

#include <windows.h>

#include <string>

namespace zelesta::stub {

// Debugger, breakpoints, parent process, analysis tools, kernel drivers: reports and exits. Slow CPUID is only reported.
void scanForDebuggers(const std::string& buildSignatureId);

// Repeats the scan every 800 ms.
DWORD WINAPI debuggerWatchThread(LPVOID);

struct VmCheck {
    bool detected = false;
    std::string reason;
};

VmCheck detectVirtualMachine();

}  // namespace zelesta::stub
