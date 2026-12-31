#pragma once

#include <string>

namespace zelesta::stub {

// Decrypts app\launcher.zenc in memory and starts the bundled Java, which reads the jar from its standard input: it
// never exists on disk. Shows a message when that fails. Returns the exit code of this program.
int launchJava(const std::wstring& imageDirectory, const std::wstring& version);

}  // namespace zelesta::stub
