#pragma once

// TweetNaCl 20140427 (public domain; D. J. Bernstein, B. van Gastel, W. Janssen, T. Lange, P. Schwabe, S. Smetsers).
// Only Ed25519 signatures and SHA-512 are used here.

#ifdef __cplusplus
extern "C" {
#endif

int crypto_hash(unsigned char* out, const unsigned char* m, unsigned long long n);
int crypto_sign(unsigned char* sm, unsigned long long* smlen, const unsigned char* m, unsigned long long n,
                const unsigned char* sk);
int crypto_sign_open(unsigned char* m, unsigned long long* mlen, const unsigned char* sm, unsigned long long n,
                     const unsigned char* pk);

#ifdef __cplusplus
}
#endif
