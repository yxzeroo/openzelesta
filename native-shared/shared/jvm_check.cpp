#include "jvm_check.h"

#include <softpub.h>
#include <wintrust.h>

#include <algorithm>
#include <cstring>
#include <vector>

#include "sha256.h"
#include "xorstr.h"

namespace zelesta::security {

LONG verifyAuthenticode(const wchar_t* path) {
    if (path == nullptr || *path == L'\0') {
        return TRUST_E_NOSIGNATURE;
    }

    WINTRUST_FILE_INFO file = {};
    file.cbStruct = sizeof(file);
    file.pcwszFilePath = path;

    WINTRUST_DATA data = {};
    data.cbStruct = sizeof(data);
    data.dwUIChoice = WTD_UI_NONE;
    data.fdwRevocationChecks = WTD_REVOKE_NONE;
    data.dwUnionChoice = WTD_CHOICE_FILE;
    data.pFile = &file;
    data.dwStateAction = WTD_STATEACTION_VERIFY;
    data.dwProvFlags = WTD_REVOCATION_CHECK_NONE | WTD_CACHE_ONLY_URL_RETRIEVAL;

    GUID policy = WINTRUST_ACTION_GENERIC_VERIFY_V2;
    const LONG result = WinVerifyTrust(nullptr, &policy, &data);
    data.dwStateAction = WTD_STATEACTION_CLOSE;
    WinVerifyTrust(nullptr, &policy, &data);
    return result;
}

bool checkJvm(const std::uint8_t* expectedSha256, std::string& category, std::string& details) {
    const HMODULE module = GetModuleHandleW(XORSTR(41, L"jvm.dll").c_str());
    if (module == nullptr) {
        return false;
    }
    wchar_t path[MAX_PATH] = {};
    if (GetModuleFileNameW(module, path, MAX_PATH) == 0) {
        return false;
    }

    const HANDLE file =
        CreateFileW(path, GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        return false;
    }
    LARGE_INTEGER size = {};
    if (!GetFileSizeEx(file, &size) || size.QuadPart <= 0 || size.QuadPart > 0x7800000) {
        CloseHandle(file);
        return false;
    }
    std::vector<std::uint8_t> image(static_cast<std::size_t>(size.QuadPart));
    DWORD read = 0;
    if (!ReadFile(file, image.data(), size.LowPart, &read, nullptr) || read != size.QuadPart) {
        CloseHandle(file);
        return false;
    }
    CloseHandle(file);

    std::uint8_t digest[32] = {};
    if (!sha256(image.data(), size.LowPart, digest)) {
        return false;
    }
    if (expectedSha256 != nullptr && memcmp(digest, expectedSha256, sizeof(digest)) != 0) {
        category = XORSTR(99, "JVM_CHECKSUM_MISMATCH");
        details = XORSTR(77, "jvm.dll SHA-256 differs from verified runtime");
        return false;
    }

    // An unsigned runtime is accepted unless its hash was pinned; a broken or distrusted signature never is.
    const LONG trust = verifyAuthenticode(path);
    if (trust == TRUST_E_BAD_DIGEST || trust == TRUST_E_EXPLICIT_DISTRUST || (expectedSha256 != nullptr && trust != 0)) {
        category = XORSTR(99, "JVM_SIGNATURE_INVALID");
        details = XORSTR(77, "jvm.dll Authenticode verification failed");
        return false;
    }

    const std::size_t fileSize = size.LowPart;
    if (fileSize < sizeof(IMAGE_DOS_HEADER)) {
        return false;
    }
    const auto* dos = reinterpret_cast<const IMAGE_DOS_HEADER*>(image.data());
    if (dos->e_magic != IMAGE_DOS_SIGNATURE || dos->e_lfanew <= 0 ||
        static_cast<std::size_t>(dos->e_lfanew) + sizeof(IMAGE_NT_HEADERS64) > fileSize) {
        return false;
    }
    const auto* nt = reinterpret_cast<const IMAGE_NT_HEADERS64*>(image.data() + dos->e_lfanew);
    if (nt->Signature != IMAGE_NT_SIGNATURE) {
        return false;
    }

    const IMAGE_SECTION_HEADER* sections = IMAGE_FIRST_SECTION(nt);
    const IMAGE_SECTION_HEADER* text = nullptr;
    for (WORD i = 0; i < nt->FileHeader.NumberOfSections; ++i) {
        if (memcmp(sections[i].Name, ".text", 6) == 0) {
            text = &sections[i];
            break;
        }
    }
    if (text == nullptr) {
        return false;
    }
    const DWORD textRva = text->VirtualAddress;
    const DWORD textRaw = text->PointerToRawData;
    const DWORD textSize = std::min<DWORD>(text->Misc.VirtualSize, text->SizeOfRawData);
    if (textSize == 0 || static_cast<std::size_t>(textRaw) + textSize > fileSize) {
        return false;
    }

    std::vector<std::uint8_t> onDisk(image.begin() + textRaw, image.begin() + textRaw + textSize);
    const auto* loaded = reinterpret_cast<const std::uint8_t*>(module) + textRva;
    std::vector<std::uint8_t> inMemory(loaded, loaded + textSize);

    // Bytes the loader relocated differ legitimately: blank them on both sides.
    const IMAGE_DATA_DIRECTORY& relocations = nt->OptionalHeader.DataDirectory[IMAGE_DIRECTORY_ENTRY_BASERELOC];
    if (relocations.VirtualAddress != 0) {
        DWORD offset = 0;
        while (offset + sizeof(IMAGE_BASE_RELOCATION) <= relocations.Size) {
            const DWORD rva = relocations.VirtualAddress + offset;
            std::size_t raw = 0;
            bool found = false;
            for (WORD i = 0; i < nt->FileHeader.NumberOfSections && !found; ++i) {
                const DWORD start = sections[i].VirtualAddress;
                const DWORD span = std::max(sections[i].SizeOfRawData, sections[i].Misc.VirtualSize);
                if (rva >= start && rva < start + span && rva - start < sections[i].SizeOfRawData) {
                    raw = rva - start + sections[i].PointerToRawData;
                    found = raw < fileSize;
                }
            }
            if (!found || raw + sizeof(IMAGE_BASE_RELOCATION) > fileSize) {
                break;
            }
            const auto* block = reinterpret_cast<const IMAGE_BASE_RELOCATION*>(image.data() + raw);
            if (block->SizeOfBlock < sizeof(IMAGE_BASE_RELOCATION) || offset + block->SizeOfBlock > relocations.Size ||
                raw + block->SizeOfBlock > fileSize) {
                break;
            }
            const auto* entries = reinterpret_cast<const WORD*>(block + 1);
            const std::size_t count = (block->SizeOfBlock - sizeof(IMAGE_BASE_RELOCATION)) / sizeof(WORD);
            for (std::size_t i = 0; i < count; ++i) {
                const int type = entries[i] >> 12;
                DWORD width = 0;
                if (type == IMAGE_REL_BASED_DIR64) {
                    width = 8;
                } else if (type == IMAGE_REL_BASED_HIGHLOW) {
                    width = 4;
                } else if (type == IMAGE_REL_BASED_HIGH || type == IMAGE_REL_BASED_LOW) {
                    width = 2;
                }
                const DWORD target = block->VirtualAddress + (entries[i] & 0xFFF);
                for (DWORD k = 0; k < width; ++k) {
                    if (target + k >= textRva && target + k < textRva + textSize) {
                        onDisk[target + k - textRva] = 0;
                        inMemory[target + k - textRva] = 0;
                    }
                }
            }
            offset += block->SizeOfBlock;
        }
    }

    if (memcmp(onDisk.data(), inMemory.data(), textSize) != 0) {
        category = XORSTR(99, "JVM_TEXT_DISK_MISMATCH");
        details = XORSTR(77, "jvm.dll memory diverges from verified disk image");
        return false;
    }
    return true;
}

}  // namespace zelesta::security
