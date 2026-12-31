# V50 VoLTE 설치 방법 (LineageOS 24.0)

**한국어** | [English](INSTALL.en.md) | [소개와 다운로드](README.md)

대상: LM-V500N, pipecitooficial LineageOS 24.0(2026-12-30), PityKernel v1.4.

위 조합에서 KT 알뜰폰 유심으로 설치, 부팅, VoLTE 등록, 통화와 문자를 확인했습니다(2026-12-31). SKT와 LG U+는 이 ROM에서 시험하지 않았고, 제거 zip은 어느 버전도 실행해 본 적이 없습니다. 항목별 결과는 [README](README.md#확인된-범위-2026-12-31)에 있습니다.

- `v50-volte-los24-a17.4-install.zip`: 설치
- `v50-volte-los24-a17.4-uninstall.zip`: 제거

받은 뒤 `sha256sum -c SHA256SUMS`로 파일을 확인하세요.

## 무엇을 바꾸나

LG 전용 IMS 앱 대신 오픈소스 IMS 앱([joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage), Apache-2.0)을 시스템 앱으로 넣습니다. 현재 슬롯의 `system`과 `product`에만 쓰고 커널, vendor, 데이터는 건드리지 않습니다. 루팅은 필요 없습니다.

| 위치 | 파일 |
|---|---|
| `/system/priv-app/JoanIms/` | IMS 앱 `org.joan.ims` |
| `/system/etc/permissions/`, `default-permissions/` | 앱 권한, IMS 기능 선언 |
| `/product/overlay/` | 기본 IMS 앱 지정, 기기 VoLTE 허용 |

대상 ROM이 AOSP 공개 테스트 키로 서명돼 있어서 앱도 같은 키로 서명했습니다. 다른 키로 서명된 ROM에는 쓰지 마세요. 이전 버전이 있으면 그 위에 그대로 설치합니다. ROM을 새 버전으로 올리면 지워지므로 다시 설치해야 합니다.

## 설치

1. ROM zip과 `boot.img`, 제거 zip을 PC에 준비하고 중요한 자료를 백업합니다.
2. 네트워크 방식을 **LTE 우선**으로 되돌립니다. 3G 전용이면 VoLTE가 등록되지 않습니다.
3. `adb reboot sideload` 후 `adb sideload v50-volte-los24-a17.4-install.zip`. 서명 경고가 나오면 폰에서 계속을 누릅니다.
4. 재부팅 **전에** 로그를 저장합니다: 리커버리에서 adb가 되면 `adb pull /tmp/joan-volte.log`. `Done. Reboot system.`이 보여야 성공입니다. `ERROR`면 재부팅하지 말고 로그부터 봅니다.
5. 재부팅 후 권한을 줍니다. **마이크 권한이 없으면 상대에게 소리가 안 들립니다.**

```
adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
```

PC 없이 하려면 앱 목록의 **joan IMS**를 한 번 열어 허용합니다.

6. 비행기 모드를 켰다 끄고 상태 표시줄에 **LTE**가 보이는지 확인합니다. 3G나 H가 계속 보이면 한 번 더 켰다 끕니다. 3G에 붙어 있는 동안에는 VoLTE가 등록되지 않습니다.

## 확인 순서

```
adb shell cmd overlay lookup com.android.phone com.android.phone:string/config_ims_mmtel_package   # org.joan.ims
adb shell cmd overlay lookup android android:bool/config_device_volte_available                    # true
adb shell content query --uri content://org.joan.ims.state
```

상태에서 `volte_gate`가 `applied`, `registered`가 `true`면 KT에 등록된 것입니다. 등록에 몇 분 걸릴 수 있습니다. 그다음 일반 휴대폰으로 발신, 수신, 양쪽 소리, 문자, 화면을 10분 이상 끈 뒤 수신을 차례로 봅니다. 119·112로는 시험하지 마세요.

## 안 될 때

먼저 기록을 저장합니다. **전화번호와 가입자 정보가 들어 있으니 공개된 곳에 올리지 마세요.**

```
adb shell content query --uri content://org.joan.ims.state > state.txt
adb shell content read --uri content://org.joan.ims.state/trace > trace.txt
adb shell content read --uri content://org.joan.ims.state/capture > capture.txt
adb logcat -b all -d > logcat.txt
```

한 번에 하나만 바꾸고 비행기 모드를 켰다 끕니다. 되돌리기는 `adb shell settings delete global <이름>`.

| 증상 | 시도 |
|---|---|
| 401 뒤 `Security-Server`가 없어 멈춤 | `adb shell settings put global joan_allow_no_ipsec 1` |
| 등록은 되는데 발신 거절(380·403 등) | 알뜰폰 고객센터에 이 회선의 VoLTE 상태와 등록 단말 모델 문의 |
| 재부팅 뒤 3G나 H만 보이고 `registered`가 `false` | 비행기 모드를 켰다 끄고 LTE가 보인 뒤 다시 확인 |
| 연결음이 겹치거나 이상함 | `adb shell settings put global joan_early_media 0` (안드로이드 연결음만 사용) |
| 발신 번호 형식 의심 | `adb shell settings put global joan_dial_format 3` |
| KT에서 문자가 안 옴 | `trace`에 `sms over ims=on`이 있는지 확인. 없으면 `adb shell settings put global joan_sms_over_ims 1` |
| 앱은 있는데 `content query`가 실패 | logcat의 `org.joan.ims`, `avc: denied` 확인 |

그동안 통화가 필요하면 네트워크를 **3G 전용**으로 두세요. KT 알뜰폰에서 이 방식으로 통화가 된 것을 확인했습니다. 3G 음성망이 없는 LG U+에서는 쓸 수 없습니다.

## 긴급전화

이 앱은 119·112를 처리하지 않고 3G로 넘깁니다. 시험한 폰은 LTE 상태에서 스스로 3G로 넘어가지 못했습니다. 따라서 **긴급전화가 연결되지 않을 수 있습니다.** 다른 전화기를 함께 두세요.

## 되돌리기

`adb reboot sideload` 후 `adb sideload v50-volte-los24-a17.4-uninstall.zip`. 부팅이 안 될 때도 버튼으로 리커버리에 들어가 같은 zip을 넣으면 됩니다. 그래도 안 되면 ROM zip을 다시 sideload합니다. 바꿨던 `joan_*` 설정은 위 명령으로 따로 지웁니다.

## 다시 빌드

원본의 커밋 `d2802993e668`에 [patches/v50-ims](../patches/v50-ims)를 `git am`으로 적용하고(0001부터 0007까지), 그 소스의 `scripts/build-los24-zips.sh`를 실행합니다. 인자는 스크립트 첫머리에 있습니다.
