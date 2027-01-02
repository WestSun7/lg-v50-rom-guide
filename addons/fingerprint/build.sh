#!/bin/bash
# usage: NDK=... AIDL=<build-tools 37>/aidl AOSP=<dir with hi, fn, hh, sc checkouts of lineage-24.0> ./build.sh <outdir>
set -euo pipefail
S=$(cd "$(dirname "$0")" && pwd); O=$1; mkdir -p "$O/gen" "$O/stub"
T=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin; CXX="$T/aarch64-linux-android35-clang++"
K=$AOSP/hi/keymaster/aidl/aidl_api/android.hardware.keymaster/4
C=$AOSP/hi/biometrics/common/aidl/aidl_api/android.hardware.biometrics.common/4
F=$AOSP/hi/biometrics/fingerprint/aidl/aidl_api/android.hardware.biometrics.fingerprint/4
for d in $K $C $F; do
  "$AIDL" --lang=ndk --structured --stability=vintf --min_sdk_version=35 --version=4 --hash="$(tail -1 $d/.hash)" \
    -I $K -I $C -I $F -o "$O/gen" -h "$O/gen" $(find $d -name '*.aidl')
done
# Link stubs: the platform-only binder calls and hw_get_module are not in the NDK.
grep -oE '^ *A[A-Za-z]+_[A-Za-z0-9_]+;' "$AOSP/fn/libs/binder/ndk/libbinder_ndk.map.txt" | tr -d ' ;' | sort -u | sed 's/.*/void &(void){}/' > "$O/stub/b.c"
echo 'void hw_get_module(){}' > "$O/stub/h.c"
"$T/aarch64-linux-android35-clang" -shared -nostdlib -Wl,-soname,libbinder_ndk.so "$O/stub/b.c" -o "$O/stub/libbinder_ndk.so"
"$T/aarch64-linux-android35-clang" -shared -nostdlib -Wl,-soname,libhardware.so "$O/stub/h.c" -o "$O/stub/libhardware.so"
B=$AOSP/hi/biometrics/common
INC="-I$S/shim -I$S/src/include -I$O/gen -I$AOSP/fn/libs/binder/ndk/include_platform -I$AOSP/fn/libs/binder/ndk/include_cpp -I$AOSP/hh/include_all -I$AOSP/sc/libcutils/include -I$B/config/include -I$B/util/include"
FL="-std=c++20 -Os -ftrivial-auto-var-init=zero -fPIE -fvisibility=hidden -ffunction-sections -Wall -Wno-format -Wno-unused-parameter -D__ANDROID_VENDOR__ -DBINDER_STABILITY_SUPPORT -include $S/shim/fpconfig.h"
mkdir -p "$O/obj"; i=0; : > "$O/objs"
while read -r f; do i=$((i+1)); echo "$O/obj/$i.o" >> "$O/objs"; echo "$f $O/obj/$i.o"; done \
  < <(ls $S/src/*.cpp $B/config/Config.cpp; find "$O/gen" -name '*.cpp') > "$O/jobs"
xargs -P"$(nproc)" -L1 bash -c "$CXX $FL $INC -c \$0 -o \$1" < "$O/jobs"
N=android.hardware.biometrics.fingerprint-service.lineage
"$CXX" -pie -static-libstdc++ -Wl,--gc-sections -Wl,--build-id=none -s $(cat "$O/objs") -L"$O/stub" -lbinder_ndk -lhardware -llog -ldl -o "$O/$N"
"$T/llvm-readelf" -d "$O/$N" | grep NEEDED
