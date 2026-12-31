#include "telemetry.h"

#include <windows.h>
#include <winhttp.h>

#include <cstring>
#include <cwchar>
#include <new>
#include <string_view>

#include "process_guard.h"
#include "xorstr.h"

namespace zelesta::security {

namespace {

volatile LONG g_activeReports = 0;

struct Alert {
    std::wstring userAgent;
    std::string category;
    std::string details;
};

std::string jsonString(std::string_view text) {
    const char digits[] = "0123456789abcdef";
    std::string out;
    out.reserve(text.size() + 2);
    out.push_back('"');
    for (const unsigned char c : text) {
        if (c == '"' || c == '\\') {
            out.push_back('\\');
            out.push_back(static_cast<char>(c));
        } else if (c >= 0x20) {
            out.push_back(static_cast<char>(c));
        } else {
            out.append("\\u00", 4);
            out.push_back(digits[c >> 4]);
            out.push_back(digits[c & 15]);
        }
    }
    out.push_back('"');
    return out;
}

std::wstring resolveSiteHost(INTERNET_PORT& port, bool& secure) {
    wchar_t buffer[256];
    port = INTERNET_DEFAULT_HTTPS_PORT;
    secure = true;

    DWORD length = GetEnvironmentVariableW(XORSTR(91, L"ZELESTA_SITE_HOST").c_str(), buffer, 256);
    if (length > 0 && length < 256) {
        return std::wstring(buffer, length);
    }

    length = GetEnvironmentVariableW(XORSTR(91, L"ZELESTA_SITE_URL").c_str(), buffer, 256);
    if (length == 0 || length >= 256) {
        return XORSTR(90, L"zelesta-site.vercel.app");
    }

    std::wstring host(buffer, length);
    const std::size_t plainHttp = host.find(L"http://");
    const std::size_t scheme = host.find(L"://");
    if (scheme != std::wstring::npos) {
        host = host.substr(scheme + 3);
    }
    const std::size_t slash = host.find(L'/');
    if (slash != std::wstring::npos) {
        host = host.substr(0, slash);
    }
    const std::size_t colon = host.find(L':');
    if (colon != std::wstring::npos) {
        port = static_cast<INTERNET_PORT>(_wtoi(host.substr(colon + 1).c_str()));
        host = host.substr(0, colon);
    }
    if (plainHttp == 0 && host == L"127.0.0.1") {
        secure = false;
        if (colon == std::wstring::npos) {
            port = INTERNET_DEFAULT_HTTP_PORT;
        }
    }
    if (!host.empty()) {
        return host;
    }
    return XORSTR(90, L"zelesta-site.vercel.app");
}

}  // namespace

void sendAlert(const wchar_t* userAgent, const std::string& category, const std::string& details) {
    // Vendor telemetry disabled (implementation kept below).
    (void)userAgent;
    (void)category;
    (void)details;
    return;

    INTERNET_PORT port = 0;
    bool secure = false;
    const std::wstring host = resolveSiteHost(port, secure);

    const HINTERNET session =
        WinHttpOpen(userAgent != nullptr ? userAgent : XORSTR(93, L"ZelestaSecurity/1.0").c_str(),
                    secure ? WINHTTP_ACCESS_TYPE_DEFAULT_PROXY : WINHTTP_ACCESS_TYPE_NO_PROXY,
                    WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (session == nullptr) {
        return;
    }
    WinHttpSetTimeouts(session, 1200, 1200, 1500, 1500);

    const HINTERNET connection = WinHttpConnect(session, host.c_str(), port, 0);
    if (connection == nullptr) {
        WinHttpCloseHandle(session);
        return;
    }

    const HINTERNET request =
        WinHttpOpenRequest(connection, L"POST", XORSTR(92, L"/api/v1/launcher/security/alert").c_str(), nullptr,
                           WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, secure ? WINHTTP_FLAG_SECURE : 0);
    if (request == nullptr) {
        WinHttpCloseHandle(connection);
        WinHttpCloseHandle(session);
        return;
    }

    std::string body = "{\"category\":" + jsonString(category) + ",\"details\":" + jsonString(details) + "}";
    const std::wstring headers = L"Content-Type: application/json\r\nConnection: close\r\n";
    WinHttpSendRequest(request, headers.c_str(), static_cast<DWORD>(headers.size()), body.data(),
                       static_cast<DWORD>(body.size()), static_cast<DWORD>(body.size()), 0);
    WinHttpReceiveResponse(request, nullptr);
    if (!body.empty()) {
        memset(body.data(), 0, body.size());
    }
    WinHttpCloseHandle(request);
    WinHttpCloseHandle(connection);
    WinHttpCloseHandle(session);
}

namespace {

DWORD WINAPI alertThread(LPVOID parameter) {
    hideThreadFromDebugger(GetCurrentThread());
    auto* alert = static_cast<Alert*>(parameter);
    sendAlert(alert->userAgent.c_str(), alert->category, alert->details);
    delete alert;
    InterlockedDecrement(&g_activeReports);
    return 0;
}

}  // namespace

void reportAsync(const wchar_t* userAgent, const std::string& category, const std::string& details) {
    // Vendor telemetry disabled (implementation kept below).
    (void)userAgent;
    (void)category;
    (void)details;
    return;

    if (InterlockedIncrement(&g_activeReports) > 4) {
        InterlockedDecrement(&g_activeReports);
        return;
    }

    auto* alert = new (std::nothrow) Alert{
        userAgent != nullptr ? std::wstring(userAgent) : XORSTR(93, L"ZelestaSecurity/1.0"), category, details};
    const HANDLE thread = CreateThread(nullptr, 0, alertThread, alert, 0, nullptr);
    if (thread == nullptr) {
        delete alert;
        InterlockedDecrement(&g_activeReports);
        return;
    }
    CloseHandle(thread);
}

}  // namespace zelesta::security
