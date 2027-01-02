#!/system/bin/sh
# ABL appends androidboot.mode=qem_56k when ftm item #3 (qem) = 1.
# Reset ro.bootmode before init's "on boot" trigger so init.lge.usb.rc
# does not switch USB into LG factory mode.
RP=/data/adb/ksu/bin/resetprop
[ -x "$RP" ] || RP=resetprop
"$RP" -n ro.bootmode unknown
"$RP" --delete ro.boot.mode 2>/dev/null

# Ensure FTM item #3 (offset 0x3000) is 0x01 when module is enabled (no write if already 0x01).
FTM=/dev/block/by-name/ftm
if [ -b "$FTM" ]; then
    CUR=$(dd if="$FTM" bs=1 skip=12288 count=1 2>/dev/null | od -An -tx1 | tr -d ' 
')
    if [ "$CUR" != "01" ]; then
        printf '' | dd of="$FTM" bs=1 seek=12288 count=1 conv=notrunc 2>/dev/null
        sync
    fi
fi
