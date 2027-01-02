# V50 카메라·스크린샷 무음 (`v50_camera_mute`)

LineageOS 24.0(LG V50)에서 카메라 셔터음, 초점음, 동영상 녹화 시작/종료음, 스크린샷 촬영음을 무음 파일(`silence.ogg`)로 덮어쓰는 KernelSU 모듈입니다.

- **필요 조건**: 루팅 (KernelSU / KernelSU-Next), **메타모듈 불필요**
- **설치 파일**: `V50-camera-screenshot-mute-v1.0.zip` ([Releases](https://github.com/WestSun7/lg-v50-rom-guide/releases))

## 동작 방식

KernelSU는 앱 프로세스 내부에서 일반 메타모듈 마운트를 해제(umount)하기 때문에 단순 overlay 방식으로는 카메라 앱과 SystemUI에 무음이 적용되지 않을 수 있습니다. 이 모듈은 `post-fs-data.sh`에서 `tmpfs`에 `silence.ogg`를 복사한 뒤 `/product/media/audio/ui/`의 4개 파일(`camera_click.ogg`, `camera_focus.ogg`, `VideoRecord.ogg`, `VideoStop.ogg`)에 직접 `mount -o bind`합니다.

## 설치 및 원복

1. KernelSU Manager 앱 → **모듈** → **설치** → `V50-camera-screenshot-mute-v1.0.zip` 선택
2. 재부팅
3. 원복하려면 KernelSU Manager에서 모듈을 비활성화하거나 삭제하고 재부팅합니다.

## 라이선스

[Apache License 2.0](../../LICENSE) ([NOTICE.md](../../NOTICE.md)).
