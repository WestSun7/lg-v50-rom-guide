#!/bin/bash
# Runs the zips against a small ext4 image standing in for /vendor. Needs root and loop devices.
# usage: zip-test.sh <fingerprint dir> <old version> <new version>
P=$1; OLD=$2; NEW=$3; cd $(mktemp -d); mkdir bin mnt
printf '#!/bin/sh\necho _b\n' > bin/getprop
printf '#!/bin/sh\nexec python3 -c "import os,sys;os.setxattr(sys.argv[2],\\"user.con\\",sys.argv[1].encode())" "$1" "$2"\n' > bin/chcon
printf '#!/bin/bash\nif [ "$1" = -Zd ]; then python3 -c "import os,sys;print(os.getxattr(sys.argv[1],\\"user.con\\").decode(),sys.argv[1])" "$2"; else exec /bin/ls "$@"; fi\n' > bin/ls
chmod +x bin/*; dd if=/dev/zero of=v.img bs=1M count=32 status=none; mkfs.ext4 -q v.img
L=$(losetup -f --show v.img); mkdir -p /dev/block/by-name; ln -sfn $L /dev/block/by-name/vendor_b
mount $L mnt; mkdir -p mnt/lib64/hw mnt/bin/hw mnt/etc/{vintf/manifest,init,permissions}; echo ro.board.platform=msmnile > mnt/build.prop
touch mnt/lib64/{libgf_hal,libgf_algo,libfpsph,hw/fingerprint.msmnile}.so; find mnt|sort>before; umount mnt
R=$NEW
run(){ unzip -p $P/$R/v50-fingerprint-$R-$1.zip META-INF/com/google/android/update-binary > ub; PATH=$PWD/bin:$PATH dash ub 3 1 $P/$R/v50-fingerprint-$R-$1.zip 2>&1 | grep -v '^ui_print$'; echo "-- exit ${PIPESTATUS[0]}"; mount | grep v50fp && echo STILL MOUNTED; }
same(){ mount $L mnt; rm -f mnt/fill mnt/etc/vintf/manifest.xml; find mnt | sort | diff before - && echo same-as-before; umount mnt; }
echo "### install"; run install; mount $L mnt; find mnt -type f -size +0 | xargs /bin/ls -ln; umount mnt
echo "### reinstall"; run install | tail -2
echo "### uninstall"; run uninstall; same
echo "### $OLD, then $NEW over it"; R=$OLD; run install | tail -2; R=$NEW; run install | tail -3; mount $L mnt; cat mnt/etc/v50-fingerprint-addon; umount mnt; run uninstall | tail -2; same
echo "### $OLD removed by $NEW uninstaller"; R=$OLD; run install | tail -2; R=$NEW; run uninstall | tail -2; same
echo "### ROM has own"; mount $L mnt; echo '<name>android.hardware.biometrics.fingerprint</name>' > mnt/etc/vintf/manifest.xml; umount mnt; run install | tail -2; same
echo "### full disk"; mount $L mnt; dd if=/dev/zero of=mnt/fill bs=4k 2>/dev/null; truncate -s -300K mnt/fill; umount mnt; run install | tail -5; same
losetup -d $L; rm -r /dev/block
