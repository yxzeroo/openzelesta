#pragma once

#include <jni.h>
#include <windows.h>

namespace zelesta::security {

// Agents, debugger options or a library path override on the JVM's own command line end the game.
void checkCommandLine();

// Same for an attached tool: the attach pipe, or JVMTI capabilities that allow dumping or replacing classes.
void checkJvmtiAccess(JavaVM* vm);

// One tick per second; see watchdog.cpp.
DWORD WINAPI watchdogThread(LPVOID);

}  // namespace zelesta::security
