#pragma once

#include <cstddef>
#include <cstdint>

namespace zelesta::engine {

// HKDF-SHA-256 with a single output block.
bool hkdfSha256(const std::uint8_t key[32], const std::uint8_t* salt, std::size_t saltSize, const char* info,
                std::uint8_t out[32]);

// AES-256-GCM; block = nonce[12] || ciphertext || tag[16].
bool aesGcmDecrypt(const std::uint8_t key[32], const std::uint8_t* nonce, const std::uint8_t* ciphertext,
                   std::size_t size, const std::uint8_t* tag, const std::uint8_t* aad, std::size_t aadSize,
                   std::uint8_t* out);

}  // namespace zelesta::engine
