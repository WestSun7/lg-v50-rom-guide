
echo "=== install $(date) ===" >> "$LOG"
ui_print "V50 fingerprint add-on $VER for LineageOS 24.0"
rm -rf "$TMP"; mkdir -p "$TMP"
unzip -o "$ZIP" -d "$TMP" >/dev/null || error "unzip failed"
(cd "$TMP/files" && sha256sum -c SHA256SUMS >/dev/null 2>&1) || error "zip contents are damaged"

mount_part vendor /mnt/v50fp_vendor
V="$MP_RESULT"; OWNED="$MP_OWNED"
[ -f "$V/build.prop" ] || error "no build.prop; this is not /vendor"
grep -qE 'flashlmdd|msmnile' "$V/build.prop" "$V/default.prop" 2>/dev/null \
  || error "this is not a V50 vendor partition"

for l in hw/fingerprint.msmnile.so libgf_hal.so libgf_algo.so libfpsph.so; do
  [ -f "$V/lib64/$l" ] || error "LG file missing: /vendor/lib64/$l"
done
for l in libhardware.so libQSEEComAPI.so libion.so libutils.so libcutils.so libc++.so \
         libhidlbase.so vendor.lge.hardware.powerhint.rescontrol@2.0.so; do
  [ -f "$V/lib64/$l" ] || ui_print "  WARNING: /vendor/lib64/$l not found; the sensor may not open"
done

# If the ROM starts shipping its own service, leave it alone.
if [ ! -f "$V/$MARK" ]; then
  for f in "$V/$BIN" "$V/$RC" "$V/$VINTF" "$V/$FEATURE"; do
    [ -e "$f" ] && error "the ROM already has ${f#$V}; nothing installed"
  done
  if ls "$V"/bin/hw 2>/dev/null | grep -q 'biometrics\.fingerprint'; then
    error "the ROM already has another fingerprint service; nothing installed"
  fi
  grep -rq 'android\.hardware\.biometrics\.fingerprint<' "$V/etc/vintf" 2>/dev/null \
    && error "the ROM already declares a fingerprint HAL; nothing installed"
fi

CHANGED=1
ui_print "Installing"
S=u:object_r
put files/marker "$MARK" 644 0 $S:vendor_configs_file:s0
put files/service "$BIN" 755 2000 $S:hal_fingerprint_default_exec:s0
put files/service.rc "$RC" 644 0 $S:vendor_configs_file:s0
put files/feature.xml "$FEATURE" 644 0 $S:vendor_configs_file:s0
put files/vintf.xml "$VINTF" 644 0 $S:vendor_configs_file:s0
CHANGED=0
sync
[ "$OWNED" = "1" ] && umount "$V" 2>/dev/null
ui_print "Done. Reboot system."
exit 0
