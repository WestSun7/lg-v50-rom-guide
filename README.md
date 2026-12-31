# LG V50 ThinQ ROM 가이드

**한국어** | [English](README.en.md)

## VoLTE 설치 파일

LineageOS 24.0을 쓰는 LM-V500N에 VoLTE를 추가하는 zip입니다. KT 알뜰폰에서 LTE 통화, 문자, 사진 문자(MMS)가 됩니다. LG U+와 SKT는 시험 전입니다. **받기 전에 [주의 사항](volte/los24-addon/README.md#설치-전에-알아-둘-것)을 읽으세요. 긴급전화가 안 될 수 있습니다.**

- **[설치 방법](volte/los24-addon/README.md#설치)**, [어떻게 해결했나](volte/los24-addon/README.md#어떻게-해결했나)
- [설치 zip 받기](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/volte-los24-a17.4/v50-volte-los24-a17.4-install.zip) / [제거 zip 받기](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/volte-los24-a17.4/v50-volte-los24-a17.4-uninstall.zip)
- [릴리스 페이지](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/volte-los24-a17.4) (시험판), [수정한 소스](https://github.com/WestSun7/lg-v50-volte), [시험 결과](volte/los24-addon/README.md), [출처와 라이선스](volte/NOTICE.md)

## 이 저장소는

LG V50 ThinQ(`flashlmdd`, LM-V500N / LM-V500EM)용 커스텀 ROM과 커널을 만들 때 필요한 내용을 정리한 문서입니다. 사람도 읽을 수 있지만, Claude, Gemini, ChatGPT 같은 AI가 바로 작업을 이어받는 것이 주된 목적입니다.

기준일은 2026-12-31, 대상은 LineageOS 24.0(Android 17)입니다. **자체 ROM과 커널 제작은 멈춘 상태이고, 부팅해 본 적이 없습니다.** 지금은 다른 개발자가 만든 LineageOS 24.0을 씁니다.

## AI에게 맡길 때

이렇게 시작하면 됩니다.

> https://github.com/WestSun7/lg-v50-rom-guide 의 AGENTS.md를 먼저 읽고, docs/00-status.md에서 다음 할 일을 이어서 해 줘.

## 무엇으로 만드나

| 부분 | 바탕 | 더하는 것 | 상세 |
|---|---|---|---|
| ROM | LineageOS `lineage-24.0` | V50 기기 트리 22.2를 24.0에 맞게 수정, TheMuppets 블롭 | [04](docs/04-rom-port.md) |
| 커널 | V50용 Linux 4.14.357 OpenELA (`rainbowdashh`의 `lineage-23.2`) | LineageOS SM8150 24.0 커널의 백포트, KernelSU-Next `legacy`, SUSFS | [03](docs/03-kernel.md) |
| 매니저 앱 | 직접 제작 | 루트 권한 관리, SUSFS 설정 | [07](docs/07-root-banking.md) |
| VoLTE | `b1ink301/joan-volte-lineage`의 `v50-korea` | Android 17용 패치 4개 | [05](docs/05-volte.md) |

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
