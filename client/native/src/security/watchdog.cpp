#include <windows.h>

#include <cstdio>

#include "shared/xorstr.h"
#include "../engine/native_trust.h"
#include "anti_debug.h"
#include "integrity_state.h"
#include "startup.h"
#include "shared/telemetry.h"
#include "text_baseline.h"

namespace zelesta::security {

namespace {

long long elapsedMs(const LARGE_INTEGER& from, const LARGE_INTEGER& to, const LARGE_INTEGER& frequency) {
    return 1000 * (to.QuadPart - from.QuadPart) / frequency.QuadPart;
}

void requireSelfIntegrity(bool intact) {
    if (!intact) {
        poison();
        report(XORSTR(99, "SELF_TAMPER"), XORSTR(77, "Native self-integrity failure"));
    }
}

}  // namespace

DWORD WINAPI watchdogThread(LPVOID) {
    hardenLoader();
    SetThreadPriority(GetCurrentThread(), THREAD_PRIORITY_BELOW_NORMAL);

    long long antiDebugMs = 0;
    for (DWORD cycle = 0;; ++cycle) {
        LARGE_INTEGER frequency = {}, tick = {}, from = {}, to = {};
        QueryPerformanceFrequency(&frequency);
        QueryPerformanceCounter(&tick);

        if (cycle % 5 == 0) {
            QueryPerformanceCounter(&from);
            scanForDebuggers(true);
            QueryPerformanceCounter(&to);
            antiDebugMs = elapsedMs(from, to, frequency);
        }

        QueryPerformanceCounter(&from);
        scanForeignThreads();
        QueryPerformanceCounter(&to);
        const long long scanMs = elapsedMs(from, to, frequency);

        if (cycle % 3 == 0 && isJavaAttachPipeActive()) {
            poison();
            report(XORSTR(99, "JAVA_ATTACH_BLOCKED"), XORSTR(77, "Java attach listener pipe active"));
        }

        const bool jvmIntact = g_jvmText.verifyNextBlock();
        const bool selfIntact = g_selfText.verifyNextBlock();
        const bool defineClassIntact = checkJvmDefineClass();
        if (g_jvmText.start != nullptr || g_selfText.start != nullptr) {
            requireSelfIntegrity(jvmIntact && selfIntact && defineClassIntact);
        }

        LARGE_INTEGER done = {};
        QueryPerformanceCounter(&done);
        const long long tickMs = elapsedMs(tick, done, frequency);
        if (tickMs >= 250) {
            fprintf(stderr, "[zelesta] watchdogTickMs=%lld antiDebugMs=%lld scanMs=%lld cycle=%lu\n", tickMs,
                    antiDebugMs, scanMs, cycle);
            fflush(stderr);
        }
        if (isTampered()) {
            engine::revokeModuleGates();
        }
        Sleep(1000);
    }
}

}  // namespace zelesta::security
