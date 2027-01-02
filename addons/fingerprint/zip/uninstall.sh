
echo "=== uninstall $(date) ===" >> "$LOG"
ui_print "Removing the V50 fingerprint add-on"
mount_part vendor /mnt/v50fp_vendor
V="$MP_RESULT"; OWNED="$MP_OWNED"
if [ -f "$V/$MARK" ]; then
  remove_all
  for f in "$VINTF" "$FEATURE" "$RC" "$BIN" "$MARK"; do
    [ -e "$V/$f" ] && error "could not remove /vendor/$f"
  done
  ui_print "Done. Reboot system."
else
  ui_print "The add-on is not installed here; nothing changed."
fi
[ "$OWNED" = "1" ] && umount "$V" 2>/dev/null
exit 0
