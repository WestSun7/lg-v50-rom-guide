#pragma once
#include <charconv>
#include <string>
namespace android::base {
template <typename T>
bool ParseInt(const std::string& s, T* out) {
    auto r = std::from_chars(s.data(), s.data() + s.size(), *out);
    return !s.empty() && r.ec == std::errc() && r.ptr == s.data() + s.size();
}
}  // namespace android::base
