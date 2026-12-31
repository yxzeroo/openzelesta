#include "text_baseline.h"

#include <windows.h>

#include <algorithm>
#include <cstring>

#include "shared/sha256.h"
#include "shared/xorstr.h"

extern HMODULE g_nativeModule;

namespace zelesta::security {

TextBaseline g_jvmText;
TextBaseline g_selfText;

namespace {

constexpr std::size_t kBlockSize = 0x100000;

bool captureModule(HMODULE module, TextBaseline& baseline) {
    const auto* image = reinterpret_cast<const std::uint8_t*>(module);
    const auto* dos = reinterpret_cast<const IMAGE_DOS_HEADER*>(image);
    if (dos->e_magic != IMAGE_DOS_SIGNATURE) {
        return false;
    }
    const auto* nt = reinterpret_cast<const IMAGE_NT_HEADERS64*>(image + dos->e_lfanew);
    if (nt->Signature != IMAGE_NT_SIGNATURE) {
        return false;
    }
    const IMAGE_SECTION_HEADER* section = IMAGE_FIRST_SECTION(nt);
    for (WORD i = 0; i < nt->FileHeader.NumberOfSections; ++i, ++section) {
        if (memcmp(section->Name, ".text", 6) == 0) {
            baseline.start = image + section->VirtualAddress;
            baseline.size = section->Misc.VirtualSize;
            return baseline.capture(baseline.start, baseline.size);
        }
    }
    return false;
}

}  // namespace

bool TextBaseline::capture(const std::uint8_t* text, std::size_t length) {
    if (text == nullptr || length == 0) {
        return false;
    }
    const auto total = static_cast<std::uint32_t>((length + kBlockSize - 1) / kBlockSize);
    if (total == 0) {
        return false;
    }
    blocks.assign(total, {});
    count = total;
    next = 0;
    rounds = 0;
    for (std::uint32_t i = 0; i < total; ++i) {
        const std::size_t offset = i * kBlockSize;
        if (!sha256(text + offset, static_cast<unsigned long>(std::min(length - offset, kBlockSize)),
                    blocks[i].data())) {
            return false;
        }
    }
    return true;
}

bool TextBaseline::verifyNextBlock() {
    if (start == nullptr || size == 0 || count == 0) {
        return false;
    }
    const std::uint32_t index = next.fetch_add(1) % count;
    bool same = false;
    const std::size_t offset = index * kBlockSize;
    std::uint8_t digest[32] = {};
    if (sha256(start + offset, static_cast<unsigned long>(std::min(size - offset, kBlockSize)), digest)) {
        std::uint8_t difference = 0;
        for (std::size_t i = 0; i < sizeof(digest); ++i) {
            difference |= digest[i] ^ blocks[index][i];
        }
        memset(digest, 0, sizeof(digest));
        same = difference == 0;
    }
    if (index + 1 == count) {
        ++rounds;
    }
    return same;
}

bool captureJvmText() {
    const HMODULE module = GetModuleHandleW(XORSTR(41, L"jvm.dll").c_str());
    return module != nullptr && captureModule(module, g_jvmText);
}

bool captureSelfText() {
    HMODULE module = g_nativeModule;
    if (module == nullptr) {
        GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
                           reinterpret_cast<LPCWSTR>(&captureSelfText), &module);
        if (module == nullptr) {
            return false;
        }
    }
    return captureModule(module, g_selfText);
}

}  // namespace zelesta::security
