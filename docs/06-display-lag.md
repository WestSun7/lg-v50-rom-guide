# 06. 30Hz처럼 느린 화면

> **자체 제작은 2026-12-31부터 멈춘 상태입니다.** 아래 계획은 그대로 둔 것이며, 지금 쓰는 구성은 [00](00-status.md)에 있습니다.

LineageOS 23.2 비공식 ROM 사용자가 시스템 애니메이션이 30Hz처럼 느리다고 알렸습니다 **[실기기-타인]**. **원인은 밝혀지지 않았습니다.** 아래는 소스를 비교해 찾은 후보이고 측정한 값이 없습니다. 24.0이 부팅된 뒤에 확인합니다.

## 먼저 측정

```bash
adb shell dumpsys SurfaceFlinger | grep -iE 'refresh|fps|vsync'
adb shell dumpsys gfxinfo com.android.systemui reset
# 알림창을 10번 내렸다 올린 뒤
adb shell dumpsys gfxinfo com.android.systemui | grep -iE 'janky|percentile|Total frames'
```

Perfetto로 같은 동작을 기록하면 앱, SurfaceFlinger, GPU 중 어디서 늦는지 보입니다. 한 번에 하나만 바꾸고 같은 동작으로 다시 잽니다.

## 후보

| 순서 | 후보 | 확인된 사실 **[소스]** | 시험 |
|---|---|---|---|
| 1 | 프레임 속도 재정의 | V50 트리는 `ro.surface_flinger.enable_frame_rate_override`를 정하지 않음. Xiaomi 24.0은 `false` | `vendor.prop`에 `false` 추가 |
| 2 | 터치 부스트가 너무 짧음 | `powerhint.json`의 `INTERACTION` 8개가 58ms. OnePlus와 Xiaomi 24.0은 0(힌트 길이를 따름) | 0으로 변경 |
| 3 | 전원 HAL 권한 | 23.2의 마지막 커밋 `97776e8`이 전원 HAL의 DMA latency 접근을 허용 | 이 수정 반영 |
| 4 | 버퍼 래치 설정 | V50은 `debug.sf.latch_unsignaled=1`. Xiaomi 24.0은 `debug.sf.auto_latch_unsignaled=0` | Xiaomi 값으로 |
| 5 | CPU 클럭 스크립트 | `init.qcom.post_boot.sh`가 `policy4`, `policy7`에 쓸 값을 `policy0`에 씀 | 경로 수정 |
| 6 | 클라이언트 합성 캐시 | V50은 `debug.sf.disable_client_composition_cache=1` | 0으로 변경 |

부팅된 기기에서 `adb root` 뒤 `setprop`하고 `stop; start`로 시험할 수 있는 것은 `debug.*`입니다. `ro.*`는 빌드하거나 `vendor/build.prop`을 고쳐야 합니다.

## 잘못 알려지기 쉬운 것

- 6번을 "확정 원인"으로 적은 조사 보고서가 있지만, 24.0을 공식 지원하는 OnePlus SM8150도 같은 값 `1`을 씁니다 **[소스]**. 이것만으로 30Hz가 된다고 볼 수 없습니다.
- 같은 보고서가 든 시리얼 콘솔(`keep_bootcon`, `loglevel=8`)은 G8X용 커널 설정에만 있습니다 **[소스]**. V50에는 적용되지 않습니다.
