#include "handshake.h"

#include <windows.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#include "shared/sha256.h"
#include "shared/xorstr.h"
#include "../security/integrity_state.h"
#include "../security/parent_attest.h"
#include "shared/telemetry.h"
#include "payload.h"

namespace zelesta::engine {

namespace {

bool g_handshakeDone = false;

int hexDigit(char c) {
    if (c >= '0' && c <= '9') {
        return c - '0';
    }
    if (c >= 'a' && c <= 'f') {
        return c - 'a' + 10;
    }
    return c >= 'A' && c <= 'F' ? c - 'A' + 10 : -1;
}

bool isLowerHex(char c) { return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'); }

// "\\.\pipe\zelesta-" and 32 lower case hex digits, or a TCP port.
bool isLinkAddress(const std::string& text) {
    const std::string prefix = XORSTR(92, "\\\\.\\pipe\\zelesta-");
    if (text.size() == prefix.size() + 32 && text.compare(0, prefix.size(), prefix) == 0) {
        for (std::size_t i = prefix.size(); i < text.size(); ++i) {
            if (!isLowerHex(text[i])) {
                return false;
            }
        }
        return true;
    }
    if (text.empty() || text.size() > 5) {
        return false;
    }
    int port = 0;
    for (const char c : text) {
        if (c < '0' || c > '9') {
            return false;
        }
        port = port * 10 + (c - '0');
    }
    return port >= 1 && port <= 65535;
}

bool isLinkKey(const std::string& text) {
    if (text.size() != 48) {
        return false;
    }
    for (const char c : text) {
        if (!isLowerHex(c)) {
            return false;
        }
    }
    return true;
}

bool parseHash(const std::string& text, std::uint8_t out[32]) {
    if (text.size() != 64) {
        return false;
    }
    for (int i = 0; i < 32; ++i) {
        const int high = hexDigit(text[2 * i]);
        const int low = hexDigit(text[2 * i + 1]);
        if (high < 0 || low < 0) {
            return false;
        }
        out[i] = static_cast<std::uint8_t>(high << 4 | low);
    }
    return true;
}

struct PipePair {
    HANDLE input;
    HANDLE output;
};

// The launcher keeps talking on standard input. This thread also answers when the JVM itself hangs.
DWORD WINAPI launcherPipeThread(LPVOID parameter) {
    const PipePair pipes = *static_cast<PipePair*>(parameter);
    free(parameter);

    char line[2048] = {};
    char answer[256];
    for (;;) {
        std::size_t length = 0;
        while (length < sizeof(line) - 1) {
            char c = 0;
            DWORD read = 0;
            if (!ReadFile(pipes.input, &c, 1, &read, nullptr) || read == 0) {
                // The launcher is gone.
                security::poison();
                security::scheduleTermination();
                return 0;
            }
            if (c == '\n' || c == '\r') {
                if (length != 0) {
                    break;
                }
                continue;
            }
            line[length++] = c;
        }
        line[length] = '\0';

        const bool canAnswer = pipes.output != INVALID_HANDLE_VALUE && pipes.output != nullptr;
        if (strncmp(line, "LOCKDOWN", 8) == 0) {
            security::poison();
            security::scheduleTermination();
            return 0;
        }
        if (strncmp(line, "TICKET ", 7) == 0) {
            if (canAnswer) {
                snprintf(answer, sizeof(answer), "ZLS_PROOF 1 ok\n");
                DWORD written = 0;
                WriteFile(pipes.output, answer, static_cast<DWORD>(strlen(answer)), &written, nullptr);
            }
        } else if (strncmp(line, "PING ", 5) == 0 && canAnswer) {
            snprintf(answer, sizeof(answer), "ZLS_PONG %s\n", line + 5);
            DWORD written = 0;
            WriteFile(pipes.output, answer, static_cast<DWORD>(strlen(answer)), &written, nullptr);
        }
    }
}

void startLauncherPipeThread(HANDLE input, HANDLE output) {
    if (input == nullptr || input == INVALID_HANDLE_VALUE) {
        return;
    }
    auto* pipes = static_cast<PipePair*>(malloc(sizeof(PipePair)));
    if (pipes != nullptr) {
        pipes->input = input;
        pipes->output = output;
    }
    CreateThread(nullptr, 0, launcherPipeThread, pipes, 0, nullptr);
}

}  // namespace

jstring JNICALL readHandshakeNative(JNIEnv* env, jclass) {
    char line[1024] = {};
    const HANDLE input = GetStdHandle(STD_INPUT_HANDLE);
    if (g_handshakeDone || input == nullptr || input == INVALID_HANDLE_VALUE) {
        return nullptr;
    }
    std::size_t length = 0;
    for (;;) {
        char c = 0;
        DWORD read = 0;
        if (!ReadFile(input, &c, 1, &read, nullptr) || read != 1) {
            return nullptr;
        }
        if (c == '\n') {
            break;
        }
        if (c == '\r') {
            continue;
        }
        if (length >= sizeof(line) - 1) {
            return nullptr;
        }
        line[length++] = c;
    }

    std::vector<std::string> words(1);
    for (std::size_t i = 0; i < length; ++i) {
        if (line[i] == ' ') {
            words.emplace_back();
        } else {
            words.back().push_back(line[i]);
        }
    }
    SecureZeroMemory(line, sizeof(line));
    if (words.size() < 2 || !isLinkAddress(words[0]) || !isLinkKey(words[1])) {
        return nullptr;
    }
    std::uint8_t payloadKey[32] = {};
    std::uint8_t jvmHash[32] = {};
    const bool hasPayloadKey = words.size() > 2 && words[2] != "-";
    const bool hasJvmHash = words.size() > 3 && words[3] != "-";
    if ((hasPayloadKey && !parseHash(words[2], payloadKey)) || (hasJvmHash && !parseHash(words[3], jvmHash))) {
        return nullptr;
    }
    const std::string token = words.size() > 4 ? words[4] : std::string();

    std::uint8_t sessionHash[32] = {};
    if (!sha256(words[1].data(), static_cast<unsigned long>(words[1].size()), sessionHash)) {
        return nullptr;
    }
    // Vendor parent attestation disabled (attestParent kept in security/parent_attest.cpp).
    (void)token;
    (void)sessionHash;

    const jstring result = env->NewStringUTF((words[0] + " " + words[1]).c_str());
    if (result == nullptr) {
        return nullptr;
    }
    if (hasPayloadKey) {
        memcpy(g_payload.key, payloadKey, sizeof(payloadKey));
        g_payload.hasKey = true;
    }
    if (hasJvmHash) {
        memcpy(g_jvmHash, jvmHash, sizeof(jvmHash));
        g_hasJvmHash = true;
    }
    SecureZeroMemory(payloadKey, sizeof(payloadKey));
    g_handshakeDone = true;
    startLauncherPipeThread(input, GetStdHandle(STD_ERROR_HANDLE));
    return result;
}

}  // namespace zelesta::engine
