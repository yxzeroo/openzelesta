#include "session.h"

#include <windows.h>

#include <cstdio>
#include <cstring>
#include <ctime>
#include <vector>

#include "shared/sha256.h"
#include "../security/anti_debug.h"
#include "../security/hooks.h"
#include "../security/integrity_state.h"
#include "../security/startup.h"
#include "../security/text_baseline.h"
#include "third_party/tweetnacl.h"
#include "entitlements.h"
#include "health_key.h"
#include "native_trust.h"
#include "server_key.h"

namespace zelesta::engine {

Session g_session;
std::mutex g_sessionMutex;

namespace {

constexpr char kTicketContext[] = "ZLS-GAME-TICKET-V2";
constexpr char kHealthContext[] = "ZLS-HEALTH-V3";

std::size_t skipSpace(const std::string& json, std::size_t i) {
    while (i < json.size() && (json[i] == ' ' || json[i] == '\t' || json[i] == '\n' || json[i] == '\r')) {
        ++i;
    }
    return i;
}

// Calls read(position of the value) for every "key" : ... until one succeeds.
template <typename Read>
bool findValue(const std::string& json, const char* key, Read read) {
    const std::string quoted = std::string("\"") + key + "\"";
    for (std::size_t at = json.find(quoted); at != std::string::npos; at = json.find(quoted, at + 1)) {
        std::size_t i = skipSpace(json, at + quoted.size());
        if (i >= json.size() || json[i] != ':') {
            continue;
        }
        i = skipSpace(json, i + 1);
        if (i < json.size() && read(i)) {
            return true;
        }
    }
    return false;
}

int hexNibble(char c) {
    if (c >= '0' && c <= '9') {
        return c - '0';
    }
    return c >= 'a' && c <= 'f' ? c - 'a' + 10 : -1;
}

bool parseHex(const std::string& text, std::uint8_t* out, std::size_t size) {
    if (text.size() != 2 * size) {
        return false;
    }
    for (std::size_t i = 0; i < size; ++i) {
        const int high = hexNibble(text[2 * i]);
        const int low = hexNibble(text[2 * i + 1]);
        if (high < 0 || low < 0) {
            return false;
        }
        out[i] = static_cast<std::uint8_t>(high << 4 | low);
    }
    return true;
}

std::string toHex(const std::uint8_t* data, std::size_t size) {
    const char digits[] = "0123456789abcdef";
    std::string out;
    for (std::size_t i = 0; i < size; ++i) {
        out.push_back(digits[data[i] >> 4]);
        out.push_back(digits[data[i] & 15]);
    }
    return out;
}

bool equal(const void* a, const void* b, std::size_t size) {
    const auto* x = static_cast<const std::uint8_t*>(a);
    const auto* y = static_cast<const std::uint8_t*>(b);
    std::uint8_t difference = 0;
    for (std::size_t i = 0; i < size; ++i) {
        difference |= x[i] ^ y[i];
    }
    return difference == 0;
}

}  // namespace

bool jsonString(const std::string& json, const char* key, std::string& out) {
    return findValue(json, key, [&](std::size_t i) {
        if (json[i] != '"') {
            return false;
        }
        std::string value;
        for (++i; i < json.size(); ++i) {
            char c = json[i];
            if (c == '"') {
                out = value;
                return true;
            }
            if (c == '\\' && i + 1 < json.size()) {
                c = json[++i];
            }
            value.push_back(c);
        }
        return false;
    });
}

bool jsonNumber(const std::string& json, const char* key, long long& out) {
    return findValue(json, key, [&](std::size_t i) {
        const bool negative = json[i] == '-';
        if (negative) {
            ++i;
        }
        if (i >= json.size() || json[i] < '0' || json[i] > '9') {
            return false;
        }
        long long value = 0;
        for (; i < json.size() && json[i] >= '0' && json[i] <= '9'; ++i) {
            value = value * 10 + (json[i] - '0');
        }
        out = negative ? -value : value;
        return true;
    });
}

// Ticket: JSON {"typ":"game","lnk":hex(session hash),"sub":user,"jti":hex16,"chl":hex16,"exp":seconds}, signed by the
// server as "ZLS-GAME-TICKET-V2\0" || JSON. Later tickets may only extend the session of the same user.
// Returns SHA-256(signature || challenge || subject hash), or null.
jbyteArray JNICALL openTicket(JNIEnv* env, jclass, jbyteArray payload, jbyteArray signature, jbyteArray sessionHash) {
    // Vendor signed ticket verification disabled (implementation kept below).
    (void)env;
    (void)payload;
    (void)signature;
    (void)sessionHash;
    return nullptr;

    if (payload == nullptr || signature == nullptr || sessionHash == nullptr) {
        return nullptr;
    }
    const jsize payloadSize = env->GetArrayLength(payload);
    if (payloadSize <= 0 || env->GetArrayLength(signature) != 64 || env->GetArrayLength(sessionHash) != 32) {
        return nullptr;
    }
    std::vector<std::uint8_t> json(static_cast<std::size_t>(payloadSize));
    std::vector<std::uint8_t> sig(64);
    std::vector<std::uint8_t> link(32);
    env->GetByteArrayRegion(payload, 0, payloadSize, reinterpret_cast<jbyte*>(json.data()));
    env->GetByteArrayRegion(signature, 0, 64, reinterpret_cast<jbyte*>(sig.data()));
    env->GetByteArrayRegion(sessionHash, 0, 32, reinterpret_cast<jbyte*>(link.data()));

    std::vector<std::uint8_t> signedMessage(64 + sizeof(kTicketContext) + json.size());
    memcpy(signedMessage.data(), sig.data(), 64);
    memcpy(signedMessage.data() + 64, kTicketContext, sizeof(kTicketContext));
    memcpy(signedMessage.data() + 64 + sizeof(kTicketContext), json.data(), json.size());
    std::vector<std::uint8_t> opened(signedMessage.size());
    unsigned long long openedSize = 0;
    if (crypto_sign_open(opened.data(), &openedSize, signedMessage.data(), signedMessage.size(), kServerPublicKey) !=
            0 ||
        openedSize <= sizeof(kTicketContext) || memcmp(opened.data(), kTicketContext, sizeof(kTicketContext)) != 0) {
        return nullptr;
    }

    const std::string text(reinterpret_cast<const char*>(opened.data()) + sizeof(kTicketContext),
                           static_cast<std::size_t>(openedSize) - sizeof(kTicketContext));
    std::string type;
    std::string linkHex;
    std::string subject;
    std::string ticketId;
    std::string challengeHex;
    long long expires = 0;
    std::uint8_t ticketIdBytes[16];
    std::uint8_t challenge[16];
    if (!jsonString(text, "typ", type) || type != "game" ||                                        //
        !jsonString(text, "lnk", linkHex) || linkHex.size() != 64 ||                               //
        !jsonString(text, "sub", subject) || subject.empty() ||                                    //
        !jsonString(text, "jti", ticketId) || ticketId.size() != 32 ||                             //
        !jsonString(text, "chl", challengeHex) || challengeHex.size() != 32 ||                     //
        !jsonNumber(text, "exp", expires) ||                                                       //
        !parseHex(ticketId, ticketIdBytes, sizeof(ticketIdBytes)) ||                               //
        !parseHex(challengeHex, challenge, sizeof(challenge)) ||                                   //
        !equal(toHex(link.data(), link.size()).data(), linkHex.data(), linkHex.size()) ||          //
        expires <= static_cast<long long>(time(nullptr))) {
        return nullptr;
    }

    Session session;
    session.valid = true;
    memcpy(session.sessionHash, link.data(), sizeof(session.sessionHash));
    memcpy(session.signature, sig.data(), sizeof(session.signature));
    memcpy(session.challenge, challenge, sizeof(session.challenge));
    if (!sha256(subject.data(), static_cast<unsigned long>(subject.size()), session.subjectHash) ||
        !sha256(session.signature, sizeof(session.signature), session.signatureHash)) {
        return nullptr;
    }
    std::uint8_t proofInput[64 + 16 + 32];
    memcpy(proofInput, session.signature, 64);
    memcpy(proofInput + 64, session.challenge, 16);
    memcpy(proofInput + 80, session.subjectHash, 32);
    std::uint8_t proof[32];
    if (!sha256(proofInput, sizeof(proofInput), proof)) {
        return nullptr;
    }

    {
        const std::lock_guard<std::mutex> lock(g_sessionMutex);
        if (g_session.valid && (!equal(g_session.sessionHash, session.sessionHash, 32) ||
                                !equal(g_session.subjectHash, session.subjectHash, 32))) {
            return nullptr;
        }
        g_session = session;
    }

    const jbyteArray result = env->NewByteArray(sizeof(proof));
    if (result != nullptr) {
        env->SetByteArrayRegion(result, 0, sizeof(proof), reinterpret_cast<const jbyte*>(proof));
    }
    return result;
}

// 80 bytes: "ZHP" | version 3 | flags | 0xA5 | u64 sequence | first 2 bytes of SHA-256(ticket signature) |
// Ed25519 signature over "ZLS-HEALTH-V3\0" || ticket signature || challenge || subject hash || the 16 bytes before.
// flags: 1 = entitlements loaded, 2 = jvm.dll baseline taken, 4 = own baseline taken, 128 = tampered.
jbyteArray JNICALL healthProof(JNIEnv* env, jclass, jlong sequence) {
    LARGE_INTEGER frequency = {};
    LARGE_INTEGER start = {};
    LARGE_INTEGER end = {};
    QueryPerformanceFrequency(&frequency);
    QueryPerformanceCounter(&start);
    if (env == nullptr || sequence <= 0) {
        return nullptr;
    }

    // Vendor anti-debug/integrity checks disabled here (functions kept in security/).
    std::uint8_t proof[80] = {};
    std::uint8_t message[sizeof(kHealthContext) + 64 + 16 + 32 + 16];
    {
        const std::lock_guard<std::mutex> lock(g_sessionMutex);
        if (!g_session.valid) {
            return nullptr;
        }
        std::uint8_t flags = 0;
        if (entitlementsLoaded()) {
            flags |= 1;
        }
        if (security::g_jvmText.start != nullptr) {
            flags |= 2;
        }
        if (security::g_selfText.start != nullptr) {
            flags |= 4;
        }
        if (security::isTampered()) {
            flags |= 0x80;
        }
        proof[0] = 'Z';
        proof[1] = 'H';
        proof[2] = 'P';
        proof[3] = 3;
        proof[4] = flags;
        proof[5] = 0xA5;
        for (int i = 0; i < 8; ++i) {
            proof[6 + i] = static_cast<std::uint8_t>(static_cast<std::uint64_t>(sequence) >> (56 - 8 * i));
        }
        proof[14] = g_session.signatureHash[0];
        proof[15] = g_session.signatureHash[1];

        std::uint8_t* out = message;
        memcpy(out, kHealthContext, sizeof(kHealthContext));
        out += sizeof(kHealthContext);
        memcpy(out, g_session.signature, 64);
        out += 64;
        memcpy(out, g_session.challenge, 16);
        out += 16;
        memcpy(out, g_session.subjectHash, 32);
        out += 32;
        memcpy(out, proof, 16);
    }

    std::uint8_t key[64];
    if (!loadHealthSigningKey(key)) {
        return nullptr;
    }
    std::uint8_t signedMessage[64 + sizeof(message)];
    unsigned long long signedSize = 0;
    crypto_sign(signedMessage, &signedSize, message, sizeof(message), key);
    SecureZeroMemory(key, sizeof(key));
    memcpy(proof + 16, signedMessage, 64);

    const jbyteArray result = env->NewByteArray(sizeof(proof));
    if (result != nullptr) {
        env->SetByteArrayRegion(result, 0, sizeof(proof), reinterpret_cast<const jbyte*>(proof));
    }
    return result;
}

}  // namespace zelesta::engine
