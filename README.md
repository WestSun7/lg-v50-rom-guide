# LG V50 ThinQ ROM 가이드

**한국어** | [English](README.en.md)

LG V50 ThinQ(`flashlmdd`)에서 LineageOS 24.0을 쓰는 데 필요한 정보와 VoLTE·지문·커널 설치 파일로 가는 길, 그리고 다음 버전을 만들 AI와 개발자를 위한 기술 문서를 모은 저장소입니다. 기준일은 2027-01-01입니다.

## VoLTE 설치

LineageOS 24.0을 쓰는 LM-V500N에서 전화와 문자가 되게 하는 zip입니다. 루팅은 필요 없습니다.

1. **[내려받기](https://github.com/WestSun7/lg-v50-volte/releases/tag/a17.4)**
2. **[설치 방법](https://github.com/WestSun7/lg-v50-volte#설치)**
3. 안 되면 [증상별로 해 볼 것](volte/los24-addon/INSTALL.md)

## 지문 설치

ROM에 빠져 있는 지문 인식을 추가하는 zip입니다. 루팅은 필요 없습니다.

1. **[내려받기](https://github.com/WestSun7/lg-v50-fingerprint/releases/tag/fp2)**
2. **[설치 방법](https://github.com/WestSun7/lg-v50-fingerprint#설치)**
3. 안 되면 [안 될 때](https://github.com/WestSun7/lg-v50-fingerprint#안-될-때)

VoLTE와 지문 zip은 ROM을 업데이트하면 지워지므로 둘 다 다시 설치합니다.

## 커널 설치 (선택)

[PityKernel 포크](https://github.com/WestSun7/PityKernel)는 Pipe(pipecitooficial)님의 PityKernel에서 부팅 때 `ksud`가 안 켜지는 문제와 설치 zip에서 파일이 빠지는 문제를 고친 비공식 버전입니다. VoLTE와 지문에는 필요 없습니다.

| 버전 | 상태 |
|---|---|
| [v1.4-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.4-fork.1) | V50에서 사용 중 |
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | 시험판. EROFS가 켜져 있음. PC에서만 시험했고 V50에서는 시험 전 |

## 다른 일

| 하려는 일 | 볼 곳 |
|---|---|
| 폰에 ROM 설치 | [ROM 개발자의 XDA 글](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)의 순서를 따르고, 먼저 [알려진 문제](#알려진-문제)를 읽으세요 |
| VoLTE 소스와 시험 결과 보기 | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) |
| 지문 소스와 시험 결과 보기 | [lg-v50-fingerprint](https://github.com/WestSun7/lg-v50-fingerprint) |
| VoLTE를 어떻게 해결했는지 보기 | [해결 과정](volte/los24-addon/README.md#어떻게-해결했나) |
| AI에게 ROM이나 커널 작업 맡기기 | [아래 문장](#ai에게-맡길-때)을 붙여 넣으세요 |

## 지금 되는 것

폰 한 대, KT 알뜰폰 한 회선에서 확인했습니다. VoLTE와 지문은 위의 zip을 설치했을 때의 결과입니다.

| 기능 | 상태 |
|---|---|
| LineageOS 24.0 부팅, LTE 데이터 | 됨 |
| VoLTE 통화, 문자, 사진 문자(MMS) | KT에서 됨. SKT와 LG U+는 시험 전 |
| 긴급전화(112·119) | **안 될 수 있음.** VoLTE 앱이 처리하지 않음. 긴급번호로 시험하지 마세요 |
| 구글 앱 | MindTheGapps 17.0.0은 이 ROM에서 문제가 있음 (아래) |
| 지문 등록과 잠금 해제 | 됨. 재부팅한 뒤에도 됨 |
| 은행 앱 | 안 됨. 시험한 4개가 모두 루팅 안내를 띄우고 꺼짐. 아직 해결하지 못함 |
| 블루투스 통화, 카메라 | 확인한 기록 없음 |

시험 환경: LM-V500N, [LineageOS 24.0 비공식 2026-12-30 핫픽스](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/)(pipecitooficial, Android 17), [PityKernel v1.4](https://github.com/pipeprogamer89/PityKernel)와 [v1.4-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.4-fork.1)(`4.14.357`), KernelSU-Next 3.4.2, VoLTE 앱 a17.4, 지문 fp2. 자세한 값은 [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte#시험-환경)에 있습니다.

## 알려진 문제

ROM과 커널을 만들고 고쳐 온 개발자들 덕분에 V50에서 Android 17을 쓸 수 있습니다. 아래는 2026-12-30 ROM과 PityKernel v1.4에서 겪은 것입니다.

- **MindTheGapps 17.0.0을 넣으면 초기 설정이 멈출 수 있습니다.** 커널에 EROFS가 꺼져 있어 Play 서비스가 빠집니다. PityKernel v1.5와 v1.5-fork.1에서는 켜졌지만, MindTheGapps가 되는지는 시험하지 않았습니다.
- **PityKernel v1.4 zip을 설치해도 매니저 앱이 안 보일 수 있습니다.** `/data`에 넣는 파일이 저장되지 않습니다. **v1.4-fork.1에서 고쳤습니다.**
- **PityKernel v1.4에서 KernelSU 모듈이 부팅 때 실행되지 않습니다.** **v1.4-fork.1에서 고쳤습니다.**
- **신호 막대가 1칸으로만 보입니다.** 표시만 그렇고 실제 신호는 좋았습니다.
- **부팅이 가끔 약 19초 길어집니다.** 대략 두 번에 한 번꼴이며 v1.4와 v1.4-fork.1에서 같았습니다.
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

빌드에 쓰는 파일은 [manifests/](manifests), [scripts/](scripts), [volte/](volte)에 있습니다.

## 알림

플래시의 책임은 직접 하는 사람에게 있습니다. LG, LineageOS, 통신사와 관련 없는 비공식 문서입니다. 링크한 프로젝트에는 각자의 라이선스가 적용됩니다. VoLTE 파일의 출처와 라이선스는 [NOTICE](volte/NOTICE.md)에 있습니다.
