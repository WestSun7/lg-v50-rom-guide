# LG V50 VoLTE 추가 파일 (LineageOS 24)

**한국어** | [English](README.en.md)

LG V50 ThinQ(LM-V500N)의 LineageOS 24.0에 VoLTE를 추가하는 리커버리용 zip입니다. 루팅이 필요 없습니다.

| | |
|---|---|
| 설치 zip | [v50-volte-los24-install.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-install.zip) |
| 제거 zip | [v50-volte-los24-uninstall.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-uninstall.zip) |
| 설치 방법 | **[아래 설치 순서](#설치)** |
| 체크섬 | [SHA256SUMS](SHA256SUMS) |

## 확인된 범위 (2026-12-31)

시험한 조합은 하나입니다: LM-V500N, pipecitooficial의 LineageOS 24.0(2026-12-30), PityKernel v1.4, KT 알뜰폰 유심(450-08) 한 회선.

| 통신사 | 이 zip | 원본 앱의 LineageOS 22.2 기록 |
|---|---|---|
| KT (알뜰폰) | **LTE에서 통화와 문자 됨.** 통화를 끊을 때 [알려진 문제](#알려진-문제-kt-2026-12-31) 있음. 문자는 아래 7번 설정을 켠 뒤 됨. MMS와 장시간 대기는 기록 없음 | 없음 |
| LG U+ | 시험 안 함 | 통화와 문자 됨 |
| SKT | 시험 안 함 | 등록은 되고 발신은 거절됨 |

## 알려진 문제 (KT, 2026-12-31)

**고친 버전을 만들고 있습니다.** 급하지 않으면 새 버전을 기다리세요.

1. **내가 건 전화는 끊어도 상대 쪽이 안 끊길 수 있습니다. 요금이 계속 나올 수 있습니다.** 고친 버전이 나올 때까지는 상대방도 전화를 끊게 하세요. 통화를 끝내는 신호(BYE)의 경로 순서가 잘못돼 KT 서버가 `481`로 거절하는 것이 원인입니다. 지금 받을 수 있는 a17.1에서 확인했습니다.
2. **전화를 걸 때 연결음이 안 들립니다.** 상대가 받은 뒤에는 소리가 정상입니다. 시험용 a17.2에서 확인했고, a17.1에서는 확인하지 않았습니다.
3. **상대가 거절해도 약 24초 동안 거는 중으로 보입니다.** 시험용 a17.2에서 확인했고, a17.1에서는 확인하지 않았습니다.

## 설치 전에 알아 둘 것

- **긴급전화가 안 될 수 있습니다.** 이 앱은 112·119를 처리하지 않습니다. 다른 전화기를 함께 두고, 긴급번호로 시험하지 마세요.
- **AOSP 공개 테스트 키로 서명된 ROM에서만** 제대로 동작합니다. 공식 LineageOS나 자체 키로 서명한 ROM에는 맞지 않습니다. 이 키는 누구나 쓸 수 있으므로 이런 ROM은 보안이 약합니다.
- Android 17(SDK 37)용입니다. 그보다 낮은 버전에는 설치되지 않습니다.
- 제거 zip은 아직 실제로 써 보지 않았습니다. ROM zip과 백업을 준비하세요.
- ROM을 업데이트하면 다시 설치해야 합니다.
- 시험한 ROM은 신호 막대가 1칸으로 보일 수 있습니다. ROM에 `android.hardware.radio-service.lge`가 없어서 생기는 표시 문제로, 이 zip과는 관계가 없습니다. 1칸일 때도 실제 신호는 좋았습니다(RSRP -85 dBm).
- `generic-ims` 등 다른 IMS 앱이 든 ROM에는 넣지 마세요.

## 설치

먼저 위의 [설치 전에 알아 둘 것](#설치-전에-알아-둘-것)을 읽으세요. PC에 adb가 있고 폰의 USB 디버깅이 켜져 있어야 합니다.

1. 설치 zip과 제거 zip을 받고, 문제가 생길 때를 위해 쓰던 ROM zip과 `boot.img`도 PC에 둡니다. 중요한 자료를 백업합니다.
2. 받은 파일을 확인합니다. Windows는 `certutil -hashfile v50-volte-los24-install.zip SHA256`, Linux는 `sha256sum v50-volte-los24-install.zip`의 결과가 [SHA256SUMS](SHA256SUMS)와 같아야 합니다.
3. 폰의 네트워크 방식을 **LTE 우선**으로 둡니다. 3G 전용이면 VoLTE가 등록되지 않습니다.
4. zip을 받은 폴더에서 실행합니다. 서명 경고가 나오면 폰에서 계속을 누릅니다.

```
adb reboot sideload
adb sideload v50-volte-los24-install.zip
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

7. **KT와 KT 알뜰폰은 문자 설정을 켭니다.** 켜지 않으면 통화만 되고 문자가 오지 않습니다. 재부팅해도 유지됩니다. LG U+는 앱이 알아서 켜고, SKT는 원본 개발자가 켜지 말라고 적었으니 그대로 둡니다.

```
adb shell settings put global joan_sms_over_ims 1
```

8. 비행기 모드를 켰다 끄고 몇 분 기다립니다. 아래 결과에서 `volte_gate`가 `applied`, `registered`가 `true`면 VoLTE가 켜진 것입니다.

```
adb shell content query --uri content://org.joan.ims.state
```

9. 일반 휴대폰으로 발신, 수신, 양쪽 소리, 문자를 확인합니다. 112·119로는 시험하지 마세요.

**지우려면** `adb reboot sideload` 후 `adb sideload v50-volte-los24-uninstall.zip`을 실행합니다. 아직 시험하지 않은 zip이므로, 안 되면 ROM zip을 다시 설치합니다. 7번 설정은 `adb shell settings delete global joan_sms_over_ims`로 따로 지웁니다.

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
7. **KT 문자 켜기.** 처음에는 통화만 되고 문자가 오지 않았습니다. 이 앱은 문자를 IMS로 받는 기능을 LG U+(450-06)에서만 기본으로 켜고, 다른 통신사는 기존 방식에 맡깁니다. 시험한 KT 회선에서는 기존 방식으로 문자가 오지 않았습니다. `joan_sms_over_ims`를 1로 켜고 비행기 모드를 켰다 끄자 밀린 문자가 몇 초 만에 들어왔습니다.

**결과.** 앱이 유심으로 KT 서버에 인증하고(AKAv1-MD5) 암호화된 연결(IPsec)을 만들어 등록됐고, LTE에서 통화와 문자가 됩니다. KT 접속 설정(APN)과 커널의 IPsec 기능은 이미 있어서 그대로 썼습니다.

통신사별 차이와 다른 방법을 쓰지 않은 이유는 [docs/05-volte.md](../../docs/05-volte.md)에 있습니다.

## 출처와 라이선스

[b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage)(원작 [ShapeShifter499](https://github.com/ShapeShifter499/joan-volte-lineage))를 Android 17에 맞게 고친 것입니다. Apache-2.0이며, 바꾼 내용은 [NOTICE](../NOTICE.md), 소스 변경은 [patches](../patches/v50-ims)에 있습니다. 모든 책임은 설치하는 사람에게 있습니다.
