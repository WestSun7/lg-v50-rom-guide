# 라이선스 및 출처 / License and Credits

이 저장소의 문서, 스크립트, 매니페스트 및 모든 추가 기능 소스(`addons/`)는 **Apache License 2.0**을 따릅니다. 라이선스 전문은 [LICENSE](LICENSE)에 있습니다.

All documentation, scripts, manifests, and add-on sources under `addons/` in this repository are licensed under the **Apache License 2.0**. The full license text is in [LICENSE](LICENSE).

---

## 구성 요소별 라이선스 및 출처 / Component Summary

| 경로 / Path | 내용 / Description | 원본 / Upstream | 라이선스 / License |
|---|---|---|---|
| `README*.md`, `docs/`, `manifests/`, `scripts/` | LG V50 LineageOS 24 가이드·기술 문서·빌드 스크립트 | 이 저장소 작성 (WestSun7) | Apache-2.0 |
| `addons/volte/` | V50 LineageOS 24 VoLTE IMS 앱·설치 zip·ROM 패치 | [ShapeShifter499/joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage) → [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) (`v50-korea`, `d2802993e668`) | Apache-2.0 ([`addons/volte/LICENSE`](addons/volte/LICENSE)) |
| `addons/fingerprint/` | V50 LineageOS 24 지문 AIDL HAL·설치 zip | [LineageOS/android_hardware_lineage_interfaces](https://github.com/LineageOS/android_hardware_lineage_interfaces) (`lineage-24.0`, `a8cf59b8e6af`), AOSP, `joan-volte-lineage` | Apache-2.0 ([`addons/fingerprint/LICENSE`](addons/fingerprint/LICENSE), [`NOTICE.md`](addons/fingerprint/NOTICE.md)) |
| `addons/camera-mute/` | 카메라·스크린샷 무음 KernelSU 모듈 (`v50_camera_mute`) | 이 저장소 작성 (WestSun7) | Apache-2.0 |
| `addons/logo-light-off/` | 뒷면 5G 로고 LED 끄기 KernelSU 모듈 (`v50_logo_light_off`) | 이 저장소 작성 (WestSun7) | Apache-2.0 |

> **외부 링크 프로젝트 / Linked external projects:**
> - [WestSun7/PityKernel](https://github.com/WestSun7/PityKernel) (기반: [pipeprogamer89/PityKernel](https://github.com/pipeprogamer89/PityKernel)): 커널 **GPL-2.0**, PityKernel Manager 및 KernelSU-Next **GPL-3.0** — 해당 저장소의 `COPYING`과 릴리스 zip 내 `NOTICE`를 따릅니다.

---

## 1. VoLTE (`addons/volte/`) 상세 출처 및 변경 내역

### 원본 / Upstream
- [ShapeShifter499/joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage): 원작 (LG V30) / original work (LG V30)
- [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage), `v50-korea`, commit `d2802993e668ea1e40a4c721efa544117b3c8e11`: V50과 국내 통신사 대응 / V50 and Korean carrier work (원본에 NOTICE 파일 없음 / upstream has no NOTICE file)

### 여기서 바꾼 것 / Changes made here (2026-12, `a17.4`)
소스와 바뀐 파일 목록은 [`addons/volte/`](addons/volte) 및 [`V50-CHANGES.md`](addons/volte/V50-CHANGES.md)에 있습니다.

1. `0001`: Android 17 telephony API에 맞춤 / match the Android 17 telephony API
2. `0002`: Soong만으로 전체 빌드 / build everything from Soong
3. `0003`: 450-04를 KT 프로파일로 연결 / map 450-04 to the KT profile
4. `0004`: LineageOS 24용 리커버리 zip 포장, 설치 스크립트를 SDK 37용으로 변경 / package as recovery zips for LineageOS 24, installer retargeted to SDK 37
5. `0005`: KT에서 IMS 문자를 기본으로 켬, 설치·제거 zip의 확인 강화 / SMS over IMS on by default for KT, stricter checks in both zips
6. `0006`: 통화 중 요청의 경로와 PRACK 수정, 연결음 추가 / fix routing of in-dialog requests and PRACK, add ringback
7. `0007`: 재등록 때 서버 포트 유지, 통화 상태 확인 / keep the server port across a registration refresh, check that calls are still alive

### VoLTE zip에 든 것 / What the VoLTE zips contain
- 위 소스로 빌드한 앱과 오버레이, 권한 파일, 설치 스크립트. LG나 퀄컴의 앱, 라이브러리, 코덱은 없습니다.
  The app, overlays, permission files and installer built from the source above. No LG or Qualcomm apps, libraries or codecs.
- `carrier-profiles.json`, `carrier-profiles-full.json`: 원작자가 LG 순정 IMS 앱의 설정 파일에서 포트, 타이머, 코덱 번호 같은 **설정값**을 뽑아 자체 형식으로 정리한 것입니다. LG 파일 자체는 아니며, 원본 저장소가 Apache-2.0으로 공개한 그대로입니다.
  These hold configuration **values** (ports, timers, codec numbers) that the original author extracted from the stock LG IMS app's settings into their own format. They are not LG's files, and are unchanged from what upstream publishes under Apache-2.0.
- 서명은 AOSP의 공개 테스트 키로 했습니다. 비밀 키가 아닙니다.
  Signed with AOSP's public test key, which is not a secret.

---

## 2. 지문 인식 (`addons/fingerprint/`) 상세 출처

자세한 파일별 출처와 변경 내역은 [`addons/fingerprint/NOTICE.md`](addons/fingerprint/NOTICE.md) 및 [`changes-from-upstream.patch`](addons/fingerprint/changes-from-upstream.patch)에 있습니다.
- `src/`, `zip/upstream/service.rc`, `zip/upstream/vintf.xml`: [LineageOS/android_hardware_lineage_interfaces](https://github.com/LineageOS/android_hardware_lineage_interfaces/tree/a8cf59b8e6afafa28d38a02efced5371fa0c5ead/biometrics/fingerprint/aidl) (`lineage-24.0`, Apache-2.0)
- `zip/upstream/feature.xml`: Android Open Source Project (Apache-2.0)
- `zip/mount-helpers.sh`: `joan-volte-lineage` 설치 스크립트 기반 수정 (Apache-2.0)
- 릴리스 바이너리에는 AOSP AIDL 생성 코드, AOSP biometrics 헬퍼(Apache-2.0), LLVM libc++(Apache-2.0 with LLVM Exceptions)가 포함되며, 실행 시 기기 내부의 LG 지문 라이브러리를 불러옵니다. LG나 Goodix 바이너리는 포함하지 않습니다.

---

## 3. KernelSU 추가 모듈 (`addons/camera-mute/`, `addons/logo-light-off/`)

- 두 모듈 모두 이 저장소에서 직접 작성한 셸 스크립트와 무음 OGG 파일(`silence.ogg`)로 구성되어 있으며 **Apache-2.0** 라이선스로 배포됩니다. 제조사 파일은 포함하지 않습니다.

---

## 면책 / Disclaimer

LG, Qualcomm, Goodix, KT, SKT, LG U+, LineageOS와 관련 없는 비공식 프로젝트입니다. 권리자의 요청이 있으면 해당 부분을 내립니다.

Unofficial project; not affiliated with LG, Qualcomm, Goodix, any carrier, or LineageOS. Material will be taken down at a rights holder's request.
