#pragma once

#include <windows.h>

namespace zelesta::security {

// NtSetInformationThread(ThreadHideFromDebugger).
void hideThreadFromDebugger(HANDLE thread);

// Restricts the process' access list: full access for SYSTEM only, the user keeps terminate / query / synchronize.
bool applyProcessHardeningDacl(HANDLE process, DWORD* error);

// HotSpot opens \\.\pipe\javatool<pid> once somebody attaches to the VM.
bool isJavaAttachPipeActive();

// Any other thread of this process with a debug register in use.
bool hasHardwareBreakpoints();

// Devices of Cheat Engine's and other kernel debuggers' drivers.
bool isKernelDebuggerDriverPresent();

// True when code starts with one of the usual detour patterns.
bool isPatchedProlog(const unsigned char* code);

}  // namespace zelesta::security
