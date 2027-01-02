# LG V50 bootwarn-off 완전 원복 스크립트 (FTM QEM=0 + 원본 boot_a 복원)
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$OrigBoot = Join-Path $Root "backup\boot_a_orig.img"

Write-Host "[1/3] FTM QEM 플래그(0x3000) 0x00으로 복구 및 모듈 제거..."
@"
printf '\000' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc 2>/dev/null
rm -f /data/adb/post-fs-data.d/v50_bootwarn_off_guard.sh
/data/adb/ksud module uninstall v50_bootwarn_off 2>/dev/null || true
sync
"@ | adb shell su

Write-Host "[2/3] 원본 boot_a_orig.img 복원 중..."
adb push $OrigBoot /data/local/tmp/boot_a_orig.img
@"
dd if=/data/local/tmp/boot_a_orig.img of=/dev/block/by-name/boot_a bs=4096
rm -f /data/local/tmp/boot_a_orig.img
sync
"@ | adb shell su

Write-Host "[3/3] 확인 중..."
"dd if=/dev/block/by-name/ftm bs=1 skip=12288 count=4 2>/dev/null | od -An -tx1" | adb shell su
Write-Host "원복 완료! 'adb reboot' 으로 재부팅하세요."
