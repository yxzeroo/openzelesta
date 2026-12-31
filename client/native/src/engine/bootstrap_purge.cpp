#include "bootstrap_purge.h"

#include <windows.h>

#include <algorithm>
#include <cstdint>
#include <string>
#include <vector>

#include "shared/xorstr.h"
#include "shared/telemetry.h"

namespace zelesta::engine {

namespace {

std::wstring randomName() {
    LARGE_INTEGER counter = {};
    QueryPerformanceCounter(&counter);
    std::uint64_t state =
        static_cast<std::uint64_t>(counter.QuadPart) ^ (static_cast<std::uint64_t>(GetCurrentProcessId()) << 32);
    std::wstring name;
    for (int i = 0; i < 32; ++i) {
        state = state * 0x5851F42D4C957F2DULL + 0x14057B7EF767814FULL;
        name.push_back(L"0123456789abcdef"[(state >> 33) & 15]);
    }
    return name + L".dat";
}

}  // namespace

jboolean JNICALL purgeBootstrapJar(JNIEnv* env, jclass, jstring path) {
    // Vendor self-deletion disabled (implementation kept below).
    (void)env;
    (void)path;
    return JNI_TRUE;

    if (path == nullptr) {
        return JNI_FALSE;
    }
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) {
        return JNI_FALSE;
    }
    const std::string utf8 = chars;
    env->ReleaseStringUTFChars(path, chars);

    const int length = MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, utf8.c_str(), -1, nullptr, 0);
    if (length <= 1) {
        return JNI_FALSE;
    }
    std::wstring original(static_cast<std::size_t>(length - 1), L'\0');
    MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, utf8.c_str(), -1, original.data(), length);

    SetFileAttributesW(original.c_str(), FILE_ATTRIBUTE_NORMAL);
    std::wstring target = original + L".~z" + randomName();
    if (!MoveFileExW(original.c_str(), target.c_str(), MOVEFILE_REPLACE_EXISTING)) {
        target = original;
    }
    SetFileAttributesW(target.c_str(), FILE_ATTRIBUTE_NORMAL);

    const HANDLE file = CreateFileW(target.c_str(), GENERIC_WRITE, FILE_SHARE_READ | FILE_SHARE_DELETE, nullptr,
                                    OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        MoveFileExW(target.c_str(), nullptr, MOVEFILE_DELAY_UNTIL_REBOOT);
        security::report(XORSTR(99, "BOOTSTRAP_PURGE_FAIL"), XORSTR(77, "Overwrite open failed"));
        return JNI_FALSE;
    }
    LARGE_INTEGER size = {};
    if (!GetFileSizeEx(file, &size) || size.QuadPart <= 0) {
        CloseHandle(file);
        security::report(XORSTR(99, "BOOTSTRAP_PURGE_FAIL"), XORSTR(77, "Size query failed"));
        return JNI_FALSE;
    }

    SetFilePointerEx(file, LARGE_INTEGER{}, nullptr, FILE_BEGIN);
    std::vector<std::uint8_t> pattern(0x10000);
    for (std::size_t i = 0; i < pattern.size(); ++i) {
        pattern[i] = static_cast<std::uint8_t>(37 * i + 11);
    }
    bool written = true;
    for (LONGLONG left = size.QuadPart; left != 0;) {
        const auto part = static_cast<DWORD>(std::min<LONGLONG>(left, static_cast<LONGLONG>(pattern.size())));
        DWORD done = 0;
        if (!WriteFile(file, pattern.data(), part, &done, nullptr) || done != part) {
            written = false;
            break;
        }
        left -= part;
    }
    FlushFileBuffers(file);
    CloseHandle(file);
    if (!written) {
        security::report(XORSTR(99, "BOOTSTRAP_PURGE_FAIL"), XORSTR(77, "Overwrite write failed"));
    }
    if (!DeleteFileW(target.c_str())) {
        MoveFileExW(target.c_str(), nullptr, MOVEFILE_DELAY_UNTIL_REBOOT);
    }
    return JNI_TRUE;
}

}  // namespace zelesta::engine
