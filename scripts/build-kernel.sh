#!/usr/bin/env bash
# V50 커널 단독 빌드. 사용법:
#   KERNEL_SRC=<커널 소스> CLANG_DIR=<clang-r547379 폴더> ./build-kernel.sh [make 대상...]
# bison flex dtc lz4 cpio libelf-dev libssl-dev 가 시스템에 설치돼 있어야 합니다.
set -euo pipefail
: "${KERNEL_SRC:?커널 소스 폴더}" "${CLANG_DIR:?clang 폴더}"
KERNEL_SRC=$(cd "$KERNEL_SRC" && pwd)
export PATH="$CLANG_DIR/bin:$PATH" KBUILD_BUILD_USER=v50 KBUILD_BUILD_HOST=local
OUT=${OUT:-$PWD/out}; CFG=${CFG:-vendor/lineageos_flash_defconfig}
M=(make -C "$KERNEL_SRC" O="$OUT" ARCH=arm64 LLVM=1 LLVM_IAS=1
   CC=clang LD=ld.lld AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip
   HOSTCC=clang HOSTCXX=clang++ HOSTLD=ld.lld HOSTCFLAGS=-O2 HOSTLDFLAGS=-fuse-ld=lld
   CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi- CROSS_COMPILE_COMPAT=arm-linux-gnueabi-
   DTC_EXT="$(command -v dtc)")
mkdir -p "$OUT"
"${M[@]}" "$CFG"
[ $# -gt 0 ] || set -- Image.gz dtbs modules
"${M[@]}" -j"$(nproc)" "$@"
