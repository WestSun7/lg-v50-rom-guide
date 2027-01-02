# LG V50 VoLTE 추가 파일 (LineageOS 24)

**한국어** | [English](README.en.md)

| | |
|---|---|
| **설치 방법** | **[addons/volte/README.md의 설치](../../addons/volte/README.md#설치)** |
| **내려받기** | **[통합 릴리스(Releases)](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)** (`v50-volte-los24-a17.4-install.zip`) |
| 안 될 때 | [증상별로 해 볼 것](INSTALL.md) |
| 되는 기능과 시험 결과 | [addons/volte/README.md](../../addons/volte/README.md#되는-기능과-시험-결과) |

KT 알뜰폰 한 회선에서 LTE 통화, 문자, 사진 문자(MMS)가 됩니다. SKT와 LG U+는 시험 전입니다. **긴급전화(112·119)가 안 될 수 있으니** 다른 전화기를 함께 두고, 긴급번호로 시험하지 마세요.

## 어떻게 해결했나

LTE에서 통화하려면 VoLTE를 처리하는 앱(IMS)이 필요한데, LineageOS에는 LG 순정 앱이 없습니다. 그래서 LTE 데이터는 되고 전화만 안 됐습니다.

1. V50에서 통화된 기록이 있는 오픈소스 앱을 골라 Android 17에서 컴파일되게 고쳤습니다.
2. ROM과 같은 AOSP 공개 테스트 키로 서명해 시스템 권한을 받게 했습니다.
3. 이 앱을 기본 IMS 앱으로 지정하고 VoLTE를 켰습니다.
4. 커널이 부팅 때 KernelSU 모듈을 실행하지 못해, 리커버리 zip으로 시스템에 직접 넣었습니다.
5. KT에서 문자, 끊기, 거절, 연결음, 긴 통화의 문제를 차례로 고쳤습니다.

각 문제의 원인은 [docs/05-volte.md](../../docs/05-volte.md#kt에서-고친-통화-문제-실기기-2026-12-31)에, 소스는 [addons/volte/](../../addons/volte)에 있습니다.

## 버전

| 버전 | 바뀐 것 |
|---|---|
| a17.4 | 통화 중 재등록 뒤 상대가 끊은 것을 놓치던 문제를 고침 |
| a17.3 (공개 안 함) | 내가 끊어도 상대 쪽이 남던 문제, 거절해도 거는 중으로 보이던 문제, 연결음이 없던 문제를 고침 |
| a17.2 (공개 안 함) | KT에서 문자가 기본으로 켜짐. 설치·제거 zip의 확인을 강화 |
| a17.1 | 첫 버전. **위 수정이 하나도 들어 있지 않습니다. 끊어도 상대 쪽이 남아 요금이 나올 수 있으니 a17.4로 바꾸세요** |

이전 버전 위에 그대로 설치하면 됩니다. a17.1에서 켠 문자 설정은 `adb shell settings delete global joan_sms_over_ims`로 지워도 됩니다. IMS 문자는 LG U+에서도 켜져 있고, SKT에서는 원본 개발자의 권고대로 꺼져 있습니다.

출처와 라이선스는 [NOTICE](../NOTICE.md)에 있습니다.
