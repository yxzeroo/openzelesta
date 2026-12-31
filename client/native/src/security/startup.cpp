#include "startup.h"

#include <jvmti.h>
#include <shellapi.h>

#include <string>

#include "shared/xorstr.h"
#include "anti_debug.h"
#include "shared/telemetry.h"

namespace zelesta::security {

namespace {

[[noreturn]] void quit() {
    TerminateProcess(GetCurrentProcess(), 0);
    ExitProcess(0);
}

bool startsWith(const std::string& text, const std::string& prefix) {
    return text.compare(0, prefix.size(), prefix) == 0;
}

bool takesValue(const std::wstring& option) {
    for (const wchar_t* known :
         {L"-cp", L"-classpath", L"--class-path", L"-p", L"--module-path", L"--upgrade-module-path", L"--add-modules",
          L"--limit-modules", L"--add-reads", L"--add-exports", L"--add-opens", L"--patch-module",
          L"--enable-native-access"}) {
        if (option == known) {
            return true;
        }
    }
    return false;
}

}  // namespace

void checkCommandLine() {
    int count = 0;
    wchar_t** const arguments = CommandLineToArgvW(GetCommandLineW(), &count);
    if (arguments == nullptr) {
        return;
    }

    const std::string prefixes[] = {
        XORSTR(83, "-javaagent:"),
        XORSTR(71, "-agentpath:"),
        XORSTR(49, "-agentlib:"),
        XORSTR(36, "-xrunjdwp:"),
        XORSTR(61, "-djava.system.class.loader="),
    };
    const std::string exact[] = {
        XORSTR(86, "-xdebug"),
        XORSTR(57, "-xrunjdwp"),
        XORSTR(37, "-djava.system.class.loader"),
        XORSTR(54, "-xx:+enabledynamicagentloading"),
        XORSTR(98, "-xx:-disableattachmechanism"),
        XORSTR(25, "-xverify:none"),
        XORSTR(77, "-xx:+allowredefinitiontoadddeletemethods"),
    };
    const std::string libraryPath = XORSTR(50, "-djava.library.path");

    bool found = false;
    for (int i = 1; i < count; ++i) {
        const std::wstring argument = arguments[i];
        // Everything from the main class on belongs to the game.
        if (argument.empty() || argument[0] != L'-' || argument == L"-jar" || argument == L"-m" ||
            argument == L"--module") {
            break;
        }
        if (takesValue(argument)) {
            ++i;
            continue;
        }

        std::string lower;
        for (const wchar_t c : argument) {
            const wchar_t l = c >= L'A' && c <= L'Z' ? static_cast<wchar_t>(c + 32) : c;
            lower.push_back(l < 0x80 ? static_cast<char>(l) : '?');
        }
        for (const std::string& prefix : prefixes) {
            found |= startsWith(lower, prefix);
        }
        for (const std::string& option : exact) {
            found |= lower == option;
        }
        found |= startsWith(lower, libraryPath);
    }
    LocalFree(arguments);

    if (found) {
        report(XORSTR(97, "AGENT_DETECTED"), XORSTR(63, "Foreign JVM instrumentation in process command line"));
        quit();
    }
}

void checkJvmtiAccess(JavaVM* vm) {
    if (vm == nullptr) {
        return;
    }
    if (isJavaAttachPipeActive()) {
        report(XORSTR(99, "JAVA_ATTACH_BLOCKED"), XORSTR(77, "Java attach listener pipe active"));
        quit();
    }

    static jvmtiEnv* const jvmti = [vm]() -> jvmtiEnv* {
        jvmtiEnv* env = nullptr;
        if (vm->GetEnv(reinterpret_cast<void**>(&env), JVMTI_VERSION_1_1) != JNI_OK || env == nullptr) {
            return nullptr;
        }
        env->SetEventNotificationMode(JVMTI_DISABLE, JVMTI_EVENT_CLASS_FILE_LOAD_HOOK, nullptr);
        return env;
    }();
    if (jvmti == nullptr) {
        return;
    }
    jvmtiCapabilities capabilities = {};
    if (jvmti->GetCapabilities(&capabilities) != JVMTI_ERROR_NONE) {
        return;
    }
    if (capabilities.can_generate_all_class_hook_events || capabilities.can_generate_early_class_hook_events ||
        capabilities.can_retransform_classes || capabilities.can_get_bytecodes || capabilities.can_pop_frame ||
        capabilities.can_redefine_classes || capabilities.can_access_local_variables ||
        capabilities.can_force_early_return) {
        report(XORSTR(99, "JVMTI_DUMP_ATTEMPT"), XORSTR(77, "Rogue JVMTI capabilities active"));
        quit();
    }
}

}  // namespace zelesta::security
