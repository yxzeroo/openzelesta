#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>

// Compile-time string encryption. Every literal is stored as text ^ rol8((47 * i) ^ (key - 99 * i), 3)
// with the key byte directly behind it, and is decrypted into a std::(w)string where it is used.
namespace zelesta {

constexpr std::uint8_t xorStrKey(std::uint8_t key, std::size_t i) {
    const auto x = static_cast<std::uint8_t>((47 * i) ^ (key - 99 * i));
    return static_cast<std::uint8_t>((x << 3) | (x >> 5));
}

template <typename Char, std::size_t N, std::uint8_t Key>
class XorStr {
public:
    constexpr explicit XorStr(const Char (&text)[N]) {
        for (std::size_t i = 0; i < N; ++i) {
            data_[i] = static_cast<Char>(text[i] ^ static_cast<Char>(xorStrKey(Key, i)));
        }
    }

    __declspec(noinline) std::basic_string<Char> decrypt() const {
        std::basic_string<Char> out(N - 1, Char{});
        for (std::size_t i = 0; i + 1 < N; ++i) {
            out[i] = static_cast<Char>(data_[i] ^ static_cast<Char>(xorStrKey(key_, i)));
        }
        return out;
    }

private:
    Char data_[N]{};
    std::uint8_t key_ = Key;
};

}  // namespace zelesta

#define XORSTR(key, text)                                                                                   \
    ([]() {                                                                                                 \
        static constexpr ::zelesta::XorStr<std::remove_cv_t<std::remove_reference_t<decltype(text[0])>>,    \
                                           sizeof(text) / sizeof(text[0]), key>                             \
            encrypted(text);                                                                                \
        return encrypted.decrypt();                                                                         \
    }())
