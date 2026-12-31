# 05. VoLTE

목표는 SKT, KT, LG U+에서 모두 통화가 되는 것입니다. 2026-12-31 현재 KT 알뜰폰은 LineageOS 24.0에서 통화와 문자가 확인됐고, 나머지는 24.0에서 시험하지 않았습니다.

바로 설치하려면 [추가 zip](../volte/los24-addon/README.md)을 쓰세요. 아래는 원리와 직접 빌드하는 방법입니다.

## 왜 LineageOS에서 안 되나

LG 기기는 IMS(VoLTE 등록과 통화)를 LG 전용 앱 `com.lge.ims`가 처리합니다. LineageOS에는 이 앱이 없고 기기 트리에도 대신할 앱이 없습니다. 게다가 22.2 `sm8150-common`의 CarrierConfig 오버레이 `vendor.xml`이 기본값으로 `carrier_volte_available_bool=false`를 넣습니다 **[소스]**.

## 고른 방법

오픈소스 IMS 앱 [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) `v50-korea` `d2802993e668`을 ROM에 `vendor/lge/v50-ims`로 넣습니다. V50 실기 기록이 있고 LG 순정 파일이나 루트가 필요 없습니다.

| 통신사 | V50 + LineageOS 22.2 기록 **[실기기-타인]** |
|---|---|
| LG U+ | 등록, 통화 수신·발신, 음성, 문자, MMS 됨. 보류와 야간 안정성은 수정 후 미확인 |
| SKT | 등록됨. 발신은 `380`으로 거절됨. 작성자는 LG U+ 출시 모델이 SKT 전산에 VoLTE 단말로 등록되지 않았기 때문일 것으로 봄 **[추정]** |
| KT | 기록 없음. 우리 기록은 아래 |

### KT 알뜰폰 기록 [실기기, 2026-12-31]

- LM-V500N, LineageOS 24.0(2026-12-30), PityKernel v1.4, 450-08 한 회선. 앱은 `0.4.0-alpha75-kr14-a17.1`부터 `a17.4`까지. 버전별 시험 항목은 [추가 zip README](../volte/los24-addon/README.md#확인된-범위-2026-12-31)
- LTE에서 등록 성공. IPv4 UDP, 401 뒤 AKAv1-MD5, IPsec `aes-cbc` / `hmac-sha-1-96`. 등록에는 `joan_*` 설정이 필요 없었음
- 앱을 넣기 전에는 LTE에서 통화가 안 됐고 3G로 스스로 넘어가지도 않았음. 3G 전용으로 두면 통화가 됐음
- a17.4에서 통화, 재등록, 문자 받기, 약 30분 깊은 대기 뒤 수신까지 됨. 블루투스는 시험 안 함
- a17.4에서 LTE로 약 700KB MMS를 받았고, 보낸 MMS는 KT가 접수함(18:24 KST). 상대 폰에 사진이 보였는지는 확인하지 않음
- 재등록 간격은 479초. 대기 중과 통화 중 모두 확인
- **문자가 안 오던 문제.** 처음에는 등록이 됐는데도 문자가 오지 않았고, trace에 `sms impl ready enabled=false`가 있었음. `adb shell settings put global joan_sms_over_ims 1` 후 비행기 모드를 켰다 끄자 `sms over ims=on (override)`가 남고 다시 등록되면서 밀린 문자가 몇 초 만에 들어옴. 재부팅해도 유지됨
- 이유: `JoanSms.policy()`는 450-06(LG U+)에서만 IMS 문자를 기본으로 켰음 **[소스]**. `0005`가 KT를 추가함. 원본 문서 `doc-ko/12`는 KT와 LG U+가 IMS 문자를 쓰고, SKT에서는 켜지 않는 것이 맞다고 적음 **[조사]**

### KT에서 고친 통화 문제 [실기기, 2026-12-31]

다른 통신사나 다른 앱에서도 같은 증상이 나오면 여기부터 봅니다.

| 증상 | 원인 | 고친 곳 |
|---|---|---|
| 건 전화를 끊어도 상대 쪽이 남음. BYE에 `481` | 발신 쪽은 Record-Route를 전부, 역순으로 Route에 넣어야 하는데 순서를 뒤집지 않음. 수신 쪽은 받은 순서 그대로 씀 | `0006` |
| 상대가 거절해도 약 24초 동안 거는 중 | PRACK의 주소, 경로, RAck 번호가 틀려 KT가 거절함 | `0006` |
| 연결음 없음 | 앱이 울림 상태의 소리를 처리하지 않음. 지금은 안드로이드 연결음을 내다가 통신사 소리가 오면 바꿈 | `0006` |
| 통화 중 재등록 뒤 상대가 끊어도 통화가 남음 | 재등록 때 보호된 서버 포트를 새로 잡아 상대의 BYE를 못 받음. TS 33.203 7.4절대로 포트를 유지함 | `0007` |

trace(`content://org.joan.ims.state/trace`)에서 볼 것: `app PRACK reply=200`, `app BYE reply=200`, `port_s=kept`, `app contact update result=OK`, 상대가 끊었을 때 `app inbound BYE`.

남은 문제: 기록한 부팅 5번 중 1번 3G에 붙어 등록되지 않음(비행기 모드로 해결, 원인 모름). 대기 뒤 온 전화 한 통이 몇 초 늦게 울림(폰에 도착하기 전에 지연, 시간은 어림).

원본의 시험 기록은 그 저장소의 `doc-ko/`에 있습니다. 특히 10(SKT), 13과 14(LG U+)를 읽으세요.

### 우리 패치 ([volte/patches](../volte/patches))

| 패치 | 내용 |
|---|---|
| `v50-ims/0001` | Android 17의 실제 `android.telephony.ims` API에 맞춰 수정. 원본은 손으로 만든 스텁으로만 빌드됐음 |
| `v50-ims/0002` | Soong만으로 앱, 오버레이, 권한 파일을 모두 빌드 |
| `v50-ims/0003` | KT의 450-04를 KT 프로파일로 연결. 원본은 LG U+ 프로파일로 잘못 보냄 |
| `v50-ims/0004` | LineageOS 24용 설치·제거 zip을 만드는 스크립트. 설치 스크립트를 SDK 37용으로 변경 |
| `v50-ims/0005` | KT(450-02, 04, 08)에서 IMS 문자를 기본으로 켬. 설치·제거 zip의 실패 처리와 확인 강화 |
| `v50-ims/0006` | 통화 중 요청의 경로와 PRACK 수정, BYE 재전송, 연결음, 최대 180초 울림 |
| `v50-ims/0007` | 재등록 때 서버 포트 유지, 재등록 뒤 주소 알림, 8초 무음이면 통화가 살아 있는지 확인 |
| `flashlmdd/0001` | `device.mk`에 앱을 포함하는 줄 추가 |

확인한 것: 패치가 고정한 커밋에 깨끗하게 적용됨. 0001을 넣은 앱 소스가 Android 17.0.0_r1과 QPR2 API로 컴파일됨.
패치를 모두 넣은 소스는 [WestSun7/lg-v50-volte](https://github.com/WestSun7/lg-v50-volte)에도 있습니다. 태그 `a17.4`는 0001~0007을 적용한 결과와 내용이 같습니다(2026-12-31).
추가 zip으로는 설치, 부팅, KT 통화와 문자까지 확인했습니다. ROM에 넣어 함께 빌드하는 방법은 확인하지 않았습니다.

### 적용

`manifests/v50-ims.xml`을 `.repo/local_manifests/`에 넣고 sync한 뒤 실행합니다.

```bash
<이 저장소>/volte/apply.sh <LineageOS 소스>
```

기기 트리 패치가 충돌하면 `device/lge/flashlmdd/device.mk`에 이 줄만 넣습니다.

```make
$(call inherit-product, vendor/lge/v50-ims/joan-ims.mk)
```

## 통신사별 차이

| 항목 | SKT | KT | LG U+ | 근거 |
|---|---|---|---|---|
| MCC-MNC | 450-05, 450-11 | 450-02, 04, 08 | 450-06 | [소스] |
| IMS 문자 (`joan_sms_over_ims`) | 켜지 않음 | a17.2부터 기본으로 켜짐 | 앱이 기본으로 켬 | SKT는 [조사], KT는 [실기기], LG U+는 [소스] |
| SIP 포트 | 5060 | **5080** | 5060 | [소스] 앱 프로파일 |
| IMS 연결 주소 | IPv4 | IPv4 | IPv6 | [실기기-타인], KT는 [실기기] |
| 3G 음성으로 대체 | 됨 | 3G 전용이면 통화됨. LTE에서 자동 전환은 안 됨 | **안 됨** | [실기기-타인], KT는 [실기기] |

다른 개발자가 실기기에서 알아낸 것 **[실기기-타인]**:

- SKT는 User-Agent를 봅니다. `TTA-VoLTE/...` 형식일 때만 IPsec을 제안했습니다.
- SKT의 `3G Roaming`, `LTE Roaming` APN은 type이 비어 있어 IMS 요청을 가로챌 수 있습니다.
- LG U+ 유심의 첫 번째 공개 주소는 긴급용(`sos.`)입니다. 그대로 등록하면 403이 옵니다. 일반 주소를 골라야 합니다.
- 화면이 꺼지면 등록 갱신이 밀려 전화를 놓칠 수 있습니다.

## 예비안: LineageOS generic-ims

`hardware/lineage/generic-ims`에 `skt_kr.pb`, `kt_kr.pb`, `lguplus_kr.pb` 설정이 들어 있고 **[소스]**, `hardware/lge`의 AIDL 라디오와 함께 쓰도록 돼 있습니다. LineageOS의 공식 방향이므로 고른 앱이 막히면 시도할 만합니다. V50에서 통화한 기록은 찾지 못했습니다.

바꿀 때는 위 앱을 빼고, `config.xml`의 `vendor.qti.iwlan` 항목 3개와 `vendor.xml`의 VoLTE 차단 값을 함께 정리합니다. **두 IMS를 동시에 넣지 않습니다.**

조사 보고서는 `ImsStack`이 SKT User-Agent의 `#OPERATOR#`를 바꾸지 않고 보낸다고 적었습니다 **[조사]**. 우리가 소스에서 찾아봤을 때는 해당 코드를 확인하지 못했습니다.

## 쓸 수 없는 방법

| 방법 | 이유 |
|---|---|
| `*#546368#*` 숨은 메뉴 | LG 순정 앱의 메뉴라 LineageOS에 없음 |
| `/OP`를 고치는 순정용 VoLTE zip | LG 앱용 설정. 우리가 본 zip에는 한국(450) 항목도 없었음. 플래시 금지 |
| `V50-IMS-VoLTE` 모듈 | Android 14 전용, APatch 필요 |
| `Korean-LG-Universal-IMS` | Android 16까지만 허용, 라이선스 불명확. LG U+ 처리 방식은 참고할 만함 |

## 긴급전화

이 앱은 긴급전화를 처리하지 않고 3G로 넘깁니다. 3G 음성이 없는 LG U+에서는 **112, 119가 연결되지 않을 수 있습니다.** 유일한 전화기로 쓰지 말고, 긴급번호에 시험 전화를 걸지 마세요.

## 확인 순서

```bash
adb shell cmd overlay lookup com.android.phone com.android.phone:string/config_ims_mmtel_package  # org.joan.ims
adb shell cmd overlay lookup android android:bool/config_device_volte_available                   # true
adb shell content query --uri content://org.joan.ims.state                                        # registered=true
adb logcat -b all | grep -iE 'avc.*joan|JoanIms'
```

그다음 일반 번호로 발신, 수신, 양방향 음성, 문자를 확인하고, 화면을 10분 넘게 끈 뒤 전화가 오는지 봅니다. `content://org.joan.ims.state/capture`에는 전화번호와 가입자 정보가 있으니 공개하지 마세요.
