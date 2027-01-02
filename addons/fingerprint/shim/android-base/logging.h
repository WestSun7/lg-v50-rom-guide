// Minimal stand-in for libbase logging, so the HAL needs no libbase from the ROM.
#pragma once
#include <android/log.h>
#include <cstdlib>
#include <sstream>
#define FP_TAG "android.hardware.biometrics.fingerprint-service.lineage"
namespace fpshim {
enum Sev { VERBOSE = 2, DEBUG = 3, INFO = 4, WARNING = 5, ERROR = 6, FATAL = 7 };
struct Msg {
    Sev s;
    std::ostringstream os;
    explicit Msg(Sev sev) : s(sev) {}
    ~Msg() {
        __android_log_write(s, FP_TAG, os.str().c_str());
        if (s == FATAL) abort();
    }
};
}  // namespace fpshim
#define LOG(sev) ::fpshim::Msg(::fpshim::sev).os
#define UNIMPLEMENTED(sev) LOG(sev) << "unimplemented: "
#define CHECK(c) \
    if (c) {     \
    } else       \
        LOG(FATAL) << "Check failed: " #c " "
