#pragma once

#include <cstdint>

namespace zelesta::security {

// Proves that the parent process is the genuine launcher.
// token is "<pipe name>|<64 hex digits>" as handed over by the launcher, sessionHash the SHA-256 of the session id.
// The game sends 32 random bytes and the 32 token bytes through the pipe; the launcher answers with 32 non-zero bytes
// and an Ed25519 signature over "ACK|", both process ids, the session hash and the random bytes.
bool attestParent(const char* token, const std::uint8_t* sessionHash);

}  // namespace zelesta::security
