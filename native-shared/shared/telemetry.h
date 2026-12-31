#pragma once

#include <string>

namespace zelesta::security {

// Sends {"category": ..., "details": ...} to the site's security endpoint and waits for the answer.
void sendAlert(const wchar_t* userAgent, const std::string& category, const std::string& details);

// The same from a background thread (at most four at a time).
void reportAsync(const wchar_t* userAgent, const std::string& category, const std::string& details);

inline void report(const std::string& category, const std::string& details) {
    reportAsync(L"ZelestaNativeSecurity/1.0", category, details);
}

}  // namespace zelesta::security
