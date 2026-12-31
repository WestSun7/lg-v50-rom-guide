# 출처와 변경 내용 / Credits and changes

VoLTE 설치 zip과 `volte/`의 패치는 Apache License 2.0을 따릅니다. 전문은 [LICENSE-APACHE-2.0](LICENSE-APACHE-2.0)에 있습니다.
The VoLTE zips and the patch in `volte/` are under the Apache License 2.0; the full text is in [LICENSE-APACHE-2.0](LICENSE-APACHE-2.0).

## 원본 / Upstream

- [ShapeShifter499/joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage): 원작 (LG V30) / original work (LG V30)
- [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage), `v50-korea`, commit `d2802993e668ea1e40a4c721efa544117b3c8e11`: V50과 국내 통신사 대응 / V50 and Korean carrier work

원본에 NOTICE 파일은 없습니다. Upstream has no NOTICE file.

## 여기서 바꾼 것 / Changes made here (2026-12)

소스와 바뀐 파일 목록은 [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte)에 있고, zip은 태그 `a17.4`로 만들었습니다. The source and the list of changed files are in [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte); the zips are built from tag `a17.4`.

1. `0001`: Android 17 telephony API에 맞춤 / match the Android 17 telephony API
2. `0002`: Soong만으로 전체 빌드 / build everything from Soong
3. `0003`: 450-04를 KT 프로파일로 연결 / map 450-04 to the KT profile
4. `0004`: LineageOS 24용 리커버리 zip 포장, 설치 스크립트를 SDK 37용으로 변경 / package as recovery zips for LineageOS 24, installer retargeted to SDK 37
5. `0005`: KT에서 IMS 문자를 기본으로 켬, 설치·제거 zip의 확인 강화 / SMS over IMS on by default for KT, stricter checks in both zips
6. `0006`: 통화 중 요청의 경로와 PRACK 수정, 연결음 추가 / fix routing of in-dialog requests and PRACK, add ringback
7. `0007`: 재등록 때 서버 포트 유지, 통화 상태 확인 / keep the server port across a registration refresh, check that calls are still alive

## zip에 든 것 / What the zips contain

- 위 소스로 빌드한 앱과 오버레이, 권한 파일, 설치 스크립트. LG나 퀄컴의 앱, 라이브러리, 코덱은 없습니다.
  The app, overlays, permission files and installer built from the source above. No LG or Qualcomm apps, libraries or codecs.
- `carrier-profiles.json`, `carrier-profiles-full.json`: 원작자가 LG 순정 IMS 앱의 설정 파일에서 포트, 타이머, 코덱 번호 같은 **설정값**을 뽑아 자체 형식으로 정리한 것입니다. LG 파일 자체는 아니며, 원본 저장소가 Apache-2.0으로 공개한 그대로입니다.
  These hold configuration **values** (ports, timers, codec numbers) that the original author extracted from the stock LG IMS app's settings into their own format. They are not LG's files, and are unchanged from what upstream publishes under Apache-2.0.
- 서명은 AOSP의 공개 테스트 키로 했습니다. 비밀 키가 아닙니다.
  Signed with AOSP's public test key, which is not a secret.

LG, KT, SKT, LG U+, LineageOS와 관련 없는 비공식 파일입니다. 권리자의 요청이 있으면 해당 부분을 내립니다.
Unofficial; not affiliated with LG, any carrier or LineageOS. Material will be taken down at a rights holder's request.
