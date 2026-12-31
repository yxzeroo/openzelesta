#include "attest_server.h"

#include <windows.h>
#include <aclapi.h>
#include <bcrypt.h>

#include <algorithm>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "attest_key.h"
#include "guard.h"
#include "shared/process_guard.h"
#include "third_party/tweetnacl.h"

namespace zelesta::launcher {

namespace {

constexpr char kAttestContext[] = "ZLS-ATTEST-V2";
constexpr ULONGLONG kChildLifetimeMs = 300000;

struct Child {
    DWORD processId;
    std::uint8_t sessionHash[32];
    ULONGLONG registeredAt;
};

std::mutex g_attestMutex;
std::uint8_t g_secret[32] = {};
std::wstring g_pipeName;
std::vector<Child> g_children;
bool g_ready = false;
volatile LONG g_serverStarted = 0;

std::string toHex(const std::uint8_t* data, std::size_t size) {
    const char digits[] = "0123456789abcdef";
    std::string out;
    for (std::size_t i = 0; i < size; ++i) {
        out.push_back(digits[data[i] >> 4]);
        out.push_back(digits[data[i] & 15]);
    }
    return out;
}

bool hmacSha256(const std::uint8_t secret[32], const std::vector<std::uint8_t>& data, std::uint8_t out[32]) {
    BCRYPT_ALG_HANDLE algorithm = nullptr;
    BCRYPT_HASH_HANDLE hash = nullptr;
    bool ok = false;
    if (BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr, BCRYPT_ALG_HANDLE_HMAC_FLAG) == 0) {
        if (BCryptCreateHash(algorithm, &hash, nullptr, 0, const_cast<PUCHAR>(secret), 32, 0) == 0) {
            if (BCryptHashData(hash, const_cast<PUCHAR>(data.data()), static_cast<ULONG>(data.size()), 0) == 0) {
                ok = BCryptFinishHash(hash, out, 32, 0) == 0;
            }
            BCryptDestroyHash(hash);
        }
        BCryptCloseAlgorithmProvider(algorithm, 0);
    }
    return ok;
}

// "REQ|" or "ACK|", launcher process id, game process id, session hash.
std::vector<std::uint8_t> statement(const char* kind, DWORD launcher, DWORD game, const std::uint8_t sessionHash[32]) {
    std::vector<std::uint8_t> out(kind, kind + 4);
    const auto append = [&out](const void* data, std::size_t size) {
        const auto* bytes = static_cast<const std::uint8_t*>(data);
        out.insert(out.end(), bytes, bytes + size);
    };
    append(&launcher, sizeof(launcher));
    append(&game, sizeof(game));
    append(sessionHash, 32);
    return out;
}

// SYSTEM and the current user only.
bool pipeSecurity(SECURITY_ATTRIBUTES& attributes, SECURITY_DESCRIPTOR& descriptor, PACL& acl) {
    acl = nullptr;
    HANDLE token = nullptr;
    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &token)) {
        return false;
    }
    alignas(8) BYTE userBuffer[256] = {};
    DWORD length = 0;
    SID_IDENTIFIER_AUTHORITY authority = SECURITY_NT_AUTHORITY;
    PSID system = nullptr;
    if (!GetTokenInformation(token, TokenUser, userBuffer, sizeof(userBuffer), &length) || length == 0 ||
        !AllocateAndInitializeSid(&authority, 1, SECURITY_LOCAL_SYSTEM_RID, 0, 0, 0, 0, 0, 0, 0, &system)) {
        CloseHandle(token);
        return false;
    }
    EXPLICIT_ACCESSW access[2] = {};
    access[0].grfAccessPermissions = GENERIC_ALL;
    access[0].grfAccessMode = SET_ACCESS;
    access[0].Trustee.TrusteeForm = TRUSTEE_IS_SID;
    access[0].Trustee.TrusteeType = TRUSTEE_IS_WELL_KNOWN_GROUP;
    access[0].Trustee.ptstrName = static_cast<LPWSTR>(system);
    access[1].grfAccessPermissions = GENERIC_READ | GENERIC_WRITE;
    access[1].grfAccessMode = SET_ACCESS;
    access[1].Trustee.TrusteeForm = TRUSTEE_IS_SID;
    access[1].Trustee.TrusteeType = TRUSTEE_IS_USER;
    access[1].Trustee.ptstrName = static_cast<LPWSTR>(reinterpret_cast<TOKEN_USER*>(userBuffer)->User.Sid);
    const DWORD result = SetEntriesInAclW(2, access, nullptr, &acl);
    FreeSid(system);
    CloseHandle(token);
    if (result != ERROR_SUCCESS || acl == nullptr) {
        return false;
    }
    if (InitializeSecurityDescriptor(&descriptor, SECURITY_DESCRIPTOR_REVISION) &&
        SetSecurityDescriptorDacl(&descriptor, TRUE, acl, FALSE)) {
        attributes = {sizeof(attributes), &descriptor, FALSE};
        return true;
    }
    LocalFree(acl);
    acl = nullptr;
    return false;
}

struct Request {
    std::uint8_t challenge[32];
    std::uint8_t mac[32];
};

struct Answer {
    std::uint8_t proof[32];
    std::uint8_t signature[64];
};

void answerRequest(HANDLE pipe, const Request& request, DWORD game) {
    std::uint8_t secret[32];
    std::uint8_t sessionHash[32];
    bool known = false;
    {
        const std::lock_guard<std::mutex> lock(g_attestMutex);
        memcpy(secret, g_secret, sizeof(secret));
        for (const Child& child : g_children) {
            if (child.processId == game) {
                memcpy(sessionHash, child.sessionHash, sizeof(sessionHash));
                known = true;
                break;
            }
        }
    }
    if (known) {
        const DWORD self = GetCurrentProcessId();
        std::uint8_t expected[32] = {};
        std::uint8_t difference = 0;
        const bool computed = hmacSha256(secret, statement("REQ|", self, game, sessionHash), expected);
        for (int i = 0; i < 32; ++i) {
            difference |= expected[i] ^ request.mac[i];
        }
        SecureZeroMemory(expected, sizeof(expected));
        std::uint8_t key[64];
        if (computed && difference == 0) {
            std::vector<std::uint8_t> confirmation = statement("ACK|", self, game, sessionHash);
            confirmation.insert(confirmation.end(), request.challenge, request.challenge + 32);
            Answer answer = {};
            if (hmacSha256(secret, confirmation, answer.proof) && loadAttestKey(key)) {
                std::vector<std::uint8_t> message(kAttestContext, kAttestContext + sizeof(kAttestContext));
                message.insert(message.end(), confirmation.begin(), confirmation.end());
                std::vector<std::uint8_t> signedMessage(message.size() + 64);
                unsigned long long signedSize = 0;
                crypto_sign(signedMessage.data(), &signedSize, message.data(), message.size(), key);
                SecureZeroMemory(key, sizeof(key));
                if (signedSize >= 64) {
                    memcpy(answer.signature, signedMessage.data(), 64);
                }
                DWORD written = 0;
                WriteFile(pipe, &answer, sizeof(answer), &written, nullptr);
                FlushFileBuffers(pipe);
                SecureZeroMemory(&answer, sizeof(answer));
            }
        }
    }
    SecureZeroMemory(secret, sizeof(secret));
}

DWORD WINAPI attestThread(LPVOID) {
    security::hideThreadFromDebugger(GetCurrentThread());
    std::wstring name;
    {
        const std::lock_guard<std::mutex> lock(g_attestMutex);
        name = g_pipeName;
    }
    for (;;) {
        SECURITY_ATTRIBUTES attributes = {};
        SECURITY_DESCRIPTOR descriptor = {};
        PACL acl = nullptr;
        const bool restricted = pipeSecurity(attributes, descriptor, acl);
        const HANDLE pipe = CreateNamedPipeW(name.c_str(), PIPE_ACCESS_DUPLEX, PIPE_TYPE_BYTE | PIPE_WAIT, 8, 512, 512,
                                             0, restricted ? &attributes : nullptr);
        if (acl != nullptr) {
            LocalFree(acl);
        }
        if (pipe == INVALID_HANDLE_VALUE) {
            Sleep(200);
            continue;
        }
        if (ConnectNamedPipe(pipe, nullptr) || GetLastError() == ERROR_PIPE_CONNECTED) {
            Request request = {};
            DWORD received = 0;
            while (received < sizeof(request)) {
                DWORD read = 0;
                if (!ReadFile(pipe, reinterpret_cast<std::uint8_t*>(&request) + received,
                              static_cast<DWORD>(sizeof(request)) - received, &read, nullptr) ||
                    read == 0) {
                    break;
                }
                received += read;
            }
            ULONG game = 0;
            if (GetNamedPipeClientProcessId(pipe, &game) && received == sizeof(request)) {
                answerRequest(pipe, request, game);
            }
            DisconnectNamedPipe(pipe);
        }
        CloseHandle(pipe);
    }
}

}  // namespace

bool startAttestServer() {
    const std::lock_guard<std::mutex> lock(g_attestMutex);
    if (!g_ready) {
        std::uint8_t suffix[8] = {};
        if (BCryptGenRandom(nullptr, g_secret, sizeof(g_secret), BCRYPT_USE_SYSTEM_PREFERRED_RNG) != 0 ||
            BCryptGenRandom(nullptr, suffix, sizeof(suffix), BCRYPT_USE_SYSTEM_PREFERRED_RNG) != 0) {
            return false;
        }
        const std::string hex = toHex(suffix, sizeof(suffix));
        g_pipeName = L"\\\\.\\pipe\\ZlsAttest_" + std::to_wstring(GetCurrentProcessId()) + L"_" +
                     std::wstring(hex.begin(), hex.end());
        g_ready = true;
    }
    if (InterlockedCompareExchange(&g_serverStarted, 1, 0) == 0) {
        const HANDLE thread = CreateThread(nullptr, 0x400000, attestThread, nullptr, 0, nullptr);
        if (thread == nullptr) {
            InterlockedExchange(&g_serverStarted, 0);
            return false;
        }
        CloseHandle(thread);
    }
    return true;
}

jstring JNICALL registerAttestedChild(JNIEnv* env, jclass, jlong processId, jbyteArray sessionHash) {
    // Vendor parent attestation disabled (implementation kept below).
    (void)env;
    (void)processId;
    (void)sessionHash;
    return nullptr;

    if (env == nullptr || processId <= 0 || sessionHash == nullptr || isViolated() ||
        env->GetArrayLength(sessionHash) != 32 || !startAttestServer()) {
        return nullptr;
    }
    Child child = {};
    child.processId = static_cast<DWORD>(processId);
    env->GetByteArrayRegion(sessionHash, 0, 32, reinterpret_cast<jbyte*>(child.sessionHash));
    child.registeredAt = GetTickCount64();

    std::uint8_t mac[32] = {};
    std::string pipeName;
    {
        const std::lock_guard<std::mutex> lock(g_attestMutex);
        std::erase_if(g_children, [&child](const Child& other) {
            return other.processId == child.processId || child.registeredAt - other.registeredAt > kChildLifetimeMs;
        });
        g_children.push_back(child);
        if (!hmacSha256(g_secret, statement("REQ|", GetCurrentProcessId(), child.processId, child.sessionHash), mac)) {
            return nullptr;
        }
        const int length =
            WideCharToMultiByte(CP_UTF8, 0, g_pipeName.c_str(), -1, nullptr, 0, nullptr, nullptr);
        if (length > 1) {
            pipeName.resize(static_cast<std::size_t>(length - 1));
            WideCharToMultiByte(CP_UTF8, 0, g_pipeName.c_str(), -1, pipeName.data(), length, nullptr, nullptr);
        }
    }
    if (pipeName.empty()) {
        return nullptr;
    }
    const std::string token = pipeName + "|" + toHex(mac, sizeof(mac));
    SecureZeroMemory(mac, sizeof(mac));
    return env->NewStringUTF(token.c_str());
}

}  // namespace zelesta::launcher
