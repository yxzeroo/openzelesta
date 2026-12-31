#include "integrity_state.h"

#include <windows.h>

#include <cstdio>
#include <cstring>

#include "termination.h"

namespace zelesta::security {

namespace {

volatile LONG g_tampered = 0;
volatile LONG g_announced = 0;
char g_reason[64] = {};

void announce() {
    InterlockedExchange(&g_tampered, 1);
    if (InterlockedCompareExchange(&g_announced, 1, 0) == 0) {
        fprintf(stderr, "[zelesta] integrity_state=poison reason=%s\n", g_reason[0] ? g_reason : "UNSPECIFIED");
        fflush(stderr);
    }
}

}  // namespace

void poison(const char* reason) {
    if (reason != nullptr && *reason != '\0' && g_reason[0] == '\0') {
        strncpy_s(g_reason, sizeof(g_reason), reason, _TRUNCATE);
    }
    announce();
}

void poison() {
    if (g_reason[0] == '\0') {
        strncpy_s(g_reason, sizeof(g_reason), "INTERNAL_GUARD", _TRUNCATE);
    }
    announce();
}

bool isTampered() {
    return InterlockedCompareExchange(&g_tampered, 0, 0) != 0;
}

const char* tamperReason() {
    return g_reason;
}

void scheduleTermination() {
    static volatile LONG scheduled = 0;
    if (InterlockedCompareExchange(&scheduled, 1, 0) != 0) {
        return;
    }

    const char message[] = "[Zelesta Native] INTEGRITY_TERMINATION_SCHEDULED\r\n";
    const HANDLE console = GetStdHandle(STD_ERROR_HANDLE);
    if (console != nullptr && console != INVALID_HANDLE_VALUE) {
        DWORD written = 0;
        WriteFile(console, message, sizeof(message) - 1, &written, nullptr);
    }

    const HANDLE thread = CreateThread(nullptr, 0, terminationThread, nullptr, 0, nullptr);
    if (thread == nullptr) {
        terminateNow();
    }
    CloseHandle(thread);
}

void terminateNow() {
    const char message[] = "[Zelesta Native] INTEGRITY_CHECK_FAILED\r\n";
    const HANDLE console = GetStdHandle(STD_ERROR_HANDLE);
    if (console != nullptr && console != INVALID_HANDLE_VALUE) {
        DWORD written = 0;
        WriteFile(console, message, sizeof(message) - 1, &written, nullptr);
    }
    TerminateProcess(GetCurrentProcess(), 13);
    ExitProcess(13);
}

}  // namespace zelesta::security
