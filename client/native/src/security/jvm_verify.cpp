#include "jvm_verify.h"

#include <string>

#include "integrity_state.h"
#include "shared/telemetry.h"

namespace zelesta::security {

bool verifyJvm(const std::uint8_t* expectedSha256) {
    std::string category;
    std::string details;
    if (checkJvm(expectedSha256, category, details)) {
        return true;
    }
    if (!category.empty()) {
        report(category, details);
    }
    poison("JVM_DLL_VERIFY_FAILED");
    return false;
}

}  // namespace zelesta::security
