#pragma once

#include <windows.h>

#include <cstdint>
#include <string>

namespace zelesta::stub {

std::wstring modulePath();
std::wstring localAppData();
std::string toUtf8(const std::wstring& text);
std::string toHex(const std::uint8_t* data, std::size_t size);

bool readAt(HANDLE file, std::uint64_t offset, void* out, DWORD size);

// SHA-256 of a part of a file.
bool hashRange(HANDLE file, std::uint64_t offset, std::uint64_t size, std::uint8_t out[32]);

// Writes the whole file; an empty content deletes it instead.
bool writeWholeFile(const std::wstring& path, const std::string& content);

// Deletes a file or a whole directory. Files in use are removed at the next reboot.
void removeTree(const std::wstring& path);

// Deletes the files of one directory whose name starts and ends like this.
void deleteMatching(const std::wstring& directory, const std::wstring& prefix, const std::wstring& suffix);

}  // namespace zelesta::stub
