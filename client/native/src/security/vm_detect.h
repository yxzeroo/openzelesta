#pragma once

#include <string>

namespace zelesta::security {

struct VmCheck {
    bool detected = false;
    std::string reason;
};

VmCheck detectVirtualMachine();

}  // namespace zelesta::security
