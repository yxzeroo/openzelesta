#pragma once

#include <string>

namespace zelesta::stub {

// Leftovers of interrupted runs of the launcher and of this program.
void cleanLeftovers(const std::wstring& installRoot);

// Only the current version stays installed.
void removeOtherVersions(const std::wstring& installRoot, const std::wstring& version);

}  // namespace zelesta::stub
