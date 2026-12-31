# 02. 소스 저장소와 커밋

2026-12-31에 `git ls-remote`로 확인했습니다. 다시 작업할 때 새 커밋이 있는지 먼저 보세요.

## ROM

| 저장소 | 브랜치 | 커밋 | 용도 |
|---|---|---|---|
| [LineageOS/android](https://github.com/LineageOS/android) | `lineage-24.0` | `8600a0a3b8ec` | manifest. AOSP `android-17.0.0_r1` 기준 |
| 〃 | `lineage-24.2` | `a0d342085c2d` | 다음 분기 버전. 24.0이 부팅된 뒤에 검토 |
| [flashlmdd 기기 트리](https://github.com/LineageOS/android_device_lge_flashlmdd) | `lineage-22.2` | `fcd37bed4614` | 포팅 출발점. 공식 23, 24 브랜치 없음 |
| [sm8150-common](https://github.com/LineageOS/android_device_lge_sm8150-common) | `lineage-22.2` | `49f6801466c1` | 포팅 출발점. 공식 23, 24 브랜치 없음 |
| [hardware/lge](https://github.com/LineageOS/android_hardware_lge) | `lineage-24.0` | `9871ae2879ba` | LG용 AIDL HAL, sepolicy, VINTF |
| [TheMuppets flashlmdd 블롭](https://github.com/TheMuppets/proprietary_vendor_lge_flashlmdd) | `lineage-22.2` | `1eecca353930` | `vendor/lge/flashlmdd` |
| [TheMuppets common 블롭](https://github.com/TheMuppets/proprietary_vendor_lge_sm8150-common) | `lineage-22.2` | `7bfefdb03870` | `vendor/lge/sm8150-common` |

### 포팅할 때 비교할 트리

| 저장소 | 브랜치 | 커밋 | 볼 것 |
|---|---|---|---|
| [OnePlus sm8150-common](https://github.com/LineageOS/android_device_oneplus_sm8150-common) | `lineage-24.0` | `7a9f8a29172e` | 같은 SoC, 같은 4.14 커널의 공식 24.0 |
| [Xiaomi sm8150-common](https://github.com/LineageOS/android_device_xiaomi_sm8150-common) | `lineage-24.0` | `531ddfdcdeed` | 위와 같음 |
| [LGE sm7250-common](https://github.com/LineageOS/android_device_lge_sm7250-common) | `lineage-24.0` | `89f7a0655896` | 같은 LG 기기의 공식 24.0. HAL, VINTF, sepolicy 비교에 가장 가까움 |
| [rainbowdashh sm8150-common](https://github.com/rainbowdashh/android_device_lge_sm8150-common) | `lineage-23.2` | `97776e8498cf` | LG용 23.2. 22.2 위에 커밋 10개 |

rainbowdashh의 `android_device_lge_flashlmdd`는 공개돼 있지 않은 것으로 보입니다(조회 실패).

## 커널

| 저장소 | 브랜치 | 커밋 | 버전 / 용도 |
|---|---|---|---|
| [LineageOS lge_sm8150](https://github.com/LineageOS/android_kernel_lge_sm8150) | `lineage-22.2` | `d4f335e13d73` | 4.14.355. Android 17에 필요한 BPF 없음 |
| [rainbowdashh lge_sm8150](https://github.com/rainbowdashh/android_kernel_lge_sm8150) | `lineage-23.2` | `3f945568a28c` | 4.14.357. **자체 커널의 출발점** |
| [LineageOS qcom_sm8150](https://github.com/LineageOS/android_kernel_qcom_sm8150) | `lineage-20` | `4a6b6ab5a1e4` | 위 커널이 병합한 공통 커널 |
| [LineageOS xiaomi_sm8150](https://github.com/LineageOS/android_kernel_xiaomi_sm8150) | `lineage-24.0` | `3c22c2556e6e` | 24.0용 공식 4.14 커널. 백포트 비교 대상 |
| [LineageOS oneplus_sm8150](https://github.com/LineageOS/android_kernel_oneplus_sm8150) | `lineage-24.0` | `8921b8bd4d74` | 위와 같음 |
| [openela/kernel-lts](https://github.com/openela/kernel-lts) | `linux-4.14.y` | `1e6347375d08` | 4.14 보안 패치. 최신 4.14.357 |
| [sidex15 lge_sm8150](https://github.com/sidex15/android_kernel_lge_sm8150) | `OpenELA-4.14.y-susfs` | `929a8eac77d6` | 4.14.355에 SUSFS 2.3.0을 넣은 예 |
| [PityKernel](https://github.com/pipeprogamer89/PityKernel) | `main` | `2df9ab52463b` | **참고만. 코드 복사 금지** |
| [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) | `legacy` | `aff55cb161b4` | 구형 커널용 브랜치. UAPI v3.4.2 |
| [susfs4ksu](https://gitlab.com/simonpunk/susfs4ksu) | `kernel-4.14` | `77905b5a071e` | 공식 4.14 패치. 1.5.5에서 멈춤 |

## VoLTE

| 저장소 | 브랜치 | 커밋 | 용도 |
|---|---|---|---|
| [WestSun7/lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) | 태그 `a17.4` | `2051b8e6fb50` | **지금 쓰는 소스.** 아래를 V50과 Android 17에 맞게 고침 |
| [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) | `v50-korea` | `d2802993e668` | 원본. Apache-2.0 |
| [LineageOS generic-ims](https://github.com/LineageOS/android_hardware_lineage_generic-ims) | `lineage-24.0` | `12db0c061efb` | 예비안 |
| [Korean-LG-Universal-IMS](https://github.com/leodroid99/Korean-LG-Universal-IMS) | `main` | `49fb49a` | 참고. Android 11~16용, 라이선스 불명확 |
| [V50-IMS-VoLTE](https://github.com/xfy25/V50-IMS-VoLTE) | `main` | `d2547a7` | 참고. Android 14 전용, APatch 필요 |

## 읽을거리

- [LineageOS 빌드 안내](https://wiki.lineageos.org/devices/flashlmdd/build/), [설치 안내](https://wiki.lineageos.org/devices/flashlmdd/install/)
- [LineageOS 24.0 비공식 ROM 글](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) (지금 쓰는 ROM)
- [LineageOS 23.2 비공식 ROM 글](https://xdaforums.com/t/rom-unofficial-16-flashlmdd-lineageos-23-2-lg-v50-thinq-5g-2026-12-23.4814245/), [PityKernel 글](https://xdaforums.com/t/kernel-4-14-355-openela-flashlmdd-pitykernel-for-lg-v50-thinq-lineageos-22-2-v1-1.4812773/)
