#include "guard.h"

#include <intrin.h>
#include <tlhelp32.h>

#include <cstdio>
#include <cstring>

#include "diagnostics.h"
#include "shared/process_guard.h"
#include "shared/xorstr.h"

namespace zelesta::stub {

namespace {

[[noreturn]] void quit() {
    TerminateProcess(GetCurrentProcess(), 0);
    ExitProcess(0);
}

template <std::size_t N>
bool isOneOf(const wchar_t* name, const std::wstring (&list)[N]) {
    for (const std::wstring& entry : list) {
        if (_wcsicmp(name, entry.c_str()) == 0) {
            return true;
        }
    }
    return false;
}

bool hasSuspiciousParent() {
    const DWORD self = GetCurrentProcessId();
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return false;
    }
    DWORD parent = 0;
    PROCESSENTRY32W entry = {};
    entry.dwSize = sizeof(entry);
    if (Process32FirstW(snapshot, &entry)) {
        do {
            if (entry.th32ProcessID == self) {
                parent = entry.th32ParentProcessID;
                break;
            }
        } while (Process32NextW(snapshot, &entry));
    }
    bool suspicious = false;
    if (parent != 0 && Process32FirstW(snapshot, &entry)) {
        static const std::wstring forbidden[] = {
            XORSTR(121, L"x64dbg.exe"),      XORSTR(121, L"x32dbg.exe"),
            XORSTR(121, L"ida.exe"),         XORSTR(121, L"ida64.exe"),
            XORSTR(121, L"cheatengine.exe"), XORSTR(121, L"cheatengine-x86_64.exe"),
            XORSTR(121, L"wireshark.exe"),   XORSTR(121, L"fiddler.exe"),
            XORSTR(121, L"httpdebugger.exe"), XORSTR(121, L"ghidra.exe"),
            XORSTR(121, L"de4dot.exe"),      XORSTR(121, L"dnspy.exe"),
            XORSTR(121, L"ilspy.exe"),       XORSTR(121, L"windbg.exe"),
            XORSTR(121, L"ollydbg.exe"),
        };
        do {
            if (entry.th32ProcessID == parent) {
                suspicious = isOneOf(entry.szExeFile, forbidden);
                break;
            }
        } while (Process32NextW(snapshot, &entry));
    }
    CloseHandle(snapshot);
    return suspicious;
}

bool isForbiddenProcessRunning() {
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return false;
    }
    static const std::wstring forbidden[] = {
        XORSTR(121, L"x64dbg.exe"),
        XORSTR(121, L"x32dbg.exe"),
        XORSTR(121, L"ida.exe"),
        XORSTR(121, L"ida64.exe"),
        XORSTR(121, L"cheatengine.exe"),
        XORSTR(121, L"cheatengine-x86_64.exe"),
        XORSTR(121, L"cheatengine-i386.exe"),
        XORSTR(121, L"cheatengine-x86_64-sse4-avx2.exe"),
        XORSTR(121, L"scylla.exe"),
        XORSTR(121, L"scylla_x64.exe"),
        XORSTR(121, L"scylla_x86.exe"),
        XORSTR(121, L"wireshark.exe"),
        XORSTR(121, L"dumpcap.exe"),
        XORSTR(121, L"fiddler.exe"),
        XORSTR(121, L"charles.exe"),
        XORSTR(121, L"httpdebuggerui.exe"),
        XORSTR(121, L"httpdebugger.exe"),
        XORSTR(121, L"processhacker.exe"),
        XORSTR(121, L"ghidra.exe"),
        XORSTR(121, L"dnspy.exe"),
        XORSTR(121, L"ilspy.exe"),
    };
    PROCESSENTRY32W entry = {};
    entry.dwSize = sizeof(entry);
    bool found = false;
    if (Process32FirstW(snapshot, &entry)) {
        do {
            found = isOneOf(entry.szExeFile, forbidden);
        } while (!found && Process32NextW(snapshot, &entry));
    }
    CloseHandle(snapshot);
    return found;
}

// CPUID traps in most hypervisors and is slow under single stepping: more than 20,000 cycles six times out of ten.
bool isTimingAnomalous() {
    int slow = 0;
    for (int i = 0; i < 10; ++i) {
        int regs[4];
        _mm_lfence();
        const unsigned __int64 start = __rdtsc();
        _mm_lfence();
        __cpuid(regs, 0);
        _mm_lfence();
        const unsigned __int64 end = __rdtsc();
        _mm_lfence();
        if (end - start > 20000) {
            ++slow;
        }
        Sleep(1);
    }
    return slow >= 6;
}

}  // namespace

void scanForDebuggers(const std::string& buildSignatureId) {
    BOOL remote = FALSE;
    const bool debugged = IsDebuggerPresent() != FALSE;
    CheckRemoteDebuggerPresent(GetCurrentProcess(), &remote);
    if (debugged || remote) {
        reportSecurityEvent(XORSTR(99, "DEBUGGER_DETECTED"),
                            XORSTR(77, "IsDebuggerPresent or CheckRemoteDebuggerPresent"), buildSignatureId);
        quit();
    }
    if (security::hasHardwareBreakpoints()) {
        reportSecurityEvent(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Hardware Breakpoint in Thread Context"),
                            buildSignatureId);
        quit();
    }
    if (hasSuspiciousParent()) {
        reportSecurityEvent(XORSTR(99, "PARENT_SUSPICIOUS"), XORSTR(77, "Debugger/Decompiler Parent Process"),
                            buildSignatureId);
        quit();
    }
    if (isForbiddenProcessRunning()) {
        reportSecurityEvent(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Disallowed Process Running"),
                            buildSignatureId);
        quit();
    }
    if (security::isKernelDebuggerDriverPresent()) {
        reportSecurityEvent(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Kernel Debugger Driver Present"),
                            buildSignatureId);
        quit();
    }
    if (isTimingAnomalous()) {
        reportSecurityEvent(XORSTR(99, "TIMING_ANOMALY"), XORSTR(77, "Instruction Step Timing Anomaly (RDTSC)"),
                            buildSignatureId);
    }
}

DWORD WINAPI debuggerWatchThread(LPVOID) {
    security::hideThreadFromDebugger(GetCurrentThread());
    for (;;) {
        scanForDebuggers({});
        Sleep(800);
    }
}

VmCheck detectVirtualMachine() {
    const auto found = [](const char* reason) { return VmCheck{true, reason}; };
    char text[128];

    int regs[4] = {};
    __cpuid(regs, 1);
    if ((regs[2] & 0x80000000) != 0) {
        __cpuid(regs, 0x40000000);
        char vendor[13] = {};
        memcpy(vendor, &regs[1], 4);
        memcpy(vendor + 4, &regs[2], 4);
        memcpy(vendor + 8, &regs[3], 4);
        const std::string name = vendor;
        if (name == "VMwareVMware") {
            return found("CPUID: VMware");
        }
        if (name == "VBoxVBoxVBox") {
            return found("CPUID: VirtualBox");
        }
        if (name.starts_with("KVMKVMKVM")) {
            return found("CPUID: KVM");
        }
        if (name == "XenVMMXenVMM") {
            return found("CPUID: Xen");
        }
        if (name == "TCGTCGTCGTCG") {
            return found("CPUID: QEMU TCG");
        }
        if (name.starts_with("bhyve")) {
            return found("CPUID: bhyve");
        }
    }

    const std::wstring devices[] = {
        XORSTR(165, L"\\\\.\\VBoxMiniRdrDN"),      XORSTR(165, L"\\\\.\\VBoxGuest"),
        XORSTR(165, L"\\\\.\\pipe\\VBoxTrayIPC"),  XORSTR(165, L"\\\\.\\pipe\\VBoxMiniRdDN"),
        XORSTR(165, L"\\\\.\\VBoxMouse"),          XORSTR(165, L"\\\\.\\HGFS"),
    };
    for (const std::wstring& device : devices) {
        const HANDLE handle = CreateFileW(device.c_str(), GENERIC_READ, 0, nullptr, OPEN_EXISTING,
                                          FILE_ATTRIBUTE_NORMAL, nullptr);
        if (handle != INVALID_HANDLE_VALUE) {
            CloseHandle(handle);
            snprintf(text, 64, "Device: %ls", device.c_str());
            return found(text);
        }
    }

    HKEY bios = nullptr;
    if (RegOpenKeyExW(HKEY_LOCAL_MACHINE, L"HARDWARE\\DESCRIPTION\\System\\BIOS", 0, KEY_READ, &bios) ==
        ERROR_SUCCESS) {
        for (const wchar_t* value :
             {L"SystemManufacturer", L"SystemProductName", L"BIOSVendor", L"BaseBoardManufacturer"}) {
            wchar_t content[256] = {};
            DWORD size = sizeof(content);
            if (RegQueryValueExW(bios, value, nullptr, nullptr, reinterpret_cast<LPBYTE>(content), &size) !=
                ERROR_SUCCESS) {
                continue;
            }
            for (const wchar_t* marker : {L"VMware", L"VirtualBox", L"QEMU", L"innotek GmbH", L"Bochs"}) {
                if (wcsstr(content, marker) != nullptr) {
                    RegCloseKey(bios);
                    snprintf(text, sizeof(text), "Registry BIOS: %ls", content);
                    return found(text);
                }
            }
        }
        RegCloseKey(bios);
    }
    return {};
}

}  // namespace zelesta::stub
