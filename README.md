# LG V50 ThinQ ROM 가이드

LG V50 ThinQ(`flashlmdd`, LM-V500N / LM-V500EM)용 커스텀 ROM과 커널을 만들 때 필요한 내용을 정리한 문서입니다. 사람도 읽을 수 있지만, Claude, Gemini, ChatGPT 같은 AI가 바로 작업을 이어받는 것이 주된 목적입니다.

기준일은 2026-12-31, 대상은 LineageOS 24.0(Android 17)입니다. **아직 완성된 ROM은 없고 실기기에서 부팅해 본 적도 없습니다.**

## AI에게 맡길 때

이렇게 시작하면 됩니다.

> https://github.com/WestSun7/lg-v50-rom-guide 의 AGENTS.md를 먼저 읽고, docs/00-status.md에서 다음 할 일을 이어서 해 줘.

## 무엇으로 만드나

| 부분 | 바탕 | 더하는 것 | 상세 |
|---|---|---|---|
| ROM | LineageOS `lineage-24.0` | V50 기기 트리 22.2를 24.0에 맞게 수정, TheMuppets 블롭 | [04](docs/04-rom-port.md) |
| 커널 | V50용 Linux 4.14.357 OpenELA (`rainbowdashh`의 `lineage-23.2`) | LineageOS SM8150 24.0 커널의 백포트, KernelSU-Next `legacy`, SUSFS | [03](docs/03-kernel.md) |
| 매니저 앱 | 직접 제작 | 루트 권한 관리, SUSFS 설정 | [07](docs/07-root-banking.md) |
| VoLTE | `b1ink301/joan-volte-lineage`의 `v50-korea` | Android 17용 패치 3개 | [05](docs/05-volte.md) |

## 문서

- [00 현재 상태와 다음 할 일](docs/00-status.md)
- [01 기기 정보](docs/01-device.md)
- [02 소스 저장소와 커밋](docs/02-sources.md)
- [03 커널](docs/03-kernel.md)
- [04 ROM 포팅과 빌드](docs/04-rom-port.md)
- [05 VoLTE](docs/05-volte.md)
- [06 30Hz처럼 느린 화면](docs/06-display-lag.md)
- [07 루트 은닉, 은행 앱, 매니저 앱](docs/07-root-banking.md)
- [08 새 안드로이드 버전으로 올릴 때](docs/08-new-version.md)

바로 쓰는 파일은 [manifests/](manifests), [scripts/](scripts), [volte/](volte)에 있습니다.

작업에 따른 책임은 직접 플래시하는 사람에게 있습니다. LG, LineageOS, 통신사와 관련 없는 비공식 문서입니다. 링크한 프로젝트에는 각자의 라이선스가 적용됩니다.
