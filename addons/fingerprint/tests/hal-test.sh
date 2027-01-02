#!/bin/bash
# usage: NDK=.. AOSP=.. hal-test.sh <src dir> <build.sh out dir>   (mock sensor and binder, runs on the PC)
# Locals are filled with a pattern, so an uninitialised token field shows up.
P=$(cd "$(dirname "$0")/.." && pwd); SRC=$1; O=$2; A=$AOSP; B=$A/hi/biometrics/common; cd $(mktemp -d)
X=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/x86_64-linux-android35-clang++
I="-I$P/shim -I$SRC -I$SRC/include -I$O/gen -I$A/fn/libs/binder/ndk/include_platform -I$A/fn/libs/binder/ndk/include_cpp -I$A/hh/include_all -I$A/sc/libcutils/include -I$B/config/include -I$B/util/include"
ls $SRC/{CancellationSignal,Fingerprint,FingerprintConfig,LockoutTracker,Session}.cpp $B/config/Config.cpp $P/tests/{t,l,s}.cpp $(find $O/gen -name '*.cpp') | xargs -P4 -I{} sh -c "$X -std=c++20 -O0 -w -ftrivial-auto-var-init=pattern -D__ANDROID_VENDOR__ -include $P/shim/fpconfig.h $I -c {} -o \$(echo {}|md5sum|cut -c1-12).o"
$X -static *.o -Wl,--unresolved-symbols=ignore-all -o t && timeout 60 ./t; echo "exit $?"
