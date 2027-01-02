TMPDM=$(stat -c %d /tmp 2>/dev/null)
ROOTDM=$(stat -c %d / 2>/dev/null)
UNLOCK_WHY=""

# The bootloader's verity mode. Context for a failure message only: it is
# the kernel cmdline, not a statement about how /system is mapped, and a
# check that treated it as one very nearly shipped. See the failure
# branch in mount_part.
verity_mode() {
  getprop ro.boot.veritymode 2>/dev/null
}

unlock_device() {
  ud_dev=$(readlink -f "$1" 2>/dev/null)
  [ -n "$ud_dev" ] || ud_dev="$1"
  UNLOCK_WHY="dev=${ud_dev:-none}"
  case "$ud_dev" in
    */dm-*) ;;
    *) UNLOCK_WHY="$UNLOCK_WHY not-a-dm-node"; return 1 ;;
  esac
  # Read-only by any of sysfs force_ro, sysfs ro, or blockdev. A recovery
  # can lack the force_ro node and still have blockdev, so a missing node
  # must not end the attempt.
  ud_ro="/sys/block/${ud_dev##*/}/force_ro"
  if dev_is_ro "$ud_dev"; then
    :
  elif [ -f "$ud_ro" ] || blockdev --getro "$ud_dev" >/dev/null 2>&1; then
    UNLOCK_WHY="$UNLOCK_WHY already-writable"
    return 1
  else
    # Nothing on this recovery can say. That is not the same as writable,
    # so it gets its own token rather than being filed under one.
    UNLOCK_WHY="$UNLOCK_WHY no-ro-indicator"
    return 1
  fi
  echo 0 > "$ud_ro" 2>/dev/null || true
  # Some recoveries ship blockdev and not a writable sysfs, some the
  # reverse. Try both, then believe only what reads back.
  blockdev --setrw "$ud_dev" 2>/dev/null || true
  if dev_is_ro "$ud_dev"; then
    UNLOCK_WHY="$UNLOCK_WHY clear-refused"
    return 1
  fi
  UNLOCK_WHY="$UNLOCK_WHY cleared"
  return 0
}

# The block device currently backing a mount point, or empty.
device_of() {
  mount | grep " $1 " | head -1 | cut -d" " -f1
}

# Read-only state of a block device as one line, for logs. "-" means
# that source does not exist on this recovery.
ro_state() {
  rs_dev=$(readlink -f "$1" 2>/dev/null)
  [ -n "$rs_dev" ] || rs_dev="$1"
  rs_n="${rs_dev##*/}"
  rs_f=$(cat "/sys/block/$rs_n/force_ro" 2>/dev/null) || rs_f="-"
  rs_r=$(cat "/sys/block/$rs_n/ro" 2>/dev/null) || rs_r="-"
  rs_b=$(blockdev --getro "$rs_dev" 2>/dev/null) || rs_b="-"
  echo "$rs_dev force_ro=$rs_f ro=$rs_r blockdev=$rs_b"
}

# True if any read-only indicator for the device says 1.
dev_is_ro() {
  case "$(ro_state "$1")" in
    *force_ro=1*|*" ro=1"*|*blockdev=1*) return 0 ;;
  esac
  return 1
}

# Try the 5-byte write. On failure, WERR holds the reason. The recovery
# shell prints no message for a failed redirection, so ask dd, which
# reports the errno through libc. (touch is no good here: creating the
# file needs only an inode, so it succeeds when the data write hits
# ENOSPC.)
write_probe() {
  if echo v50fp > "$1" 2>/dev/null; then
    WERR=""
    return 0
  fi
  WERR=$(dd if=/dev/zero of="$1" bs=1 count=5 2>&1)
  wp_rc=$?
  if [ "$wp_rc" = "0" ]; then
    WERR="echo failed but dd wrote 5 bytes"
  else
    WERR=$(echo "$WERR" | head -1)
  fi
  return 1
}

# Log stdin line by line, prefixed with $1.
log_lines() {
  while IFS= read -r ll_l; do
    ui_print "  $1: $ll_l"
  done
}

# Run a command and log its combined output and exit status on one line.
# usage: probe <label> <command> [args...]
probe() {
  pr_label="$1"
  shift
  pr_out=$("$@" 2>&1)
  pr_rc=$?
  ui_print "  probe $pr_label: rc=$pr_rc $(echo "$pr_out" | tr '\n' ' ')"
}

# Evidence for a write that failed on a filesystem that claims rw.
# $1 = block device, $2 = mount point.
write_diag() {
  ui_print "  diag: $(grep " $2 " /proc/mounts | head -1)"
  ui_print "  diag: block device $(ro_state "$1")"

  # The same three operations on the partition, plus one on the ramdisk
  # as a control: if the control fails too, the probes prove nothing.
  probe tmp-touch touch /tmp/.v50fp_probe
  probe touch touch "$2/.v50fp_probe_t"
  probe mkdir mkdir "$2/.v50fp_probe_d"
  probe dd dd if=/dev/zero of="$2/.v50fp_probe_z" bs=1024 count=1
  rm -rf /tmp/.v50fp_probe "$2/.v50fp_probe_t" "$2/.v50fp_probe_d" \
         "$2/.v50fp_probe_z" "$wt" 2>/dev/null

  # Directory context, mode and attributes (an immutable flag would do it).
  probe ls ls -ldZ "$2"
  probe lsattr lsattr -d "$2"
  probe getenforce getenforce
  rc_dev=$(readlink -f "$1" 2>/dev/null)
  probe reserved_clusters cat "/sys/fs/ext4/${rc_dev##*/}/reserved_clusters"

  # ext4 features and state; try dumpe2fs, fall back to tune2fs.
  d_out=$(dumpe2fs -h "$1" 2>&1)
  case "$d_out" in
    *"Filesystem features"*) ;;
    *) d_out=$(tune2fs -l "$1" 2>&1) ;;
  esac
  echo "$d_out" | grep -iE 'features|state|reserved|free|not found|no such' \
    | log_lines ext4

  dmesg 2>/dev/null | grep -iE 'ext4-fs|erofs|verity|dm-[0-9]|i/o error' \
    | grep -v 'init:' | tail -8 | log_lines dmesg
  dmesg 2>/dev/null | grep -i 'avc:' | tail -5 | log_lines avc
}

# The filesystem type of a mount point (ext4, erofs, ...), or empty.
fstype_of() {
  grep " $1 " /proc/mounts | head -1 | cut -d" " -f3
}

# True if an ext4 device carries the shared_blocks feature. Such a
# filesystem is deduplicated and the kernel refuses to mount it rw.
# Best effort: needs dumpe2fs or tune2fs in the recovery, and reports
# false if neither is there.
has_shared_blocks() {
  { dumpe2fs -h "$1" 2>/dev/null; tune2fs -l "$1" 2>/dev/null; } \
    | grep -q shared_blocks
}

# ext4 holds back reserved_clusters (up to 4096 blocks by default) that
# even root cannot allocate from. On a nearly full read-mostly partition
# that is more than what is free, so data writes fail with ENOSPC while
# df and the superblock still report free blocks and inodes. Observed on
# US998 system: 805 free blocks, 0 root-reserved, every mkdir and dd
# failed; echo 0 > reserved_clusters made the same write succeed.
# The setting is runtime only and is restored at the next mount.
# Returns 0 if it lowered the reserve.
release_ext4_reserve() {
  rr_dev=$(readlink -f "$1" 2>/dev/null)
  [ -n "$rr_dev" ] || rr_dev="$1"
  rr_f="/sys/fs/ext4/${rr_dev##*/}/reserved_clusters"
  [ -f "$rr_f" ] || return 1
  rr_old=$(cat "$rr_f" 2>/dev/null)
  [ -n "$rr_old" ] && [ "$rr_old" != "0" ] || return 1
  echo 0 > "$rr_f" 2>/dev/null || return 1
  [ "$(cat "$rr_f" 2>/dev/null)" = "0" ] || return 1
  ui_print "  $name: ext4 reserved_clusters $rr_old -> 0 (runtime only, resets at next mount)"
  return 0
}

# Failure inside mount_part. A required partition aborts the install; an
# optional one warns, releases anything it mounted itself, and returns 1
# so the caller can skip it.
fail() {
  if [ "$MP_OPTIONAL" = "1" ]; then
    ui_print "  WARNING: $1"
    ui_print "  Skipping $name."
    if [ "$MP_OWNED" = "1" ] && mount | grep -q " $mp "; then
      umount "$mp" 2>/dev/null
    fi
    MP_RESULT=""
    MP_OWNED=0
    return 1
  fi
  error "$1"
}

# mount_part <name> <mountpoint> [optional]
# Sets MP_RESULT (where it ended up mounted, empty if skipped) and
# MP_OWNED (1 if we mounted it and must unmount it). Returns 1 only when
# an optional partition was skipped.
# The active A/B slot suffix ("_a" / "_b"), or empty on a device with
# no slots.
#
# v50fp's partitions are logical, so /dev/block/mapper/system is the
# active slot already and the suffix never mattered. An A/B device with
# static partitions has no mapper node and no unsuffixed by-name entry:
# the LG V50 (flashlmdd) exposes only by-name/system_a and system_b, and
# the lookup below found neither and reported "cannot mount system".
#
# The property first; the kernel cmdline second, because a recovery is
# entitled not to publish the property. androidboot.slot is the older
# spelling and carries no underscore.
slot_suffix() {
  ss=$(getprop ro.boot.slot_suffix 2>/dev/null)
  if [ -z "$ss" ]; then
    ss=$(tr ' ' '\n' < "${CMDLINE:-/proc/cmdline}" 2>/dev/null \
      | sed -n 's/^androidboot\.slot_suffix=//p' | head -1)
  fi
  if [ -z "$ss" ]; then
    ss=$(tr ' ' '\n' < "${CMDLINE:-/proc/cmdline}" 2>/dev/null \
      | sed -n 's/^androidboot\.slot=//p' | head -1)
    [ -n "$ss" ] && ss="_$ss"
  fi
  case "$ss" in
    _a|_b) echo "$ss" ;;
  esac
}
SLOT=$(slot_suffix)

mount_part() {
  name="$1"
  mp="$2"
  MP_OPTIONAL=0
  [ "$3" = "optional" ] && MP_OPTIONAL=1
  MP_RESULT="$mp"
  MP_OWNED=0
  mkdir -p "$mp"
  if mount | grep -q " $mp "; then
    MP_OWNED=1
  else
    found=0
    for dev in /dev/block/mapper/$name /dev/block/by-name/$name \
               ${SLOT:+/dev/block/by-name/$name$SLOT}; do
      [ -b "$dev" ] || continue
      found=1
      real=$(readlink -f "$dev" 2>/dev/null)
      [ -n "$real" ] || real="$dev"
      if unlock_device "$real"; then
        ui_print "  cleared the read-only flag on $name ($real)"
      fi
      # Recovery mounts /system itself, to read otacerts.zip while it
      # verifies the package signature. ext4 refuses a second rw mount of
      # a device it already holds read-only, so a plain "mount -o rw"
      # here failed with "cannot mount system" -- intermittently, since it
      # depends on whether recovery has let go by the time we run.
      # Observed on US998 2026-09-14: same zip, same state, sideload
      # failed while the identical run from a recovery shell succeeded.
      # Reuse recovery's mount rather than compete for the device.
      cur=$(mount | grep "^$real " | head -1 | sed "s/^[^ ]* on \\(.*\\) type .*/\\1/")
      if [ -n "$cur" ] && [ "$cur" != "/" ]; then
        mount -o rw,remount "$cur" 2>/dev/null || true
        MP_RESULT="$cur"
        ui_print "  $name is already mounted at $cur; reusing that mount"
        break
      fi
      if mount -o rw "$dev" "$mp" 2>/dev/null; then
        MP_OWNED=1
        break
      fi
    done
    if [ "$found" = "0" ] && [ "$MP_OPTIONAL" = "1" ]; then
      ui_print "  no $name partition on this device; nothing to do there"
      MP_RESULT=""
      return 1
    fi
  fi
  mp="$MP_RESULT"
  mount | grep -q " $mp " \
    || { fail "cannot mount $name (looked in /dev/block/mapper and by-name)" || return 1; }
  mount -o rw,remount "$mp" 2>/dev/null || true

  # It must not be the recovery ramdisk. /tmp is unambiguously the
  # ramdisk, so this needs no assumption about what / is on SAR.
  dm=$(stat -c %d "$mp" 2>/dev/null)
  ui_print "  $name st_dev=$dm /tmp=$TMPDM /=$ROOTDM"
  if [ -z "$dm" ] || [ "$dm" = "$TMPDM" ] || [ "$dm" = "$ROOTDM" ]; then
    fail "$name resolved to the recovery ramdisk; refusing to write" || return 1
  fi

  # EROFS and squashfs are read-only by construction. No flag, remount or
  # unlock changes that, so say so now instead of failing the write test
  # with a message that points at the wrong thing.
  fs=$(fstype_of "$mp")
  ui_print "  $name filesystem: ${fs:-unknown}"
  case "$fs" in
    erofs|squashfs)
      fail "$name is $fs, a read-only filesystem; this package cannot be installed in place. Include its files in the ROM build instead." \
        || return 1
      ;;
  esac

  wt="$mp/.v50fp_write_test"
  if ! write_probe "$wt"; then
    ui_print "  $name write failed: ${WERR:-no error text}"
    ui_print "  $name block device: $(ro_state "$(device_of "$mp")")"
    # A mount that claims rw and refuses a five-byte write is often a
    # read-only dm node underneath. Clear it and try once more before
    # blaming the filesystem for something it is not doing.
    if unlock_device "$(device_of "$mp")"; then
      ui_print "  $name cleared its read-only flag, retrying"
      mount -o rw,remount "$mp" 2>/dev/null || true
    fi
    # ENOSPC with free blocks left: see release_ext4_reserve.
    release_ext4_reserve "$(device_of "$mp")" || true
  fi
  if write_probe "$wt"; then
    got=$(cat "$wt" 2>/dev/null)
    rm -f "$wt"
    [ "$got" = "v50fp" ] || { fail "$name failed write readback" || return 1; }
  else
    # Distinguish the causes, because they need different answers and
    # guessing sent me chasing verity when /odm was simply full.
    # No awk in recovery -- this used to print nothing at all.
    free=$(df -k "$mp" 2>/dev/null | tail -1 | tr -s " " | cut -d" " -f4)
    if mount | grep " $mp " | grep -q "[(,]ro[,)]"; then
      if [ "$fs" = "ext4" ] && has_shared_blocks "$(device_of "$mp")"; then
        fail "$name is ext4 with the shared_blocks feature, which the kernel will not mount read-write; this package cannot be installed in place. Include its files in the ROM build instead." \
          || return 1
      else
        fail "$name is mounted read-only; cannot install" || return 1
      fi
    else
      inodes=$(df -ki "$mp" 2>/dev/null | tail -1 | tr -s " " | cut -d" " -f4)
      write_diag "$(device_of "$mp")" "$mp"
      hint=""
      if dev_is_ro "$(device_of "$mp")"; then
        # force_ro and dm-verity look identical from here and need
        # opposite answers. force_ro is a logical partition the bootloader
        # handed over read-only: clearing it makes writes land, and that
        # was just tried. A verity target is a hash-verified read-only
        # mapping with no flag that makes it writable -- a write that did
        # land would only make the next read fail verification. An
        # InfinityX tester reported a dm-verity error on dm-0, which is
        # the device saying exactly that.
        #
        # ro.boot.veritymode is NOT how to tell them apart: the v50fp
        # bench, where installs work, also reports veritymode=enforcing,
        # and its dm-0 is a plain dm-linear partition that clears and
        # mounts rw. So it is printed as context and never as a verdict,
        # and the guidance hangs off the clear that was refused.
        hint=" The block device is still read-only after the clear was tried (unlock: ${UNLOCK_WHY:-not-attempted}, veritymode: $(verity_mode)). That is what a dm-verity target looks like from here. If it is verity, no zip installs in place: use adb -- adb root; adb disable-verity; adb reboot; then adb root; adb remount; adb push -- or build these files into the ROM."
      fi
      fail "$name reports writable but refuses a 5-byte write: ${WERR:-no error text}. (${free:-?} KB and ${inodes:-?} inodes free; this package needs about 610 KB and 5 inodes.)$hint Report the diag and dmesg lines above." \
        || return 1
    fi
  fi
}
