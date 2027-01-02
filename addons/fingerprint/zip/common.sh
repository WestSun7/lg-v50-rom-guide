#!/sbin/sh
# V50 (flashlmdd) fingerprint add-on for LineageOS 24. Writes only to /vendor of the active slot.
# The mount helpers come from joan-volte's installer (Apache-2.0).
OUTFD="/proc/self/fd/$2"
ZIP="$3"
TMP=/tmp/v50-fingerprint
LOG=/tmp/v50-fingerprint.log
CHANGED=0

ui_print() {
  echo "ui_print $1" > "$OUTFD"
  echo "ui_print" > "$OUTFD"
  echo "$1" >> "$LOG" 2>/dev/null
}

error() {
  # Never leave half of it behind: a declared HAL with no service would stall the framework.
  if [ "$CHANGED" = "1" ]; then
    remove_all
    ui_print "  rolled back; /vendor is as it was"
  fi
  [ "$MP_OWNED" = "1" ] && [ -n "$MP_RESULT" ] && umount "$MP_RESULT" 2>/dev/null
  ui_print "ERROR: $1"
  exit 1
}

BIN=bin/hw/android.hardware.biometrics.fingerprint-service.lineage
RC=etc/init/android.hardware.biometrics.fingerprint-service.lineage.rc
VINTF=etc/vintf/manifest/android.hardware.biometrics.fingerprint-service.lineage.xml
FEATURE=etc/permissions/android.hardware.fingerprint.xml
MARK=etc/v50-fingerprint-addon
remove_all() {
  # VINTF entry first, so nothing waits for a service that is gone.
  rm -f "$V/$VINTF" "$V/$FEATURE" "$V/$RC" "$V/$BIN" "$V/$MARK"
  sync
}

put() { # <file in zip> <path in vendor> <mode> <group> <context>
  mkdir -p "$(dirname "$V/$2")"
  cat "$TMP/$1" > "$V/$2" || error "write $2 (space?)"
  cmp -s "$TMP/$1" "$V/$2" || error "readback mismatch $2"
  chown "0:$4" "$V/$2" || error "chown $2"
  chmod "$3" "$V/$2" || error "chmod $2"
  chcon "$5" "$V/$2" || error "chcon $2"
  # An unlabelled service can't start, so the label has to be proven.
  case "$(ls -Zd "$V/$2")" in *"$5"*) ;; *) error "label did not stick on $2" ;; esac
  ui_print "  /vendor/$2"
}
