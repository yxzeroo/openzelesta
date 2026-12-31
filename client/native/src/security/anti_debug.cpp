#include "anti_debug.h"

#include <intrin.h>
#include <tlhelp32.h>

#include <cstdio>
#include <cwctype>
#include <string>

#include "shared/xorstr.h"
#include "hooks.h"
#include "integrity_state.h"
#include "ntdll_exports.h"
#include "shared/telemetry.h"
#include "vm_detect.h"

namespace zelesta::security {

void hardenLoader() {
    SetDllDirectoryW(L"");
    hideThreadFromDebugger(GetCurrentThread());
}

namespace {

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

bool hasSuspiciousParent() {
    const DWORD self = GetCurrentProcessId();
    DWORD parent = 0;
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return false;
    }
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
            XORSTR(121, L"x64dbg.exe"),       XORSTR(121, L"x32dbg.exe"),
            XORSTR(121, L"ida.exe"),          XORSTR(121, L"ida64.exe"),
            XORSTR(121, L"cheatengine.exe"),  XORSTR(121, L"cheatengine-x86_64.exe"),
            XORSTR(121, L"cheatengine-i386.exe"), XORSTR(121, L"wireshark.exe"),
            XORSTR(121, L"fiddler.exe"),      XORSTR(121, L"httpdebugger.exe"),
            XORSTR(121, L"ghidra.exe"),       XORSTR(121, L"de4dot.exe"),
            XORSTR(121, L"dnspy.exe"),        XORSTR(121, L"ilspy.exe"),
            XORSTR(121, L"windbg.exe"),       XORSTR(121, L"ollydbg.exe"),
            XORSTR(121, L"scylla.exe"),       XORSTR(121, L"scylla_x64.exe"),
            XORSTR(121, L"python.exe"),       XORSTR(121, L"pythonw.exe"),
            XORSTR(121, L"python3.exe"),      XORSTR(121, L"frida.exe"),
            XORSTR(121, L"frida-server.exe"), XORSTR(121, L"frida-helper.exe"),
            XORSTR(121, L"cmd.exe"),          XORSTR(121, L"powershell.exe"),
            XORSTR(121, L"pwsh.exe"),         XORSTR(121, L"node.exe"),
            XORSTR(121, L"wscript.exe"),      XORSTR(121, L"cscript.exe"),
            XORSTR(121, L"inject.exe"),       XORSTR(121, L"injector.exe"),
        };
        do {
            if (entry.th32ProcessID == parent) {
                for (const std::wstring& name : forbidden) {
                    if (_wcsicmp(entry.szExeFile, name.c_str()) == 0) {
                        suspicious = true;
                        break;
                    }
                }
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
    PROCESSENTRY32W entry = {};
    entry.dwSize = sizeof(entry);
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
    bool found = false;
    if (Process32FirstW(snapshot, &entry)) {
        do {
            for (const std::wstring& name : forbidden) {
                if (_wcsicmp(entry.szExeFile, name.c_str()) == 0) {
                    found = true;
                    break;
                }
            }
        } while (Process32NextW(snapshot, &entry) && !found);
    }
    CloseHandle(snapshot);
    return found;
}

bool isDebuggedBySystemCall() {
    if (!prepareSystemCalls() || !g_queryInformationProcess.ready) {
        return false;
    }
    using NtQueryInformationProcess = LONG(NTAPI*)(HANDLE, ULONG, PVOID, ULONG, PULONG);
    const auto query = reinterpret_cast<NtQueryInformationProcess>(g_queryInformationProcess.code);
    const HANDLE process = GetCurrentProcess();

    DWORD_PTR debugPort = 0;
    if (query(process, 7 /* ProcessDebugPort */, &debugPort, sizeof(debugPort), nullptr) == 0 && debugPort != 0) {
        return true;
    }
    HANDLE debugObject = nullptr;
    if (query(process, 30 /* ProcessDebugObjectHandle */, &debugObject, sizeof(debugObject), nullptr) == 0 &&
        debugObject != nullptr) {
        return true;
    }
    DWORD debugFlags = 0;
    ULONG length = 0;
    return query(process, 31 /* ProcessDebugFlags */, &debugFlags, sizeof(debugFlags), &length) == 0 &&
           length == sizeof(debugFlags) && debugFlags == 0;
}

void detected(const std::string& category, const std::string& details) {
    report(category, details);
    poison();
    scheduleTermination();
}

}  // namespace

void scanForDebuggers(bool full) {
    bool timing = false;
    bool breakpoints = false;
    bool parent = false;
    bool process = false;
    if (full) {
        timing = isTimingAnomalous();
        breakpoints = hasHardwareBreakpoints();
        parent = hasSuspiciousParent();
        process = isForbiddenProcessRunning();
    }

    bool found = false;
    std::string details;
    if (isDebuggedBySystemCall()) {
        found = true;
        details = XORSTR(42, "Direct syscall debug artifacts");
    } else {
        const std::string patched = patchedNtdllFunctions();
        if (!patched.empty()) {
            // Both patched together is what debugger hiding plugins do; a single one can be an antivirus.
            if (patched.find(XORSTR(75, "NtQueryInformationProcess")) != std::string::npos &&
                patched.find(XORSTR(75, "NtGetContextThread")) != std::string::npos) {
                found = true;
                details = XORSTR(42, "ntdll core Nt prolog patched: ") + patched;
            } else if (full) {
                static volatile LONG reported = 0;
                if (InterlockedCompareExchange(&reported, 1, 0) == 0) {
                    report(XORSTR(99, "INTEGRITY_ALERT"), XORSTR(42, "ntdll core Nt prolog patched: ") + patched);
                }
            }
        }
        if (!found && isJvmDefineClassPatched()) {
            found = true;
            details = XORSTR(42, "jvm DefineClass prolog patched");
        }
    }
    if (found) {
        if (full) {
            detected(XORSTR(99, "DEBUGGER_DETECTED"), details);
        }
        poison();
    }
    if (!full) {
        return;
    }

    if (breakpoints) {
        detected(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Hardware Breakpoint in Thread Context"));
    }
    if (parent) {
        detected(XORSTR(99, "PARENT_SUSPICIOUS"), XORSTR(77, "Debugger/Decompiler Parent Process"));
    }
    if (process) {
        detected(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Disallowed Process Running"));
    }
    if (isKernelDebuggerDriverPresent()) {
        detected(XORSTR(99, "DEBUGGER_DETECTED"), XORSTR(77, "Kernel Debugger Driver Present"));
    }
    if (timing) {
        report(XORSTR(99, "TIMING_ANOMALY"), XORSTR(77, "Instruction Step Timing Anomaly (RDTSC)"));
    }
    const VmCheck vm = detectVirtualMachine();
    if (vm.detected) {
        detected(XORSTR(99, "VM_DETECTED"), vm.reason);
    }
}

namespace {

enum class ThreadOrigin { Trusted, NoModule, UnknownModule };

ThreadOrigin classifyThread(HANDLE thread) {
    if (!g_queryInformationThread.ready) {
        return ThreadOrigin::Trusted;
    }
    using NtQueryInformationThread = LONG(NTAPI*)(HANDLE, ULONG, PVOID, ULONG, PULONG);
    const auto query = reinterpret_cast<NtQueryInformationThread>(g_queryInformationThread.code);
    LPCWSTR start = nullptr;
    ULONG length = 0;
    if (query(thread, 9 /* ThreadQuerySetWin32StartAddress */, &start, sizeof(start), &length) != 0 ||
        length != sizeof(start) || start == nullptr) {
        return ThreadOrigin::Trusted;
    }

    HMODULE module = nullptr;
    if (!GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
                            start, &module)) {
        return ThreadOrigin::NoModule;
    }
    wchar_t modulePath[MAX_PATH + 1] = {};
    if (GetModuleFileNameW(module, modulePath, MAX_PATH) == 0) {
        return ThreadOrigin::Trusted;
    }

    wchar_t systemDirectory[MAX_PATH + 1] = {};
    wchar_t windowsDirectory[MAX_PATH + 1] = {};
    wchar_t executable[MAX_PATH + 1] = {};
    GetSystemDirectoryW(systemDirectory, MAX_PATH);
    GetWindowsDirectoryW(windowsDirectory, MAX_PATH);
    GetModuleFileNameW(nullptr, executable, MAX_PATH);

    const std::wstring path = modulePath;
    std::wstring executableDirectory = executable;
    const std::size_t separator = executableDirectory.find_last_of(L"\\/");
    if (separator != std::wstring::npos) {
        executableDirectory = executableDirectory.substr(0, separator);
    }
    if (_wcsnicmp(path.c_str(), systemDirectory, wcslen(systemDirectory)) == 0 ||
        _wcsnicmp(path.c_str(), windowsDirectory, wcslen(windowsDirectory)) == 0 ||
        _wcsnicmp(path.c_str(), executableDirectory.c_str(), executableDirectory.size()) == 0) {
        return ThreadOrigin::Trusted;
    }

    std::wstring lower = path;
    for (wchar_t& c : lower) {
        c = static_cast<wchar_t>(towlower(c));
    }
    for (const wchar_t* known : {L"zelesta-native", L"\\natives\\", L"/natives/", L"openal", L"glfw", L"jemalloc"}) {
        if (lower.find(known) != std::wstring::npos) {
            return ThreadOrigin::Trusted;
        }
    }
    return ThreadOrigin::UnknownModule;
}

}  // namespace

void scanForeignThreads() {
    static DWORD lastScan = 0;
    static DWORD lastReported = 0;

    const DWORD now = GetTickCount();
    if (now - lastScan < 3000) {
        return;
    }
    lastScan = now;
    if (!prepareSystemCalls()) {
        return;
    }

    const DWORD process = GetCurrentProcessId();
    const DWORD self = GetCurrentThreadId();
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPTHREAD, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return;
    }
    DWORD unknown = 0;
    THREADENTRY32 entry = {};
    entry.dwSize = sizeof(entry);
    if (Thread32First(snapshot, &entry)) {
        do {
            if (entry.th32OwnerProcessID != process || entry.th32ThreadID == self) {
                continue;
            }
            const HANDLE thread = OpenThread(THREAD_QUERY_INFORMATION, FALSE, entry.th32ThreadID);
            if (thread == nullptr) {
                continue;
            }
            const ThreadOrigin origin = classifyThread(thread);
            CloseHandle(thread);
            if (origin == ThreadOrigin::NoModule) {
                CloseHandle(snapshot);
                poison();
                report(XORSTR(99, "SHELLCODE_THREAD_DETECTED"), XORSTR(77, "Unbacked memory thread start detected"));
                scheduleTermination();
                return;
            }
            if (origin == ThreadOrigin::UnknownModule) {
                ++unknown;
            }
        } while (Thread32Next(snapshot, &entry));
    }
    CloseHandle(snapshot);

    // Overlays and drivers add a thread or two; only a growing number is worth reporting.
    if (unknown >= 3 && unknown > lastReported) {
        lastReported = unknown;
        report(XORSTR(99, "FOREIGN_THREAD"),
               XORSTR(77, "Thread start outside trusted modules: ") + std::to_string(unknown));
    }
}

bool checkJvmDefineClass() {
    if (!isJvmDefineClassPatched()) {
        return true;
    }
    poison();
    report(XORSTR(99, "JVM_HOOK_DETECTED"), XORSTR(77, "JVM_DefineClass prolog patched"));
    return false;
}

}  // namespace zelesta::security
