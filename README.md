# LG V50 ThinQ ROM 가이드

**한국어** | [English](README.en.md)

LG V50 ThinQ(`flashlmdd`)에서 LineageOS 24.0을 쓰는 데 필요한 추가 기능 zip(VoLTE·지문·카메라 무음·5G 로고 LED 끄기·부트로더 경고 제거)과 설치 방법, 커널 정보, 그리고 다음 버전을 만들 AI와 개발자를 위한 기술 문서를 한곳에 모은 저장소입니다. 기준일은 2027-01-02입니다.

## 한눈에 보는 다운로드 (Releases)

모든 설치 zip과 패치 도구는 **[최신 통합 릴리스(Releases)](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)**에서 한 번에 내려받을 수 있습니다.

| 기능 | 설치 파일 (Releases) | 설치 방식 | 루팅 | 원복 / 제거 |
|---|---|---|---|---|
| **VoLTE** (통화·문자·MMS) | `v50-volte-los24-a17.4-install.zip` | 리커버리 `adb sideload` | 불필요 | `v50-volte-los24-a17.4-uninstall.zip` |
| **지문 인식** | `v50-fingerprint-fp2-install.zip` | 리커버리 `adb sideload` | 불필요 | `v50-fingerprint-fp2-uninstall.zip` |
| **카메라·스크린샷 무음** | `V50-camera-screenshot-mute-v1.0.zip` | KernelSU Manager 모듈 | 필요 | 모듈 끄기/삭제 후 재부팅 |
| **뒷면 5G 로고 불 끄기** | `V50-5G-logo-light-off-v1.0.zip` | KernelSU Manager 모듈 | 필요 | 모듈 끄기/삭제 후 재부팅 |
| **부트로더 주황 경고 제거** | `V50-bootwarn-off-v1.0.zip` + `patch_boot_qem.py` | KernelSU 모듈 + `boot_a` 1바이트 패치 | 필요 | 모듈 끄기/삭제 또는 `restore.ps1` |

> **참고:** VoLTE와 지문 zip은 ROM을 업데이트하면 지워지므로 업데이트 뒤 다시 설치해야 합니다. 부트로더 경고 제거를 쓰는 상태에서 새 커널(`boot.img`)을 올리면 `patch_boot_qem.py`로 다시 1바이트 패치를 적용해야 합니다.

---

## 1. VoLTE 설치 (루팅 불필요)

LineageOS 24.0을 쓰는 LM-V500N에서 LTE 통화, 문자, 사진 문자(MMS)가 되게 하는 리커버리용 zip입니다. AOSP 공개 테스트 키로 서명된 Android 17 ROM 전용이며 공식 LineageOS에는 맞지 않습니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) 또는 [lg-v50-volte a17.4](https://github.com/WestSun7/lg-v50-volte/releases/tag/a17.4)에서 `v50-volte-los24-a17.4-install.zip` 내려받기
- **주의:** **긴급전화(112·119)가 안 될 수 있습니다.** 이 앱은 긴급전화를 처리하지 않고 3G에 맡깁니다. 긴급번호로 시험하지 마세요.

### 설치 순서

1. PC에서 zip을 받은 폴더를 열고 실행:
   ```bash
   adb reboot sideload
   adb sideload v50-volte-los24-a17.4-install.zip
   ```
2. 폰 화면에 서명 경고가 나오면 **Yes** 선택
3. `Done. Reboot system.`이 나오면 재부팅 (`ERROR`가 나오면 재부팅하지 말 것)
4. 부팅 후 **joan IMS** 앱을 열어 권한 허용(특히 마이크), 비행기 모드를 켰다 끄기
5. 상태바에 LTE가 안 보이면 비행기 모드를 한 번 더 켰다 끄기

- 자세한 안내: [lg-v50-volte 설치 방법](https://github.com/WestSun7/lg-v50-volte#설치) · [증상별 대처](volte/los24-addon/INSTALL.md) · [해결 과정](volte/los24-addon/README.md#어떻게-해결했나)

---

## 2. 지문 인식 설치 (루팅 불필요)

ROM에 빠져 있는 지문 인식을 추가하는 리커버리용 zip입니다. 데이터는 지워지지 않습니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) 또는 [lg-v50-fingerprint fp2](https://github.com/WestSun7/lg-v50-fingerprint/releases/tag/fp2)에서 `v50-fingerprint-fp2-install.zip` 내려받기

### 설치 순서

1. PC에서 zip을 받은 폴더를 열고 실행:
   ```bash
   adb reboot sideload
   adb sideload v50-fingerprint-fp2-install.zip
   ```
2. 서명 경고가 나오면 폰에서 **Yes** 선택
3. `Done. Reboot system.`이 나오면 **Reboot system now**
4. 설정 → 보안 메뉴에서 PIN을 만들고 지문 등록

- 자세한 안내: [lg-v50-fingerprint 설치 방법](https://github.com/WestSun7/lg-v50-fingerprint#설치) · [안 될 때](https://github.com/WestSun7/lg-v50-fingerprint#안-될-때)

---

## 3. 커널 설치 (선택, 루팅 포함)

[PityKernel 포크](https://github.com/WestSun7/PityKernel)는 Pipe(pipecitooficial)님의 PityKernel v1.5를 바탕으로, 설치 zip에서 파일이 빠지는 문제를 고치고 Manager 앱에 영어와 한국어를 더한 비공식 버전입니다. VoLTE와 지문에는 필요 없지만, 아래 4~6번 KernelSU 모듈을 쓰려면 루팅된 커널이 필요합니다.

| 버전 | 상태 |
|---|---|
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | EROFS가 켜져 있음. **V50 한 대에서 확인함** (2027-01-01): 부팅, 앱 자동 설치, VoLTE 발신 통화와 문자, 지문 |

---

## 4. 카메라·스크린샷 무음 (KernelSU 모듈)

카메라 셔터음, 초점음, 동영상 녹화 시작/종료음, 스크린샷 소리를 없앱니다. `post-fs-data.sh`에서 `tmpfs`로 직접 bind mount하므로 메타모듈이 필요 없습니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) 또는 [camerasound 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/camerasound)의 `V50-camera-screenshot-mute-v1.0.zip` ([소스 및 설명](addons/camera-mute/README.md))
- **설치:** KernelSU Manager → **모듈** → **설치** → `V50-camera-screenshot-mute-v1.0.zip` 선택 후 재부팅
- **원복:** KernelSU Manager에서 모듈을 끄거나 삭제하고 재부팅

---

## 5. 뒷면 5G 로고 불 끄기 (KernelSU 모듈)

부팅할 때 켜지고 꺼지지 않는 뒷면 5G 로고 LED(`/sys/devices/virtual/lg_rgb_led/use_patterns/setting`)를 끕니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) 또는 [lightoff 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/lightoff)의 `V50-5G-logo-light-off-v1.0.zip` ([소스 및 설명](addons/logo-light-off/README.md))
- **설치:** KernelSU Manager → **모듈** → **설치** → `V50-5G-logo-light-off-v1.0.zip` 선택 후 재부팅
- **원복:** KernelSU Manager에서 모듈을 끄거나 삭제하고 재부팅

---

## 6. 부트로더 주황 경고 화면 제거 (KernelSU 모듈 + `boot_a` 1바이트 패치)

부팅할 때마다 뜨는 **"Your device software cannot be checked for corruption. Lock the bootloader."** 주황 경고 화면과 5초 대기를 건너뜁니다. 서명된 `abl_a`나 `raw_resources_a`는 건드리지 않고, `ftm` 파티션의 QEM 플래그(`0x3000` = `0x01`)를 사용하며, 커널 1바이트 패치(`androidboot.mode=` → `androidboot.modx=`)와 KernelSU `post-fs-data.sh`(`resetprop -n ro.bootmode unknown`)로 커널 충전 드라이버(`A_N`)와 USB/ADB를 원래 일반 모드로 유지합니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) 또는 [bootwarn-off-v1.0 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/bootwarn-off-v1.0)의 `V50-bootwarn-off-v1.0.zip`, `patch_boot_qem.py`, `restore.ps1` ([상세 원리 및 가이드](addons/bootwarn-off/README.md))

### 설치 순서 (슬롯 `_a` 기준)

1. **원본 `boot_a`·`ftm` 백업** (PC, PowerShell + Python 3):
   ```powershell
   python -c "import subprocess; open('boot_a_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/boot_a bs=4096 2>/dev/null']))"
   python -c "import subprocess; open('ftm_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/ftm bs=4096 2>/dev/null']))"
   ```
2. **KernelSU 모듈 먼저 설치** (USB `factory` 모드 전환 방지):
   - KernelSU Manager에서 `V50-bootwarn-off-v1.0.zip` 설치 (또는 `adb push` 후 `"/data/adb/ksud module install /data/local/tmp/V50-bootwarn-off-v1.0.zip" | adb shell su`)
3. **`boot_a` 1바이트 패치 후 플래싱**:
   ```powershell
   python patch_boot_qem.py boot_a_orig.img boot_a_no_qem.img
   adb push boot_a_no_qem.img /data/local/tmp/boot_a_no_qem.img
   "dd if=/data/local/tmp/boot_a_no_qem.img of=/dev/block/by-name/boot_a bs=4096; sync; rm -f /data/local/tmp/boot_a_no_qem.img" | adb shell su
   ```
4. **재부팅**:
   - 그대로 재부팅하면 첫 부팅 때 모듈이 `ftm` QEM=`0x01`을 자동 기록하고 **그다음 부팅부터** 경고가 사라집니다.
   - 첫 재부팅부터 바로 적용하려면 재부팅 직전에 아래 명령을 한 번 실행합니다:
     ```powershell
     "printf '\001' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc; sync" | adb shell su
     ```
- **참고:** 전원 OFF 상태에서 충전기를 꽂으면 충전 화면 대신 바로 안드로이드로 부팅됩니다. 슬롯 `_b`로 전환하는 OTA 전에는 모듈을 끄거나 `restore.ps1`로 원복하세요.
- **원복:** KernelSU Manager에서 모듈을 끄거나 삭제 후 재부팅하면 `ftm` QEM이 자동으로 `0x00`으로 복구됩니다. `boot_a` 원본까지 완전 원복하려면 `restore.ps1`을 실행하세요.

---

## 다른 일

| 하려는 일 | 볼 곳 |
|---|---|
| 폰에 ROM 설치 | [ROM 개발자의 XDA 글](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)의 순서를 따르고, 먼저 [알려진 문제](#알려진-문제)를 읽으세요 |
| VoLTE 소스와 시험 결과 보기 | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) |
| 지문 소스와 시험 결과 보기 | [lg-v50-fingerprint](https://github.com/WestSun7/lg-v50-fingerprint) |
| KernelSU 추가 모듈 소스 보기 | [addons/](addons) (`camera-mute`, `logo-light-off`, `bootwarn-off`) |
| VoLTE를 어떻게 해결했는지 보기 | [해결 과정](volte/los24-addon/README.md#어떻게-해결했나) |
| AI에게 ROM이나 커널 작업 맡기기 | [아래 문장](#ai에게-맡길-때)을 붙여 넣으세요 |

## 지금 되는 것

폰 한 대(LM-V500N), KT 알뜰폰 한 회선에서 확인했습니다. VoLTE·지문·추가 모듈은 위의 파일들을 설치했을 때의 결과입니다.

| 기능 | 상태 |
|---|---|
| LineageOS 24.0 부팅, LTE 데이터 | 됨 |
| VoLTE 통화, 문자, 사진 문자(MMS) | KT에서 됨. SKT와 LG U+는 시험 전 |
| 긴급전화(112·119) | **안 될 수 있음.** VoLTE 앱이 처리하지 않음. 긴급번호로 시험하지 마세요 |
| 구글 앱 | MindTheGapps 17.0.0은 이 ROM에서 문제가 있음 (아래). NikGapps core 사용 중 |
| 지문 등록과 잠금 해제 | 됨. 재부팅한 뒤에도 됨 |
| 카메라·스크린샷 무음 / 뒷면 5G 로고 LED 끄기 | 됨 (`v50_camera_mute`, `v50_logo_light_off`) |
| 부트로더 주황 경고 화면 제거 | 됨 (`v50_bootwarn_off` + `patch_boot_qem.py`). 커널/충전 `A_N` 일반 모드, USB/ADB 정상 확인 |
| 은행 앱 | 안 됨. 시험한 4개가 모두 루팅 안내를 띄우고 꺼짐. 아직 해결하지 못함 |
| 블루투스 통화 | 확인한 기록 없음 |

시험 환경: LM-V500N, [LineageOS 24.0 비공식 2026-12-30 핫픽스](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)(pipecitooficial, Android 17), [PityKernel v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1)(`4.14.357-openela-PityKernel+`, NikGapps core와 함께), KernelSU-Next, VoLTE 앱 a17.4, 지문 fp2, 카메라 무음 v1.0, 5G 로고 불 끄기 v1.0, 부트로더 경고 제거 v1.0. 자세한 값은 [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte#시험-환경)에 있습니다.

## 알려진 문제

ROM과 커널을 만들고 고쳐 온 개발자들 덕분에 V50에서 Android 17을 쓸 수 있습니다. 아래는 2026-12-30 ROM과 PityKernel v1.4에서 겪은 것입니다.

- **MindTheGapps 17.0.0을 넣으면 초기 설정이 멈출 수 있습니다.** 커널에 EROFS가 꺼져 있어 Play 서비스가 빠집니다. PityKernel v1.5와 v1.5-fork.1에서는 켜졌지만, MindTheGapps가 되는지는 시험하지 않았습니다.
- **PityKernel v1.4 zip을 설치해도 매니저 앱이 안 보일 수 있습니다.** `/data`에 넣는 파일이 저장되지 않습니다. 포크에서 고쳤습니다.
- **PityKernel v1.4에서 KernelSU 모듈이 부팅 때 실행되지 않습니다.** v1.5와 포크에서 고쳐졌습니다.
- **신호 막대가 1칸으로만 보입니다.** 표시만 그렇고 실제 신호는 좋았습니다.
- **부팅이 가끔 약 19초 길어집니다.** 대략 두 번에 한 번꼴이며 v1.4와 이전 포크에서 같았습니다.
- **부팅 뒤 가끔 3G에 붙습니다.** 그동안 VoLTE가 안 되며, 비행기 모드를 켰다 끄면 풀렸습니다.

원인과 확인 방법은 [09 기성 ROM에서 겪은 문제](docs/09-known-issues.md)에 있습니다.

## AI에게 맡길 때

> https://github.com/WestSun7/lg-v50-rom-guide 의 AGENTS.md를 먼저 읽고, docs/00-status.md에서 지금 상태를 확인한 뒤 작업해 줘.

자체 ROM과 커널 제작은 **지금 멈춘 상태**이고, 부팅해 본 적은 없습니다. 계획과 조사 내용은 다시 시작하거나 LineageOS 24.2, 25 같은 새 버전을 만들 때 쓰려고 그대로 두었습니다.

### 자체 제작 계획: 무엇으로 만드나

| 부분 | 바탕 | 더하는 것 | 상세 |
|---|---|---|---|
| ROM | LineageOS `lineage-24.0` | V50 기기 트리 22.2를 24.0에 맞게 수정, TheMuppets 블롭 | [04](docs/04-rom-port.md) |
| 커널 | V50용 Linux 4.14.357 OpenELA (`rainbowdashh`의 `lineage-23.2`) | LineageOS SM8150 24.0 커널의 백포트, KernelSU-Next `legacy`, SUSFS | [03](docs/03-kernel.md) |
| 매니저 앱 | 직접 제작 | 루트 권한 관리, SUSFS 설정 | [07](docs/07-root-banking.md) |
| VoLTE | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) (완성, 사용 중) | | [05](docs/05-volte.md) |

### 문서

| 문서 | 내용 |
|---|---|
| [00 현재 상태](docs/00-status.md) | 지금 쓰는 구성, 멈춘 작업, 다시 시작하는 순서 |
| [01 기기 정보](docs/01-device.md) | 하드웨어, 파티션, 부트로더 |
| [02 소스와 커밋](docs/02-sources.md) | 저장소, 브랜치, 확인한 커밋 |
| [03 커널](docs/03-kernel.md) | Android 17 요구 사항, 백포트, KernelSU, SUSFS |
| [04 ROM 포팅](docs/04-rom-port.md) | 기기 트리 변경, 블롭, 빌드 |
| [05 VoLTE](docs/05-volte.md) | 원리, KT에서 고친 문제, 통신사별 차이 |
| [06 느린 화면](docs/06-display-lag.md) | 30Hz처럼 느린 화면의 후보와 측정법 |
| [07 루트와 은행 앱](docs/07-root-banking.md) | 루트 은닉의 한계, 매니저 앱 계획 |
| [08 새 버전으로 올릴 때](docs/08-new-version.md) | 24.2, 25에서 먼저 볼 것 |
| [09 알려진 문제](docs/09-known-issues.md) | 지금 쓰는 ROM과 커널에서 겪은 문제 |

빌드에 쓰는 파일은 [manifests/](manifests), [scripts/](scripts), [volte/](volte), 추가 모듈 소스는 [addons/](addons)에 있습니다.

## 알림

플래시의 책임은 직접 하는 사람에게 있습니다. LG, LineageOS, 통신사와 관련 없는 비공식 문서입니다. 링크한 프로젝트에는 각자의 라이선스가 적용됩니다. VoLTE 파일의 출처와 라이선스는 [NOTICE](volte/NOTICE.md)에 있습니다.
