# 04. ROM 포팅과 빌드

> **자체 제작은 2026-12-31부터 멈춘 상태입니다.** 아래 계획은 그대로 둔 것이며, 지금 쓰는 구성은 [00](00-status.md)에 있습니다.

## 준비

- LineageOS 위키는 21 이상에 메모리 64GB, 저장공간 400GB를 권합니다. 우리는 메모리 30GB, 16스레드 PC에서 진행하다 멈췄고, 전체 빌드가 끝나는지는 확인하지 못했습니다. 메모리가 적으면 스왑을 넉넉히 만들고 `m -j8`처럼 작업 수를 줄이세요.
- `--depth=1`로 받은 소스가 약 150GB였습니다.
- `git-lfs`가 필요합니다.
- **bash에서 실행하세요.** zsh에서 `build/envsetup.sh`를 불러오면 `lunch`가 `Cannot locate config makefile`로 실패했습니다.

## 소스 받기

```bash
mkdir lineage && cd lineage
repo init -u https://github.com/LineageOS/android.git -b lineage-24.0 --depth=1 --git-lfs --no-clone-bundle
mkdir -p .repo/local_manifests
cp <이 저장소>/manifests/*.xml .repo/local_manifests/
repo sync -c -j8 --no-tags --no-clone-bundle --optimized-fetch
```

[flashlmdd.xml](../manifests/flashlmdd.xml)은 22.2 기기 트리를 그대로 받습니다. 아래 변경을 하기 전에는 24.0에서 빌드되지 않습니다.

## 기기 트리에서 바꿀 것

모두 `device/lge/sm8150-common`입니다. "진행"의 ✓는 우리 작업 트리에 커밋이 있다는 뜻이고, 빌드 통과는 아닙니다. 커밋이 정리되면 소스를 따로 공개합니다.

| 진행 | 변경 | 근거 |
|---|---|---|
| ✓ | FCM `target-level`을 5에서 7로 (`manifest.xml`의 두 곳) | **[소스]** 24.0에 5, 6 매트릭스가 없음 |
| ✓ | `vendor/lineage/config/device_framework_matrix.xml`, 자체 `framework_compatibility_matrix.xml` 대신 `hardware/lge/vintf/device_framework_matrix.xml` | **[소스]** 23.2의 `936979a`, `hardware/lge` |
| ✓ | 없어진 패키지 제거: ANT+, `disable_configstore`, ContextHub 1.0 | **[소스]** 23.2의 `1d650d0`(ANT+), 나머지 **[조사]** |
| ✓ | Android 17에 맞는 빌드 플래그: `QTI_GPT_UTILS` bool, `power-libperfmgr` 네임스페이스, `libion` `legacy_impl` + `device/lineage/sepolicy/libion` | **[소스]** OnePlus 24.0, 23.2의 `459aa2f` |
| ✓ | 중복 sepolicy 정리. 대부분 `hardware/lge/sepolicy`로 옮겨졌고 `per_boot_file`은 플랫폼과 겹침 | **[조사]** |
| ✓ | 터치 HAL을 `vendor.lineage.touch-service.lge`로 | **[소스]** `hardware/lge/aidl/touch` |
| ✓ | 라디오를 `android.hardware.radio-service.lge`로 | **[소스]** `hardware/lge/aidl/radio` |
| ✓ | 블롭 수정 2개 (아래) | **[소스]** |
| 확인 | `product.prop`에 `ro.bpf.kver_override=5.10.239` | **[소스]** 23.2, OnePlus, Xiaomi 모두 설정 |
| 확인 | Health 2.1, SoundTrigger 2.1을 새 버전으로 | FCM 7이 받지 않음 **[조사]** |
| 확인 | `PRODUCT_OTA_ENFORCE_VINTF_KERNEL_REQUIREMENTS := false` | **[소스]** OnePlus 24.0이 사용 |
| 확인 | Android 17에 없는 오버레이 항목 제거 | **[조사]** 빌드 오류를 보고 하나씩 지움 |
| 확인 | `sepolicy/vendor/vendor_wcnss_service.te` 마지막 줄의 빠진 쉼표 | **[소스]** `r_dir_file(vendor_wcnss_service vendor_sysfs_slpi)` |

### 라디오 HAL 주의점

`hardware/lge`의 AIDL 라디오는 **[소스]** 다음이 모두 있어야 시작합니다. 하나라도 없으면 `CHECK`로 죽습니다.

- 슬롯마다 HIDL `IRadio@1.5`. 22.2 manifest는 1.4만 선언합니다. TheMuppets의 `libril-qc-hal-qmi.so`는 1.5를 참조합니다.
- `ILgeRadio@2.0`의 `lge_radio`, 두 번째 슬롯은 `lge_radio2`
- `vendor.lge.hardware.lgdata`

manifest에 `lge_radio2`와 `radio2_wifi`를 추가하세요. 23.2의 `6047d80`은 이 선언이 없을 때 생긴 오류 로그를 담고 있습니다. AIDL 인스턴스도 VINTF에 선언돼 있어야 서비스가 등록됩니다.

## 블롭

TheMuppets `lineage-22.2`를 씁니다. 저작권이 LG와 퀄컴에 있으므로 다른 저장소에 올리지 않습니다.

| 파일 | 처리 | 근거 |
|---|---|---|
| `vendor/lib64/vendor.lge.hardware.powerhint.rescontrol@2.0-common.so` | `x24`, `x25` 레지스터를 보존하는 바이너리 패치. 없으면 SIGSEGV | **[실기기-타인]** 23.2 `1861e87`의 `sig_replace`에 로그와 함께 있음 |
| `vendor/lib64/libdpps.so` | `libtinyxml2.so`를 `libtinyxml2-v34.so`로 | **[소스]** Xiaomi 24.0 `extract-files.py` |
| `vendor.lge.hardware.lgdata@1.0` | 블롭 제거. `hardware/lge`가 소스로 만들어 `partition is different` 오류가 남 | 우리 빌드에서 겪음 |

블롭을 직접 뽑으려면 국내판은 `V500NO40d`, 공통은 G8X `G850UM40c` 펌웨어가 기준입니다.

## 빌드

```bash
<이 저장소>/addons/volte/rom-integration/apply.sh "$PWD"     # VoLTE를 넣을 때
export LINEAGE_SRC=$PWD
<이 저장소>/scripts/build-rom.sh nothing                   # 설정 단계만 확인
<이 저장소>/scripts/build-rom.sh bacon                     # 전체 빌드
```

lunch 대상은 `lineage_flashlmdd-cp2a-userdebug`이고, 이 이름으로 설정 단계가 `PLATFORM_VERSION=17`까지 읽히는 것을 확인했습니다. 결과물은 `out/target/product/flashlmdd/`에 생깁니다. 전체 빌드는 아직 끝나지 않았습니다.

`apply.sh`는 `git am`을 쓰므로 git 사용자 이름과 이메일이 설정돼 있어야 합니다.

## 첫 부팅 때 볼 것

```bash
adb wait-for-device
adb logcat -b all | tee boot.log
adb shell dmesg | grep -iE 'bpf|avc|panic'
adb shell getprop ro.bpf.kver_override
```

| 증상 | 먼저 의심할 것 |
|---|---|
| `NetBpfLoad` 또는 `bpfloader` 오류 뒤 재부팅 | 커널 BPF 백포트, `kver_override` |
| `zygote`, `system_server` 반복 종료 | `CONFIG_USERFAULTFD`, 특권 권한 허용 목록 |
| `lge-radio-aidl` CHECK 실패 | 위 라디오 조건 |
| 화면은 나오는데 디스플레이 서비스가 죽음 | `libdpps` 수정 |

부팅 로그가 없으면 리커버리로 들어가 `/sys/fs/pstore`를 확인합니다.
