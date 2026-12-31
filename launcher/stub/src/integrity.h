#pragma once

#include <windows.h>

#include <string>

namespace zelesta::stub {

// "path=sha256\n" for every file below the directory, sorted; without .complete, .integrity and build-metadata.json.
bool buildManifest(const std::wstring& directory, std::string& manifest, DWORD* error);

enum class IntegrityStatus {
    Ok = 0,
    Missing = 1,   // files or the seal are gone: probably antivirus software
    Tampered = 2,
    IoError = 3,
};

// Writes <directory>\.integrity:
//   "ZLSI03" | HMAC-SHA-256[32] | u32 size | manifest encrypted with DPAPI | u32 size | signature by a TPM key
// The HMAC covers "ZLSI03", the encrypted and the plain manifest and whether there is a signature. The signature is
// left out on computers without a TPM.
bool sealManifest(const std::wstring& directory, const std::string& manifest);

// Compares the files as they are now with the seal.
bool verifyManifest(const std::wstring& directory, const std::string& manifest, IntegrityStatus& status,
                    std::wstring& detail);

}  // namespace zelesta::stub
