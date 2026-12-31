#pragma once

#include <cstdint>

#include "shared/jvm_check.h"

namespace zelesta::security {

// checkJvm() that reports and poisons on failure.
bool verifyJvm(const std::uint8_t* expectedSha256);

}  // namespace zelesta::security
