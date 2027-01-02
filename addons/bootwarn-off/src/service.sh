#!/system/bin/sh
# Safety net in case USB config was changed before post-fs-data ran.
RP=/data/adb/ksu/bin/resetprop
[ -x "$RP" ] || RP=resetprop
"$RP" -n ro.bootmode unknown
"$RP" --delete ro.boot.mode 2>/dev/null

if [ "$(getprop sys.usb.config)" = "factory" ] || [ "$(getprop sys.usb.configfs)" = "2" ]; then
    setprop sys.usb.configfs 1
    PERSIST=$(getprop persist.sys.usb.config)
    [ -n "$PERSIST" ] || PERSIST=adb
    setprop sys.usb.config "$PERSIST"
fi
