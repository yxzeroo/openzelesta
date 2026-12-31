#pragma once

#include <cstdint>

namespace zelesta::engine {

// Ed25519 secret key (seed || public key) the health proof is signed with. Stored in two halves xored together as in
// the original DLL. Can be overridden at build time with -DZELESTA_HEALTH_KEY=<128 hex digits>.
bool loadHealthSigningKey(std::uint8_t out[64]);

}  // namespace zelesta::engine
