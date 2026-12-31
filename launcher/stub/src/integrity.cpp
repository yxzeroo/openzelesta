#include "integrity.h"

#include <bcrypt.h>
#include <dpapi.h>
#include <ncrypt.h>
#include <wincrypt.h>

#include <algorithm>
#include <cstdint>
#include <cstring>
#include <utility>
#include <vector>

#include "diagnostics.h"
#include "files.h"

namespace zelesta::stub {

namespace {

using Bytes = std::vector<std::uint8_t>;

constexpr char kMagic[] = "ZLSI03";
constexpr std::size_t kMagicSize = 6;
constexpr wchar_t kSealKeyName[] = L"ZelestaIntegritySealV2";

// Fixed secret of the seal, stored in two halves. It only keeps others from writing a seal by accident: the real
// protection is DPAPI and the TPM key.
constexpr std::uint64_t kSecretA[4] = {0xEB7B7B90B6A39190, 0x044EF46F64E0D0D4, 0xA8DB854A42382C63, 0xE9621977D7659F98};
constexpr std::uint64_t kSecretB[4] = {0xA04C4B98AF77B49B, 0xE1520957BA720EB6, 0xF100899323D55821, 0x6C89530064E33703};

void sealSecret(std::uint8_t out[32]) {
    for (int i = 0; i < 32; ++i) {
        out[i] = static_cast<std::uint8_t>((kSecretA[i / 8] ^ kSecretB[i / 8]) >> (56 - 8 * (i % 8)));
    }
}

template <typename Container>
void append(Bytes& out, const Container& data) {
    const auto* bytes = reinterpret_cast<const std::uint8_t*>(data.data());
    out.insert(out.end(), bytes, bytes + data.size());
}

void append(Bytes& out, const void* data, std::size_t size) {
    const auto* bytes = static_cast<const std::uint8_t*>(data);
    out.insert(out.end(), bytes, bytes + size);
}

bool digest(const Bytes& data, const std::uint8_t* hmacKey, std::uint8_t out[32]) {
    BCRYPT_ALG_HANDLE algorithm = nullptr;
    BCRYPT_HASH_HANDLE hash = nullptr;
    bool ok = false;
    if (BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr,
                                    hmacKey != nullptr ? BCRYPT_ALG_HANDLE_HMAC_FLAG : 0) == 0) {
        if (BCryptCreateHash(algorithm, &hash, nullptr, 0, const_cast<PUCHAR>(hmacKey), hmacKey != nullptr ? 32 : 0,
                             0) == 0) {
            ok = BCryptHashData(hash, const_cast<PUCHAR>(data.data()), static_cast<ULONG>(data.size()), 0) == 0 &&
                 BCryptFinishHash(hash, out, 32, 0) == 0;
            BCryptDestroyHash(hash);
        }
        BCryptCloseAlgorithmProvider(algorithm, 0);
    }
    return ok;
}

// Ties the encrypted manifest to its directory.
bool dpapiEntropy(const std::wstring& directory, std::uint8_t out[32]) {
    std::uint8_t secret[32];
    sealSecret(secret);
    Bytes data(secret, secret + sizeof(secret));
    append(data, "ZLS_INTEGRITY_ENTROPY_V2", 24);
    append(data, directory.data(), directory.size() * sizeof(wchar_t));
    return digest(data, nullptr, out);
}

Bytes sealedPart(const Bytes& encrypted, const std::string& manifest) {
    Bytes out;
    append(out, kMagic, kMagicSize);
    append(out, encrypted);
    append(out, manifest);
    return out;
}

bool openTpm(NCRYPT_PROV_HANDLE& provider) {
    return NCryptOpenStorageProvider(&provider, MS_PLATFORM_CRYPTO_PROVIDER, 0) >= 0;
}

// Empty when there is no usable TPM.
Bytes signWithTpm(const std::uint8_t hash[32]) {
    Bytes signature;
    NCRYPT_PROV_HANDLE provider = 0;
    NCRYPT_KEY_HANDLE key = 0;
    if (openTpm(provider) &&
        (NCryptOpenKey(provider, &key, kSealKeyName, 0, NCRYPT_SILENT_FLAG) >= 0 ||
         (NCryptCreatePersistedKey(provider, &key, NCRYPT_ECDSA_P256_ALGORITHM, kSealKeyName, 0, NCRYPT_SILENT_FLAG) >=
              0 &&
          NCryptFinalizeKey(key, NCRYPT_SILENT_FLAG) >= 0))) {
        DWORD size = 0;
        auto* input = const_cast<PBYTE>(hash);
        if (NCryptSignHash(key, nullptr, input, 32, nullptr, 0, &size, NCRYPT_SILENT_FLAG) >= 0 && size != 0) {
            signature.resize(size);
            if (NCryptSignHash(key, nullptr, input, 32, signature.data(), size, &size, NCRYPT_SILENT_FLAG) >= 0) {
                signature.resize(size);
            } else {
                signature.clear();
            }
        }
    }
    if (key != 0) {
        NCryptFreeObject(key);
    }
    if (provider != 0) {
        NCryptFreeObject(provider);
    }
    return signature;
}

enum class TpmResult { NoKey, Valid, Invalid };

TpmResult checkTpmSignature(const std::uint8_t hash[32], const Bytes& signature) {
    NCRYPT_PROV_HANDLE provider = 0;
    NCRYPT_KEY_HANDLE key = 0;
    TpmResult result = TpmResult::NoKey;
    if (openTpm(provider)) {
        if (NCryptOpenKey(provider, &key, kSealKeyName, 0, NCRYPT_SILENT_FLAG) >= 0) {
            result = !signature.empty() &&
                             NCryptVerifySignature(key, nullptr, const_cast<PBYTE>(hash), 32,
                                                   const_cast<PBYTE>(signature.data()),
                                                   static_cast<DWORD>(signature.size()), NCRYPT_SILENT_FLAG) >= 0
                         ? TpmResult::Valid
                         : TpmResult::Invalid;
            NCryptFreeObject(key);
        }
        NCryptFreeObject(provider);
    }
    return result;
}

bool collectFiles(const std::wstring& root, const std::wstring& directory,
                  std::vector<std::pair<std::string, std::string>>& files, DWORD* error) {
    const auto fail = [error](DWORD code) {
        if (error != nullptr) {
            *error = code;
        }
        return false;
    };
    WIN32_FIND_DATAW entry = {};
    const HANDLE search = FindFirstFileW((directory + L"\\*").c_str(), &entry);
    if (search == INVALID_HANDLE_VALUE) {
        return fail(GetLastError());
    }
    bool ok = true;
    do {
        const std::wstring name = entry.cFileName;
        if (name == L"." || name == L"..") {
            continue;
        }
        const std::wstring path = directory + L"\\" + name;
        if ((entry.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) != 0) {
            ok = collectFiles(root, path, files, error);
            continue;
        }
        if (name == L".complete" || name == L".integrity" || name == L"build-metadata.json") {
            continue;
        }
        const HANDLE file = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING,
                                        FILE_ATTRIBUTE_NORMAL, nullptr);
        if (file == INVALID_HANDLE_VALUE) {
            ok = fail(GetLastError());
            continue;
        }
        LARGE_INTEGER size = {};
        std::uint8_t hash[32];
        const bool hashed =
            GetFileSizeEx(file, &size) && hashRange(file, 0, static_cast<std::uint64_t>(size.QuadPart), hash);
        const DWORD hashError = GetLastError();
        CloseHandle(file);
        if (!hashed) {
            ok = fail(hashError);
            continue;
        }
        const std::string relative = toUtf8(path.substr(root.size() + 1));
        if (relative.empty()) {
            ok = fail(ERROR_INVALID_DATA);
            continue;
        }
        files.emplace_back(relative, toHex(hash, sizeof(hash)));
    } while (ok && FindNextFileW(search, &entry));
    FindClose(search);
    return ok;
}

std::string readWholeFile(const std::wstring& path, DWORD& error) {
    error = ERROR_SUCCESS;
    const HANDLE file = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING,
                                    FILE_ATTRIBUTE_NORMAL, nullptr);
    if (file == INVALID_HANDLE_VALUE) {
        error = GetLastError();
        return {};
    }
    std::string content;
    LARGE_INTEGER size = {};
    if (GetFileSizeEx(file, &size) && size.QuadPart > 0 && size.QuadPart < 0x4000000) {
        content.resize(static_cast<std::size_t>(size.QuadPart));
        if (!readAt(file, 0, content.data(), static_cast<DWORD>(content.size()))) {
            error = GetLastError();
            content.clear();
        }
    }
    CloseHandle(file);
    return content;
}

// Is a file of the sealed manifest gone altogether?
bool hasMissingFile(const std::string& sealed, const std::string& current) {
    std::size_t start = 0;
    while (start < sealed.size()) {
        std::size_t end = sealed.find('\n', start);
        if (end == std::string::npos) {
            end = sealed.size();
        }
        const std::size_t equals = sealed.rfind('=', end);
        if (equals != std::string::npos && equals > start) {
            const std::string name = sealed.substr(start, equals - start + 1);
            if (current.compare(0, name.size(), name) != 0 && current.find("\n" + name) == std::string::npos) {
                return true;
            }
        }
        start = end + 1;
    }
    return false;
}

}  // namespace

bool buildManifest(const std::wstring& directory, std::string& manifest, DWORD* error) {
    std::vector<std::pair<std::string, std::string>> files;
    if (!collectFiles(directory, directory, files, error)) {
        return false;
    }
    std::sort(files.begin(), files.end());
    for (const auto& [path, hash] : files) {
        manifest += path + "=" + hash + "\n";
    }
    return !files.empty();
}

bool sealManifest(const std::wstring& directory, const std::string& manifest) {
    std::uint8_t secret[32];
    std::uint8_t entropy[32];
    sealSecret(secret);
    if (!dpapiEntropy(directory, entropy)) {
        return false;
    }
    DATA_BLOB input = {static_cast<DWORD>(manifest.size()),
                       reinterpret_cast<BYTE*>(const_cast<char*>(manifest.data()))};
    DATA_BLOB entropyBlob = {sizeof(entropy), entropy};
    DATA_BLOB output = {};
    if (!CryptProtectData(&input, L"zelesta-integrity-v2", &entropyBlob, nullptr, nullptr, CRYPTPROTECT_UI_FORBIDDEN,
                          &output)) {
        return false;
    }
    const Bytes encrypted(output.pbData, output.pbData + output.cbData);
    LocalFree(output.pbData);
    if (encrypted.empty()) {
        return false;
    }

    Bytes covered = sealedPart(encrypted, manifest);
    std::uint8_t hash[32] = {};
    Bytes signature;
    if (digest(covered, nullptr, hash)) {
        signature = signWithTpm(hash);
    }
    covered.push_back(signature.empty() ? 0 : 1);
    std::uint8_t mac[32];
    if (!digest(covered, secret, mac)) {
        return false;
    }

    const auto encryptedSize = static_cast<std::uint32_t>(encrypted.size());
    const auto signatureSize = static_cast<std::uint32_t>(signature.size());
    std::string file(kMagic, kMagicSize);
    file.append(reinterpret_cast<const char*>(mac), sizeof(mac));
    file.append(reinterpret_cast<const char*>(&encryptedSize), sizeof(encryptedSize));
    file.append(encrypted.begin(), encrypted.end());
    file.append(reinterpret_cast<const char*>(&signatureSize), sizeof(signatureSize));
    file.append(signature.begin(), signature.end());
    SecureZeroMemory(secret, sizeof(secret));
    SecureZeroMemory(entropy, sizeof(entropy));
    return writeWholeFile(directory + L"\\.integrity", file);
}

bool verifyManifest(const std::wstring& directory, const std::string& manifest, IntegrityStatus& status,
                    std::wstring& detail) {
    const auto fail = [&](IntegrityStatus reason, const wchar_t* text) {
        status = reason;
        detail = text;
        return false;
    };
    DWORD error = 0;
    const std::string file = readWholeFile(directory + L"\\.integrity", error);
    if (file.empty()) {
        return fail(isAccessError(error) ? IntegrityStatus::Missing : IntegrityStatus::IoError,
                    L"integrity file read failed");
    }
    const std::size_t headerSize = kMagicSize + 32 + 4;
    if (file.size() < headerSize || file.compare(0, kMagicSize, kMagic) != 0) {
        return fail(IntegrityStatus::Tampered, L"integrity container invalid or legacy");
    }
    const auto readSize = [&file](std::size_t at) {
        std::uint32_t value;
        memcpy(&value, file.data() + at, sizeof(value));
        return static_cast<std::size_t>(value);
    };
    const std::size_t encryptedSize = readSize(headerSize - 4);
    if (encryptedSize == 0 || headerSize + encryptedSize + 4 > file.size()) {
        return fail(IntegrityStatus::Tampered, L"integrity container length invalid");
    }
    const std::size_t signatureSize = readSize(headerSize + encryptedSize);
    const std::size_t signatureStart = headerSize + encryptedSize + 4;
    if (signatureStart + signatureSize != file.size()) {
        return fail(IntegrityStatus::Tampered, L"integrity container trailing bytes");
    }
    const Bytes encrypted(file.begin() + headerSize, file.begin() + headerSize + encryptedSize);
    const Bytes signature(file.begin() + signatureStart, file.end());

    std::uint8_t secret[32];
    std::uint8_t entropy[32] = {};
    sealSecret(secret);
    dpapiEntropy(directory, entropy);
    DATA_BLOB input = {static_cast<DWORD>(encrypted.size()), const_cast<BYTE*>(encrypted.data())};
    DATA_BLOB entropyBlob = {sizeof(entropy), entropy};
    DATA_BLOB output = {};
    if (!CryptUnprotectData(&input, nullptr, &entropyBlob, nullptr, nullptr, CRYPTPROTECT_UI_FORBIDDEN, &output)) {
        return fail(IntegrityStatus::Tampered, L"dpapi unprotect failed");
    }
    const std::string sealed(reinterpret_cast<const char*>(output.pbData), output.cbData);
    LocalFree(output.pbData);

    Bytes covered = sealedPart(encrypted, sealed);
    std::uint8_t hash[32] = {};
    digest(covered, nullptr, hash);
    covered.push_back(signature.empty() ? 0 : 1);
    std::uint8_t mac[32] = {};
    const bool computed = digest(covered, secret, mac);
    SecureZeroMemory(secret, sizeof(secret));
    if (!computed || memcmp(mac, file.data() + kMagicSize, sizeof(mac)) != 0) {
        return fail(IntegrityStatus::Tampered, L"integrity HMAC mismatch");
    }
    const TpmResult tpm = checkTpmSignature(hash, signature);
    if (signature.empty() && tpm != TpmResult::NoKey) {
        return fail(IntegrityStatus::Tampered, L"integrity TPM signature missing");
    }
    if (!signature.empty() && tpm != TpmResult::Valid) {
        return fail(IntegrityStatus::Tampered, L"integrity TPM signature mismatch");
    }
    if (sealed != manifest || sealed.empty()) {
        if (hasMissingFile(sealed, manifest)) {
            return fail(IntegrityStatus::Missing, L"manifest file missing or quarantined");
        }
        return fail(IntegrityStatus::Tampered, L"manifest hash mismatch");
    }
    status = IntegrityStatus::Ok;
    return true;
}

}  // namespace zelesta::stub
