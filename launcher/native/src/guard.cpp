#include "guard.h"

#include <jvmti.h>
#include <tlhelp32.h>

#include <algorithm>
#include <array>
#include <cctype>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <vector>

#include "attest_server.h"
#include "shared/jvm_check.h"
#include "shared/process_guard.h"
#include "shared/sha256.h"
#include "shared/telemetry.h"
#include "shared/xorstr.h"

namespace zelesta::launcher {

JavaVM* g_vm = nullptr;
HMODULE g_module = nullptr;

namespace {

volatile LONG g_violated = 0;
volatile LONG g_initialized = 0;
volatile LONG g_watching = 0;

std::mutex g_scanMutex;
std::mutex g_textMutex;

// SHA-256 of every 4 KiB of a module's code.
struct TextSnapshot {
    static constexpr std::size_t kBlock = 4096;

    const std::uint8_t* start = nullptr;
    std::size_t size = 0;
    std::vector<std::array<std::uint8_t, 32>> blocks;
    bool valid = false;

    bool capture(HMODULE module) {
        const auto* image = reinterpret_cast<const std::uint8_t*>(module);
        if (image == nullptr) {
            return false;
        }
        const auto* dos = reinterpret_cast<const IMAGE_DOS_HEADER*>(image);
        if (dos->e_magic != IMAGE_DOS_SIGNATURE || dos->e_lfanew <= 0) {
            return false;
        }
        const auto* nt = reinterpret_cast<const IMAGE_NT_HEADERS64*>(image + dos->e_lfanew);
        if (nt->Signature != IMAGE_NT_SIGNATURE) {
            return false;
        }
        const IMAGE_SECTION_HEADER* section = IMAGE_FIRST_SECTION(nt);
        for (WORD i = 0; i < nt->FileHeader.NumberOfSections; ++i, ++section) {
            if (memcmp(section->Name, ".text", 6) != 0 || section->Misc.VirtualSize == 0) {
                continue;
            }
            const std::uint8_t* text = image + section->VirtualAddress;
            const std::size_t length = section->Misc.VirtualSize;
            std::vector<std::array<std::uint8_t, 32>> digests((length + kBlock - 1) / kBlock);
            for (std::size_t b = 0; b < digests.size(); ++b) {
                const std::size_t offset = b * kBlock;
                if (!sha256(text + offset, static_cast<unsigned long>(std::min(length - offset, kBlock)),
                            digests[b].data())) {
                    return false;
                }
            }
            start = text;
            size = length;
            blocks = std::move(digests);
            valid = true;
            return true;
        }
        return false;
    }

    bool intact() const {
        if (!valid || start == nullptr || size == 0 || blocks.empty()) {
            return false;
        }
        for (std::size_t b = 0; b < blocks.size(); ++b) {
            const std::size_t offset = b * kBlock;
            std::uint8_t digest[32] = {};
            if (!sha256(start + offset, static_cast<unsigned long>(std::min(size - offset, kBlock)), digest) ||
                memcmp(digest, blocks[b].data(), sizeof(digest)) != 0) {
                return false;
            }
        }
        return true;
    }
};

TextSnapshot g_ownText;
TextSnapshot g_jvmText;

std::string toLower(std::string text) {
    for (char& c : text) {
        c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
    }
    return text;
}

std::string lowerCommandLine() {
    const wchar_t* line = GetCommandLineW();
    if (line == nullptr || *line == L'\0') {
        return {};
    }
    const int length = WideCharToMultiByte(CP_UTF8, 0, line, -1, nullptr, 0, nullptr, nullptr);
    if (length <= 1) {
        return {};
    }
    std::string utf8(static_cast<std::size_t>(length - 1), '\0');
    WideCharToMultiByte(CP_UTF8, 0, line, -1, utf8.data(), length, nullptr, nullptr);
    return toLower(utf8);
}

bool containsForbiddenOption(const std::string& lower) {
    static const std::string forbidden[] = {
        XORSTR(66, "-javaagent:"),
        XORSTR(66, "-agentlib:"),
        XORSTR(66, "-agentpath:"),
        XORSTR(66, "-xdebug"),
        XORSTR(66, "-xrunjdwp"),
        XORSTR(66, "java.system.class.loader"),
        XORSTR(66, "allowattachself=true"),
        XORSTR(66, "-xx:+enabledynamicagentloading"),
        XORSTR(66, "-xx:-disableattachmechanism"),
        XORSTR(66, "-xx:+allowredefinitiontoadddeletemethods"),
        XORSTR(66, "-xverify:none"),
    };
    for (const std::string& option : forbidden) {
        if (lower.find(option) != std::string::npos) {
            return true;
        }
    }
    return false;
}

bool isAnalysisToolRunning() {
    const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snapshot == INVALID_HANDLE_VALUE) {
        return false;
    }
    const std::wstring tools[] = {
        XORSTR(121, L"x64dbg.exe"),
        XORSTR(121, L"x32dbg.exe"),
        XORSTR(121, L"ida.exe"),
        XORSTR(121, L"ida64.exe"),
        XORSTR(121, L"cheatengine.exe"),
        XORSTR(121, L"cheatengine-x86_64.exe"),
        XORSTR(121, L"cheatengine-i386.exe"),
        XORSTR(121, L"scylla.exe"),
        XORSTR(121, L"scylla_x64.exe"),
        XORSTR(121, L"scylla_x86.exe"),
        XORSTR(121, L"processhacker.exe"),
        XORSTR(121, L"ghidra.exe"),
        XORSTR(121, L"dnspy.exe"),
        XORSTR(121, L"ilspy.exe"),
        XORSTR(121, L"recaf.exe"),
        XORSTR(121, L"jclasslib.exe"),
    };
    PROCESSENTRY32W entry = {};
    entry.dwSize = sizeof(entry);
    bool found = false;
    if (Process32FirstW(snapshot, &entry)) {
        do {
            for (const std::wstring& tool : tools) {
                if (_wcsicmp(entry.szExeFile, tool.c_str()) == 0) {
                    found = true;
                    break;
                }
            }
        } while (!found && Process32NextW(snapshot, &entry));
    }
    CloseHandle(snapshot);
    return found;
}

bool isDefineClassPatched() {
    const HMODULE jvm = GetModuleHandleW(XORSTR(79, L"jvm.dll").c_str());
    if (jvm == nullptr) {
        return true;
    }
    const auto* withSource = reinterpret_cast<const unsigned char*>(
        GetProcAddress(jvm, XORSTR(94, "JVM_DefineClassWithSource").c_str()));
    const auto* plain =
        reinterpret_cast<const unsigned char*>(GetProcAddress(jvm, XORSTR(70, "JVM_DefineClass").c_str()));
    return security::isPatchedProlog(withSource) || security::isPatchedProlog(plain);
}

bool scan(bool includeText) {
    const std::lock_guard<std::mutex> lock(g_scanMutex);
    const bool breakpoints = security::hasHardwareBreakpoints();
    const bool tool = isAnalysisToolRunning();
    bool textChanged = false;
    if (includeText) {
        const std::lock_guard<std::mutex> textLock(g_textMutex);
        textChanged = !g_ownText.intact() || !g_jvmText.intact();
    }

    if (IsDebuggerPresent()) {
        violation(XORSTR(99, "LAUNCHER_DEBUGGER_DETECTED"), XORSTR(77, "IsDebuggerPresent triggered in launcher"));
    }
    BOOL remote = FALSE;
    if (CheckRemoteDebuggerPresent(GetCurrentProcess(), &remote) && remote) {
        violation(XORSTR(99, "LAUNCHER_DEBUGGER_DETECTED"),
                  XORSTR(77, "CheckRemoteDebuggerPresent triggered in launcher"));
    }
    if (breakpoints) {
        violation(XORSTR(99, "LAUNCHER_DEBUGGER_DETECTED"), XORSTR(77, "Hardware breakpoint in launcher thread"));
    }
    if (security::isJavaAttachPipeActive()) {
        violation(XORSTR(99, "LAUNCHER_ATTACH_PIPE"), XORSTR(77, "Java dynamic attach pipe active in launcher"));
    }
    if (tool) {
        violation(XORSTR(99, "LAUNCHER_DEBUGGER_DETECTED"), XORSTR(77, "Disallowed analysis tool active"));
    }
    if (security::isKernelDebuggerDriverPresent()) {
        violation(XORSTR(99, "LAUNCHER_DEBUGGER_DETECTED"), XORSTR(77, "Kernel debugger driver present"));
    }
    if (isDefineClassPatched()) {
        violation(XORSTR(99, "LAUNCHER_JVM_HOOK"), XORSTR(77, "jvm.dll DefineClass hook detected"));
    }
    if (textChanged) {
        violation(XORSTR(99, "LAUNCHER_TEXT_TAMPER"), XORSTR(77, "Launcher native or jvm.dll .text modified"));
    }
    return true;
}

DWORD WINAPI watchThread(LPVOID) {
    security::hideThreadFromDebugger(GetCurrentThread());
    InterlockedExchange(&g_watching, 1);
    while (InterlockedCompareExchange(&g_watching, 1, 1) == 1) {
        scan(true);
        Sleep(900);
    }
    return 0;
}

}  // namespace

void violation(const std::string& category, const std::string& details) {
    InterlockedExchange(&g_violated, 1);
    security::sendAlert(XORSTR(93, L"ZelestaLauncherNative/1.0").c_str(), category, details);
    TerminateProcess(GetCurrentProcess(), 13);
    ExitProcess(13);
}

bool isViolated() { return InterlockedCompareExchange(&g_violated, 0, 0) != 0; }

bool hasForbiddenJvmOptions(JavaVM* vm) {
    if (containsForbiddenOption(lowerCommandLine())) {
        return true;
    }
    if (vm == nullptr) {
        return false;
    }
    jvmtiEnv* jvmti = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&jvmti), JVMTI_VERSION_1_2) != JNI_OK || jvmti == nullptr) {
        return false;
    }
    char* value = nullptr;
    if (jvmti->GetSystemProperty("jdk.attach.allowAttachSelf", &value) == JVMTI_ERROR_NONE && value != nullptr) {
        const bool allowed = _stricmp(value, "true") == 0;
        jvmti->Deallocate(reinterpret_cast<unsigned char*>(value));
        if (allowed) {
            return true;
        }
    }
    value = nullptr;
    if (jvmti->GetSystemProperty("sun.java.command", &value) == JVMTI_ERROR_NONE && value != nullptr) {
        const std::string command = toLower(value);
        jvmti->Deallocate(reinterpret_cast<unsigned char*>(value));
        return containsForbiddenOption(command);
    }
    return false;
}

jboolean JNICALL initGuard(JNIEnv*, jclass) {
    // Vendor JVM/anti-debug/integrity checks, watchdog, and attestation server disabled (implementations kept).
    InterlockedExchange(&g_initialized, 1);
    return JNI_TRUE;

    if (hasForbiddenJvmOptions(g_vm)) {
        violation(XORSTR(99, "LAUNCHER_AGENT_DETECTED"),
                  XORSTR(77, "Disallowed JVM agent or attach flag in launcher"));
    }
    std::string category;
    std::string details;
    if (!security::checkJvm(nullptr, category, details)) {
        violation(category.empty() ? XORSTR(99, "LAUNCHER_JVM_TAMPER") : category,
                  details.empty() ? XORSTR(77, "jvm.dll mismatch at launcher init") : details);
    }
    {
        const std::lock_guard<std::mutex> lock(g_textMutex);
        const bool own = g_ownText.capture(g_module);
        const bool jvm = g_jvmText.capture(GetModuleHandleW(XORSTR(79, L"jvm.dll").c_str()));
        if (!own || !jvm) {
            return JNI_FALSE;
        }
    }
    if (InterlockedCompareExchange(&g_initialized, 1, 0) == 0) {
        const HANDLE thread = CreateThread(nullptr, 0, watchThread, nullptr, 0, nullptr);
        if (thread != nullptr) {
            CloseHandle(thread);
        }
    }
    startAttestServer();
    return scan(true) ? JNI_TRUE : JNI_FALSE;
}

jboolean JNICALL checkRuntime(JNIEnv*, jclass) {
    // Vendor runtime guard checks disabled (scan() kept above).
    return JNI_TRUE;

    if (isViolated() || InterlockedCompareExchange(&g_initialized, 0, 0) == 0) {
        return JNI_FALSE;
    }
    return scan(true) ? JNI_TRUE : JNI_FALSE;
}

jboolean JNICALL verifyAuthenticodeNative(JNIEnv* env, jclass, jstring path) {
    // Vendor Authenticode check disabled (implementation kept below).
    (void)env;
    (void)path;
    return JNI_TRUE;

    if (env == nullptr || path == nullptr) {
        return JNI_FALSE;
    }
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) {
        return JNI_FALSE;
    }
    const std::string utf8 = chars;
    env->ReleaseStringUTFChars(path, chars);
    const int length = MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, utf8.c_str(), -1, nullptr, 0);
    if (length <= 1) {
        return JNI_FALSE;
    }
    std::wstring wide(static_cast<std::size_t>(length - 1), L'\0');
    MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, utf8.c_str(), -1, wide.data(), length);
    return security::verifyAuthenticode(wide.c_str()) == 0 ? JNI_TRUE : JNI_FALSE;
}

// Same scrambling as in the game: StringVeil only decrypts correctly while the guard is active.
jint JNICALL foldSeed(JNIEnv*, jclass, jint seed) {
    std::uint32_t h = static_cast<std::uint32_t>(seed) ^ 0xA17C3F59U;
    h *= 0x85EBCA6BU;
    h ^= h >> 13;
    h *= 0xC2B2AE35U;
    h ^= h >> 16;
    if (InterlockedCompareExchange(&g_initialized, 0, 0) == 0 || isViolated()) {
        h ^= 0x51A7BEEFU;
    }
    return static_cast<jint>(h);
}

}  // namespace zelesta::launcher
