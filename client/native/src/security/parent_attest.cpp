#include "parent_attest.h"

#include <windows.h>
#include <bcrypt.h>
#include <tlhelp32.h>

#include <cstring>
#include <string>
#include <vector>

#include "shared/xorstr.h"
#include "third_party/tweetnacl.h"
#include "integrity_state.h"
#include "jvm_verify.h"

namespace zelesta::security {

namespace {

// The public key is stored in two halves that are xored together.
constexpr std::uint8_t kAttestKeyA[32] = {
    0x44, 0xBA, 0x44, 0x34, 0x09, 0xA3, 0x50, 0xB7, 0x30, 0x74, 0x41, 0x36, 0xF0, 0x47, 0xC7, 0xC0,
    0x49, 0x75, 0x8E, 0xB2, 0x76, 0xEA, 0x59, 0x1D, 0xDA, 0xDE, 0x52, 0xB7, 0x4D, 0x89, 0x09, 0x3D,
};
constexpr std::uint8_t kAttestKeyB[32] = {
    0x49, 0x01, 0x01, 0x1E, 0xB1, 0x17, 0x97, 0xA1, 0x92, 0x9A, 0xA8, 0x30, 0x4B, 0xB5, 0x54, 0x2D,
    0x77, 0x4F, 0xD7, 0x34, 0x3E, 0x6B, 0xE8, 0x59, 0x43, 0xCF, 0x01, 0x37, 0x87, 0xD1, 0x6B, 0x8A,
};

constexpr char kAttestContext[] = "ZLS-ATTEST-V2";

DWORD findParentProcess(DWORD self) {
    DWORD parent = 0;
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snapshot != INVALID_HANDLE_VALUE) {
        PROCESSENTRY32W entry = {};
        entry.dwSize = sizeof(entry);
        if (Process32FirstW(snapshot, &entry)) {
            do {
                if (entry.th32ProcessID == self) {
                    parent = entry.th32ParentProcessID;
                    break;
                }
            } while (Process32NextW(snapshot, &entry));
        }
        CloseHandle(snapshot);
    }
    return parent;
}

// The launcher executable carries its payload behind a 48 byte footer that ends with "ZELPAK01", optionally followed by
// a signature block "<signature> <u32 length> ZELSIG01".
bool hasLauncherPackage(const wchar_t* path) {
    const HANDLE file =
        CreateFileW(path, GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        return false;
    }
    bool ok = false;
    LARGE_INTEGER size = {};
    if (GetFileSizeEx(file, &size) && size.QuadPart > 0) {
        LONGLONG end = size.QuadPart;
#pragma pack(push, 1)
        struct {
            DWORD length;
            char magic[8];
        } signature = {};
#pragma pack(pop)
        LARGE_INTEGER position;
        DWORD read = 0;
        if (end >= static_cast<LONGLONG>(sizeof(signature))) {
            position.QuadPart = end - static_cast<LONGLONG>(sizeof(signature));
            if (SetFilePointerEx(file, position, nullptr, FILE_BEGIN) &&
                ReadFile(file, &signature, sizeof(signature), &read, nullptr) && read == sizeof(signature) &&
                memcmp(signature.magic, "ZELSIG01", 8) == 0) {
                if (signature.length == 0 || signature.length > 0x2000 ||
                    end < static_cast<LONGLONG>(signature.length) + 12) {
                    CloseHandle(file);
                    return false;
                }
                end -= 12 + static_cast<LONGLONG>(signature.length);
            }
        }
        if (end > 48) {
            char footer[48] = {};
            read = 0;
            position.QuadPart = end - 48;
            if (SetFilePointerEx(file, position, nullptr, FILE_BEGIN) &&
                ReadFile(file, footer, sizeof(footer), &read, nullptr) && read == sizeof(footer)) {
                ok = memcmp(footer + 40, "ZELPAK01", 8) == 0;
            }
        }
    }
    CloseHandle(file);
    return ok;
}

int hexDigit(char c) {
    if (c >= '0' && c <= '9') {
        return c - '0';
    }
    if (c >= 'a' && c <= 'f') {
        return c - 'a' + 10;
    }
    if (c >= 'A' && c <= 'F') {
        return c - 'A' + 10;
    }
    return -1;
}

bool fail(const char* reason) {
    poison(reason);
    return false;
}

template <typename T>
void append(std::vector<std::uint8_t>& out, const T* data, std::size_t size) {
    const auto* bytes = reinterpret_cast<const std::uint8_t*>(data);
    out.insert(out.end(), bytes, bytes + size);
}

}  // namespace

bool attestParent(const char* token, const std::uint8_t* sessionHash) {
    const DWORD self = GetCurrentProcessId();
    const DWORD parent = findParentProcess(self);
    if (parent == 0) {
        return fail("PARENT_PID_MISSING");
    }
    const HANDLE process = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, FALSE, parent);
    if (process == nullptr) {
        return fail("PARENT_OPEN_FAILED");
    }

    // A process id can be reused: the real parent must have been started before this process.
    FILETIME parentCreated = {}, created = {}, exit = {}, kernel = {}, user = {};
    bool older = false;
    if (GetProcessTimes(process, &parentCreated, &exit, &kernel, &user) &&
        GetProcessTimes(GetCurrentProcess(), &created, &exit, &kernel, &user) &&
        CompareFileTime(&parentCreated, &created) < 0) {
        older = true;
    }
    wchar_t image[MAX_PATH] = {};
    DWORD imageLength = MAX_PATH;
    const bool haveImage = QueryFullProcessImageNameW(process, 0, image, &imageLength) && imageLength != 0;
    CloseHandle(process);
    if (!older || !haveImage) {
        return fail("PARENT_TIME_OR_PATH");
    }

    const std::wstring path = image;
    const std::size_t separator = path.find_last_of(L"\\/");
    const std::wstring name = separator == std::wstring::npos ? path : path.substr(separator + 1);
    const bool isJava = _wcsicmp(name.c_str(), L"javaw.exe") == 0 || _wcsicmp(name.c_str(), L"java.exe") == 0;
    if (_wcsicmp(name.c_str(), XORSTR(95, L"ZelestaLauncher.exe").c_str()) != 0) {
        if (!isJava || verifyAuthenticode(image) != 0) {
            return fail("PARENT_IMAGE_OR_MODULE_INVALID");
        }
    } else if (!hasLauncherPackage(image)) {
        return fail("PARENT_IMAGE_OR_MODULE_INVALID");
    }

    if (sessionHash == nullptr) {
        return fail("PARENT_LINK_HASH_MISSING");
    }
    if (token == nullptr || *token == '\0') {
        return fail("PARENT_ATTEST_TOKEN_MISSING");
    }
    const std::string text = token;
    const std::size_t bar = text.find('|');
    if (bar == std::string::npos || text.size() - bar - 1 != 64) {
        return fail("PARENT_ATTEST_FORMAT");
    }
    const std::string pipeName = text.substr(0, bar);
    const std::string macHex = text.substr(bar + 1);

    const std::string expectedPrefix = "\\\\.\\pipe\\ZlsAttest_" + std::to_string(parent) + "_";
    if (pipeName.find(expectedPrefix) != 0) {
        return fail("PARENT_PIPE_PID_MISMATCH");
    }

    struct {
        std::uint8_t challenge[32];
        std::uint8_t mac[32];
    } request = {};
    if (BCryptGenRandom(nullptr, request.challenge, sizeof(request.challenge), BCRYPT_USE_SYSTEM_PREFERRED_RNG) != 0) {
        return fail("PARENT_RNG_FAIL");
    }
    for (std::size_t i = 0; i < sizeof(request.mac); ++i) {
        const int high = hexDigit(macHex[2 * i]);
        const int low = hexDigit(macHex[2 * i + 1]);
        if (high < 0 || low < 0) {
            return fail("PARENT_MAC_HEX");
        }
        request.mac[i] = static_cast<std::uint8_t>(high << 4 | low);
    }

    const int wideLength = MultiByteToWideChar(CP_UTF8, 0, pipeName.c_str(), -1, nullptr, 0);
    if (wideLength <= 1) {
        return fail("PARENT_PIPE_CONV");
    }
    std::wstring pipePath(static_cast<std::size_t>(wideLength - 1), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, pipeName.c_str(), -1, pipePath.data(), wideLength);

    const auto open = [&pipePath] {
        return CreateFileW(pipePath.c_str(), GENERIC_READ | GENERIC_WRITE, 0, nullptr, OPEN_EXISTING, 0, nullptr);
    };
    HANDLE pipe = open();
    if (pipe == INVALID_HANDLE_VALUE) {
        if (!WaitNamedPipeW(pipePath.c_str(), 2000)) {
            return fail("PARENT_PIPE_CONNECT_FAIL");
        }
        pipe = open();
        if (pipe == INVALID_HANDLE_VALUE) {
            pipe = open();
            if (pipe == INVALID_HANDLE_VALUE) {
                return fail("PARENT_PIPE_OPEN_FAIL");
            }
        }
    }

    ULONG server = 0;
    if (!GetNamedPipeServerProcessId(pipe, &server) || server != parent) {
        CloseHandle(pipe);
        return fail("PARENT_PIPE_SERVER_PID_MISMATCH");
    }

    struct {
        std::uint8_t proof[32];
        std::uint8_t signature[64];
    } answer = {};
    DWORD written = 0;
    if (!WriteFile(pipe, &request, sizeof(request), &written, nullptr) || written != sizeof(request)) {
        CloseHandle(pipe);
        return fail("PARENT_PIPE_CHALLENGE_FAIL");
    }
    DWORD received = 0;
    while (received < sizeof(answer)) {
        DWORD read = 0;
        if (!ReadFile(pipe, reinterpret_cast<std::uint8_t*>(&answer) + received, sizeof(answer) - received, &read,
                      nullptr) ||
            read == 0) {
            break;
        }
        received += read;
    }
    CloseHandle(pipe);
    if (received != sizeof(answer)) {
        return fail("PARENT_PIPE_CHALLENGE_FAIL");
    }
    std::uint8_t any = 0;
    for (const std::uint8_t b : answer.proof) {
        any |= b;
    }
    if (any == 0) {
        return fail("PARENT_ACK_EMPTY");
    }

    std::vector<std::uint8_t> signedMessage;
    signedMessage.reserve(154);
    append(signedMessage, answer.signature, sizeof(answer.signature));
    append(signedMessage, kAttestContext, sizeof(kAttestContext));
    append(signedMessage, "ACK|", 4);
    append(signedMessage, &parent, sizeof(parent));
    append(signedMessage, &self, sizeof(self));
    append(signedMessage, sessionHash, 32);
    append(signedMessage, request.challenge, sizeof(request.challenge));

    std::uint8_t key[32];
    for (std::size_t i = 0; i < sizeof(key); ++i) {
        key[i] = kAttestKeyA[i] ^ kAttestKeyB[i];
    }
    std::vector<std::uint8_t> opened(signedMessage.size());
    unsigned long long openedLength = 0;
    const int result =
        crypto_sign_open(opened.data(), &openedLength, signedMessage.data(), signedMessage.size(), key);
    memset(key, 0, sizeof(key));
    memset(&answer, 0, sizeof(answer));
    if (result != 0 || openedLength != signedMessage.size() - 64) {
        return fail("PARENT_ATTEST_SIG_INVALID");
    }
    return true;
}

}  // namespace zelesta::security
