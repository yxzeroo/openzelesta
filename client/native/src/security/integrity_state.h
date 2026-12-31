#pragma once

namespace zelesta::security {

// "Poison" is the soft reaction to tampering: nothing stops, but the gameplay maths starts returning wrong
// results and the module gates close. The first reason is kept and printed once.
void poison(const char* reason);
void poison();
bool isTampered();
const char* tamperReason();

// The hard reaction: print a notice, then terminate from another thread.
void scheduleTermination();
[[noreturn]] void terminateNow();

}  // namespace zelesta::security
