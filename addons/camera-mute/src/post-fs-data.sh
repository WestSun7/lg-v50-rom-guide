#!/system/bin/sh
# Cover the ROM's camera sound files with a silent one. SystemUI plays
# camera_click.ogg for screenshots too.
# KernelSU unmounts metamodule mounts inside every app, so the camera and
# SystemUI would still see the original files. These binds are not registered
# with KernelSU and come from a tmpfs, so apps keep them.
MODDIR=${0%/*}
UI=/product/media/audio/ui
TMP=$MODDIR/tmp

mkdir -p "$TMP"
mount -t tmpfs -o mode=755 tmpfs "$TMP" || exit 0

for name in camera_click camera_focus VideoRecord VideoStop; do
  [ -f "$UI/$name.ogg" ] || continue
  cp "$MODDIR/sounds/silence.ogg" "$TMP/$name.ogg" || continue
  chmod 644 "$TMP/$name.ogg"
  chcon u:object_r:system_file:s0 "$TMP/$name.ogg" || continue
  mount -o bind "$TMP/$name.ogg" "$UI/$name.ogg"
done

# The binds stay; only the staging mount goes away.
umount -l "$TMP"
