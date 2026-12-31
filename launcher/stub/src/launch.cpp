#include "launch.h"

#include <windows.h>
#include <aclapi.h>
#include <bcrypt.h>
#include <shlobj.h>

#include <algorithm>
#include <cstdint>
#include <cwchar>
#include <vector>

#include "diagnostics.h"
#include "files.h"
#include "pack_key.h"
#include "shared/process_guard.h"
#include "shared/xorstr.h"
#include "site.h"

namespace zelesta::stub {

namespace {

using Bytes = std::vector<std::uint8_t>;

enum class Failure { None = 0, MissingFile = 1, Integrity = 2, Other = 3 };

// nonce[12] | AES-256-GCM ciphertext | tag[16]
bool decryptPackage(const std::wstring& path, Bytes& jar, Failure& failure, NTSTATUS& status, DWORD& error) {
    const HANDLE file = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING,
                                    FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        error = GetLastError();
        failure = Failure::MissingFile;
        return false;
    }
    LARGE_INTEGER size = {};
    Bytes data;
    if (!GetFileSizeEx(file, &size) || size.QuadPart <= 0) {
        CloseHandle(file);
        return false;
    }
    data.resize(static_cast<std::size_t>(size.QuadPart));
    const bool read = readAt(file, 0, data.data(), static_cast<DWORD>(data.size()));
    error = read ? ERROR_SUCCESS : GetLastError();
    CloseHandle(file);
    if (!read || data.size() <= 28) {
        failure = Failure::MissingFile;
        return false;
    }

    std::uint8_t key[32];
    for (std::size_t i = 0; i < sizeof(key); ++i) {
        key[i] = kPackKeyA[i] ^ kPackKeyB[i];
    }
    BCRYPT_ALG_HANDLE algorithm = nullptr;
    BCRYPT_KEY_HANDLE handle = nullptr;
    status = BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_AES_ALGORITHM, nullptr, 0);
    if (status == 0) {
        status = BCryptSetProperty(algorithm, BCRYPT_CHAINING_MODE,
                                   reinterpret_cast<PUCHAR>(const_cast<wchar_t*>(BCRYPT_CHAIN_MODE_GCM)),
                                   sizeof(BCRYPT_CHAIN_MODE_GCM), 0);
    }
    if (status == 0) {
        status = BCryptGenerateSymmetricKey(algorithm, &handle, nullptr, 0, key, sizeof(key), 0);
    }
    SecureZeroMemory(key, sizeof(key));
    if (status == 0) {
        const std::size_t length = data.size() - 28;
        BCRYPT_AUTHENTICATED_CIPHER_MODE_INFO info;
        BCRYPT_INIT_AUTH_MODE_INFO(info);
        info.pbNonce = data.data();
        info.cbNonce = 12;
        info.pbTag = data.data() + 12 + length;
        info.cbTag = 16;
        jar.resize(length);
        ULONG written = 0;
        status = BCryptDecrypt(handle, data.data() + 12, static_cast<ULONG>(length), &info, nullptr, 0, jar.data(),
                               static_cast<ULONG>(length), &written, 0);
        BCryptDestroyKey(handle);
    }
    if (algorithm != nullptr) {
        BCryptCloseAlgorithmProvider(algorithm, 0);
    }
    if (status != 0) {
        jar.clear();
        failure = Failure::Integrity;
        return false;
    }
    failure = Failure::None;
    return true;
}

// Security attributes with the same access list that protects this process.
class ChildSecurity {
public:
    ChildSecurity() {
        HANDLE token = nullptr;
        if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &token)) {
            return;
        }
        alignas(8) BYTE userBuffer[256] = {};
        DWORD length = 0;
        SID_IDENTIFIER_AUTHORITY authority = SECURITY_NT_AUTHORITY;
        PSID system = nullptr;
        if (GetTokenInformation(token, TokenUser, userBuffer, sizeof(userBuffer), &length) && length != 0 &&
            AllocateAndInitializeSid(&authority, 1, SECURITY_LOCAL_SYSTEM_RID, 0, 0, 0, 0, 0, 0, 0, &system)) {
            EXPLICIT_ACCESSW access[2] = {};
            access[0].grfAccessPermissions = PROCESS_ALL_ACCESS;
            access[0].grfAccessMode = SET_ACCESS;
            access[0].Trustee.TrusteeForm = TRUSTEE_IS_SID;
            access[0].Trustee.TrusteeType = TRUSTEE_IS_WELL_KNOWN_GROUP;
            access[0].Trustee.ptstrName = static_cast<LPWSTR>(system);
            access[1].grfAccessPermissions = PROCESS_TERMINATE | PROCESS_QUERY_LIMITED_INFORMATION | SYNCHRONIZE;
            access[1].grfAccessMode = SET_ACCESS;
            access[1].Trustee.TrusteeForm = TRUSTEE_IS_SID;
            access[1].Trustee.TrusteeType = TRUSTEE_IS_USER;
            access[1].Trustee.ptstrName = static_cast<LPWSTR>(reinterpret_cast<TOKEN_USER*>(userBuffer)->User.Sid);
            if (SetEntriesInAclW(2, access, nullptr, &acl_) == ERROR_SUCCESS && acl_ != nullptr &&
                InitializeSecurityDescriptor(&descriptor_, SECURITY_DESCRIPTOR_REVISION) &&
                SetSecurityDescriptorDacl(&descriptor_, TRUE, acl_, FALSE)) {
                SetSecurityDescriptorControl(&descriptor_, SE_DACL_PROTECTED, SE_DACL_PROTECTED);
                attributes_ = {sizeof(attributes_), &descriptor_, FALSE};
                ready_ = true;
            }
            FreeSid(system);
        }
        CloseHandle(token);
    }
    ~ChildSecurity() {
        if (acl_ != nullptr) {
            LocalFree(acl_);
        }
    }
    ChildSecurity(const ChildSecurity&) = delete;
    ChildSecurity& operator=(const ChildSecurity&) = delete;

    bool ready() const { return ready_; }
    SECURITY_ATTRIBUTES* attributes() { return &attributes_; }

private:
    SECURITY_ATTRIBUTES attributes_ = {};
    SECURITY_DESCRIPTOR descriptor_ = {};
    PACL acl_ = nullptr;
    bool ready_ = false;
};

// Nothing from outside may influence the JVM or redirect the launcher.
bool prepareEnvironment() {
    bool ok = true;
    for (const wchar_t* name :
         {L"_JAVA_TOOL_OPTIONS", L"JAVA_TOOL_OPTIONS", L"JDK_JAVA_OPTIONS", L"_JAVA_OPTIONS", L"JAVA_OPTIONS",
          L"CLASSPATH", L"ZLS_NATIVE", L"ZLS_LINK_PORT", L"ZLS_LINK_PIPE", L"ZELESTA_SITE_HOST", L"ZELESTA_SITE_URL",
          L"ZELESTA_API_URL"}) {
        if (!SetEnvironmentVariableW(name, nullptr) && GetLastError() != ERROR_ENVVAR_NOT_FOUND) {
            ok = false;
        }
    }
    const std::wstring site = std::wstring(L"https://") + kSiteHost + L":" + std::to_wstring(kSitePort);
    return SetEnvironmentVariableW(L"ZELESTA_SITE_URL", site.c_str()) && ok;
}

bool exists(const std::wstring& path) { return GetFileAttributesW(path.c_str()) != INVALID_FILE_ATTRIBUTES; }

struct Handle {
    HANDLE value = nullptr;
    ~Handle() { close(); }
    void close() {
        if (value != nullptr && value != INVALID_HANDLE_VALUE) {
            CloseHandle(value);
        }
        value = nullptr;
    }
};

struct Attempt {
    Failure failure = Failure::Other;
    DWORD error = 0;
    NTSTATUS decryptStatus = 0;
    bool haveExitCode = false;
    DWORD exitCode = 0;
};

bool start(const std::wstring& image, const std::wstring& version, Attempt& attempt) {
    const auto fail = [&attempt](Failure failure, DWORD error) {
        attempt.failure = failure;
        attempt.error = error;
        return false;
    };
    const std::wstring package = image + L"\\app\\launcher.zenc";
    const std::wstring bootClasses = image + L"\\app\\boot";
    std::wstring java = image + XORSTR(87, L"\\runtime\\bin\\javaw.exe");
    if (!exists(java)) {
        java = image + XORSTR(87, L"\\runtime\\bin\\java.exe");
    }
    if (!exists(java) || !exists(bootClasses)) {
        const DWORD error = GetLastError();
        writeDiagnostic("LAUNCH_MISSING_RUNTIME", error, exists(bootClasses) ? java : bootClasses);
        return fail(Failure::MissingFile, error);
    }

    Bytes jar;
    if (!decryptPackage(package, jar, attempt.failure, attempt.decryptStatus, attempt.error) || jar.empty()) {
        writeDiagnostic(attempt.failure == Failure::Integrity ? "LAUNCH_ZENC_AUTH_TAG_MISMATCH"
                                                              : "LAUNCH_ZENC_READ_ERROR",
                        attempt.error, package);
        return false;
    }
    const auto wipe = [&jar] { SecureZeroMemory(jar.data(), jar.size()); };

    SECURITY_ATTRIBUTES inherit = {sizeof(inherit), nullptr, TRUE};
    Handle readEnd;
    Handle writeEnd;
    if (!CreatePipe(&readEnd.value, &writeEnd.value, &inherit, 0) ||
        !SetHandleInformation(writeEnd.value, HANDLE_FLAG_INHERIT, 0)) {
        const DWORD error = GetLastError();
        wipe();
        return fail(Failure::Other, error);
    }

    wchar_t profile[MAX_PATH];
    const DWORD profileLength = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
    if (profileLength == 0 || profileLength >= MAX_PATH) {
        wipe();
        return false;
    }
    const std::wstring logs = std::wstring(profile) + L"\\.zelesta\\logs";
    SHCreateDirectoryExW(nullptr, logs.c_str(), nullptr);
    Handle log;
    log.value = CreateFileW((logs + L"\\launcher.log").c_str(), GENERIC_WRITE, FILE_SHARE_READ | FILE_SHARE_WRITE,
                            &inherit, CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (log.value == INVALID_HANDLE_VALUE) {
        log.value = CreateFileW(L"NUL", GENERIC_WRITE, FILE_SHARE_READ | FILE_SHARE_WRITE, &inherit, OPEN_EXISTING,
                                FILE_ATTRIBUTE_NORMAL, nullptr);
        if (log.value == INVALID_HANDLE_VALUE) {
            wipe();
            return false;
        }
    }
    STARTUPINFOW startup = {};
    startup.cb = sizeof(startup);
    startup.dwFlags = STARTF_USESTDHANDLES;
    startup.hStdInput = readEnd.value;
    startup.hStdOutput = log.value;
    startup.hStdError = log.value;

    // Vendor launcher native bridge, process DACL hardening, and attach-disable JVM flags are not required.
    std::wstring command =
        L"\"" + java + L"\"" +
        L" -Xms32m -Xmx512m -XX:+UseG1GC -XX:MaxHeapFreeRatio=20 -XX:MinHeapFreeRatio=5"
        L" -XX:G1PeriodicGCInterval=15000" +
        L" -Djpackage.app-version=" + version + L" \"-Djpackage.app-path=" + image + L"\\ZelestaLauncher.exe\"" +
        L" -Dfile.encoding=UTF-8 -cp \"" + bootClasses +
        L"\" zelesta.boot.Boot zelesta.launcher.Main";

    PROCESS_INFORMATION process = {};
    if (!CreateProcessW(java.c_str(), command.data(), nullptr, nullptr, TRUE, 0, nullptr, image.c_str(), &startup,
                        &process)) {
        const DWORD error = GetLastError();
        writeDiagnostic("LAUNCH_CREATE_PROCESS_FAIL", error, java);
        wipe();
        return fail(isAccessError(error) ? Failure::MissingFile : Failure::Other, error);
    }
    const Handle processHandle{process.hProcess};
    const Handle threadHandle{process.hThread};

    readEnd.close();
    std::size_t sent = 0;
    while (sent < jar.size()) {
        const auto part = static_cast<DWORD>(std::min<std::size_t>(jar.size() - sent, 0x100000));
        DWORD written = 0;
        if (!WriteFile(writeEnd.value, jar.data() + sent, part, &written, nullptr) || written != part) {
            const DWORD error = GetLastError();
            attempt.haveExitCode = GetExitCodeProcess(process.hProcess, &attempt.exitCode) != FALSE;
            writeEnd.close();
            TerminateProcess(process.hProcess, 1);
            wipe();
            return fail(Failure::Other, error);
        }
        sent += written;
    }
    writeEnd.close();
    wipe();
    return true;
}

}  // namespace

int launchJava(const std::wstring& imageDirectory, const std::wstring& version) {
    Attempt attempt;
    if (start(imageDirectory, version, attempt)) {
        return 0;
    }
    if (attempt.failure == Failure::Integrity) {
        return showError(
            L"Zelesta Launcher integrity verification failed (file may be tampered). Re-download from your Account "
            L"Dashboard.",
            L"Weryfikacja integralności Zelesta Launcher nie powiodła się (możliwa ingerencja w pliki). Pobierz "
            L"launcher ponownie z panelu konta.");
    }
    if (attempt.failure == Failure::MissingFile) {
        return showError(
            L"Zelesta Launcher files are missing or blocked (possibly quarantined by antivirus). Add "
            L"%LOCALAPPDATA%\\Zelesta to exclusions or reinstall.",
            L"Brakuje plików Zelesta Launcher lub zostały zablokowane (np. kwarantanna antywirusa). Dodaj "
            L"%LOCALAPPDATA%\\Zelesta do wyjątków lub zainstaluj ponownie.");
    }
    const std::wstring exitCode = attempt.haveExitCode ? std::to_wstring(attempt.exitCode) : L"unknown";
    wchar_t detail[128];
    swprintf_s(detail, L"decStatus=0x%08lX childExit=%s", static_cast<unsigned long>(attempt.decryptStatus),
               exitCode.c_str());
    writeDiagnostic("LAUNCH_GENERIC_FAIL", attempt.error, detail);
    return showError(L"Zelesta Launcher could not be started. Download it again from your Account Dashboard.",
                     L"Nie udało się uruchomić Zelesta Launcher. Pobierz go ponownie z panelu konta.");
}

}  // namespace zelesta::stub
