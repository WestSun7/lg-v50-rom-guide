# LG V50 VoLTE 추가 파일 (LineageOS 24)

**한국어** | [English](README.en.md)

LG V50 ThinQ(LM-V500N)의 LineageOS 24.0에 VoLTE를 추가하는 리커버리용 zip입니다. 루팅이 필요 없습니다.

| | |
|---|---|
| 설치 zip | [v50-volte-los24-install.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-install.zip) |
| 제거 zip | [v50-volte-los24-uninstall.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-uninstall.zip) |
| 설치 방법 | **[INSTALL.md](INSTALL.md)** |
| 체크섬 | [SHA256SUMS](SHA256SUMS) |

## 확인된 범위 (2026-12-31)

시험한 조합은 하나입니다: LM-V500N, pipecitooficial의 LineageOS 24.0(2026-12-30), PityKernel v1.4, KT 알뜰폰 유심.

| 통신사 | 이 zip | 원본 앱의 LineageOS 22.2 기록 |
|---|---|---|
| KT (알뜰폰) | 설치, 부팅, LTE에서 VoLTE 등록 됨. 사용자가 잘 된다고 했으나 항목별 통화 시험 기록은 아직 없음 | 없음 |
| LG U+ | 시험 안 함 | 통화와 문자 됨 |
| SKT | 시험 안 함 | 등록은 되고 발신은 거절됨 |

## 설치 전에 알아 둘 것

- **긴급전화가 안 될 수 있습니다.** 이 앱은 112·119를 처리하지 않습니다. 다른 전화기를 함께 두고, 긴급번호로 시험하지 마세요.
- **AOSP 공개 테스트 키로 서명된 ROM에서만** 제대로 동작합니다. 공식 LineageOS나 자체 키로 서명한 ROM에는 맞지 않습니다. 이 키는 누구나 쓸 수 있으므로 이런 ROM은 보안이 약합니다.
- Android 17(SDK 37)용입니다. 그보다 낮은 버전에는 설치되지 않습니다.
- 제거 zip은 아직 실제로 써 보지 않았습니다. ROM zip과 백업을 준비하세요.
- ROM을 업데이트하면 다시 설치해야 합니다.
- `generic-ims` 등 다른 IMS 앱이 든 ROM에는 넣지 마세요.

## 출처와 라이선스

[b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)(원작 [ShapeShifter499](https://github.com/ShapeShifter499/joan-volte-lineage))를 Android 17에 맞게 고친 것입니다. Apache-2.0이며, 바꾼 내용은 [NOTICE](../NOTICE.md), 소스 변경은 [patches](../patches/v50-ims)에 있습니다. 모든 책임은 설치하는 사람에게 있습니다.
