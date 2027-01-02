# V50 뒷면 5G 로고 불 끄기 (`v50_logo_light_off`)

부팅할 때 켜지고 계속 반복되는 LG V50 뒷면 5G 로고 LED를 끄는 KernelSU 모듈입니다.

- **필요 조건**: 루팅 (KernelSU / KernelSU-Next)
- **설치 파일**: `V50-5G-logo-light-off-v1.0.zip` ([Releases](https://github.com/WestSun7/lg-v50-rom-guide/releases))

## 동작 방식

부팅 과정에서 커널과 벤더 스크립트가 `/sys/devices/virtual/lg_rgb_led/use_patterns/setting`에 전원 켜짐 패턴(`1`)을 설정하며, 이 ROM에는 이를 끄는 lights 서비스가 없어 불이 계속 켜져 있습니다. `service.sh`가 부팅 시점과 `sys.boot_completed=1` 이후에 해당 노드에 `0`을 기록해 LED를 끕니다.

## 설치 및 원복

1. KernelSU Manager 앱 → **모듈** → **설치** → `V50-5G-logo-light-off-v1.0.zip` 선택
2. 재부팅
3. 원복하려면 KernelSU Manager에서 모듈을 비활성화하거나 삭제하고 재부팅합니다.

## 라이선스

[Apache License 2.0](../../LICENSE) ([NOTICE.md](../../NOTICE.md)).
