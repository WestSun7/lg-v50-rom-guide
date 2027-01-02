# LG V50 지문 인식 (LineageOS 24)

**한국어** | [English](README.en.md)

LG V50 ThinQ(LM-V500N)의 비공식 LineageOS 24.0(Android 17)에 빠져 있는 지문 인식을 추가하는 zip과 그 소스입니다. 설치하면 지문을 등록하고 잠금을 풀 수 있습니다.

**다운로드:** [설치 zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/addons-2027.01.02/v50-fingerprint-fp2-install.zip) · [제거 zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/addons-2027.01.02/v50-fingerprint-fp2-uninstall.zip) · [통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)

**바로 가기:** [설치](#설치) · [안 될 때](#안-될-때) · [제거](#제거) · [시험 결과](#시험-결과)

> ROM 개발자나 LineageOS가 만든 것이 아닌 비공식 추가 파일입니다. 여기서 생긴 문제를 그분들에게 묻지 마세요. 폰 한 대에서만 시험했습니다.

## 설치

루팅은 필요 없고, 데이터는 지워지지 않습니다.

### 필요한 것

- LG V50 ThinQ(LM-V500N)와 [시험 환경](#시험-환경)에 적은 LineageOS 24.0
- LineageOS 리커버리
- PC, USB 케이블, [adb](https://developer.android.com/tools/releases/platform-tools). 폰에서 **USB 디버깅**을 켜 둡니다.
- 위의 설치 zip과 제거 zip
- 문제가 생겼을 때 쓸 ROM zip, 중요한 자료의 백업

받은 파일은 체크섬을 확인하세요. 결과가 릴리스의 `SHA256SUMS`와 같아야 합니다.

```
certutil -hashfile v50-fingerprint-fp2-install.zip SHA256
```

### 순서

1. zip을 받은 폴더에서 명령 창을 열고 실행합니다. 폰이 리커버리로 다시 켜집니다.

   ```
   adb reboot sideload
   ```

2. 폰에 sideload 화면이 나오면 실행합니다.

   ```
   adb sideload v50-fingerprint-fp2-install.zip
   ```

3. 폰에 서명 확인 실패(Signature verification failed) 경고가 나오면 **Yes**를 누릅니다. 직접 만든 zip이라 나오는 경고입니다.
4. 폰 화면을 봅니다.
   - `Done. Reboot system.`이 나오면 설치된 것입니다. **Reboot system now**로 재부팅합니다.
   - `ERROR`가 나오면 설치되지 않은 것입니다. [안 될 때](#안-될-때)를 보세요.
   - **Factory reset**과 **Format data**는 누르지 마세요. 데이터가 지워집니다.
5. 켜진 뒤 1분쯤 기다렸다가, 설정의 보안 메뉴에서 화면 잠금(PIN 등)을 만들고 지문을 등록합니다.
6. 화면을 끄고 뒷면 센서로 잠금이 풀리는지 봅니다.

### ROM을 업데이트한 뒤

ROM을 업데이트하면 지워집니다. 설치 zip을 같은 방법으로 다시 설치하세요.

## 안 될 때

**설치 중 `ERROR`가 나온 경우.** 설치하던 파일은 zip이 스스로 지웁니다. 재부팅하기 전에 리커버리에서 **Advanced → Enable ADB**를 누르고 기록을 저장하면 원인을 볼 수 있습니다.

```
adb pull /tmp/v50-fingerprint.log
```

`the ROM already has ...`나 `the ROM already declares ...`는 ROM에 지문 기능이 이미 들어 있다는 뜻입니다. 이 zip은 필요 없습니다.

**설치는 됐는데 설정에 지문이 없는 경우.** 기록을 봅니다.

```
adb logcat -b all -d | findstr /i "fingerprint gf_hal goodix"
```

- `fingerprint module opened`: 센서가 열렸습니다.
- `fingerprint module did not open; reporting no sensor`: 센서를 열지 못했습니다. 다른 ROM이라면 아래 명령의 결과에 `tee_device`와 `fingerprint_device`가 모두 나와야 합니다. 없으면 그 ROM에서는 동작하지 않습니다.

  ```
  adb shell grep -E "hal_fingerprint_default.*(tee_device|fingerprint_device)" /vendor/etc/selinux/vendor_sepolicy.cil
  ```

[Issues](https://github.com/WestSun7/lg-v50-rom-guide/issues)에 기록을 올릴 때는 개인 정보가 없는지 먼저 확인하세요.

## 제거

```
adb reboot sideload
adb sideload v50-fingerprint-fp2-uninstall.zip
```

**제거 zip은 아직 폰에서 실행해 본 적이 없습니다.** 안 되면 ROM zip을 데이터 삭제 없이 다시 설치하세요. 이때 따로 설치한 다른 추가 파일도 지워질 수 있습니다. 폰이 부팅되지 않을 때는 버튼으로 리커버리에 들어가 같은 순서로 하면 됩니다.

## 시험 결과

| 항목 | 결과 |
|---|---|
| 지문 등록과 잠금 해제 | 됨 |
| 재부팅한 뒤 잠금 해제 | 됨 |
| 인식 속도 | 약 0.1초, 10번 중 10번 인식. 화면이 켜지는 시간은 뺀 값 |
| 이전 시험판(fp1) 위에 설치 | 됨. 시험한 폰은 이 방법으로 설치함 |
| fp1 없이 처음 설치 | 폰에서 시험 안 함 |
| 제거 zip | 폰에서 시험 안 함 |
| 다른 모델, 다른 ROM 빌드 | 시험 안 함 |
| 은행 앱 등 앱의 지문 인증 | 확인한 기록 없음 |

### 시험 환경

| 항목 | 값 |
|---|---|
| 시험한 날 | 2026-12-31 |
| 폰 | LG V50 ThinQ, LM-V500N (`flashlmdd`) |
| ROM | [LineageOS 24.0 비공식, pipecitooficial, 2026-12-30 핫픽스](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) |

### 알려진 문제

보안 영역 서비스(`qseecomd`)가 `/mnt/vendor/persist-lg/goodix`에 쓰는 것을 ROM의 SELinux 규칙이 막습니다. 지금까지 눈에 띄는 영향은 없었습니다. 이 zip은 SELinux 규칙을 바꾸지 않습니다.

## 무엇을 설치하나

ROM에는 LG의 지문 라이브러리가 있지만, 그것을 Android에 연결하는 서비스가 없습니다. 이 zip은 현재 슬롯의 `/vendor`에 파일 5개를 새로 넣습니다. 이미 있는 파일은 고치지 않고, LG의 파일은 들어 있지 않습니다.

| 위치 (`/vendor`) | 역할 |
|---|---|
| `bin/hw/android.hardware.biometrics.fingerprint-service.lineage` | 지문 서비스 |
| `etc/init/android.hardware.biometrics.fingerprint-service.lineage.rc` | 부팅 때 서비스 시작 |
| `etc/vintf/manifest/android.hardware.biometrics.fingerprint-service.lineage.xml` | 시스템에 지문 HAL 등록 |
| `etc/permissions/android.hardware.fingerprint.xml` | 지문 기능 선언 |
| `etc/v50-fingerprint-addon` | 설치 표시 |

### LineageOS 원본과 다른 점

- 센서가 안 열리면 최대 3번 시도하고, 그래도 안 되면 "센서 없음"으로 답합니다.
- 등록에 쓰는 인증 토큰의 버전을 직접 넣고, 형식이 맞지 않는 토큰은 거부합니다.
- 여러 번 틀려 잠긴 동안에는 센서를 켜지 않습니다.
- 센서 위치의 기본값이 뒷면(`rear`)입니다.

전체 차이는 [changes-from-upstream.patch](changes-from-upstream.patch)에 있습니다.

## 빌드

Linux, Android NDK(릴리스는 r30), Android SDK build-tools 37의 `aidl`, 그리고 LineageOS `lineage-24.0` 브랜치의 저장소 4개가 필요합니다. 한 폴더에 아래 이름으로 받습니다.

| 폴더 | 저장소 |
|---|---|
| `hi` | [android_hardware_interfaces](https://github.com/LineageOS/android_hardware_interfaces/tree/lineage-24.0) |
| `fn` | [android_frameworks_native](https://github.com/LineageOS/android_frameworks_native/tree/lineage-24.0) |
| `hh` | [android_hardware_libhardware](https://github.com/LineageOS/android_hardware_libhardware/tree/lineage-24.0) |
| `sc` | [android_system_core](https://github.com/LineageOS/android_system_core/tree/lineage-24.0) |

```
NDK=<ndk> AIDL=<build-tools>/aidl AOSP=<위 폴더> bash build.sh out
bash zip/pack.sh out/android.hardware.biometrics.fingerprint-service.lineage zip/upstream/feature.xml out fp2
```

## 라이선스

[Apache License 2.0](LICENSE). 출처는 [NOTICE.md](NOTICE.md)에 있습니다. LG, Goodix, LineageOS와 관련 없는 비공식 프로젝트이며, 설치의 책임은 직접 하는 사람에게 있습니다.
