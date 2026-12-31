#pragma once

#include <windows.h>

#include <cstdint>
#include <string>

namespace zelesta::stub {

// What tools/make_launcher_exe.py appends to this program:
//   "ZLSEPOCH" epoch id[32] | ZIP with the launcher image | footer | signature JSON | u32 its length | "ZELSIG01"
//   footer (48 bytes): u64 ZIP size | version[32] | "ZELPAK01"
struct Pack {
    std::uint64_t zipOffset = 0;
    std::uint64_t zipSize = 0;
    std::wstring version;    // "1.0.0-<first 12 hex digits of the ZIP's SHA-256>"
    std::string signature;   // written to build-metadata.json for the launcher
};

bool readPack(HANDLE file, Pack& pack);

// The ZIP must hash to the digits in the version.
bool verifyPack(HANDLE file, const Pack& pack);

// Unpacks into <target>.partial with Windows' tar.exe and renames it when complete.
bool extractPack(HANDLE file, const Pack& pack, const std::wstring& target);

}  // namespace zelesta::stub
