#pragma once
#include <string>
#include <vector>
namespace android::base {
inline std::vector<std::string> Split(const std::string& s, const std::string& d) {
    std::vector<std::string> v;
    size_t b = 0, e;
    while ((e = s.find_first_of(d, b)) != std::string::npos) {
        v.push_back(s.substr(b, e - b));
        b = e + 1;
    }
    v.push_back(s.substr(b));
    return v;
}
inline std::string Join(const std::vector<std::string>& v, const std::string& sep) {
    std::string r;
    for (size_t i = 0; i < v.size(); i++) r += (i ? sep : "") + v[i];
    return r;
}
}  // namespace android::base
