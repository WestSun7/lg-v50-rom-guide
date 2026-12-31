# 09. 기성 ROM에서 겪은 문제

대상은 pipecitooficial의 LineageOS 24.0(2026-12-30 핫픽스)과 PityKernel v1.4입니다. 모두 2026-12-31에 LM-V500N 한 대에서 확인했습니다 **[실기기]**. 새 버전이 나오면 고쳐졌는지 먼저 확인하세요.

| 문제 | 상태 |
|---|---|
| [EROFS와 MindTheGapps](#erofs와-mindthegapps) | 개발자가 다음 ROM과 커널에서 켜겠다고 함 |
| [PityKernel zip의 `/data` 파일](#pitykernel-zip의-data-파일) | 개발자가 확인하고 수정판을 예고함 |
| [부팅 때 ksud가 실행되지 않음](#부팅-때-ksud가-실행되지-않음) | 원인 모름 |
| [신호 막대 1칸](#신호-막대-1칸) | ROM 문제. 고치지 않고 둠 |
| [부팅 뒤 3G에 붙음](#부팅-뒤-3g에-붙음) | 원인 모름. 비행기 모드로 풀림 |

## EROFS와 MindTheGapps

- 증상: MindTheGapps 17.0.0을 넣고 첫 부팅하면 "휴대전화 준비 중"에서 멈췄습니다.
- 원인: ROM 커널과 PityKernel v1.4 모두 `CONFIG_EROFS_FS`가 꺼져 있습니다. MindTheGapps는 Play 서비스를 EROFS 이미지로 넣기 때문에 마운트되지 않고 Play 서비스가 빠집니다.
- 지금 할 수 있는 것: 구글 앱 없이 설치합니다. 개발자는 자신의 폰에서 이 ROM과 PityKernel에 NikGapps가 된다고 했습니다 **[실기기-타인]**. 우리는 시험하지 않았습니다.
- 커널을 직접 만들 때: `CONFIG_EROFS_FS`를 켭니다. EROFS 소스는 `lineage-22.2` 커널 트리에 이미 있습니다 **[소스]**.

확인: `adb shell cat /proc/filesystems`에 `erofs`가 있는지 봅니다.

## PityKernel zip의 `/data` 파일

- 증상: 커널은 바뀌는데 KernelSU-Next와 PityKernel Manager 앱이 보이지 않습니다. boot 백업도 남지 않습니다.
- 원인: 리커버리가 zip을 실행하기 전에 `/data`를 해제합니다. zip이 이를 확인하지 않아 파일이 임시 공간에 쓰이고 재부팅하면 사라집니다.
- 해결: 두 앱을 USB로 따로 설치했습니다. **설치 전에 ROM의 `boot.img`를 PC에 보관하세요.** 원래 커널로 돌아갈 때 필요합니다.
- 설치 zip을 직접 만들 때: 리커버리에서 `/data`에 쓸 수 있다고 가정하지 않습니다. 쓰기 전에 마운트됐는지, 실제 파티션인지 확인합니다.

## 부팅 때 ksud가 실행되지 않음

- 증상: `ksud`와 `service.d` 스크립트를 제자리에 두어도 부팅 때 실행되지 않습니다. `dmesg`에도 실행 기록이 없습니다. KernelSU 모듈도 불러오지 못할 수 있습니다.
- 원인: 모릅니다. `init.rc` 크기를 `fstat`에 반영하는 훅이 빠졌을 가능성이 있습니다 **[추정]**.
- 영향: VoLTE를 KernelSU 모듈이 아니라 시스템에 직접 넣는 zip으로 만든 이유입니다.

## 신호 막대 1칸

- 증상: 막대가 1칸으로만 보입니다. VoLTE 앱을 넣기 전에는 막대가 비어 있었습니다.
- 원인: ROM에 `android.hardware.radio-service.lge`가 없습니다. 이 서비스가 LG 방식의 신호 값을 안드로이드에 전달합니다. 자세한 조건은 [04 라디오 HAL](04-rom-port.md#라디오-hal-주의점)에 있습니다.
- 실제 신호는 좋았습니다(RSRP -85 dBm). 기기 주인이 고치지 않고 두기로 했습니다.

## 부팅 뒤 3G에 붙음

- 증상: 기록한 부팅 5번 중 1번, LTE가 아니라 3G에 붙었습니다. 그동안 VoLTE가 등록되지 않습니다.
- 원인: 모릅니다.
- 해결: 비행기 모드를 켰다 끕니다.
