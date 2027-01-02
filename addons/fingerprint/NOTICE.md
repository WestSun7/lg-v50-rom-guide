# 출처 / Sources

Unofficial add-on for the LG V50. Not made or endorsed by any of the projects below.

| Files | Source | License |
|---|---|---|
| `src/`, `zip/upstream/service.rc`, `zip/upstream/vintf.xml` | [LineageOS/android_hardware_lineage_interfaces](https://github.com/LineageOS/android_hardware_lineage_interfaces/tree/a8cf59b8e6afafa28d38a02efced5371fa0c5ead/biometrics/fingerprint/aidl), `lineage-24.0`, commit `a8cf59b8e6afafa28d38a02efced5371fa0c5ead` | Apache-2.0 |
| `zip/upstream/feature.xml` | Android Open Source Project | Apache-2.0 |
| `zip/mount-helpers.sh` | Installer of [joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage) through [addons/volte/](../volte), adapted | Apache-2.0 |

These files in `src/` were modified for the LG V50; every change is in `changes-from-upstream.patch`:
`Fingerprint.cpp`, `Fingerprint.h`, `FingerprintConfig.cpp`, `LockoutTracker.h`, `Session.cpp`, `Session.h`, `include/Legacy2Aidl.h`.

The service binary in the release also contains code generated from the AOSP AIDL interfaces, AOSP biometrics helper code (Apache-2.0) and LLVM libc++ (Apache-2.0 with LLVM Exceptions).
It loads LG's own fingerprint library from the phone at run time. No LG or Goodix file is included here.
