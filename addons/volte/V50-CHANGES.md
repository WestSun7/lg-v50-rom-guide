# 바꾼 파일 / Changed files

원본은 [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)의 `v50-korea` 브랜치, 커밋 `d2802993e668ea1e40a4c721efa544117b3c8e11`입니다. 커밋마다 바꾼 이유가 적혀 있습니다.

Upstream is the `v50-korea` branch of [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) at commit `d2802993e668ea1e40a4c721efa544117b3c8e11`. The commit messages explain each change.

## 고친 파일 / Modified

- `Android.bp`
- `ims-service/AndroidManifest.xml`
- `ims-service/assets/carrier-plmn-map.json` (JSON이라 파일 안에 표시를 넣지 못함 / JSON, so it cannot carry a notice)
- `ims-service/src/org/joan/ims/JoanAppRegister.java`
- `ims-service/src/org/joan/ims/JoanCallSession.java`
- `ims-service/src/org/joan/ims/JoanMedia.java`
- `ims-service/src/org/joan/ims/JoanMmTelFeature.java`
- `ims-service/src/org/joan/ims/JoanSipBuilder.java`
- `ims-service/src/org/joan/ims/JoanSipUa.java`
- `ims-service/src/org/joan/ims/JoanSms.java`
- `ims-service/stubs/android/telephony/ims/ImsCallProfile.java`
- `ims-service/stubs/android/telephony/ims/ImsConferenceState.java`
- `ims-service/stubs/android/telephony/ims/ImsStreamMediaProfile.java`
- `ims-service/stubs/android/telephony/ims/feature/ImsFeature.java`
- `ims-service/stubs/android/telephony/ims/stub/ImsCallSessionImplBase.java`
- `joan-ims.mk`
- `permissions/default-permissions-org.joan.ims.xml`
- `rro-fw/AndroidManifest.xml`
- `rro/AndroidManifest.xml`
- `scripts/update-binary`
- `scripts/update-binary-cleanup`
- `tests/run-ua-tests.sh`
- `tests/ua/org/joan/ims/TestJoanSms.java`

## 새 파일 / Added

- `ims-service/stubs/android/telephony/ims/feature/CapabilityChangeRequest.java`
- `scripts/build-los24-zips.sh`
- `tests/ua/android/util/Log.java`
- `tests/ua/org/joan/ims/TestJoanEarlyDialog.java`
- `README.md`
- `README.en.md`
- `V50-CHANGES.md`

## 이름을 바꾼 파일 / Renamed

- `README.md` → `README.upstream.md` (내용은 그대로 / content unchanged)

## 뺀 파일 / Removed

- `.github/workflows/release.yml`: 원본의 자동 빌드와 릴리스 / upstream's automatic build and release. `doc-ko/`에는 이 자동 빌드 설명이 남아 있습니다. / `doc-ko/` still describes it.
