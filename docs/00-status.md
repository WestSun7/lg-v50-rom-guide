# 00. 현재 상태와 다음 할 일

기준: 2027-01-02. 이 표가 다른 문서와 다르면 이 표가 최신입니다.

**자체 ROM과 커널 제작은 멈춘 상태입니다.** 계획은 아래에 그대로 두었습니다. 이미 나온 LineageOS 24.0이 있어 그것을 쓰고, VoLTE는 오픈소스 앱을 고쳐 추가했습니다. 기기 주인이 다시 시작하자고 할 때까지 자체 빌드를 이어서 하지 마세요.

## 지금 쓰는 구성 [실기기, 2027-01-02]

| 부분 | 내용 |
|---|---|
| 기기 | LM-V500N |
| ROM | pipecitooficial의 LineageOS 24.0, 2026-12-30 빌드 (XDA 스레드 4815583). 부팅됨 |
| 커널 | [PityKernel 포크](https://github.com/WestSun7/PityKernel) [v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) (4.14.357, EROFS 켜짐, FTM `QEM=1` 부트로더 경고 제거 커널 내장), KernelSU-Next 3.4.2. `v1.5-fork.2` `boot.img` 직접 플래싱 + `ftm` `QEM=1` + 별도 부트로더 경고 모듈 없는 상태에서 부팅, `SMEM_ID_VENDOR0` 초기화, USB ADB, KT LTE 데이터(`1.1.1.1` ping) 및 `ims.ktfwing.com` PDN 연결 확인 [실기기, 2027-01-02]. 앱 자동 설치, `ksud`·튜닝 스크립트 자동 실행, VoLTE 발신 통화(양쪽 소리)·문자·지문은 [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1)에서 확인(2027-01-01). 걸려 온 통화와 블루투스는 시험 전 |
| VoLTE | [addons/volte/](../addons/volte/README.md) a17.4 ([설치 방법](../addons/volte/README.md#설치)). KT 알뜰폰 LTE에서 통화, 문자, MMS 됨. 시험 항목과 남은 문제는 `addons/volte/README.md`가 기준 |
| 지문 | [addons/fingerprint/](../addons/fingerprint/README.md) fp2. 등록과 잠금 해제 됨, 재부팅 뒤에도 됨. ROM을 업데이트하면 다시 설치. 시험 항목은 `addons/fingerprint/README.md`가 기준 |
| 추가 KernelSU 모듈 | [addons/](../addons) — `v50_camera_mute` v1.0(카메라·스크린샷 무음), `v50_logo_light_off` v1.0(뒷면 5G 로고 LED 끄기). 부트로더 주황 경고 제거(`ftm` `QEM=1`)는 `PityKernel v1.5-fork.2` 커널 패치로 해결되어 별도 모듈 없이 사용 중 [실기기, 2027-01-02] |
| 구글 앱 | NikGapps core |
| 은행 앱 | 안 됨. 시험한 4개가 모두 루팅 안내를 띄우고 꺼짐. 미해결 |

이 ROM은 AOSP 공개 테스트 키로 서명된 `userdebug` 빌드입니다. 이 구성에서 겪은 문제(EROFS, PityKernel zip, `ksud`, 신호 막대, 3G)는 [09](09-known-issues.md)에 있습니다.

## 자체 제작이 멈춘 지점

| 작업 | 상태 |
|---|---|
| LineageOS 24.0 소스 받기 | 완료 |
| 기기 트리 24.0 포팅 | 중단. 커밋 있음, 전체 빌드는 끝내지 못함 |
| 커널 24.0용 백포트 | 중단. 백포트 일부를 넣은 커널이 컴파일됨(KernelSU와 defconfig 변경 전). 부팅은 미확인 |
| KernelSU-Next, SUSFS | 소스만 받음. 아직 합치지 않음 |
| 매니저 앱 | 시작 전 |
| VoLTE 앱 Android 17 수정 | 완료. 추가 zip으로 사용 중. ROM에 넣어 함께 빌드하는 방법은 미확인 |
| 자체 ROM 전체 빌드와 부팅, 은행 앱, 화면 랙 확인 | 안 함 |

## 자체 제작을 다시 시작할 때의 순서

1. KernelSU를 넣지 않은 커널을 먼저 빌드합니다.
2. 같은 커널로 ROM을 빌드하고 부팅시킵니다. 루트와 튜닝을 섞지 않아야 부팅 실패 원인을 찾기 쉽습니다.
3. 통화, 데이터, 와이파이, 카메라, 소리, 지문, 듀얼스크린을 확인합니다.
4. 화면 랙을 측정하고 [06](06-display-lag.md)의 후보를 하나씩 바꿔 봅니다.
5. KernelSU-Next와 SUSFS를 넣고 다시 부팅을 확인합니다.
6. 매니저 앱을 만들고 은행 앱을 시험합니다.

## 아직 정하지 않았거나 모르는 것

- 이 zip으로 SKT와 LG U+에서 VoLTE가 되는지. 목표는 세 통신사 모두입니다.
- 부팅 뒤 3G에 붙는 원인 ([09](09-known-issues.md)).
- VoLTE와 지문의 제거 zip이 제대로 동작하는지. 실행해 본 적이 없습니다.
- EROFS를 켠 v1.5-fork.1에서 MindTheGapps 17이 되는지.
- SUSFS를 어느 버전으로 넣을지 ([03](03-kernel.md#kernelsu-next와-susfs)).
- 매니저 앱의 이름과 패키지명.
- 23.2에서 화면이 느린 실제 원인.
