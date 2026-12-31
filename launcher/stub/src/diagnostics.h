#pragma once

#include <windows.h>

#include <string>

namespace zelesta::stub {

// Appends "[time] code winErr=... detail=..." to %USERPROFILE%\.zelesta\logs\stub-diag.log (started anew above 512 KiB).
void writeDiagnostic(const std::string& code, DWORD error, const std::wstring& detail);

// Reports to the site's security endpoint and waits for the answer. The signature id is left out when empty.
void reportSecurityEvent(const std::string& category, const std::string& details, const std::string& buildSignatureId);

// Message box in Polish on Polish systems, else in English. Always returns 1, the exit code.
int showError(const wchar_t* english, const wchar_t* polish);

// Errors that antivirus software or missing permissions cause.
bool isAccessError(DWORD error);

}  // namespace zelesta::stub
