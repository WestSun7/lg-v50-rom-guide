# LG V50 ThinQ ROM 가이드

**한국어** | [English](README.en.md)

LG V50 ThinQ(`flashlmdd`)에서 LineageOS 24.0을 쓰는 데 필요한 추가 기능 zip(VoLTE·지문·카메라 무음·5G 로고 LED 끄기), 커널([PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2)) 연계 부트로더 경고 제거 방법, 그리고 다음 버전을 만들 AI와 개발자를 위한 기술 문서를 한곳에 모은 저장소입니다. 기준일은 2027-01-02입니다.

## 한눈에 보는 다운로드 (Releases)

추가 기능 zip은 **[최신 통합 릴리스(Releases)](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)**에서, 커널은 **[PityKernel 포크 Releases](https://github.com/WestSun7/PityKernel/releases/latest)**에서 내려받을 수 있습니다.

| 기능 | 설치 파일 (Releases) | 설치 방식 | 루팅 | 원복 / 제거 |
|---|---|---|---|---|
| **VoLTE** (통화·문자·MMS) | `v50-volte-los24-a17.4-install.zip` | 리커버리 `adb sideload` | 불필요 | `v50-volte-los24-a17.4-uninstall.zip` |
| **지문 인식** | `v50-fingerprint-fp2-install.zip` | 리커버리 `adb sideload` | 불필요 | `v50-fingerprint-fp2-uninstall.zip` |
| **커널** (KernelSU-Next · EROFS · 부트로더 경고 제거 지원) | [`PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip`](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) | 리커버리 `adb sideload` | 포함 | `fastboot flash boot_a/b` 원본 `boot.img` |
| **카메라·스크린샷 무음** | `V50-camera-screenshot-mute-v1.0.zip` | KernelSU Manager 모듈 | 필요 | 모듈 끄기/삭제 후 재부팅 |
| **뒷면 5G 로고 불 끄기** | `V50-5G-logo-light-off-v1.0.zip` | KernelSU Manager 모듈 | 필요 | 모듈 끄기/삭제 후 재부팅 |
| **부트로더 주황 경고 제거** (5초 대기 생략) | 별도 모듈 불필요 (`PityKernel v1.5-fork.2` 커널 내장) | 커널 설치 후 `ftm` 1회 설정 ([6번](#6-부트로더-주황-경고5초-대기-제거-선택-pitykernel-v15-fork2-연계)) | 1회 설정 시 필요 | `ftm` 오프셋 `12288` 0 초기화 |

> **참고:** VoLTE와 지문 zip은 ROM을 업데이트하면 지워지므로 업데이트 뒤 다시 설치해야 합니다.

---

## 1. VoLTE 설치 (루팅 불필요)

LineageOS 24.0을 쓰는 LM-V500N에서 LTE 통화, 문자, 사진 문자(MMS)가 되게 하는 리커버리용 zip입니다. AOSP 공개 테스트 키로 서명된 Android 17 ROM 전용이며 공식 LineageOS에는 맞지 않습니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)에서 `v50-volte-los24-a17.4-install.zip` 내려받기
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

- 자세한 안내: [VoLTE 상세 설치·시험 결과](addons/volte/README.md#설치) · [증상별 대처](addons/volte/TROUBLESHOOTING.md) · [해결 과정](addons/volte/README.md#어떻게-해결했나)

---

## 2. 지문 인식 설치 (루팅 불필요)

ROM에 빠져 있는 지문 인식을 추가하는 리커버리용 zip입니다. 데이터는 지워지지 않습니다.

- **파일:** [최신 통합 릴리스](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)에서 `v50-fingerprint-fp2-install.zip` 내려받기

### 설치 순서

1. PC에서 zip을 받은 폴더를 열고 실행:
   ```bash
   adb reboot sideload
   adb sideload v50-fingerprint-fp2-install.zip
   ```
2. 서명 경고가 나오면 폰에서 **Yes** 선택
3. `Done. Reboot system.`이 나오면 **Reboot system now**
4. 설정 → 보안 메뉴에서 PIN을 만들고 지문 등록

- 자세한 안내: [지문 상세 설치·시험 결과](addons/fingerprint/README.md#설치) · [안 될 때](addons/fingerprint/README.md#안-될-때)

---

## 3. 커널 설치 (선택, 루팅·부트로더 경고 제거 지원 포함)

[PityKernel 포크](https://github.com/WestSun7/PityKernel)는 Pipe(pipecitooficial)님의 PityKernel v1.5를 바탕으로, 설치 zip에서 파일이 빠지는 문제를 고치고 Manager 앱에 영어와 한국어를 더했으며, `v1.5-fork.2`부터는 **FTM `QEM=1` 부트로더 주황 경고 제거를 커널에서 직접 지원**하는 비공식 버전입니다. VoLTE와 지문에는 필요 없지만, 아래 4~5번 KernelSU 모듈이나 6번 부트로더 경고 제거를 쓰려면 설치해야 합니다.

| 버전 | 상태 |
|---|---|
| **[v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) (권장)** | `v1.5-fork.1`의 모든 기능 + **FTM `QEM=1` 부트로더 경고 제거 커널 내장** (`smem.c`, `devices_lge.c`, `cmdline.c` 패치로 별도 모듈 없이 USB/LTE/VoLTE 정상). **V50 한 대에서 확인함** (2027-01-02): 부팅, `SMEM_ID_VENDOR0` 초기화, USB ADB, KT LTE 데이터·IMS 연결 |
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | EROFS가 켜져 있음. **V50 한 대에서 확인함** (2027-01-01): 부팅, 앱 자동 설치, VoLTE 발신 통화와 문자, 지문 |

### 커널 설치 순서

1. ROM 원본 `boot.img`를 PC에 미리 보관 (되돌릴 때 필요)
2. [PityKernel v1.5-fork.2 릴리스](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2)에서 `PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip` 내려받기
3. PC에서 실행:
   ```bash
   adb reboot sideload
   adb sideload PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip
   ```
4. 재부팅 후 잠금 해제하면 약 1분 뒤 KernelSU-Next와 PityKernel Manager가 자동 설치됨 (`v1.5-fork.1` 위에도 그대로 설치 가능)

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

## 6. 부트로더 주황 경고(5초 대기) 제거 (선택, `PityKernel v1.5-fork.2` 연계)

부팅할 때 뜨는 `"Your device software cannot be checked for corruption"` 주황색 경고 화면과 5초 대기를 건너뜁니다.
[`PityKernel v1.5-fork.2`](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) 커널이 `ftm` `QEM=1`의 부작용 3가지(`SMEM_ID_VENDOR0` 모뎀 QEM 플래그, 커널 부트모드, `/proc/cmdline`의 `qem_56k`)를 부팅 초기에 직접 처리하므로 **별도 KernelSU 모듈이 필요 없습니다.**

### 전제 조건
- **반드시 [`PityKernel v1.5-fork.2`](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) 이상이 설치되어 있어야 합니다.** 패치되지 않은 커널에서 아래 명령을 실행하면 USB가 `factory` 모드로 바뀌고 LTE 망 등록이 막힙니다.

### 적용 순서 (최초 1회)

1. 3번 안내에 따라 **`PityKernel v1.5-fork.2`** 를 설치하고 정상 부팅 확인
2. `ftm` 파티션 백업 (권장):
   ```bash
   adb shell su -c "dd if=/dev/block/by-name/ftm of=/sdcard/ftm_backup.img bs=4096"
   ```
3. `ftm` 오프셋 `12288`(`0x3000`)을 `0x01`로 1회 설정 후 재부팅:
   ```bash
   adb shell su -c "printf '\001' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc && sync"
   adb reboot
   ```
4. 부팅 후 정상 적용 확인 (선택):
   ```bash
   adb shell su -c "dmesg | grep -E 'ignoring qem_56k|cleared LGE SMEM_ID_VENDOR0|BOOTMOD:'"
   ```
   `cleared LGE SMEM_ID_VENDOR0 qem (1 -> 0, sz=28)` 와 `->A_N` 이 보이면 정상입니다.

### 끄기 / 원복 (ROM 업데이트·다른 커널 설치 전 필수)

```bash
adb shell su -c "dd if=/dev/zero of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc && sync"
adb reboot
```

> **주의사항:**
> - **LineageOS OTA/업데이트나 패치 없는 순정 커널(`boot.img`)을 올리기 전에 반드시 위 끄기 명령으로 `ftm`을 `0`으로 원복하세요.** 원복하지 않고 패치 없는 커널로 부팅하면 USB가 `factory` 모드로 바뀌고 LTE가 잡히지 않습니다(그럴 경우 `PityKernel v1.5-fork.2`를 다시 플래싱하거나 리커버리/루트에서 위 끄기 명령을 실행하면 바로 복구됩니다).
> - `QEM=1` 상태에서는 전원이 꺼진 채 충전기를 꽂으면 충전 애니메이션 대신 바로 안드로이드로 부팅되며, 부트로더가 항상 `boot_a` 슬롯을 부팅합니다(LG `LinuxLoader.efi` 동작 특성).

---

## 다른 일

| 하려는 일 | 볼 곳 |
|---|---|
| 폰에 ROM 설치 | [ROM 개발자의 XDA 글](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)의 순서를 따르고, 먼저 [알려진 문제](#알려진-문제)를 읽으세요 |
| VoLTE 소스와 시험 결과 보기 | [addons/volte/](addons/volte/README.md) |
| 지문 소스와 시험 결과 보기 | [addons/fingerprint/](addons/fingerprint/README.md) |
| KernelSU 추가 모듈 소스 보기 | [addons/](addons) (`camera-mute`, `logo-light-off`) |
| VoLTE를 어떻게 해결했는지 보기 | [해결 과정](addons/volte/README.md#어떻게-해결했나) |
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
| 부트로더 언락 주황 경고(5초 대기) 제거 | 됨 ([PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) 커널 내장 + `ftm` `QEM=1` 1회 설정, 모듈 불필요, USB·KT LTE·IMS 정상) |
| 은행 앱 | 안 됨. 시험한 4개가 모두 루팅 안내를 띄우고 꺼짐. 아직 해결하지 못함 |
| 블루투스 통화 | 확인한 기록 없음 |

시험 환경: LM-V500N, [LineageOS 24.0 비공식 2026-12-30 핫픽스](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)(pipecitooficial, Android 17), [PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2)(`4.14.357-openela-PityKernel+`, NikGapps core와 함께), KernelSU-Next, VoLTE 앱 a17.4, 지문 fp2, 카메라 무음 v1.0, 5G 로고 불 끄기 v1.0. 자세한 값은 [addons/volte/README.md](addons/volte/README.md#시험-환경)에 있습니다.

## 알려진 문제

ROM과 커널을 만들고 고쳐 온 개발자들 덕분에 V50에서 Android 17을 쓸 수 있습니다. 아래는 2026-12-30 ROM과 PityKernel v1.4에서 겪은 것입니다.

- **MindTheGapps 17.0.0을 넣으면 초기 설정이 멈출 수 있습니다.** 커널에 EROFS가 꺼져 있어 Play 서비스가 빠집니다. PityKernel v1.5와 포크(`v1.5-fork.1`, `v1.5-fork.2`)에서는 켜졌지만, MindTheGapps가 되는지는 시험하지 않았습니다.
- **PityKernel v1.4 zip을 설치해도 매니저 앱이 안 보일 수 있습니다.** `/data`에 넣는 파일이 저장되지 않습니다. 포크에서 고쳤습니다.
- **PityKernel v1.4에서 KernelSU 모듈이 부팅 때 실행되지 않습니다.** v1.5와 포크에서 고쳐졌습니다.
- **신호 막대가 1칸으로만 보입니다.** 표시만 그렇고 실제 신호는 좋았습니다.
- **부팅이 가끔 약 19초 길어집니다.** 대략 두 번에 한 번꼴이며 v1.4와 포크에서 같았습니다.
- **부팅 뒤 가끔 3G에 붙습니다.** 그동안 VoLTE가 안 되며, 비행기 모드를 켰다 끄면 풀렸습니다.
- **부트로더 언락 주황 경고(5초 대기) 제거는 `PityKernel v1.5-fork.2`와 함께 써야 합니다.** 순정 커널에서 `ftm` QEM=1만 켜면 부트로더가 SMEM(`ID_VENDOR0`)에 `qem=1`을 기록해 LTE가 막히고 USB가 `factory` 모드로 바뀝니다. `PityKernel v1.5-fork.2`는 이를 커널에서 직접 해결합니다([6번 참고](#6-부트로더-주황-경고5초-대기-제거-선택-pitykernel-v15-fork2-연계)).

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
| VoLTE | [addons/volte/](addons/volte/README.md) (완성, 사용 중) | | [05](docs/05-volte.md) |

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

빌드에 쓰는 파일은 [manifests/](manifests), [scripts/](scripts)에, 모든 추가 기능 소스와 VoLTE ROM 통합 패치는 [addons/](addons)에 있습니다.

## 라이선스 및 알림

이 저장소의 문서, 스크립트, 추가 기능 소스(`addons/`)는 **[Apache License 2.0](LICENSE)**을 따릅니다. 구성 요소별 상세 출처와 변경 내역은 **[NOTICE.md](NOTICE.md)**에 정리되어 있습니다.

플래시의 책임은 직접 하는 사람에게 있습니다. LG, Qualcomm, Goodix, LineageOS, 통신사와 관련 없는 비공식 프로젝트이며, 외부 링크 프로젝트(예: [PityKernel](https://github.com/WestSun7/PityKernel) — GPL-2.0/GPL-3.0)에는 각 저장소의 라이선스가 적용됩니다.
