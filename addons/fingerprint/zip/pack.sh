#!/bin/bash
# usage: pack.sh <service binary> <android.hardware.fingerprint.xml> <out dir> <version, e.g. fp2>
set -euo pipefail
S=$(cd "$(dirname "$0")" && pwd); W=$(mktemp -d); O=$3; R=$4; mkdir -p "$O" "$W/i/files" "$W/u"
U=$S/upstream
cp "$1" "$W/i/files/service"; cp "$2" "$W/i/files/feature.xml"
cp "$U"/service.rc "$W/i/files/service.rc"; cp "$U"/vintf.xml "$W/i/files/vintf.xml"; echo "$R" > "$W/i/files/marker"
(cd "$W/i/files" && sha256sum service feature.xml service.rc vintf.xml marker > SHA256SUMS)
for k in i:install u:uninstall; do d=$W/${k%%:*}; n=${k#*:}; m=$d/META-INF/com/google/android; mkdir -p $m
 { head -1 "$S/common.sh"; echo "VER=$R"; tail -n +2 "$S/common.sh"; } > "$W/c.sh"; cat "$W/c.sh" "$S/mount-helpers.sh" "$S/$n.sh" > $m/update-binary; echo '# Dummy. Lineage recovery runs update-binary (shell).' > $m/updater-script
 sh -n $m/update-binary; find $d -exec touch -t 198001010000 {} +; rm -f "$O/v50-fingerprint-$R-$n.zip"; (cd $d && zip -qrX "$O/v50-fingerprint-$R-$n.zip" .); done
(cd "$O" && sha256sum *.zip > SHA256SUMS); rm -r "$W"
