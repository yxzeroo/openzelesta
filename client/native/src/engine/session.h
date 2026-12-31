#pragma once

#include <jni.h>

#include <cstdint>
#include <mutex>
#include <string>

namespace zelesta::engine {

// The ticket the launcher delivered last.
struct Session {
    bool valid = false;
    std::uint8_t sessionHash[32] = {};    // SHA-256 of the launcher's session id
    std::uint8_t subjectHash[32] = {};    // SHA-256 of the user id
    std::uint8_t reserved[32] = {};
    std::uint8_t signature[64] = {};
    std::uint8_t signatureHash[32] = {};
    std::uint8_t challenge[16] = {};
};

extern Session g_session;
extern std::mutex g_sessionMutex;

// Small readers for the flat JSON of a ticket.
bool jsonString(const std::string& json, const char* key, std::string& out);
bool jsonNumber(const std::string& json, const char* key, long long& out);

jbyteArray JNICALL openTicket(JNIEnv* env, jclass, jbyteArray payload, jbyteArray signature, jbyteArray sessionHash);
jbyteArray JNICALL healthProof(JNIEnv* env, jclass, jlong sequence);

}  // namespace zelesta::engine
