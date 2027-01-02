#!/usr/bin/env bash
# Build the install and uninstall recovery zips for a LineageOS 24
# (Android 17) ROM signed with AOSP's public test keys.
#
#   scripts/build-los24-zips.sh <sdk> <system.jar> <platform.pk8> <platform.x509.pem> <out dir>
#
# <sdk>         has platforms/android-37 and build-tools/37.0.0
# <system.jar>  AOSP prebuilts/sdk 37/system/android.jar: the real SystemApi
# platform.*    build/make/target/product/security. The ROM's own platform key
#               exempts the app from the hidden-API checks.
set -euo pipefail
sdk=$1 sysjar=$2 pk8=$3 pem=$4 out=$5
cd "$(dirname "$0")/.."
bt=$sdk/build-tools/37.0.0
jar=$sdk/platforms/android-37/android.jar
ver=$(sed -n 's/.*versionName="[^"]*-\(a17[^"]*\)".*/\1/p' ims-service/AndroidManifest.xml)
w=$(mktemp -d); trap 'rm -rf "$w"' EXIT
mkdir -p "$w/obj" "$w/dex" "$out"

sign() { # <in> <out>
    "$bt/zipalign" -f -P 16 4 "$1" "$1.al"
    "$bt/apksigner" sign --key "$pk8" --cert "$pem" --min-sdk-version 35 \
        --v4-signing-enabled false --out "$2" "$1.al"
}

# Stubs supply the few members the SystemApi hides; they never ship.
javac -nowarn --release 17 -cp "$sysjar" -d "$w/obj" \
    $(find ims-service/stubs ims-service/src -name '*.java')
"$bt/d8" --release --min-api 35 --lib "$sysjar" --output "$w/dex" \
    $(find "$w/obj/org" -name '*.class')
"$bt/aapt2" link -o "$w/ims.apk" -I "$jar" \
    --manifest ims-service/AndroidManifest.xml -A ims-service/assets
(cd "$w/dex" && TZ=UTC touch -t 198001010000 classes.dex && zip -qX "$w/ims.apk" classes.dex)
sign "$w/ims.apk" "$w/joan-ims.apk"

for o in rro:joan-ims-rro rro-fw:joan-fw-volte; do
    d=${o%%:*} n=${o##*:}
    "$bt/aapt2" compile --dir "$d/res" -o "$w/$d.zip"
    "$bt/aapt2" link -o "$w/$d.apk" -I "$jar" \
        --manifest "$d/AndroidManifest.xml" "$w/$d.zip" --auto-add-overlay
    sign "$w/$d.apk" "$w/$n.apk"
done

python3 -I - "$PWD" "$w" "$out" "$ver" <<'PY'
import sys, zipfile
root, w, out, ver = sys.argv[1:]
G = 'META-INF/com/google/android/'
def pack(name, files):
    with zipfile.ZipFile(f'{out}/{name}', 'w') as z:
        for arc, p in files.items():
            e = zipfile.ZipInfo(arc, (1980, 1, 1, 0, 0, 0))
            e.compress_type = zipfile.ZIP_DEFLATED
            e.external_attr = (0o755 if arc.endswith('binary') else 0o644) << 16
            z.writestr(e, open(p, 'rb').read())
script = f'{root}/{G}updater-script'
pack(f'v50-volte-los24-{ver}-install.zip', {
    G + 'update-binary': f'{root}/scripts/update-binary',
    G + 'updater-script': script,
    'LICENSE': f'{root}/LICENSE',
    'app/joan-ims.apk': f'{w}/joan-ims.apk',
    'app/joan-ims-rro.apk': f'{w}/joan-ims-rro.apk',
    'app/joan-fw-volte.apk': f'{w}/joan-fw-volte.apk',
    'etc/permissions/org.joan.ims.xml': f'{root}/permissions/org.joan.ims.xml',
    'etc/permissions/android.hardware.telephony.ims.xml':
        f'{root}/permissions/android.hardware.telephony.ims.xml',
    'etc/default-permissions/org.joan.ims.xml':
        f'{root}/permissions/default-permissions-org.joan.ims.xml',
})
pack(f'v50-volte-los24-{ver}-uninstall.zip', {
    G + 'update-binary': f'{root}/scripts/update-binary-cleanup',
    G + 'updater-script': script,
})
PY
