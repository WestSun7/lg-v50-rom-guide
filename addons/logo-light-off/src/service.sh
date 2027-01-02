#!/system/bin/sh
# The kernel and the vendor boot script start the looping "power on" LED
# pattern (1) and this ROM has no lights service to stop it. Pattern 0 is off.
NODE=/sys/devices/virtual/lg_rgb_led/use_patterns/setting

[ -e "$NODE" ] || exit 0
echo 0 > "$NODE"

# Write it once more when boot has finished, in case it was set again.
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done
echo 0 > "$NODE"
