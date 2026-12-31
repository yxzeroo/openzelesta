#include "pack.h"

#include <shlobj.h>

#include <algorithm>
#include <cstring>
#include <vector>

#include "files.h"

namespace zelesta::stub {

bool readPack(HANDLE file, Pack& pack) {
    LARGE_INTEGER size = {};
    if (!GetFileSizeEx(file, &size)) {
        return false;
    }
    auto end = static_cast<std::uint64_t>(size.QuadPart);

#pragma pack(push, 1)
    struct {
        std::uint32_t length;
        char magic[8];
    } trailer = {};
    struct {
        std::uint64_t zipSize;
        char version[32];
        char magic[8];
    } footer = {};
#pragma pack(pop)

    if (end >= sizeof(trailer) && readAt(file, end - sizeof(trailer), &trailer, sizeof(trailer)) &&
        memcmp(trailer.magic, "ZELSIG01", 8) == 0) {
        if (trailer.length == 0 || trailer.length > 0x2000 || end < trailer.length + sizeof(trailer)) {
            return false;
        }
        pack.signature.resize(trailer.length);
        end -= trailer.length + sizeof(trailer);
        if (!readAt(file, end, pack.signature.data(), trailer.length)) {
            return false;
        }
    }
    if (end < sizeof(footer) || !readAt(file, end - sizeof(footer), &footer, sizeof(footer)) ||
        memcmp(footer.magic, "ZELPAK01", 8) != 0) {
        return false;
    }
    end -= sizeof(footer);
    if (footer.zipSize == 0 || footer.zipSize > end) {
        return false;
    }
    pack.zipSize = footer.zipSize;
    pack.zipOffset = end - footer.zipSize;
    // The version becomes a directory name.
    for (const char c : footer.version) {
        if (c == '\0') {
            break;
        }
        const bool allowed = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '-' ||
                             c == '.';
        if (!allowed) {
            return false;
        }
        pack.version.push_back(static_cast<wchar_t>(c));
    }
    return !pack.version.empty();
}

bool verifyPack(HANDLE file, const Pack& pack) {
    const std::size_t dash = pack.version.rfind(L'-');
    if (dash == std::wstring::npos) {
        return false;
    }
    const std::wstring expected = pack.version.substr(dash + 1);
    std::uint8_t digest[32] = {};
    if (expected.size() != 12 || !hashRange(file, pack.zipOffset, pack.zipSize, digest)) {
        return false;
    }
    const std::string actual = toHex(digest, 6);
    return std::equal(expected.begin(), expected.end(), actual.begin(),
                      [](wchar_t a, char b) { return a == static_cast<wchar_t>(b); });
}

namespace {

bool copyRange(HANDLE source, const Pack& pack, const std::wstring& target) {
    const HANDLE file =
        CreateFileW(target.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS, FILE_ATTRIBUTE_TEMPORARY, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        return false;
    }
    std::vector<std::uint8_t> buffer(0x100000);
    std::uint64_t done = 0;
    bool ok = true;
    while (done < pack.zipSize) {
        const auto part = static_cast<DWORD>(std::min<std::uint64_t>(pack.zipSize - done, buffer.size()));
        DWORD written = 0;
        if (!readAt(source, pack.zipOffset + done, buffer.data(), part) ||
            !WriteFile(file, buffer.data(), part, &written, nullptr) || written != part) {
            ok = false;
            break;
        }
        done += part;
    }
    CloseHandle(file);
    return ok;
}

}  // namespace

bool extractPack(HANDLE file, const Pack& pack, const std::wstring& target) {
    wchar_t tempDirectory[MAX_PATH + 1];
    wchar_t zipPath[MAX_PATH];
    if (GetTempPathW(MAX_PATH + 1, tempDirectory) == 0 || GetTempFileNameW(tempDirectory, L"zls", 0, zipPath) == 0) {
        return false;
    }
    const std::wstring partial = target + L".partial";
    removeTree(partial);
    removeTree(target);

    bool ok = false;
    wchar_t system[MAX_PATH];
    if (copyRange(file, pack, zipPath) && SHCreateDirectoryExW(nullptr, partial.c_str(), nullptr) == ERROR_SUCCESS &&
        GetSystemDirectoryW(system, MAX_PATH) != 0) {
        std::wstring command =
            std::wstring(L"\"") + system + L"\\tar.exe\" -xf \"" + zipPath + L"\" -C \"" + partial + L"\"";
        STARTUPINFOW startup = {};
        startup.cb = sizeof(startup);
        PROCESS_INFORMATION process = {};
        if (CreateProcessW(nullptr, command.data(), nullptr, nullptr, FALSE, CREATE_NO_WINDOW, nullptr,
                           partial.c_str(), &startup, &process)) {
            DWORD exitCode = 1;
            const bool extracted = WaitForSingleObject(process.hProcess, INFINITE) == WAIT_OBJECT_0 &&
                                   GetExitCodeProcess(process.hProcess, &exitCode) && exitCode == 0;
            CloseHandle(process.hProcess);
            CloseHandle(process.hThread);
            ok = extracted && MoveFileExW(partial.c_str(), target.c_str(), 0);
        }
    }
    DeleteFileW(zipPath);
    if (!ok) {
        removeTree(partial);
    }
    return ok;
}

}  // namespace zelesta::stub
