#include "process_guard.h"

#include <aclapi.h>
#include <tlhelp32.h>

#include <cstdio>
#include <string>

#include "xorstr.h"

namespace zelesta::security {

void hideThreadFromDebugger(HANDLE thread) {
    const HMODULE ntdll = GetModuleHandleW(XORSTR(79, L"ntdll.dll").c_str());
    if (ntdll == nullptr) {
        return;
    }
    using NtSetInformationThread = LONG(NTAPI*)(HANDLE, ULONG, PVOID, ULONG);
    const auto setInformation =
        reinterpret_cast<NtSetInformationThread>(GetProcAddress(ntdll, XORSTR(53, "NtSetInformationThread").c_str()));
    if (setInformation != nullptr) {
        setInformation(thread, 17 /* ThreadHideFromDebugger */, nullptr, 0);
    }
}

bool applyProcessHardeningDacl(HANDLE process, DWORD* error) {
    const auto fail = [error](DWORD code) {
        if (error != nullptr) {
            *error = code;
        }
        return false;
    };
    if (process == nullptr) {
        return fail(ERROR_INVALID_HANDLE);
    }

    HANDLE token = nullptr;
    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &token)) {
        return fail(GetLastError());
    }
    alignas(8) BYTE userBuffer[256] = {};
    DWORD length = 0;
    if (!GetTokenInformation(token, TokenUser, userBuffer, sizeof(userBuffer), &length) || length == 0) {
        fail(GetLastError());
        CloseHandle(token);
        return false;
    }
    const PSID user = reinterpret_cast<TOKEN_USER*>(userBuffer)->User.Sid;

    SID_IDENTIFIER_AUTHORITY authority = SECURITY_NT_AUTHORITY;
    PSID system = nullptr;
    if (!AllocateAndInitializeSid(&authority, 1, SECURITY_LOCAL_SYSTEM_RID, 0, 0, 0, 0, 0, 0, 0, &system)) {
        fail(GetLastError());
        CloseHandle(token);
        return false;
    }

    EXPLICIT_ACCESSW access[2] = {};
    access[0].grfAccessPermissions = PROCESS_ALL_ACCESS;
    access[0].grfAccessMode = SET_ACCESS;
    access[0].grfInheritance = NO_INHERITANCE;
    access[0].Trustee.TrusteeForm = TRUSTEE_IS_SID;
    access[0].Trustee.TrusteeType = TRUSTEE_IS_WELL_KNOWN_GROUP;
    access[0].Trustee.ptstrName = static_cast<LPWSTR>(system);
    access[1].grfAccessPermissions = PROCESS_TERMINATE | PROCESS_QUERY_LIMITED_INFORMATION | SYNCHRONIZE;
    access[1].grfAccessMode = SET_ACCESS;
    access[1].grfInheritance = NO_INHERITANCE;
    access[1].Trustee.TrusteeForm = TRUSTEE_IS_SID;
    access[1].Trustee.TrusteeType = TRUSTEE_IS_USER;
    access[1].Trustee.ptstrName = static_cast<LPWSTR>(user);

    bool ok = false;
    PACL acl = nullptr;
    DWORD result = SetEntriesInAclW(2, access, nullptr, &acl);
    if (result != ERROR_SUCCESS || acl == nullptr) {
        fail(result);
    } else {
        result = SetSecurityInfo(process, SE_KERNEL_OBJECT,
                                 DACL_SECURITY_INFORMATION | PROTECTED_DACL_SECURITY_INFORMATION, nullptr, nullptr, acl,
                                 nullptr);
        if (result != ERROR_SUCCESS) {
            fail(result);
        } else {
            ok = true;
        }
        LocalFree(acl);
    }
    FreeSid(system);
    CloseHandle(token);
    return ok;
}

bool isJavaAttachPipeActive() {
    wchar_t name[64] = {};
    swprintf_s(name, 64, XORSTR(58, L"\\\\.\\pipe\\javatool%lu").c_str(), GetCurrentProcessId());
    const HANDLE pipe = CreateFileW(name, GENERIC_READ, 0, nullptr, OPEN_EXISTING, 0, nullptr);
    if (pipe == INVALID_HANDLE_VALUE) {
        return false;
    }
    CloseHandle(pipe);
    return true;
}

bool hasHardwareBreakpoints() {
    const DWORD process = GetCurrentProcessId();
    const DWORD self = GetCurrentThreadId();
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPTHREAD, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return false;
    }
    bool found = false;
    THREADENTRY32 entry = {};
    entry.dwSize = sizeof(entry);
    if (Thread32First(snapshot, &entry)) {
        do {
            if (entry.th32OwnerProcessID != process || entry.th32ThreadID == self) {
                continue;
            }
            const HANDLE thread =
                OpenThread(THREAD_GET_CONTEXT | THREAD_QUERY_INFORMATION, FALSE, entry.th32ThreadID);
            if (thread == nullptr) {
                continue;
            }
            CONTEXT context = {};
            context.ContextFlags = CONTEXT_DEBUG_REGISTERS;
            if (GetThreadContext(thread, &context) &&
                (context.Dr0 != 0 || context.Dr1 != 0 || context.Dr2 != 0 || context.Dr3 != 0)) {
                found = true;
            }
            CloseHandle(thread);
        } while (!found && Thread32Next(snapshot, &entry));
    }
    CloseHandle(snapshot);
    return found;
}

bool isKernelDebuggerDriverPresent() {
    const std::wstring devices[] = {
        XORSTR(90, L"\\\\.\\DBKP"),
        XORSTR(90, L"\\\\.\\CEDRIVER73"),
        XORSTR(90, L"\\\\.\\CEDRIVER72"),
        XORSTR(90, L"\\\\.\\SyserDebug"),
    };
    for (const std::wstring& device : devices) {
        const HANDLE handle = CreateFileW(device.c_str(), GENERIC_READ, 0, nullptr, OPEN_EXISTING,
                                          FILE_ATTRIBUTE_NORMAL, nullptr);
        if (handle != INVALID_HANDLE_VALUE) {
            CloseHandle(handle);
            return true;
        }
    }
    return false;
}

bool isPatchedProlog(const unsigned char* code) {
    if (code == nullptr) {
        return false;
    }
    if (code[0] == 0xE9 || (code[0] == 0xFF && code[1] == 0x25)) {  // jmp rel32 / jmp [rip+x]
        return true;
    }
    switch (code[0]) {
        case 0x48:
            if (code[1] == 0xB8) {  // mov rax, imm64; jmp rax | push rax; ret
                if (code[10] == 0xFF) {
                    return code[11] == 0xE0;
                }
                return code[10] == 0x50 && code[11] == 0xC3;
            }
            return code[1] == 0xFF && code[2] == 0x25;
        case 0x68:  // push imm32; ret
            return code[5] == 0xC3;
        case 0xCC:
        case 0xEB:
            return true;
        default:
            return code[0] == 0x90 && code[1] == 0x90 && code[2] == 0x90;
    }
}

}  // namespace zelesta::security
