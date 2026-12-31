#pragma once

#include <windows.h>

#include <string>

namespace zelesta::security {

// ntdll.dll's export table, read directly from memory.
struct NtdllExports {
    HMODULE module = nullptr;
    const unsigned char* base = nullptr;
    const IMAGE_NT_HEADERS64* nt = nullptr;
    const IMAGE_EXPORT_DIRECTORY* directory = nullptr;
    const DWORD* names = nullptr;
    const WORD* ordinals = nullptr;
    const DWORD* functions = nullptr;
    DWORD count = 0;

    bool load();
    int find(const char* name) const;
    const unsigned char* function(int index) const;

    // "mov r10, rcx; mov eax, <number>" at the start of an untouched system call stub.
    static bool readSystemCall(const unsigned char* code, DWORD& number);

    // Works the number out from the untouched stubs on both sides when the function itself is patched.
    bool inferSystemCall(const char* name, DWORD& number) const;
};

// Executable stub "mov r10, rcx; mov eax, number; syscall; ret".
struct SystemCall {
    void* code = nullptr;
    bool ready = false;

    bool build(DWORD number);
};

extern SystemCall g_queryInformationProcess;
extern SystemCall g_queryInformationThread;

// Prepares both system calls; true when they are usable.
bool prepareSystemCalls();

// Comma separated names of the security relevant ntdll functions whose stub no longer looks original.
std::string patchedNtdllFunctions();

}  // namespace zelesta::security
