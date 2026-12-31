#include "ntdll_exports.h"

#include <cstring>

#include "shared/xorstr.h"

namespace zelesta::security {

SystemCall g_queryInformationProcess;
SystemCall g_queryInformationThread;

bool NtdllExports::load() {
    const HMODULE ntdll = GetModuleHandleW(XORSTR(79, L"ntdll.dll").c_str());
    if (ntdll == nullptr) {
        return false;
    }
    const auto* image = reinterpret_cast<const unsigned char*>(ntdll);
    const auto* dos = reinterpret_cast<const IMAGE_DOS_HEADER*>(image);
    if (dos->e_magic != IMAGE_DOS_SIGNATURE) {
        return false;
    }
    const auto* headers = reinterpret_cast<const IMAGE_NT_HEADERS64*>(image + dos->e_lfanew);
    if (headers->Signature != IMAGE_NT_SIGNATURE) {
        return false;
    }
    const DWORD exports = headers->OptionalHeader.DataDirectory[IMAGE_DIRECTORY_ENTRY_EXPORT].VirtualAddress;
    if (exports == 0) {
        return false;
    }
    module = ntdll;
    base = image;
    nt = headers;
    directory = reinterpret_cast<const IMAGE_EXPORT_DIRECTORY*>(image + exports);
    names = reinterpret_cast<const DWORD*>(image + directory->AddressOfNames);
    ordinals = reinterpret_cast<const WORD*>(image + directory->AddressOfNameOrdinals);
    functions = reinterpret_cast<const DWORD*>(image + directory->AddressOfFunctions);
    count = directory->NumberOfNames;
    return true;
}

int NtdllExports::find(const char* name) const {
    for (DWORD i = 0; i < count; ++i) {
        if (strcmp(reinterpret_cast<const char*>(base + names[i]), name) == 0) {
            return static_cast<int>(i);
        }
    }
    return -1;
}

const unsigned char* NtdllExports::function(int index) const {
    return base + functions[ordinals[index]];
}

bool NtdllExports::readSystemCall(const unsigned char* code, DWORD& number) {
    if (code[0] != 0x4C || code[1] != 0x8B || code[2] != 0xD1 || code[3] != 0xB8) {
        return false;
    }
    number = code[4] | code[5] << 8 | code[6] << 16 | static_cast<DWORD>(code[7]) << 24;
    return number < 0x1000;
}

bool NtdllExports::inferSystemCall(const char* name, DWORD& number) const {
    const int index = find(name);
    if (index < 0) {
        return false;
    }

    // Names and numbers of the Nt* functions run in parallel, so the neighbours must agree on the gap.
    bool haveBelow = false;
    bool haveAbove = false;
    DWORD fromBelow = 0;
    DWORD fromAbove = 0;
    const auto isNt = [this](int i) {
        const unsigned char* text = base + names[i];
        return text[0] == 'N' && text[1] == 't' && text[2] != '\0';
    };
    for (int distance = 1; distance <= 96 && !(haveBelow && haveAbove); ++distance) {
        DWORD found = 0;
        if (!haveBelow && index - distance >= 0 && isNt(index - distance) &&
            readSystemCall(function(index - distance), found)) {
            fromBelow = found + distance;
            haveBelow = true;
        }
        if (!haveAbove && index + distance < static_cast<int>(count) && isNt(index + distance) &&
            readSystemCall(function(index + distance), found)) {
            fromAbove = found - distance;
            haveAbove = true;
        }
    }
    if (!haveBelow || !haveAbove || fromBelow != fromAbove || fromBelow >= 0x1000) {
        return false;
    }
    number = fromBelow;
    return true;
}

bool SystemCall::build(DWORD number) {
    auto* stub = static_cast<unsigned char*>(VirtualAlloc(nullptr, 64, MEM_COMMIT | MEM_RESERVE, PAGE_READWRITE));
    if (stub == nullptr) {
        return false;
    }
    const unsigned char bytes[] = {0x4C, 0x8B, 0xD1,  // mov r10, rcx
                                   0xB8,              // mov eax, number
                                   static_cast<unsigned char>(number),
                                   static_cast<unsigned char>(number >> 8),
                                   static_cast<unsigned char>(number >> 16),
                                   static_cast<unsigned char>(number >> 24),
                                   0x0F, 0x05,        // syscall
                                   0xC3};             // ret
    memcpy(stub, bytes, sizeof(bytes));
    DWORD previous = 0;
    if (!VirtualProtect(stub, 64, PAGE_EXECUTE_READ, &previous)) {
        VirtualFree(stub, 0, MEM_RELEASE);
        return false;
    }
    code = stub;
    ready = true;
    return true;
}

bool prepareSystemCalls() {
    if (g_queryInformationProcess.ready && g_queryInformationThread.ready) {
        return true;
    }
    NtdllExports exports;
    if (!exports.load()) {
        return false;
    }

    const auto numberOf = [&exports](const std::string& zwName, const auto& ntName, DWORD& number) {
        const int index = exports.find(zwName.c_str());
        if (index >= 0 && NtdllExports::readSystemCall(exports.function(index), number)) {
            return true;
        }
        return exports.inferSystemCall(ntName().c_str(), number);
    };

    DWORD process = 0;
    if (!numberOf(XORSTR(73, "ZwQueryInformationProcess"), [] { return XORSTR(75, "NtQueryInformationProcess"); },
                  process)) {
        return false;
    }
    DWORD thread = 0;
    if (!numberOf(XORSTR(73, "ZwQueryInformationThread"), [] { return XORSTR(75, "NtQueryInformationThread"); },
                  thread)) {
        return false;
    }
    if (!g_queryInformationProcess.ready && !g_queryInformationProcess.build(process)) {
        return false;
    }
    if (!g_queryInformationThread.ready) {
        return g_queryInformationThread.build(thread);
    }
    return true;
}

std::string patchedNtdllFunctions() {
    std::string patched;
    NtdllExports exports;
    if (!exports.load()) {
        return patched;
    }
    static const std::string watched[] = {
        XORSTR(75, "NtQueryInformationProcess"), XORSTR(75, "NtQuerySystemInformation"),
        XORSTR(75, "NtQueryVirtualMemory"),      XORSTR(75, "NtAllocateVirtualMemory"),
        XORSTR(75, "NtProtectVirtualMemory"),    XORSTR(75, "NtWriteVirtualMemory"),
        XORSTR(75, "NtCreateThreadEx"),          XORSTR(75, "NtSetContextThread"),
        XORSTR(75, "NtGetContextThread"),        XORSTR(75, "NtReadVirtualMemory"),
    };
    for (const std::string& name : watched) {
        const int index = exports.find(name.c_str());
        DWORD number = 0;
        if (index >= 0 && !NtdllExports::readSystemCall(exports.function(index), number)) {
            if (!patched.empty()) {
                patched.append(",", 1);
            }
            patched.append(name);
        }
    }
    return patched;
}

}  // namespace zelesta::security
