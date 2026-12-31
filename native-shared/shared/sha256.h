#pragma once

#include <cstddef>
#include <cstdint>

namespace zelesta {

// SHA-256 through Windows CNG.
bool sha256(const void* data, unsigned long size, std::uint8_t out[32]);

}  // namespace zelesta
