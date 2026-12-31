#pragma once

#include <atomic>
#include <array>
#include <cstddef>
#include <cstdint>
#include <vector>

namespace zelesta::security {

// SHA-256 of every 1 MiB block of a code section, taken at start-up. The watchdog re-checks one block per tick.
struct TextBaseline {
    std::vector<std::array<std::uint8_t, 32>> blocks;
    std::uint32_t count = 0;
    std::atomic<std::uint32_t> next{0};
    std::atomic<std::uint32_t> rounds{0};

    const std::uint8_t* start = nullptr;
    std::size_t size = 0;

    bool capture(const std::uint8_t* text, std::size_t length);
    bool verifyNextBlock();
};

extern TextBaseline g_jvmText;
extern TextBaseline g_selfText;

bool captureJvmText();
bool captureSelfText();

}  // namespace zelesta::security
