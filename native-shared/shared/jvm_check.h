#pragma once

#include <windows.h>

#include <cstdint>
#include <string>

namespace zelesta::security {

// WinVerifyTrust result for a file on disk; 0 = trusted signature.
LONG verifyAuthenticode(const wchar_t* path);

// Checks the loaded jvm.dll: SHA-256 of the file (when an expected hash is known), its signature, and that .text in
// memory is identical to the file apart from relocated bytes. Fills in what to report when it is not.
bool checkJvm(const std::uint8_t* expectedSha256, std::string& category, std::string& details);

}  // namespace zelesta::security
