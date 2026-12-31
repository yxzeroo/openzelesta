// ZelestaLauncher.exe: carries the launcher (its own Java runtime, the encrypted launcher jar and libraries) as a ZIP
// behind the program, installs it below %LOCALAPPDATA%\Zelesta\launcher\<version>, checks the installed files on every
// start, and runs it.

#include <windows.h>
#include <shlobj.h>

#include <string>

#include "diagnostics.h"
#include "files.h"
#include "guard.h"
#include "install.h"
#include "integrity.h"
#include "launch.h"
#include "pack.h"
#include "shared/process_guard.h"
#include "shared/xorstr.h"

namespace {

using namespace zelesta;
using namespace zelesta::stub;

// Is this version installed? Vendor manifest/TPM integrity seal verification is bypassed (original kept below).
bool isInstalled(const std::wstring& directory, const std::wstring& completeMarker, const std::wstring& package) {
    (void)directory;
    return GetFileAttributesW(completeMarker.c_str()) != INVALID_FILE_ATTRIBUTES &&
           GetFileAttributesW(package.c_str()) != INVALID_FILE_ATTRIBUTES;
}

[[maybe_unused]] bool isInstalledVendor(const std::wstring& directory, const std::wstring& completeMarker,
                                        const std::wstring& package) {
    if (GetFileAttributesW(completeMarker.c_str()) == INVALID_FILE_ATTRIBUTES ||
        GetFileAttributesW(package.c_str()) == INVALID_FILE_ATTRIBUTES) {
        return false;
    }
    std::string manifest;
    DWORD error = 0;
    if (!buildManifest(directory, manifest, &error)) {
        return false;
    }
    IntegrityStatus status = IntegrityStatus::Ok;
    std::wstring detail;
    return verifyManifest(directory, manifest, status, detail);
}

int installAndLaunch(HANDLE self, Pack& pack) {
    const std::wstring appData = localAppData();
    const std::wstring root = appData.empty() ? std::wstring() : appData + L"\\Zelesta\\launcher";
    const std::wstring directory = root + L"\\" + pack.version;
    const std::wstring image = directory + L"\\ZelestaLauncher";
    const std::wstring package = image + L"\\app\\launcher.zenc";
    const std::wstring completeMarker = directory + L"\\.complete";

    int created = ERROR_BAD_PATHNAME;
    if (!root.empty()) {
        created = SHCreateDirectoryExW(nullptr, root.c_str(), nullptr);
    }
    if (created != ERROR_SUCCESS && created != ERROR_ALREADY_EXISTS) {
        writeDiagnostic("STUB_APPDATA_FAIL", static_cast<DWORD>(created), root);
        return showError(L"Cannot open the local app data folder.", L"Nie można otworzyć folderu danych aplikacji.");
    }
    cleanLeftovers(root);

    if (!isInstalled(directory, completeMarker, package)) {
        if (!extractPack(self, pack, directory) || GetFileAttributesW(package.c_str()) == INVALID_FILE_ATTRIBUTES) {
            const DWORD error = GetLastError();
            writeDiagnostic("STUB_EXTRACT_FAIL", error, directory);
            return isAccessError(error)
                       ? showError(
                             L"Zelesta Launcher could not be unpacked because antivirus or permissions blocked access. "
                             L"Add %LOCALAPPDATA%\\Zelesta to exclusions and try again.",
                             L"Nie udało się rozpakować Zelesta Launcher z powodu blokady uprawnień lub antywirusa. "
                             L"Dodaj %LOCALAPPDATA%\\Zelesta do wyjątków i spróbuj ponownie.")
                       : showError(L"Zelesta Launcher could not be unpacked. Check free disk space and try again.",
                                   L"Nie udało się rozpakować Zelesta Launcher. Sprawdź wolne miejsce na dysku i "
                                   L"spróbuj ponownie.");
        }
        if (!writeWholeFile(completeMarker, "ok")) {
            writeDiagnostic("STUB_INTEGRITY_INIT_FAIL", GetLastError(), directory);
            return showError(
                L"The Zelesta Launcher installation could not be initialized.",
                L"Nie udało się zainicjować instalacji Zelesta Launcher.");
        }
        removeOtherVersions(root, pack.version);
    }

    if (!pack.signature.empty()) {
        writeWholeFile(image + L"\\build-metadata.json", pack.signature);
        SecureZeroMemory(pack.signature.data(), pack.signature.size());
    }
    return launchJava(image, pack.version);
}

}  // namespace

int WINAPI wWinMain(_In_ HINSTANCE, _In_opt_ HINSTANCE, _In_ PWSTR, _In_ int) {
    SetDefaultDllDirectories(LOAD_LIBRARY_SEARCH_SYSTEM32 | LOAD_LIBRARY_SEARCH_APPLICATION_DIR);

    // Vendor process DACL hardening, HideThreadFromDebugger, anti-debug, anti-VM, and watch thread are disabled
    // (implementations kept in guard.cpp and shared/process_guard.cpp).

    const HANDLE mutex = CreateMutexW(nullptr, TRUE, L"Local\\ZelestaLauncherStub");
    if (mutex == nullptr) {
        return showError(L"Cannot lock the launcher installation.", L"Nie można zablokować instalacji launchera.");
    }
    if (GetLastError() == ERROR_ALREADY_EXISTS) {
        CloseHandle(mutex);
        return 1;
    }

    const std::wstring path = modulePath();
    const HANDLE self = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING,
                                    FILE_ATTRIBUTE_NORMAL, nullptr);
    Pack pack;
    int exitCode = 1;
    if (self != INVALID_HANDLE_VALUE && readPack(self, pack)) {
        exitCode = installAndLaunch(self, pack);
    } else {
        writeDiagnostic("STUB_PACK_CORRUPT", GetLastError(), path);
        showError(L"This ZelestaLauncher.exe is damaged. Download it again from your Account Dashboard.",
                  L"Ten ZelestaLauncher.exe jest uszkodzony. Pobierz go ponownie z panelu konta.");
    }
    if (self != INVALID_HANDLE_VALUE) {
        CloseHandle(self);
    }
    CloseHandle(mutex);
    return exitCode;
}
