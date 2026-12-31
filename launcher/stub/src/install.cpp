#include "install.h"

#include <windows.h>

#include "files.h"

namespace zelesta::stub {

namespace {

template <typename Visit>
void forEachDirectory(const std::wstring& parent, Visit visit) {
    WIN32_FIND_DATAW entry = {};
    const HANDLE search = FindFirstFileW((parent + L"\\*").c_str(), &entry);
    if (search == INVALID_HANDLE_VALUE) {
        return;
    }
    do {
        const std::wstring name = entry.cFileName;
        if (name != L"." && name != L".." && (entry.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) != 0) {
            visit(name);
        }
    } while (FindNextFileW(search, &entry));
    FindClose(search);
}

void deleteTemporaries(const std::wstring& directory) {
    deleteMatching(directory, L"~zls_", L".tmp.jar");
    deleteMatching(directory, L"~zls_", L".tmp");
}

}  // namespace

void cleanLeftovers(const std::wstring& installRoot) {
    const std::wstring appData = localAppData();
    if (!appData.empty()) {
        deleteTemporaries(appData + L"\\Zelesta");
    }
    forEachDirectory(installRoot, [&](const std::wstring& name) {
        if (name.size() > 8 && name.ends_with(L".partial")) {
            removeTree(installRoot + L"\\" + name);
        }
    });

    wchar_t profile[MAX_PATH];
    const DWORD length = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
    if (length != 0 && length < MAX_PATH) {
        const std::wstring modules = std::wstring(profile) + L"\\.zelesta\\modules";
        deleteTemporaries(modules);
        forEachDirectory(modules, [&](const std::wstring& name) {
            const std::wstring directory = modules + L"\\" + name;
            deleteTemporaries(directory);
            SetFileAttributesW(directory.c_str(), FILE_ATTRIBUTE_NORMAL);
            RemoveDirectoryW(directory.c_str());  // only succeeds when it is empty now
        });
    }

    wchar_t temp[MAX_PATH + 1];
    if (GetTempPathW(MAX_PATH + 1, temp) != 0) {
        deleteMatching(temp, L"zls", L".tmp");
        deleteMatching(temp, L"~zls_", L".tmp.jar");
    }
}

void removeOtherVersions(const std::wstring& installRoot, const std::wstring& version) {
    forEachDirectory(installRoot, [&](const std::wstring& name) {
        if (name != version) {
            removeTree(installRoot + L"\\" + name);
        }
    });
}

}  // namespace zelesta::stub
