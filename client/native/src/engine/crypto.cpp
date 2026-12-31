#include "crypto.h"

#include <windows.h>
#include <bcrypt.h>

#include <cstring>

namespace zelesta::engine {

namespace {

bool hmac(BCRYPT_ALG_HANDLE algorithm, const std::uint8_t* key, std::size_t keySize, const void* a, std::size_t aSize,
          const void* b, std::size_t bSize, std::uint8_t out[32]) {
    BCRYPT_HASH_HANDLE hash = nullptr;
    if (BCryptCreateHash(algorithm, &hash, nullptr, 0, const_cast<PUCHAR>(key), static_cast<ULONG>(keySize), 0) != 0) {
        return false;
    }
    bool ok = BCryptHashData(hash, static_cast<PUCHAR>(const_cast<void*>(a)), static_cast<ULONG>(aSize), 0) == 0;
    if (ok && b != nullptr) {
        ok = BCryptHashData(hash, static_cast<PUCHAR>(const_cast<void*>(b)), static_cast<ULONG>(bSize), 0) == 0;
    }
    ok = ok && BCryptFinishHash(hash, out, 32, 0) == 0;
    BCryptDestroyHash(hash);
    return ok;
}

// Opened once and kept for the life of the process.
BCRYPT_ALG_HANDLE aesGcm() {
    static const BCRYPT_ALG_HANDLE algorithm = []() -> BCRYPT_ALG_HANDLE {
        BCRYPT_ALG_HANDLE handle = nullptr;
        if (BCryptOpenAlgorithmProvider(&handle, BCRYPT_AES_ALGORITHM, nullptr, 0) != 0) {
            return nullptr;
        }
        if (BCryptSetProperty(handle, BCRYPT_CHAINING_MODE,
                              reinterpret_cast<PUCHAR>(const_cast<wchar_t*>(BCRYPT_CHAIN_MODE_GCM)),
                              sizeof(BCRYPT_CHAIN_MODE_GCM), 0) != 0) {
            BCryptCloseAlgorithmProvider(handle, 0);
            return nullptr;
        }
        return handle;
    }();
    return algorithm;
}

}  // namespace

bool hkdfSha256(const std::uint8_t key[32], const std::uint8_t* salt, std::size_t saltSize, const char* info,
                std::uint8_t out[32]) {
    BCRYPT_ALG_HANDLE algorithm = nullptr;
    if (BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr, BCRYPT_ALG_HANDLE_HMAC_FLAG) != 0) {
        return false;
    }
    std::uint8_t pseudoRandomKey[32] = {};
    const std::uint8_t blockIndex = 1;
    const bool ok = hmac(algorithm, salt, saltSize, key, 32, nullptr, 0, pseudoRandomKey) &&
                    hmac(algorithm, pseudoRandomKey, sizeof(pseudoRandomKey), info, strlen(info), &blockIndex, 1, out);
    SecureZeroMemory(pseudoRandomKey, sizeof(pseudoRandomKey));
    BCryptCloseAlgorithmProvider(algorithm, 0);
    return ok;
}

bool aesGcmDecrypt(const std::uint8_t key[32], const std::uint8_t* nonce, const std::uint8_t* ciphertext,
                   std::size_t size, const std::uint8_t* tag, const std::uint8_t* aad, std::size_t aadSize,
                   std::uint8_t* out) {
    const BCRYPT_ALG_HANDLE algorithm = aesGcm();
    if (algorithm == nullptr) {
        return false;
    }
    BCRYPT_KEY_HANDLE handle = nullptr;
    if (BCryptGenerateSymmetricKey(algorithm, &handle, nullptr, 0, const_cast<PUCHAR>(key), 32, 0) != 0) {
        return false;
    }
    BCRYPT_AUTHENTICATED_CIPHER_MODE_INFO info;
    BCRYPT_INIT_AUTH_MODE_INFO(info);
    info.pbNonce = const_cast<PUCHAR>(nonce);
    info.cbNonce = 12;
    info.pbTag = const_cast<PUCHAR>(tag);
    info.cbTag = 16;
    if (aadSize != 0) {
        info.pbAuthData = const_cast<PUCHAR>(aad);
        info.cbAuthData = static_cast<ULONG>(aadSize);
    }
    ULONG written = 0;
    const NTSTATUS status = BCryptDecrypt(handle, const_cast<PUCHAR>(ciphertext), static_cast<ULONG>(size), &info,
                                          nullptr, 0, out, static_cast<ULONG>(size), &written, 0);
    BCryptDestroyKey(handle);
    return status == 0 && written == size;
}

}  // namespace zelesta::engine
