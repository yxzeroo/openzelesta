#include "diagnostics.h"

#include <shlobj.h>
#include <winhttp.h>

#include <cstdio>
#include <string_view>

#include "site.h"

namespace zelesta::stub {

namespace {

std::string jsonString(std::string_view text) {
    const char digits[] = "0123456789abcdef";
    std::string out = "\"";
    for (const unsigned char c : text) {
        if (c == '"' || c == '\\') {
            out.push_back('\\');
            out.push_back(static_cast<char>(c));
        } else if (c >= 0x20) {
            out.push_back(static_cast<char>(c));
        } else {
            out.append("\\u00");
            out.push_back(digits[c >> 4]);
            out.push_back(digits[c & 15]);
        }
    }
    out.push_back('"');
    return out;
}

}  // namespace

void writeDiagnostic(const std::string& code, DWORD error, const std::wstring& detail) {
    wchar_t profile[MAX_PATH];
    const DWORD length = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
    if (length == 0 || length >= MAX_PATH) {
        return;
    }
    const std::wstring directory = std::wstring(profile) + L"\\.zelesta\\logs";
    SHCreateDirectoryExW(nullptr, directory.c_str(), nullptr);
    const std::wstring path = directory + L"\\stub-diag.log";

    WIN32_FILE_ATTRIBUTE_DATA attributes = {};
    if (GetFileAttributesExW(path.c_str(), GetFileExInfoStandard, &attributes) && attributes.nFileSizeLow > 0x80000) {
        DeleteFileW(path.c_str());
    }
    const HANDLE file = CreateFileW(path.c_str(), FILE_APPEND_DATA, FILE_SHARE_READ | FILE_SHARE_WRITE, nullptr,
                                    OPEN_ALWAYS, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        return;
    }
    SYSTEMTIME now = {};
    GetSystemTime(&now);
    std::string utf8;
    const int size = WideCharToMultiByte(CP_UTF8, 0, detail.c_str(), -1, nullptr, 0, nullptr, nullptr);
    if (size > 1) {
        utf8.resize(static_cast<std::size_t>(size - 1));
        WideCharToMultiByte(CP_UTF8, 0, detail.c_str(), -1, utf8.data(), size, nullptr, nullptr);
    }
    char line[1024];
    const int written =
        snprintf(line, sizeof(line), "[%04u-%02u-%02uT%02u:%02u:%02uZ] %s winErr=%lu detail=%s\r\n", now.wYear,
                 now.wMonth, now.wDay, now.wHour, now.wMinute, now.wSecond, code.c_str(), error, utf8.c_str());
    if (written > 0) {
        DWORD done = 0;
        WriteFile(file, line, static_cast<DWORD>(written), &done, nullptr);
    }
    CloseHandle(file);
}

void reportSecurityEvent(const std::string& category, const std::string& details,
                         const std::string& buildSignatureId) {
    // Vendor security alert telemetry disabled (implementation kept below).
    (void)category;
    (void)details;
    (void)buildSignatureId;
    return;

    const HINTERNET session = WinHttpOpen(L"ZelestaLauncherSecurity/1.0", WINHTTP_ACCESS_TYPE_DEFAULT_PROXY,
                                          WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (session == nullptr) {
        return;
    }
    WinHttpSetTimeouts(session, 1500, 1500, 2000, 2000);
    const HINTERNET connection = WinHttpConnect(session, kSiteHost, kSitePort, 0);
    if (connection == nullptr) {
        WinHttpCloseHandle(session);
        return;
    }
    const HINTERNET request =
        WinHttpOpenRequest(connection, L"POST", L"/api/v1/launcher/security/alert", nullptr, WINHTTP_NO_REFERER,
                           WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE);
    if (request != nullptr) {
        std::string body = "{\"category\":" + jsonString(category) + ",\"details\":" + jsonString(details);
        if (!buildSignatureId.empty()) {
            body += ",\"buildSignatureId\":" + jsonString(buildSignatureId);
        }
        body += "}";
        const std::wstring headers = L"Content-Type: application/json\r\nConnection: close\r\n";
        WinHttpSendRequest(request, headers.c_str(), static_cast<DWORD>(headers.size()), body.data(),
                           static_cast<DWORD>(body.size()), static_cast<DWORD>(body.size()), 0);
        WinHttpReceiveResponse(request, nullptr);
        SecureZeroMemory(body.data(), body.size());
        WinHttpCloseHandle(request);
    }
    WinHttpCloseHandle(connection);
    WinHttpCloseHandle(session);
}

int showError(const wchar_t* english, const wchar_t* polish) {
    const bool isPolish = PRIMARYLANGID(GetUserDefaultUILanguage()) == LANG_POLISH;
    MessageBoxW(nullptr, isPolish ? polish : english, L"Zelesta Launcher", MB_ICONERROR);
    return 1;
}

bool isAccessError(DWORD error) {
    switch (error) {
        case ERROR_FILE_NOT_FOUND:
        case ERROR_PATH_NOT_FOUND:
        case ERROR_ACCESS_DENIED:
        case ERROR_SHARING_VIOLATION:
        case ERROR_LOCK_VIOLATION:
        case ERROR_VIRUS_INFECTED:
        case ERROR_VIRUS_DELETED:
        case ERROR_FILE_CORRUPT:
            return true;
        default:
            return false;
    }
}

}  // namespace zelesta::stub
