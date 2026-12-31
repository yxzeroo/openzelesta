#pragma once

#include <cstdint>

namespace zelesta::launcher {

// Ed25519 secret key (seed || public key) the launcher attests started games with; the game carries the public half in
// security/parent_attest.cpp. Stored in two halves xored together as in the original DLL. Can be overridden at build
// time with -DZELESTA_ATTEST_KEY=<128 hex digits>.
bool loadAttestKey(std::uint8_t out[64]);

}  // namespace zelesta::launcher
