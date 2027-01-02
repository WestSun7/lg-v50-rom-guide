# LG V50 VoLTE (LineageOS 24)

**한국어** | [English](README.en.md)

LG V50 ThinQ(LM-V500N)의 LineageOS 24.0(Android 17)에서 VoLTE 통화와 문자를 쓰게 해 주는 IMS 앱의 소스입니다. LG나 퀄컴의 앱을 쓰지 않습니다.

> **[b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)를 바탕으로 LG V50과 LineageOS 24에 맞게 고친 것입니다.** 그 저장소는 LG V30용 원작 [ShapeShifter499/joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage)에서 나왔습니다. 원작자들이 만들거나 보증한 것이 아니며, 여기서 생긴 문제를 원작자에게 묻지 마세요. 원본 설명은 [README.upstream.md](README.upstream.md)에 있습니다.

**다운로드:** [통합 릴리스(Releases)](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) · **[설치 방법](#설치)** · [되는 기능과 시험 결과](#되는-기능과-시험-결과)

> **긴급전화(112·119)가 안 될 수 있습니다.** 이 앱은 긴급전화를 처리하지 않고 3G에 맡깁니다. 다른 전화기를 함께 두고, 긴급번호로 시험하지 마세요.

## 설치

루팅은 필요 없고, 데이터는 지워지지 않습니다. 이전 버전 위에 그대로 설치하면 됩니다.

### 필요한 것

- LG V50 ThinQ(LM-V500N)와 [시험 환경](#시험-환경)에 적은 LineageOS 24.0. AOSP 공개 테스트 키로 서명된 Android 17 ROM이어야 합니다. 공식 LineageOS에는 맞지 않습니다.
- LineageOS 리커버리
- PC, USB 케이블, [adb](https://developer.android.com/tools/releases/platform-tools). 폰에서 **USB 디버깅**을 켜 둡니다.
- [통합 릴리스(Releases)](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)의 `v50-volte-los24-a17.4-install.zip`과 `v50-volte-los24-a17.4-uninstall.zip`
- 문제가 생겼을 때 쓸 ROM zip과 `boot.img`, 중요한 자료의 백업

받은 파일은 체크섬을 확인하세요. 결과가 릴리스의 `SHA256SUMS`와 같아야 합니다.

```
certutil -hashfile v50-volte-los24-a17.4-install.zip SHA256
```

Linux에서는 `sha256sum v50-volte-los24-a17.4-install.zip`을 씁니다.

### 순서

1. 폰의 선호 네트워크 유형을 **LTE**로 둡니다. 3G로 두면 등록되지 않습니다.
2. zip을 받은 폴더에서 실행합니다.

   ```
   adb reboot sideload
   adb sideload v50-volte-los24-a17.4-install.zip
   ```

3. 폰에 서명 확인 실패(Signature verification failed) 경고가 나오면 **Yes**를 누릅니다. 직접 만든 zip이라 나오는 경고입니다.
4. 폰 화면을 봅니다.
   - `Done. Reboot system.`이 나오면 설치된 것입니다. **Reboot system now**로 재부팅합니다.
   - `ERROR`가 나오면 **재부팅하지 마세요.** **Advanced → Enable ADB**를 누르고 `adb pull /tmp/joan-volte.log`로 기록을 저장해 원인을 봅니다.
   - **Factory reset**과 **Format data**는 누르지 마세요. 데이터가 지워집니다.
5. 앱 목록에서 **joan IMS**를 열어 권한을 모두 허용합니다. **마이크 권한이 없으면 상대에게 소리가 안 들립니다.** PC에서 할 수도 있습니다.

   ```
   adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
   adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
   adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
   adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
   adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
   ```

6. 비행기 모드를 켰다 끕니다.

### 되는지 확인

상태바에 **LTE**가 보이면 PC에서 상태를 봅니다.

```
adb shell content query --uri content://org.joan.ims.state
```

`registered`가 `true`, `volte_gate`가 `applied`면 등록된 것입니다. 몇 분 걸릴 수 있습니다. 그다음 다른 휴대폰과 전화를 걸고 받아 양쪽 소리를 듣고, 문자도 주고받아 보세요. **112·119로는 시험하지 마세요.**

### LTE가 안 보이거나 등록이 안 되면

- 상태바에 3G나 H가 보이면 비행기 모드를 켰다 끕니다. 재부팅한 뒤에 이런 일이 한 번 있었고, 이렇게 해결됐습니다.
- 선호 네트워크 유형이 LTE인지, **joan IMS**의 권한이 모두 허용됐는지 확인합니다.
- KT에서 전화가 급하면 선호 네트워크 유형을 3G로 바꿉니다. 시험한 회선에서는 3G로 통화가 됐습니다.
- 증상별로 해 볼 것은 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)에 있습니다.

### ROM을 업데이트한 뒤

ROM을 업데이트하면 이 앱이 지워집니다. 설치 zip을 같은 방법으로 다시 설치하세요.

### 제거

```
adb reboot sideload
adb sideload v50-volte-los24-a17.4-uninstall.zip
```

**제거 zip은 아직 실행해 본 적이 없습니다.** 안 되면 ROM zip을 다시 설치하세요. 폰이 부팅되지 않을 때도 버튼으로 리커버리에 들어가 같은 순서로 하면 됩니다.

## 되는 기능과 시험 결과

**폰 한 대, KT 알뜰폰 한 회선**에서 시험했습니다. 다른 폰, ROM, 회선에서는 다를 수 있습니다.

### 시험 환경

| 항목 | 값 |
|---|---|
| 시험한 날 | 2026-12-31 |
| 폰 | LG V50 ThinQ, LM-V500N (`flashlmdd`). 시험한 폰의 시스템 정보에는 `LM-G850N`으로 나옴 |
| ROM | [LineageOS 24.0 비공식, pipecitooficial, 2026-12-30 핫픽스](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) |
| LineageOS 버전 | `24.0-20261230-UNOFFICIAL-flashlmdd` |
| 빌드 번호 | `CP2A.260605.016 test-keys` (`1798644668`) |
| Android | 17 (API 37) |
| 보안 패치 | 2026-12-01 (vendor 2022-08-01) |
| 커널 | [PityKernel v1.4](https://github.com/pipeprogamer89/PityKernel), `4.14.357-openela-PityKernel+` |
| 루트 | KernelSU-Next v3.4.2-405 (이 앱에는 필요 없음) |
| 베이스밴드 | `5.3.c1-00109-SM8150_GENFUSION_PACK-8.354299.2` |
| 통신사 | KT 알뜰폰 한 회선 (MCC/MNC 450-08) |
| 네트워크 | LTE, IMS는 IPv4와 IPsec |
| 구글 앱 | 없음 |
| VoLTE 앱 | `0.4.0-alpha75-kr14-a17.4`. 표에 a17.3으로 적은 항목은 `a17.3` |

### 결과

| 기능 | 결과 | 시험한 버전 |
|---|---|---|
| VoLTE 등록 | 됨. SIM 인증(AKAv1-MD5)과 IPsec으로 KT에 등록 | a17.4 |
| 재부팅 뒤 자동 등록 | 됨. LTE로 켜지고 약 2초 뒤 등록 | a17.4 |
| 자동 재등록 | 됨. 약 8분(479초)마다, 대기 중과 통화 중 모두 | a17.4 |
| 전화 걸기 | 됨 | a17.4 |
| 전화 받기 | 됨. 신호가 들어온 뒤 0.25~0.3초에 울리기 시작 | a17.4 |
| 긴 통화 | 됨. 11분 30초, 통화 중 재등록 1번, 받은 음성 손실 0% | a17.4 |
| 상대가 끊기 | 됨. 긴 통화에서도 바로 끝남 | a17.4 |
| 받은 전화를 내가 끊기 | 됨 | a17.4 |
| 건 전화를 내가 끊기 | 됨. 상대 쪽도 끊김 | a17.3 |
| 상대가 받기 전에 끊기 | 됨. 벨이 울릴 때와 안내 음성이 나올 때 모두 | a17.4 |
| 연결음 | 들림 | a17.3 |
| 상대가 거절했을 때 | KT 안내 음성이 나옴. 안내가 끝까지 나온 뒤 저절로 끝나는지는 못 봄 | a17.3 |
| 대기 중 전화 받기 | 됨. USB를 뽑고 화면을 끈 채 깊은 절전 약 30분 뒤 바로 울림 | a17.4 |
| 문자 받기 | 됨 | a17.4 |
| 문자 보내기 | 됨 | a17.3 |
| 사진 문자(MMS) 받기 | 됨. LTE, 약 700KB 한 통 | a17.4 |
| 사진 문자(MMS) 보내기 | 됨. LTE, 약 700KB 한 통, 통신사가 정상 접수 | a17.4 |

통화 코덱은 AMR-WB입니다.

## 시험하지 않았거나 안 되는 것

| 항목 | 상태 |
|---|---|
| 긴급전화(112·119) | 이 앱에 기능이 없음. 3G로 되는지도 시험하지 못함 |
| 부팅 뒤 3G에 붙었을 때 | **등록 안 됨.** 기록한 부팅 5번 중 1번 있었고, 비행기 모드를 켰다 끄자 해결됨. 원인은 모름 |
| 대기 뒤 늦게 울림 | 전화 한 통이 몇 초 늦게 울림(어림한 시간). 전화가 폰에 도착하기 전에 늦어진 것으로 보임 |
| SKT | 시험 안 함. 원본의 LineageOS 22.2 기록에서는 등록은 되고 발신은 거절됨 |
| LG U+ | 시험 안 함. 원본의 LineageOS 22.2 기록에서는 통화와 문자 됨 |
| 다른 KT 회선 | 시험 안 함 |
| 깊은 절전 중 문자 받기 | 시험 안 함 |
| 블루투스 통화 | 시험 안 함 |
| 제거 zip | 실행해 본 적 없음 |

AOSP 공개 테스트 키로 서명된 Android 17 ROM에서만 제대로 동작합니다. 공식 LineageOS에는 맞지 않습니다.

## 원본에서 바꾼 것

- Android 17의 실제 telephony API에 맞춰 컴파일되게 고침
- Soong으로 전체를 빌드하고, LineageOS 24용 설치·제거 zip을 만드는 스크립트 추가
- 건 통화의 경로 순서를 바로잡아, 끊기와 거절이 상대와 통신사에 제대로 전달되게 함
- 연결음과 통신사 안내 음성 재생
- 재등록할 때 받는 포트를 유지해, 긴 통화에서 상대가 끊은 것을 놓치지 않게 함
- KT(450-02, 04, 08)에서 IMS 문자를 기본으로 켜고, 450-04를 KT로 처리

파일별 목록은 [V50-CHANGES.md](V50-CHANGES.md)에 있습니다. 고친 파일에는 고쳤다는 표시가 있습니다.

## 빌드

### 설치 zip

bash, JDK 17 이상, `zip`, Python 3, Android SDK의 `platforms/android-37`과 `build-tools/37.0.0`이 필요합니다.

```
scripts/build-los24-zips.sh <sdk> <system.jar> <platform.pk8> <platform.x509.pem> <출력 폴더>
```

- `<system.jar>`: AOSP `prebuilts/sdk`의 `37/system/android.jar`
- `platform.pk8`, `platform.x509.pem`: AOSP `build/make/target/product/security`의 공개 테스트 키. ROM과 같은 키여야 합니다.

릴리스의 a17.4 zip을 만든 소스는 `a17.4` 기준이며 현재 이 디렉터리(`addons/volte/`)에 통합되어 있습니다. `main`에는 그 뒤로 설명과 수정 표시가 더해져서, `main`으로 만든 zip은 체크섬이 릴리스와 다릅니다.

### ROM에 넣기

이 폴더(`addons/volte/`)를 `vendor/lge/joan-ims/`에 두고 `rom-integration/apply.sh`를 실행하거나 기기 makefile에 한 줄을 더합니다. 이 방법으로 ROM 전체를 빌드해 폰에서 시험해 보지는 않았습니다.

```
$(call inherit-product, vendor/lge/joan-ims/joan-ims.mk)
```

## 어떻게 해결했나

LTE에서 통화하려면 VoLTE를 처리하는 앱(IMS)이 필요한데, LineageOS에는 LG 순정 앱이 없어 LTE 데이터는 되고 전화만 안 됐습니다.

1. V50에서 통화된 기록이 있는 오픈소스 앱을 골라 Android 17에서 컴파일되게 고쳤습니다.
2. ROM과 같은 AOSP 공개 테스트 키로 서명해 시스템 권한을 받게 했습니다.
3. 이 앱을 기본 IMS 앱으로 지정하고 VoLTE를 켰습니다.
4. 당시 커널이 부팅 때 KernelSU 모듈을 실행하지 못해 리커버리 zip으로 시스템에 직접 넣었습니다.
5. KT에서 문자, 끊기, 거절, 연결음, 긴 통화의 문제를 차례로 고쳤습니다.

각 문제의 원인은 [docs/05-volte.md](../../docs/05-volte.md#kt에서-고친-통화-문제-실기기-2026-12-31)에 있습니다.

### 버전

| 버전 | 바뀐 것 |
|---|---|
| `a17.4` | 통화 중 재등록 뒤 상대가 끊은 것을 놓치던 문제를 고침 |
| `a17.3` (미공개) | 내가 끊어도 상대 쪽이 남던 문제, 거절해도 거는 중으로 보이던 문제, 연결음이 없던 문제를 고침 |
| `a17.2` (미공개) | KT에서 문자가 기본으로 켜짐. 설치·제거 zip의 확인을 강화 |
| `a17.1` | 첫 버전 (**위 수정이 하나도 없으므로 `a17.4`를 사용하세요**) |

## 라이선스

[Apache License 2.0](LICENSE) (상세 출처 및 변경 내역은 [NOTICE.md](../../NOTICE.md) 참고). 원본의 라이선스와 저작권 표시를 그대로 두었습니다. LG, 통신사, LineageOS와 관련 없는 비공식 프로젝트입니다.
