# 03. 커널

> **자체 제작은 2026-12-31부터 멈춘 상태입니다.** 아래 계획은 그대로 둔 것이며, 지금 쓰는 구성은 [00](00-status.md)에 있습니다.

## 무엇으로 만드나

| 항목 | 선택 |
|---|---|
| 출발점 | `rainbowdashh/android_kernel_lge_sm8150` `lineage-23.2` `3f945568a28c` (4.14.357-openela) |
| 보안 패치 | OpenELA 4.14.357까지 들어 있음. 이후 버전은 `openela/kernel-lts` `linux-4.14.y`에서 가져옴 |
| Android 17 백포트 | LineageOS `xiaomi_sm8150`, `oneplus_sm8150`의 `lineage-24.0`에서 빠진 커밋을 cherry-pick |
| 루트 | KernelSU-Next `legacy` `aff55cb161b4` |
| 은닉 | SUSFS. 버전 미정(아래) |
| 설정 | `vendor/lineageos_flash_defconfig` |
| 컴파일러 | Android Clang 20.0.0 (`clang-r547379`), `LLVM=1 LLVM_IAS=1` |

PityKernel은 참고만 하고 코드를 복사하지 않습니다.

### 왜 공식 22.2가 아니라 이 브랜치인가

23.2 브랜치는 공식 22.2의 마지막 커밋(`d4f335e13d73`) 바로 위에 이어집니다 **[소스]**.

| 커밋 | 내용 |
|---|---|
| `c714b95a` | `struct sched_param`을 uapi 밖으로 이동 |
| `a3f8f9fd`, `f03b4d6e` | LineageOS `qcom_sm8150` `lineage-20` 병합. BPF, `MREMAP_DONTUNMAP` 등이 여기서 들어옴 |
| `23d36802` | 삭제된 시간 API를 LG 드라이버에서 교체 |
| `7e94aaf8` | USB 시리얼 콘솔 켜기. **우리 커널에는 필요 없음** |
| `fa4a3ebb` | `mh2lm`용 대역폭 제한 설정 |
| `3f945568` | 꺼진 상태 충전 화면 밝기 유지 |

`7e94aaf8`의 커널 명령줄 변경(`keep_bootcon`, `loglevel=8`)은 `mh2lm`(G8X) 설정 파일에만 들어갑니다. V50의 `lineageos_flash_defconfig`는 22.2와 23.2가 **똑같습니다** **[소스]**. 다만 같은 커밋이 공용 시리얼 드라이버의 버튼 확인을 없애므로 되돌리는 편이 깔끔합니다.

## Android 17이 요구하는 것

| 요구 | 근거 | 할 일 |
|---|---|---|
| 커널 5.10 이상 | **[소스]** `NetBpfLoad.cpp`: "Android 25Q4 requires kernel 5.10", 실패 시 7 반환 | ROM의 `product.prop`에 `ro.bpf.kver_override=5.10.239` |
| 실제 5.10급 BPF | **[소스]** 공식 22.2에는 `btf.c`, `ringbuf.c`가 없고 23.2에는 있음 | 23.2에서 출발. 버전 값만 속이고 기능이 없으면 부팅에 실패할 것 **[추정]** |
| userfaultfd GC | **[소스]** `default_art_config.mk`의 `PRODUCT_ENABLE_UFFD_GC := true` | `MREMAP_DONTUNMAP`(23.2에 있음) + `CONFIG_USERFAULTFD=y` |
| VINTF FCM 레벨 7 | **[소스]** 24.0에 남은 가장 낮은 레벨이 7 | 기기 manifest를 7로 |
| 4.14 필수 설정 | **[소스]** LineageOS `android_kernel_configs`의 `t/android-4.14/android-base.config` | 아래 표 |

### defconfig에서 바꿀 것

현재 값은 22.2와 23.2의 `lineageos_flash_defconfig`에서 읽었습니다 **[소스]**.

| 옵션 | 현재 | 목표 | 이유 |
|---|---|---|---|
| `CONFIG_USERFAULTFD` | 없음 | `y` | ART GC. Xiaomi 24.0도 켬 |
| `CONFIG_NET_CLS_MATCHALL` | 없음 | `y` | android-base 필수 |
| `CONFIG_NET_ACT_POLICE` | 없음 | `y` | 〃 |
| `CONFIG_NET_ACT_BPF` | 없음 | `y` | 〃 |
| `CONFIG_RD_LZ4` | 꺼짐 | `y` | 〃 |
| `CONFIG_ANDROID_LOW_MEMORY_KILLER` | `y` | 끔 | 〃. PSI를 쓰는 사용자 공간 lmkd로 대체 |
| `CONFIG_EROFS_FS` | 꺼짐 | `y` | MindTheGapps 17.0.0의 Play 서비스가 EROFS 이미지 ([09](09-known-issues.md#erofs와-mindthegapps)) |
| `CONFIG_TMPFS_XATTR` | 없음 | `y` | SUSFS와 모듈 마운트 **[조사]** |
| `CONFIG_IOMMU_DEBUG`, `CONFIG_IOMMU_DEBUG_TRACKING` | `y` | 끔 | 디버그 부하 |

이미 켜져 있으니 유지할 것: `PSI`, `MEMCG`, `BPF_SYSCALL`, `BPF_JIT`, `BPF_JIT_ALWAYS_ON`, `CGROUP_BPF`, `ANDROID_BINDERFS`, `INCREMENTAL_FS`, `FS_VERITY`, `OVERLAY_FS`, `KALLSYMS_ALL`, `ASHMEM`.

VoLTE의 IPsec용으로 유지할 것: `XFRM_USER`, `INET_ESP`, `INET6_ESP`, `NET_KEY`, `CRYPTO_CBC`, `CRYPTO_HMAC`, `CRYPTO_SHA1`, `CRYPTO_AES`.

PityKernel은 `MEMCG`와 `PSI`를 끄고 Simple LMK를 씁니다. Android 17용 커널에서는 따라 하지 마세요. 사용자 공간 lmkd가 PSI를 씁니다.

## 빌드

Ubuntu/Mint 24.04 계열에서 `bison flex device-tree-compiler lz4 cpio libelf-dev libssl-dev m4`가 필요합니다. Clang은 AOSP prebuilts의 `clang-r547379`를 씁니다.

```bash
git clone -b lineage-23.2 https://github.com/rainbowdashh/android_kernel_lge_sm8150 kernel
git -C kernel switch -c v50/lineage-24.0
KERNEL_SRC=kernel CLANG_DIR=/path/to/clang-r547379 ./scripts/build-kernel.sh
```

[build-kernel.sh](../scripts/build-kernel.sh)는 실제 작업에 쓰는 스크립트에서 PC별 경로를 뺀 것입니다. 이렇게 바꾼 뒤에는 문법 검사만 했습니다. 원래 스크립트로는 2026-12-31에 아래 상태의 소스가 `Image.gz dtbs modules`까지 오류 없이 끝났습니다.

- 출발점: 23.2 `3f945568a28c` + 24.0 참고 커널에서 고른 커밋(정리를 마치지 않아 공개하지 않음)
- KernelSU, SUSFS, defconfig 변경은 아직 없음
- 부팅은 시험하지 않음

LineageOS 소스 안에서 빌드하면 `vendor/lineage/config/BoardConfigKernel.mk`가 `LLVM=1 LLVM_IAS=1`을 강제하고, `TARGET_KERNEL_CLANG_VERSION`을 정하지 않으면 AOSP 기본 Clang을 씁니다. 조사 보고서는 Clang 22에서 `techpack/audio`에 오류가 난다고 적었습니다(`wcd9xxx-core.c`의 `const`, `usf.c`의 초기화) **[조사]**.

### 백포트 cherry-pick 방법

1. `xiaomi`와 `oneplus`의 `lineage-24.0`을 원격으로 추가하고 가져옵니다.
2. 제목으로 비교해 우리 브랜치에 없는 커밋만 고릅니다.
3. 오래된 순서로 적용합니다. 다른 기기 전용 커밋은 뺍니다.
4. 충돌 해결을 재사용하도록 `git config rerere.enabled true`를 켭니다.
5. 묶음마다 빌드합니다.

## KernelSU-Next와 SUSFS

아직 합치지 않았습니다.

- `legacy` 브랜치를 씁니다. `dev`는 최신 커널용입니다.
- **반드시 수동 훅**(`CONFIG_KSU_MANUAL_HOOK=y`)을 씁니다. Kconfig 설명에 따르면 kprobes 훅은 5.10 미만에서 쓰지 말라고 돼 있고, syscall table 훅은 4.17 이상이 필요합니다 **[소스]**. 훅을 넣지 않으면 Kbuild가 `No hooks were defined`로 빌드를 멈춥니다.
- 훅을 넣을 곳: `kernel/reboot.c`, `fs/exec.c`, `fs/open.c`, `fs/stat.c`, `fs/read_write.c`, `drivers/input/input.c` **[조사]**
- 매니저 앱 서명은 빌드 변수로 정합니다 **[소스]** `kernel/Kbuild`: `KSU_NEXT_MANAGER_SIZE`, `KSU_NEXT_MANAGER_HASH`(기본값은 공식 매니저). 자체 매니저를 쓰려면 이 둘을 우리 인증서 값으로 바꿉니다.

### SUSFS 버전 선택

| 후보 | 장점 | 단점 |
|---|---|---|
| 공식 `susfs4ksu` `kernel-4.14` (1.5.5) | 공식 패치 | 2025-02에서 멈춤. 최신 KernelSU-Next와 맞지 않을 수 있음 |
| `sidex15`의 `OpenELA-4.14.y-susfs` (2.3.0) | 같은 LG SM8150, KernelSU-Next와 묶여 있음 | 아래 버그를 고쳐야 함. KernelSU는 `sidex15/KernelSU-Next`의 `next-susfs-experimental`을 씀 |

2.3.0을 쓸 때 고칠 것:

1. **[소스]** `include/linux/susfs.h:72` `KSTAT_SPOOF_CTIME_TV_SEC (1 < 8)`를 `(1 << 8)`로. 지금은 값이 1이 됩니다.
2. **[소스]** `mm/memory.c`의 `__access_remote_vm()`이 `mmap_sem`을 잡기 전에 `find_vma()`를 부르고, 반복문 안에서 `vma`를 `get_user_pages_remote()`가 돌려준 값으로 이어 씁니다. 잠금 안으로 옮기고 주소마다 다시 찾아야 합니다.
3. **[조사]** 23.2 계열은 SELinux의 LSM blob 구조가 5.x 방식이라, 커널 버전 번호로 분기하는 KernelSU 코드가 옛 `cred->security`를 직접 읽으면 안 됩니다. `selinux_cred()`를 쓰게 고칩니다.
4. **[조사]** `fs/proc/task_mmu.c`, `fs/proc/cmdline.c`는 패치가 그대로 붙지 않아 손으로 옮겨야 합니다.

## 듀얼스크린 터치 모듈

`CONFIG_MODULE_SIG_FORCE=y`인데 듀얼스크린 터치 드라이버(`S3706`, `FT3518`)는 모듈입니다 **[소스]**. 그래서 `boot`만 바꾸는 커널 zip을 설치하면 `/vendor`에 있던 모듈의 서명이 맞지 않아 듀얼스크린 터치가 안 될 수 있습니다 **[추정]**.

해결 방향은 커널에 내장(`=y`)하는 것입니다. 두 파일 모두 `touch_module_init()`과 `touch_module_exit()`를 `static` 없이 정의하므로 **[소스]**, 그대로 내장하면 이름이 충돌합니다. 네 함수에 `static`을 붙이고, 다른 파일에서 부르지 않는지 확인하세요. `SW49106`은 defconfig에 있지만 Makefile에서 주석 처리돼 있습니다.

ROM과 함께 빌드하면 모듈도 같이 만들어지므로 이 문제는 없습니다.

## 설치용 zip

아직 만들지 않았습니다. 계획은 다음과 같습니다.

- 현재 슬롯의 `boot`를 백업하고, ramdisk와 보안 패치 날짜는 그대로 둔 채 `Image.gz`와 DTB만 바꿉니다(AnyKernel3 방식).
- 리커버리가 `boot` 안에 있으므로 ramdisk를 지우면 리커버리도 사라집니다.
- 리커버리는 zip을 실행하기 전에 `/data`를 해제할 수 있습니다. `/data`에 파일을 넣지 않거나, 마운트를 확인합니다 ([09](09-known-issues.md#pitykernel-zip의-data-파일)).
- `super`, `persist`, 모뎀, `metadata`, `userdata`는 건드리지 않습니다.
