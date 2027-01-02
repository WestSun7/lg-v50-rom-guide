// Reads the same persist.vendor.fingerprint.* names as upstream's generated sysprop library.
#pragma once
#include <sys/system_properties.h>
#include <android-base/parseint.h>
#include <optional>
#include <string>
namespace android::fingerprint::lineage::FingerprintHalProperties {
inline std::optional<std::string> raw(const char* name) {
    char v[PROP_VALUE_MAX] = {};
    std::string full = std::string("persist.vendor.fingerprint.") + name;
    if (__system_property_get(full.c_str(), v) <= 0) return std::nullopt;
    return std::string(v);
}
inline bool put(const char* name, const std::string& v) {
    return __system_property_set((std::string("persist.vendor.fingerprint.") + name).c_str(),
                                 v.c_str()) == 0;
}
#define FP_STR(n)                                              \
    inline std::optional<std::string> n() { return raw(#n); } \
    inline bool n(const std::optional<std::string>& v) { return put(#n, v.value_or("")); }
#define FP_INT(n)                                  \
    inline std::optional<int32_t> n() {            \
        auto s = raw(#n);                          \
        int32_t i;                                 \
        if (!s || !::android::base::ParseInt(*s, &i)) return std::nullopt; \
        return i;                                  \
    }                                              \
    inline bool n(const std::optional<int32_t>& v) { return put(#n, v ? std::to_string(*v) : ""); }
#define FP_BOOL(n)                                 \
    inline std::optional<bool> n() {               \
        auto s = raw(#n);                          \
        if (!s) return std::nullopt;               \
        return *s == "true" || *s == "1";          \
    }                                              \
    inline bool n(const std::optional<bool>& v) { return put(#n, v ? (*v ? "true" : "false") : ""); }
FP_STR(type)
FP_STR(sensor_location)
FP_INT(sensor_id)
FP_INT(sensor_strength)
FP_BOOL(navigation_gesture)
FP_BOOL(detect_interaction)
}  // namespace android::fingerprint::lineage::FingerprintHalProperties
