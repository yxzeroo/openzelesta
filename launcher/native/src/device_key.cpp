#include "device_key.h"

#include <windows.h>
#include <ncrypt.h>
#include <wincrypt.h>

#include <cstdint>
#include <cstring>
#include <string>
#include <vector>

#include "guard.h"
#include "shared/sha256.h"
#include "shared/xorstr.h"

namespace zelesta::launcher {

namespace {

const wchar_t* const kProviders[] = {MS_PLATFORM_CRYPTO_PROVIDER, MS_KEY_STORAGE_PROVIDER};

volatile LONG g_providerKind = -1;  // -1 unknown, 0 software, 1 TPM

bool openDeviceKey(NCRYPT_PROV_HANDLE& provider, NCRYPT_KEY_HANDLE& key, bool create) {
    provider = 0;
    key = 0;
    for (int i = 0; i < 2; ++i) {
        if (NCryptOpenStorageProvider(&provider, kProviders[i], 0) < 0) {
            continue;
        }
        if (NCryptOpenKey(provider, &key, XORSTR(90, L"ZelestaDeviceKeyV1").c_str(), 0, NCRYPT_SILENT_FLAG) >= 0) {
            InterlockedExchange(&g_providerKind, i == 0 ? 1 : 0);
            return true;
        }
        NCryptFreeObject(provider);
        provider = 0;
    }
    if (!create) {
        return false;
    }
    for (int i = 0; i < 2; ++i) {
        if (NCryptOpenStorageProvider(&provider, kProviders[i], 0) < 0) {
            continue;
        }
        if (NCryptCreatePersistedKey(provider, &key, NCRYPT_ECDSA_P256_ALGORITHM,
                                     XORSTR(90, L"ZelestaDeviceKeyV1").c_str(), 0, NCRYPT_SILENT_FLAG) >= 0) {
            DWORD exportPolicy = 0;
            NCryptSetProperty(key, NCRYPT_EXPORT_POLICY_PROPERTY, reinterpret_cast<PBYTE>(&exportPolicy),
                              sizeof(exportPolicy), NCRYPT_PERSIST_FLAG | NCRYPT_SILENT_FLAG);
            if (NCryptFinalizeKey(key, NCRYPT_SILENT_FLAG) >= 0) {
                InterlockedExchange(&g_providerKind, i == 0 ? 1 : 0);
                return true;
            }
            NCryptFreeObject(key);
            key = 0;
        }
        NCryptFreeObject(provider);
        provider = 0;
    }
    return false;
}

std::string base64(const std::vector<std::uint8_t>& data) {
    constexpr DWORD format = CRYPT_STRING_BASE64 | CRYPT_STRING_NOCRLF;
    DWORD length = 0;
    if (!CryptBinaryToStringA(data.data(), static_cast<DWORD>(data.size()), format, nullptr, &length) || length == 0) {
        return {};
    }
    std::string out(length, '\0');
    if (!CryptBinaryToStringA(data.data(), static_cast<DWORD>(data.size()), format, out.data(), &length)) {
        return {};
    }
    while (!out.empty() && out.back() == '\0') {
        out.pop_back();
    }
    return out;
}

}  // namespace

jstring JNICALL getOrCreateDeviceKeyPublic(JNIEnv* env, jclass) {
    // Vendor device key / HWID disabled (implementation kept below).
    (void)env;
    return nullptr;

    NCRYPT_PROV_HANDLE provider;
    NCRYPT_KEY_HANDLE key;
    if (env == nullptr || isViolated() || !openDeviceKey(provider, key, true)) {
        return nullptr;
    }
    jstring result = nullptr;
    DWORD size = 0;
    constexpr DWORD kBlobSize = sizeof(BCRYPT_ECCKEY_BLOB) + 64;
    if (NCryptExportKey(key, 0, BCRYPT_ECCPUBLIC_BLOB, nullptr, nullptr, 0, &size, NCRYPT_SILENT_FLAG) >= 0 &&
        size >= kBlobSize) {
        std::vector<std::uint8_t> blob(size);
        const auto* header = reinterpret_cast<const BCRYPT_ECCKEY_BLOB*>(blob.data());
        if (NCryptExportKey(key, 0, BCRYPT_ECCPUBLIC_BLOB, nullptr, blob.data(), size, &size, NCRYPT_SILENT_FLAG) >= 0 &&
            header->dwMagic == BCRYPT_ECDSA_PUBLIC_P256_MAGIC && header->cbKey == 32 && size >= kBlobSize) {
            // SEQUENCE { SEQUENCE { id-ecPublicKey, prime256v1 }, BIT STRING { 04 || x || y } }
            std::vector<std::uint8_t> der = {0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2A, 0x86, 0x48,
                                             0xCE, 0x3D, 0x02, 0x01, 0x06, 0x08, 0x2A, 0x86, 0x48,
                                             0xCE, 0x3D, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00, 0x04};
            der.insert(der.end(), blob.begin() + sizeof(BCRYPT_ECCKEY_BLOB), blob.begin() + kBlobSize);
            const std::string text = base64(der);
            if (!text.empty()) {
                result = env->NewStringUTF(text.c_str());
            }
        }
    }
    NCryptFreeObject(key);
    NCryptFreeObject(provider);
    return result;
}

jstring JNICALL getDeviceKeyProvider(JNIEnv* env, jclass) {
    if (env == nullptr) {
        return nullptr;
    }
    const LONG kind = InterlockedCompareExchange(&g_providerKind, 0, 0);
    return env->NewStringUTF(kind < 0 ? "unknown" : kind != 0 ? "tpm" : "software");
}

jbyteArray JNICALL signDeviceChallenge(JNIEnv* env, jclass, jbyteArray challenge) {
    // Vendor device challenge signing disabled (implementation kept below).
    (void)env;
    (void)challenge;
    return nullptr;

    if (env == nullptr || challenge == nullptr || isViolated()) {
        return nullptr;
    }
    const jsize size = env->GetArrayLength(challenge);
    if (size < 1 || size > 4096) {
        return nullptr;
    }
    std::vector<std::uint8_t> data(static_cast<std::size_t>(size));
    env->GetByteArrayRegion(challenge, 0, size, reinterpret_cast<jbyte*>(data.data()));
    std::uint8_t digest[32] = {};
    NCRYPT_PROV_HANDLE provider;
    NCRYPT_KEY_HANDLE key;
    if (!sha256(data.data(), static_cast<unsigned long>(data.size()), digest) || !openDeviceKey(provider, key, true)) {
        return nullptr;
    }
    jbyteArray result = nullptr;
    DWORD length = 0;
    if (NCryptSignHash(key, nullptr, digest, sizeof(digest), nullptr, 0, &length, NCRYPT_SILENT_FLAG) >= 0 &&
        length != 0) {
        std::vector<std::uint8_t> signature(length);
        if (NCryptSignHash(key, nullptr, digest, sizeof(digest), signature.data(), length, &length,
                           NCRYPT_SILENT_FLAG) >= 0) {
            result = env->NewByteArray(static_cast<jsize>(length));
            if (result != nullptr) {
                env->SetByteArrayRegion(result, 0, static_cast<jsize>(length),
                                        reinterpret_cast<const jbyte*>(signature.data()));
            }
        }
    }
    NCryptFreeObject(key);
    NCryptFreeObject(provider);
    return result;
}

}  // namespace zelesta::launcher
