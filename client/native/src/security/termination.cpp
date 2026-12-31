#include "termination.h"

#include "integrity_state.h"

namespace zelesta::security {

DWORD WINAPI terminationThread(LPVOID) {
    Sleep(GetTickCount() % 45000 + 25000);
    terminateNow();
}

}  // namespace zelesta::security
