#include "sha256.h"

#include <windows.h>
#include <bcrypt.h>

namespace zelesta {

bool sha256(const void* data, unsigned long size, std::uint8_t out[32]) {
    BCRYPT_ALG_HANDLE algorithm = nullptr;
    BCRYPT_HASH_HANDLE hash = nullptr;
    bool ok = false;
    if (BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr, 0) == 0) {
        if (BCryptCreateHash(algorithm, &hash, nullptr, 0, nullptr, 0, 0) == 0) {
            if (BCryptHashData(hash, static_cast<PUCHAR>(const_cast<void*>(data)), size, 0) == 0) {
                ok = BCryptFinishHash(hash, out, 32, 0) == 0;
            }
            BCryptDestroyHash(hash);
        }
        BCryptCloseAlgorithmProvider(algorithm, 0);
    }
    return ok;
}

}  // namespace zelesta
