#include "hooks.h"

#include <windows.h>

#include <string>

#include "shared/xorstr.h"

namespace zelesta::security {

bool isJniTableHooked(const JNINativeInterface_* functions) {
    if (functions == nullptr) {
        return true;
    }
    const auto* module = reinterpret_cast<const unsigned char*>(GetModuleHandleW(XORSTR(79, L"jvm.dll").c_str()));
    if (module == nullptr) {
        return true;
    }
    const auto* dos = reinterpret_cast<const IMAGE_DOS_HEADER*>(module);
    if (dos->e_magic != IMAGE_DOS_SIGNATURE) {
        return true;
    }
    const auto* nt = reinterpret_cast<const IMAGE_NT_HEADERS64*>(module + dos->e_lfanew);
    if (nt->Signature != IMAGE_NT_SIGNATURE) {
        return true;
    }
    const auto* defineClass = reinterpret_cast<const unsigned char*>(functions->DefineClass);
    if (defineClass < module || defineClass >= module + nt->OptionalHeader.SizeOfImage) {
        return true;
    }
    return isPatchedProlog(defineClass);
}

bool isJvmDefineClassPatched() {
    const HMODULE module = GetModuleHandleW(XORSTR(79, L"jvm.dll").c_str());
    if (module == nullptr) {
        return false;
    }
    const std::string names[] = {
        XORSTR(94, "JVM_DefineClassWithSource"),
        XORSTR(57, "JVM_DefineClassWithSourceCond"),
        XORSTR(70, "JVM_DefineClass"),
    };
    for (const std::string& name : names) {
        if (isPatchedProlog(reinterpret_cast<const unsigned char*>(GetProcAddress(module, name.c_str())))) {
            return true;
        }
    }
    return false;
}

}  // namespace zelesta::security
