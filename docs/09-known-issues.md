# 09. 기성 ROM에서 겪은 문제

대상은 pipecitooficial의 LineageOS 24.0(2026-12-30 핫픽스)과 PityKernel v1.4입니다. 모두 2026-12-31에 LM-V500N 한 대에서 확인했습니다 **[실기기]**. 새 버전이 나오면 고쳐졌는지 먼저 확인하세요.

| 문제 | 상태 |
|---|---|
| [EROFS와 MindTheGapps](#erofs와-mindthegapps) | PityKernel v1.5와 v1.5-fork.1에서 켜짐. MindTheGapps는 시험 전 |
| [PityKernel zip의 `/data` 파일](#pitykernel-zip의-data-파일) | 포크에서 고침 |
| [부팅 때 ksud가 실행되지 않음](#부팅-때-ksud가-실행되지-않음) | v1.5와 포크에서 고침 |
| [신호 막대 1칸](#신호-막대-1칸) | ROM 문제. 고치지 않고 둠 |
| [부팅 뒤 3G에 붙음](#부팅-뒤-3g에-붙음) | 원인 모름. 비행기 모드로 풀림 |
| [부팅이 약 19초 길어짐](#부팅이-약-19초-길어짐) | 서명이 안 맞는 이유는 모름. 지금까지 다른 영향 없음 |
| [부트로더 언락 주황 경고 (5초 대기)](#부트로더-언락-주황-경고-5초-대기) | [PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) 커널 패치 + `ftm` `QEM=1`로 해결됨 |

## EROFS와 MindTheGapps

- 증상: MindTheGapps 17.0.0을 넣고 첫 부팅하면 "휴대전화 준비 중"에서 멈췄습니다.
- 원인: ROM 커널과 PityKernel v1.4 모두 `CONFIG_EROFS_FS`가 꺼져 있습니다. MindTheGapps는 Play 서비스를 EROFS 이미지로 넣기 때문에 마운트되지 않고 Play 서비스가 빠집니다.
- 바뀐 것: PityKernel v1.5와 이를 바탕으로 한 [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1)은 EROFS를 켰습니다. v1.5-fork.1은 V50에서 부팅됩니다 **[실기기]** (2027-01-01). 두 버전 모두 V50에서 MindTheGapps나 EROFS 사용은 시험하지 않았습니다.
- 지금 할 수 있는 것: 구글 앱 없이 설치하거나 NikGapps core를 씁니다. NikGapps core는 이 ROM과 v1.5-fork.1에서 부팅되고 초기 설정이 끝났습니다 **[실기기]** (2027-01-01).
- 커널을 직접 만들 때: `CONFIG_EROFS_FS`를 켭니다. EROFS 소스는 `lineage-22.2` 커널 트리에 이미 있습니다 **[소스]**.

확인: `adb shell cat /proc/filesystems`에 `erofs`가 있는지 봅니다.

## PityKernel zip의 `/data` 파일

- 증상: 커널은 바뀌는데 KernelSU-Next와 PityKernel Manager 앱이 보이지 않습니다. boot 백업도 남지 않습니다.
- 원인: 리커버리가 zip을 실행하기 전에 `/data`를 해제합니다. zip이 이를 확인하지 않아 파일이 임시 공간에 쓰이고 재부팅하면 사라집니다.
- 해결: 포크의 zip은 재부팅한 뒤 파일을 자동으로 설치합니다. v1.4-fork.1에서 Manager 자동 설치를 확인했습니다 **[실기기]** (2026-12-31). [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1)에서도 데이터를 지운 뒤 PityKernel Manager와 KernelSU-Next가 자동으로 설치됐습니다 **[실기기]** (2027-01-01). 원본 v1.4에서는 두 앱을 USB로 따로 설치했습니다. **설치 전에 ROM의 `boot.img`를 PC에 보관하세요.** 원래 커널로 돌아갈 때 필요합니다.
- 설치 zip을 직접 만들 때: 리커버리에서 `/data`에 쓸 수 있다고 가정하지 않습니다. 쓰기 전에 마운트됐는지, 실제 파티션인지 확인합니다.

## 부팅 때 ksud가 실행되지 않음

- 증상: `ksud`와 `service.d` 스크립트를 제자리에 두어도 부팅 때 실행되지 않습니다. `dmesg`에도 실행 기록이 없습니다. KernelSU 모듈도 불러오지 못할 수 있습니다.
- 원인: `init.rc`에 더한 실행 줄의 길이가 `fstat` 결과에 반영되지 않아, 안드로이드 17에서 그 줄이 빠집니다. PC의 가상 기기에서 v1.4는 줄이 빠지고 포크는 들어가는 것을 확인했습니다.
- 해결: v1.4-fork.1에서 `sys_newfstat`를 고쳐 V50에서 부팅할 때 `ksud`와 튜닝 스크립트가 실행됩니다 **[실기기]** (2026-12-31). [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1)에서도 재부팅 뒤 둘 다 실행됩니다 **[실기기]** (2027-01-01). 원본 v1.5에도 수정이 들어 있지만 우리는 V50에서 시험하지 않았습니다.
- v1.4-fork.1의 릴리스는 2027-01-01에 삭제해 더 이상 배포하지 않습니다.
- 영향: VoLTE를 KernelSU 모듈이 아니라 시스템에 직접 넣는 zip으로 만든 이유입니다.

## 신호 막대 1칸

- 증상: 막대가 1칸으로만 보입니다. VoLTE 앱을 넣기 전에는 막대가 비어 있었습니다.
- 원인: ROM에 `android.hardware.radio-service.lge`가 없습니다. 이 서비스가 LG 방식의 신호 값을 안드로이드에 전달합니다. 자세한 조건은 [04 라디오 HAL](04-rom-port.md#라디오-hal-주의점)에 있습니다.
- 실제 신호는 좋았습니다(RSRP -85 dBm). 기기 주인이 고치지 않고 두기로 했습니다.

## 부팅 뒤 3G에 붙음

- 증상: 기록한 부팅 5번 중 1번, LTE가 아니라 3G에 붙었습니다. 그동안 VoLTE가 등록되지 않습니다.
- 원인: 모릅니다.
- 해결: 비행기 모드를 켰다 끕니다.

## 부팅이 약 19초 길어짐

- 증상: 대략 두 번에 한 번꼴로 부팅이 약 19초 길어집니다. PityKernel v1.4와 v1.4-fork.1에서 같았습니다.
- 원인: 안드로이드(`odsign`)가 컴파일해 둔 ART 파일의 서명이 맞지 않는다며 지우고, 다음 부팅에서 다시 컴파일합니다. 서명이 왜 안 맞는지는 모릅니다.

## 부트로더 언락 주황 경고 (5초 대기)

- 증상: 부트로더가 언락된 V50은 부팅할 때마다 주황 경고 화면(`Your device software cannot be checked for corruption`)과 5초 대기가 뜹니다.
- 원인 (`abl_a` / `raw_resources_a` 역분석 **[실기기, 2027-01-02]**):
  - `abl_a`(`LinuxLoader.efi`)는 Qualcomm Secure Boot(XBL) 서명이 걸려 있고, `raw_resources_a`에도 오프셋 `0x48c384`에 256바이트 RSA-2048 서명이 걸려 있어 직접 수정할 수 없습니다(`raw_resources_a` 서명이 깨지면 오히려 10초 대기의 텍스트 경고로 폴백).
  - `LinuxLoader.efi`가 주황 경고를 건너뛰는 유일한 분기는 `ftm` 파티션 item #3(오프셋 `12288` = `0x3000`)이 `0x01`(`QEM=1`)일 때입니다.
  - 그러나 `QEM=1`만 켜면 부트로더가 커널 cmdline에 `androidboot.mode=qem_56k`를 붙여 USB가 `factory` 모드로 전환되고, Qualcomm 공유 메모리 `SMEM_ID_VENDOR0`(item `135`)의 `+0x0c`에 `qem=1`을 기록해 모뎀(MPSS)이 `OUT_OF_SERVICE`로 LTE 망 등록이 막힙니다.
- 해결 ([PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) **[실기기, 2027-01-02]**):
  - `drivers/soc/qcom/smem.c` (`qcom_smem_probe`): 모뎀 기동 약 30초 전(`t ≈ 0.16s`)에 `SMEM_ID_VENDOR0[+0x0c]`(`qem`)을 `1 → 0`으로 초기화.
  - `drivers/soc/qcom/lge/devices_lge.c` (`lge_boot_mode_init`): `androidboot.mode=qem_56k`를 무시해 커널과 충전 드라이버가 일반 모드(`A_N`) 유지.
  - `fs/proc/cmdline.c` (`proc_command_line_init`): `/proc/cmdline`에서 `androidboot.mode=qem_56k`를 제거해 Android `init`이 `ro.bootmode=unknown`과 정상 USB/ADB 유지(별도 KernelSU 모듈 불필요).
- 주의: ROM 업데이트나 패치 없는 순정 커널을 올리기 전에 반드시 `dd if=/dev/zero of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc && sync`로 `ftm`을 원복해야 합니다.
