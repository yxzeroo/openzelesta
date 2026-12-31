#include "vm_detect.h"

#include <intrin.h>
#include <windows.h>

#include <cstdio>
#include <cstring>
#include <string>

namespace zelesta::security {

VmCheck detectVirtualMachine() {
    VmCheck result;
    char text[256];

    int regs[4] = {};
    __cpuid(regs, 1);
    if ((regs[2] & 0x80000000) != 0) {
        __cpuid(regs, 0x40000000);
        char vendor[13] = {};
        memcpy(vendor, &regs[1], 4);
        memcpy(vendor + 4, &regs[2], 4);
        memcpy(vendor + 8, &regs[3], 4);
        // Hyper-V is not on the list: Windows itself runs on it when virtualisation based security is on.
        if (strcmp(vendor, "VMwareVMware") == 0 || strcmp(vendor, "VBoxVBoxVBox") == 0 ||
            strcmp(vendor, "KVMKVMKVM") == 0 || strcmp(vendor, "XenVMMXenVMM") == 0 ||
            strcmp(vendor, "TCGTCGTCGTCG") == 0 || strstr(vendor, "bhyve") != nullptr) {
            snprintf(text, sizeof(text), "CPUID: %s", vendor);
            result.detected = true;
            result.reason = text;
            return result;
        }
    }

    const std::wstring devices[] = {
        L"\\\\.\\VBoxMiniRdrDN",      L"\\\\.\\VBoxGuest", L"\\\\.\\pipe\\VBoxTrayIPC",
        L"\\\\.\\pipe\\VBoxMiniRdDN", L"\\\\.\\VBoxMouse", L"\\\\.\\HGFS",
    };
    for (const std::wstring& device : devices) {
        const HANDLE handle = CreateFileW(device.c_str(), GENERIC_READ, 0, nullptr, OPEN_EXISTING,
                                          FILE_ATTRIBUTE_NORMAL, nullptr);
        if (handle != INVALID_HANDLE_VALUE) {
            CloseHandle(handle);
            snprintf(text, sizeof(text), "Device: %ls", device.c_str());
            result.detected = true;
            result.reason = text;
            return result;
        }
    }

    HKEY bios = nullptr;
    if (RegOpenKeyExW(HKEY_LOCAL_MACHINE, L"HARDWARE\\DESCRIPTION\\System\\BIOS", 0, KEY_READ, &bios) ==
        ERROR_SUCCESS) {
        const wchar_t* const values[] = {L"SystemManufacturer", L"SystemProductName", L"BIOSVendor",
                                         L"BaseBoardManufacturer"};
        const wchar_t* const markers[] = {L"VMware", L"VirtualBox", L"QEMU", L"innotek GmbH", L"Bochs"};
        for (const wchar_t* value : values) {
            wchar_t content[256] = {};
            DWORD size = sizeof(content);
            if (RegQueryValueExW(bios, value, nullptr, nullptr, reinterpret_cast<LPBYTE>(content), &size) !=
                ERROR_SUCCESS) {
                continue;
            }
            for (const wchar_t* marker : markers) {
                if (wcsstr(content, marker) != nullptr) {
                    snprintf(text, sizeof(text), "Registry BIOS: %ls", content);
                    result.detected = true;
                    result.reason = text;
                    RegCloseKey(bios);
                    return result;
                }
            }
        }
        RegCloseKey(bios);
    }
    return result;
}

}  // namespace zelesta::security
