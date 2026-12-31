# LG V50 VoLTE 추가 파일 (LineageOS 24)

**한국어** | [English](README.en.md)

LG V50 ThinQ(LM-V500N)의 LineageOS 24.0에 VoLTE를 추가하는 리커버리용 zip입니다. 루팅이 필요 없습니다.

| | |
|---|---|
| 설치 zip | [v50-volte-los24-a17.4-install.zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/volte-los24-a17.4/v50-volte-los24-a17.4-install.zip) |
| 제거 zip | [v50-volte-los24-a17.4-uninstall.zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/volte-los24-a17.4/v50-volte-los24-a17.4-uninstall.zip) |
| 설치 방법 | **[아래 설치 순서](#설치)** |
| 체크섬 | [SHA256SUMS](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/volte-los24-a17.4/SHA256SUMS) |
| 릴리스 | [volte-los24-a17.4](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/volte-los24-a17.4) (시험판) |
| 수정한 소스 | [WestSun7/lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) |

## 확인된 범위 (2026-12-31)

시험한 조합은 하나입니다: LM-V500N, pipecitooficial의 LineageOS 24.0(2026-12-30), PityKernel v1.4, KT 알뜰폰 유심(450-08) 한 회선.

| 통신사 | 이 zip | 원본 앱의 LineageOS 22.2 기록 |
|---|---|---|
| KT (알뜰폰) | **LTE에서 통화, 문자, 사진 문자(MMS) 됨.** 자세한 항목은 아래 | 없음 |
| LG U+ | 시험 안 함 | 통화와 문자 됨 |
| SKT | 시험 안 함 | 등록은 되고 발신은 거절됨 |

KT에서 확인한 항목입니다.

| 항목 | 결과 | 확인한 버전 |
|---|---|---|
| 설치 | a17.3 위에 초기화 없이 설치됨 | a17.4 |
| 재부팅 뒤 자동 등록 | 됨. LTE로 켜지고 약 2초 뒤 등록 | a17.4 |
| 등록과 재등록 | 됨. 대기 중에도 통화 중에도 약 8분(479초)마다 재등록 | a17.4 |
| 받은 전화, 내가 끊기 | 됨 | a17.4 |
| 건 전화 11분 30초, 상대가 끊기 | 됨. 통화 중 재등록이 있었음 | a17.4 |
| 상대가 받기 전에 내가 끊기 | 됨. 벨이 울릴 때와 안내 음성이 나올 때 모두 | a17.4 |
| 건 전화를 상대가 받은 뒤 내가 끊기 | 됨 | a17.3 |
| 연결음과 KT 안내 음성 | 들림 | a17.3, a17.4 |
| 문자 받기 | 됨 | a17.4 |
| 문자 보내기 | 됨 | a17.3 |
| 사진 문자(MMS) 받기 | 됨. LTE에서 약 700KB | a17.4 |
| 사진 문자(MMS) 보내기 | KT가 접수함. 상대 폰에 사진이 보였는지는 확인하지 않음 | a17.4 |
| USB 없이 약 30분 깊은 대기 뒤 전화 받기 | 됨 | a17.4 |

시험하지 않은 것: SKT, LG U+, 다른 KT 회선, 블루투스 통화, 제거 zip.

## 알려진 문제

- **부팅 뒤 3G에 붙으면 VoLTE가 등록되지 않습니다.** 기록한 부팅 5번 중 1번 있었고, 비행기 모드를 켰다 끄자 해결됐습니다. 원인은 모릅니다.
- 오래 둔 폰으로 온 전화 한 통이 몇 초 늦게 울렸습니다(어림한 시간). 전화가 폰에 도착하기 전에 늦어진 것이었습니다.
- 신호 막대가 1칸으로만 보입니다. ROM에 `android.hardware.radio-service.lge`가 없어서 생기는 표시 문제로, 이 zip과는 관계가 없습니다. 그때도 실제 신호는 좋았습니다(RSRP -85 dBm).

## 설치 전에 알아 둘 것

- **긴급전화가 안 될 수 있습니다.** 이 앱은 112·119를 처리하지 않고 3G에 맡깁니다. 다른 전화기를 함께 두고, 긴급번호로 시험하지 마세요.
- **AOSP 공개 테스트 키로 서명된 ROM에서만** 제대로 동작합니다. 공식 LineageOS나 자체 키로 서명한 ROM에는 맞지 않습니다. 이 키는 누구나 쓸 수 있으므로 이런 ROM은 보안이 약합니다.
- Android 17(SDK 37)용입니다. 그보다 낮은 버전에는 설치되지 않습니다.
- 제거 zip은 아직 실제로 써 보지 않았습니다. ROM zip과 백업을 준비하세요.
- ROM을 업데이트하면 다시 설치해야 합니다.
- `generic-ims` 등 다른 IMS 앱이 든 ROM에는 넣지 마세요.

## 설치

먼저 위의 [설치 전에 알아 둘 것](#설치-전에-알아-둘-것)을 읽으세요. PC에 adb가 있고 폰의 USB 디버깅이 켜져 있어야 합니다.

1. 설치 zip과 제거 zip을 받고, 문제가 생길 때를 위해 쓰던 ROM zip과 `boot.img`도 PC에 둡니다. 중요한 자료를 백업합니다.
2. 받은 파일을 확인합니다. Windows는 `certutil -hashfile v50-volte-los24-a17.4-install.zip SHA256`, Linux는 `sha256sum v50-volte-los24-a17.4-install.zip`의 결과가 [SHA256SUMS](SHA256SUMS)와 같아야 합니다.
3. 폰의 네트워크 방식을 **LTE 우선**으로 둡니다. 3G 전용이면 VoLTE가 등록되지 않습니다.
4. zip을 받은 폴더에서 실행합니다. 서명 경고가 나오면 폰에서 계속을 누릅니다.

```
adb reboot sideload
adb sideload v50-volte-los24-a17.4-install.zip
```

5. 폰 화면에 `Done. Reboot system.`이 나오면 재부팅합니다. `ERROR`가 나오면 **재부팅하지 말고** `adb pull /tmp/joan-volte.log`로 로그를 저장해 원인부터 봅니다.
6. 재부팅한 뒤 앱에 권한을 줍니다. **마이크 권한이 없으면 상대에게 소리가 안 들립니다.** 앱 목록에서 **joan IMS**를 열어 허용하거나, PC에서 아래를 실행합니다.

```
adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
```

7. 비행기 모드를 켰다 끄고 몇 분 기다립니다. 상태 표시줄에 **LTE**가 보여야 합니다. 3G나 H가 계속 보이면 비행기 모드를 한 번 더 켰다 끕니다. 아래 결과에서 `volte_gate`가 `applied`, `registered`가 `true`면 VoLTE가 켜진 것입니다.

```
adb shell content query --uri content://org.joan.ims.state
```

8. 일반 휴대폰으로 발신, 수신, 양쪽 소리, 문자를 확인합니다. 112·119로는 시험하지 마세요.

**지우려면** `adb reboot sideload` 후 `adb sideload v50-volte-los24-a17.4-uninstall.zip`을 실행합니다. 아직 시험하지 않은 zip이므로, 안 되면 ROM zip을 다시 설치합니다. 제거 zip은 어느 버전도 실행해 본 적이 없습니다.

잘 안 될 때 볼 것과 바뀌는 파일 목록은 [INSTALL.md](INSTALL.md)에 있습니다.

## 어떻게 해결했나

**원인.** LTE에서 통화하려면 VoLTE를 처리하는 앱(IMS)이 필요합니다. LG 순정에서는 LG 전용 앱 `com.lge.ims`가 하는데 LineageOS에는 없습니다. 그래서 시험한 폰은 LTE 데이터는 되지만 통화가 안 됐고, 이 앱이 필요 없는 3G 전용에서는 통화가 됐습니다.

**해결.**

1. **앱 고르기.** 오픈소스 앱 [joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)의 V50용 브랜치를 골랐습니다. V50의 LineageOS 22.2에서 LG U+ 통화가 된 기록이 있고, LG 순정 파일이 필요 없습니다.
2. **Android 17에 맞추기.** 원본은 손으로 만든 API 정의로 빌드하게 돼 있었고, 실제 Android 17 API로는 컴파일되지 않았습니다. 다른 부분을 고쳤습니다([0001](../patches/v50-ims/0001-ims-service-Compile-against-the-real-Android-17-tele.patch)).
3. **KT 설정 고치기.** 450-04 유심이 LG U+ 설정을 받던 문제를 고쳤습니다([0003](../patches/v50-ims/0003-ims-service-Give-KT-s-450-04-the-KT-profile.patch)). 시험한 유심은 450-08이라 원래부터 KT 설정을 받으며, 이 수정은 실제 유심으로 확인하지 않았습니다.
4. **시스템 권한 받기.** 이 앱은 ROM과 같은 키로 서명돼야 필요한 권한을 받습니다. 대상 ROM이 AOSP 공개 테스트 키를 쓰는 것을 확인하고 같은 키로 서명했습니다.
5. **VoLTE 켜기.** 오버레이 두 개로 이 앱을 기본 IMS 앱으로 지정하고, 기기의 VoLTE 지원 값을 켭니다. 통신사 설정의 VoLTE 허용 값은 앱이 실행될 때 켭니다.
6. **리커버리 zip으로 넣기.** 시험한 폰의 PityKernel v1.4가 부팅할 때 KernelSU 모듈을 실행하지 못해서, 모듈 대신 시스템 파티션에 직접 넣도록 만들었습니다. 그래서 루팅도 필요 없습니다([0004](../patches/v50-ims/0004-Package-for-LineageOS-24-as-a-recovery-add-on.patch)).
7. **KT 문자 켜기.** 처음에는 통화만 되고 문자가 오지 않았습니다. 이 앱은 문자를 IMS로 받는 기능을 LG U+(450-06)에서만 기본으로 켜고, 다른 통신사는 기존 방식에 맡깁니다. 시험한 KT 회선에서는 기존 방식으로 문자가 오지 않았습니다. `joan_sms_over_ims`를 1로 켜고 비행기 모드를 켰다 끄자 밀린 문자가 몇 초 만에 들어왔습니다. a17.2부터는 KT(450-02, 04, 08)에서 처음부터 켜져 있습니다([0005](../patches/v50-ims/0005-Turn-SMS-over-IMS-on-for-KT-and-harden-the-zips.patch)).
8. **통화 끊기와 거절 고치기.** 처음에는 내가 건 전화를 끊어도 상대 쪽이 남았고, 상대가 거절해도 약 24초 동안 거는 중으로 보였습니다. 건 전화에서는 서버가 알려 준 경로(Record-Route)를 거꾸로 뒤집어 보내야 하는데 그대로 보내서, KT가 ACK, PRACK, BYE를 `481`로 거절했습니다. 순서를 바로잡고, 끊는 신호는 답이 올 때까지 다시 보냅니다([0006](../patches/v50-ims/0006-Route-in-dialog-requests-properly-and-give-callers-a.patch)).
9. **연결음 넣기.** 상대 폰이 울리면 안드로이드 연결음을 내고, KT가 컬러링이나 안내 음성을 보내면 그 소리로 바꿉니다. 받기 전에는 마이크를 켜지 않습니다([0006](../patches/v50-ims/0006-Route-in-dialog-requests-properly-and-give-callers-a.patch)).
10. **긴 통화에서 상대가 끊은 것을 놓치지 않기.** 앱은 약 8분마다 다시 등록하는데, 그때 신호를 받는 포트까지 바꿔서 상대가 끊었다는 신호를 못 받았습니다. 3GPP TS 33.203대로 그 포트를 유지하게 했습니다([0007](../patches/v50-ims/0007-Keep-calls-reachable-across-a-registration-refresh.patch)).

**결과.** 앱이 유심으로 KT 서버에 인증하고(AKAv1-MD5) 암호화된 연결(IPsec)을 만들어 등록됐고, LTE에서 통화와 문자가 됩니다. KT 접속 설정(APN)과 커널의 IPsec 기능은 이미 있어서 그대로 썼습니다.

통신사별 차이와 다른 방법을 쓰지 않은 이유는 [docs/05-volte.md](../../docs/05-volte.md)에 있습니다.

## 버전

| 버전 | 바뀐 것 |
|---|---|
| a17.4 | 통화 중 재등록 뒤 상대가 끊은 것을 놓치던 문제를 고침 |
| a17.3 (공개 안 함) | 내가 끊어도 상대 쪽이 남던 문제, 거절해도 거는 중으로 보이던 문제, 연결음이 없던 문제를 고침 |
| a17.2 (공개 안 함) | KT에서 문자가 기본으로 켜짐. 설치·제거 zip의 확인을 강화 |
| a17.1 | 첫 버전. **위 수정이 하나도 들어 있지 않습니다. 끊어도 상대 쪽이 남아 요금이 나올 수 있으니 a17.4로 바꾸세요** |

이전 버전 위에 그대로 설치하면 됩니다. a17.1에서 켠 문자 설정은 `adb shell settings delete global joan_sms_over_ims`로 지워도 됩니다. IMS 문자는 LG U+에서도 켜져 있고, SKT에서는 원본 개발자의 권고대로 꺼져 있습니다.

## 출처와 라이선스

[b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)(원작 [ShapeShifter499](https://github.com/ShapeShifter499/joan-volte-lineage))를 Android 17에 맞게 고친 것입니다. Apache-2.0이며, 바꾼 내용은 [NOTICE](../NOTICE.md), 소스 변경은 [patches](../patches/v50-ims)에 있습니다. 패치를 모두 넣은 소스는 [WestSun7/lg-v50-volte](https://github.com/WestSun7/lg-v50-volte)에 있습니다. 모든 책임은 설치하는 사람에게 있습니다.
