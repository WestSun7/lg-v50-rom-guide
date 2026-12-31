# 08. 새 안드로이드 버전으로 올릴 때

예: LineageOS 24.2, 25. 아래 순서로 보면 조사량이 크게 줄어듭니다.

## 1. 기존 작업이 있는지

이미 나온 비공식 ROM이 있는지 XDA에서 먼저 찾습니다. 24.0도 그렇게 찾은 ROM을 쓰고 있습니다. 있으면 [09](09-known-issues.md)의 문제가 남아 있는지 확인합니다.

```bash
for r in LineageOS/android_device_lge_flashlmdd LineageOS/android_device_lge_sm8150-common \
         LineageOS/android_kernel_lge_sm8150 LineageOS/android_hardware_lge \
         rainbowdashh/android_kernel_lge_sm8150 rainbowdashh/android_device_lge_sm8150-common \
         LineageOS/android_device_lge_sm7250-common \
         LineageOS/android_device_oneplus_sm8150-common LineageOS/android_device_xiaomi_sm8150-common \
         LineageOS/android_kernel_oneplus_sm8150 LineageOS/android_kernel_xiaomi_sm8150 \
         TheMuppets/proprietary_vendor_lge_flashlmdd TheMuppets/proprietary_vendor_lge_sm8150-common; do
  echo "== $r"; git ls-remote --heads https://github.com/$r | grep -E 'lineage-2[2-9]'
done
```

OnePlus와 Xiaomi SM8150에 새 버전 브랜치가 있으면 4.14 커널로도 가능하다는 가장 좋은 신호입니다. 없으면 먼저 그 이유를 찾습니다.

## 2. 커널 요구가 올라갔는지

| 볼 곳 | 볼 것 |
|---|---|
| `packages/modules/Connectivity` `bpf/loader/NetBpfLoad.cpp` | `requires kernel` |
| 같은 저장소 `bpf/headers/include/bpf/KernelUtils.h` | 버전별 최소 커널. 24.0 소스에 이미 Android 18은 5.15, 19는 6.1로 적혀 있음 **[소스]** |
| `system/bpf` `loader/bpfloader.rs` | `ro.bpf.kver_override`가 남아 있는지 |
| `hardware/interfaces` `compatibility_matrices/` | 가장 낮은 FCM 레벨. 24.0은 7 |
| `build` `target/product/default_art_config.mk` | GC 설정 |

FCM 7이 사라지거나 `kver_override`가 없어지면 LineageOS가 옛 기기를 어떻게 처리하는지 OnePlus, Xiaomi 트리에서 확인합니다.

## 3. 차이만 옮기기

1. OnePlus, Xiaomi `sm8150-common`과 LG `sm7250-common`의 이전 브랜치와 새 브랜치를 비교합니다. 제목으로 공통 변경만 추립니다.
2. V50 트리에 필요한 것만 커밋 단위로 옮깁니다.
3. 커널도 같은 방법으로 비교합니다 ([03](03-kernel.md#백포트-cherry-pick-방법)).
4. `hardware/lge`의 HAL 이름이 바뀌었는지 봅니다.
5. VoLTE 앱([lg-v50-volte](https://github.com/WestSun7/lg-v50-volte))을 새 `android.telephony.ims` API로 컴파일해 봅니다. 추가 zip은 ROM의 서명 키와 SDK 버전도 맞아야 합니다.
6. `m nothing`으로 설정 오류를 먼저 없애고, `bacon`을 빌드하고, 루트 없이 부팅합니다.

## 4. 기록

[00-status.md](00-status.md), [02-sources.md](02-sources.md)의 커밋, 겪은 오류와 해결을 고칩니다. 확인한 방법에 맞는 근거 표시를 붙입니다.
