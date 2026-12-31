# V50 VoLTE: 안 될 때

**한국어** | [English](INSTALL.en.md)

**설치 방법은 [lg-v50-volte의 설치](https://github.com/WestSun7/lg-v50-volte#설치)에 있습니다.** 여기에는 증상별로 해 볼 것과 바뀌는 파일을 적습니다.

## 안 될 때

| 증상 | 시도 |
|---|---|
| 재부팅 뒤 3G나 H만 보이고 `registered`가 `false` | 비행기 모드를 켰다 끄고, LTE가 보인 뒤 다시 확인 |
| 상대에게 내 소리가 안 들림 | joan IMS 앱의 마이크 권한 확인 |
| 등록은 되는데 발신이 거절됨(380, 403 등) | 통신사에 이 회선의 VoLTE 상태와 등록된 단말 모델 문의 |
| KT에서 문자가 안 옴 | `adb shell settings put global joan_sms_over_ims 1` |
| 연결음이 겹치거나 이상함 | `adb shell settings put global joan_early_media 0` |
| 401 뒤 `Security-Server`가 없어 멈춤 | `adb shell settings put global joan_allow_no_ipsec 1` |
| 발신 번호 형식이 의심됨 | `adb shell settings put global joan_dial_format 3` |
| 앱은 있는데 상태 확인 명령이 실패 | logcat에서 `org.joan.ims`, `avc: denied` 확인 |

한 번에 하나만 바꾸고 비행기 모드를 켰다 끕니다. 되돌리기는 `adb shell settings delete global <이름>`입니다. 급하면 네트워크를 **3G 전용**으로 두고 통화할 수 있습니다. KT 알뜰폰에서 확인했고, 3G 음성망이 없는 LG U+에서는 안 됩니다.

기록은 이렇게 저장합니다. **전화번호와 가입자 정보가 들어 있으니 공개하지 마세요.**

```
adb shell content query --uri content://org.joan.ims.state > state.txt
adb shell content read --uri content://org.joan.ims.state/trace > trace.txt
adb shell content read --uri content://org.joan.ims.state/capture > capture.txt
adb logcat -b all -d > logcat.txt
```

## 무엇을 바꾸나

현재 슬롯의 `system`과 `product`에만 쓰고 커널, vendor, 데이터는 건드리지 않습니다.

| 위치 | 파일 |
|---|---|
| `/system/priv-app/JoanIms/` | IMS 앱 `org.joan.ims` |
| `/system/etc/permissions/`, `default-permissions/` | 앱 권한, IMS 기능 선언 |
| `/product/overlay/` | 기본 IMS 앱 지정, 기기 VoLTE 허용 |
