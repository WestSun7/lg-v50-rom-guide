# V50 부트로더 주황 경고 화면 제거 (`v50_bootwarn_off`)

부트로더 언락 상태에서 매 부팅마다 나타나는 **"Your device software cannot be checked for corruption. Lock the bootloader."** 주황 경고 화면과 5초 대기를 건너뛰게 해 주는 KernelSU 보조 모듈 및 커널 1바이트 패치 도구입니다.

- **필요 조건**: 루팅 (KernelSU / KernelSU-Next), PC(ADB + Python 3), 슬롯 `_a` 사용 환경
- **설치 파일**: `V50-bootwarn-off-v1.0.zip`, `patch_boot_qem.py` ([Releases](https://github.com/WestSun7/lg-v50-rom-guide/releases))
- **확인 환경 [실기기, 2027-01-02]**: LM-V500N, LineageOS 24.0 (2026-12-30), PityKernel v1.5 (`4.14.357-openela-PityKernel+`), KernelSU-Next

## 왜 이 방식을 쓰나 (`abl_a` / `xbl_a` 역분석 결과)

- `abl_a`(`LinuxLoader.efi`)는 Qualcomm Secure Boot(XBL)가 서명을 검증하므로 직접 수정하면 EDL 9008 벽돌이 됩니다.
- `raw_resources_a`도 끝부분(`0x48c384`)에 256바이트 RSA-2048 서명이 있으며 `LinuxLoader.efi`(`0x1d790`)가 `VerifiedUnlockDxe`로 검증합니다. 서명이 깨지면 오히려 Qualcomm 기본 텍스트 경고(`<!>`)로 바뀌고 대기 시간이 **10초**로 늘어납니다.
- 반면 `LinuxLoader.efi`(`0x499c`)에는 `ftm` 파티션 item #3(오프셋 `0x3000`)이 `0x01`(`qem=1`)이고 부트 상태가 ORANGE일 때 `"Skip the orange warning because of mini OS boot"` 경로로 **주황 경고 화면과 5초 대기를 통째로 건너뛰는 분기**가 들어 있습니다.

## 3단계 조합으로 부작용 제거

`ftm` QEM을 `1`로 켜면 부트로더가 커널 cmdline에 `androidboot.mode=qem_56k`를 붙입니다. 이를 그대로 두면 커널 충전/부트모드 드라이버가 `M_A`(MiniOS)로 바뀌고, `/vendor/etc/init/hw/init.lge.usb.rc`가 USB를 LG `factory` 모드로 바꿔 ADB/MTP가 끊깁니다. 아래 3가지를 함께 적용해 부작용을 차단합니다.

1. **KernelSU 모듈 (`V50-bootwarn-off-v1.0.zip`)**: `post-fs-data.sh`에서 `on boot` 이전에 `resetprop -n ro.bootmode unknown` 및 `ro.boot.mode` 삭제를 실행해 USB를 정상 모드(`adb`, `configfs=1`)로 유지합니다. 또한 모듈 활성화 상태에서 `ftm` 오프셋 `0x3000`을 `0x01`로 설정합니다.
2. **커널 1바이트 패치 (`patch_boot_qem.py`)**: `boot_a` 안의 커널 `Image`에서 `__setup("androidboot.mode=", ...)` 문자열 1바이트(`androidboot.mode=` → `androidboot.modx=`)만 바꿔 커널 `lge_boot_mode`와 LG 충전 드라이버(`unified_bootmode_setup`)가 `A_N`(일반 모드)을 유지하게 합니다.
3. **자동 원복 가드**: 모듈을 비활성화하거나 삭제하면 `uninstall.sh`와 `/data/adb/post-fs-data.d/v50_bootwarn_off_guard.sh`가 다음 부팅 시 `ftm` 오프셋 `0x3000`을 자동으로 `0x00`으로 되돌립니다.

## 설치 순서

작업 전 반드시 현재 `boot_a`와 `ftm`을 PC에 백업해 두세요.

### 1) 원본 백업 (PC, PowerShell + Python)

```powershell
python -c "import subprocess; open('boot_a_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/boot_a bs=4096 2>/dev/null']))"
python -c "import subprocess; open('ftm_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/ftm bs=4096 2>/dev/null']))"
```

### 2) KernelSU 모듈 먼저 설치 (중요)

USB가 `factory` 모드로 바뀌는 것을 막으려면 반드시 `ftm` 변경 전에 모듈부터 설치해야 합니다.

- KernelSU Manager 앱에서 `V50-bootwarn-off-v1.0.zip` 설치, 또는:
  ```powershell
  adb push V50-bootwarn-off-v1.0.zip /data/local/tmp/
  "/data/adb/ksud module install /data/local/tmp/V50-bootwarn-off-v1.0.zip" | adb shell su
  ```

### 3) `boot_a` 1바이트 패치 및 플래싱

```powershell
python patch_boot_qem.py boot_a_orig.img boot_a_no_qem.img
adb push boot_a_no_qem.img /data/local/tmp/boot_a_no_qem.img
"dd if=/data/local/tmp/boot_a_no_qem.img of=/dev/block/by-name/boot_a bs=4096; sync; rm -f /data/local/tmp/boot_a_no_qem.img" | adb shell su
```

### 4) 재부팅

- 그대로 재부팅하면 첫 부팅 때 모듈이 `ftm` QEM을 `0x01`로 기록하고, **그다음 부팅부터** 주황 경고가 사라집니다.
- 첫 재부팅부터 바로 적용하려면 재부팅 직전에 아래 한 줄을 실행합니다:
  ```powershell
  "printf '' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc; sync" | adb shell su
  ```
- 확인: 재부팅 후 `dmesg | grep BOOTMOD:`에서 `A_N`, `getprop ro.bootmode`에서 `unknown`, `getprop sys.usb.config`에서 `adb`가 나오면 정상입니다.

## 알려진 사소한 변화

- **전원 OFF 충전 화면(`chargerlogo`) 생략**: 전원이 꺼진 상태에서 충전기를 꽂으면 배터리 충전 화면 대신 바로 안드로이드로 부팅됩니다.
- **슬롯 `_a` 고정**: `qem=1` 부팅 경로(`0x410c`)는 `boot_a`를 부팅합니다. 추후 슬롯 `_b`로 전환하는 OTA를 설치하기 전에는 모듈을 끄거나 원복하세요.
- **새 커널 업데이트 시**: 새 `boot.img`를 플래싱한 뒤 `patch_boot_qem.py`로 다시 1바이트 패치를 적용해야 커널/충전 드라이버가 `A_N` 일반 모드를 유지합니다.

## 원복 방법

- **기기에서**: KernelSU Manager에서 **V50 부트로더 경고 제거 (QEM)** 모듈을 끄거나 삭제 후 재부팅 (`ftm` QEM=0 자동 복구).
- **PC에서 (`boot_a` 포함 완전 원복)**: 백업한 `boot_a_orig.img`를 `backupoot_a_orig.img`에 두고 `restore.ps1` 실행 후 `adb reboot`.
