# LG V50 fingerprint (LineageOS 24)

[한국어](README.md) | **English**

A zip, with its source, that adds the missing fingerprint support to unofficial LineageOS 24.0 (Android 17) on the LG V50 ThinQ (LM-V500N). Once installed, you can enrol fingerprints and unlock the phone with them.

**Download:** [install zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/addons-2027.01.02/v50-fingerprint-fp2-install.zip) · [uninstall zip](https://github.com/WestSun7/lg-v50-rom-guide/releases/download/addons-2027.01.02/v50-fingerprint-fp2-uninstall.zip) · [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)

**Jump to:** [Install](#install) · [If it does not work](#if-it-does-not-work) · [Uninstall](#uninstall) · [Test results](#test-results)

> This is an unofficial add-on, not made by the ROM's developer or LineageOS. Please don't take its problems to them. It was tested on one phone only.

## Install

No root is needed and no data is erased.

### What you need

- An LG V50 ThinQ (LM-V500N) with the LineageOS 24.0 listed under [Test environment](#test-environment)
- LineageOS recovery
- A PC, a USB cable and [adb](https://developer.android.com/tools/releases/platform-tools), with **USB debugging** turned on in the phone
- The install zip and the uninstall zip from above
- Your ROM zip in case something goes wrong, and a backup of anything important

Check the download. The result must match `SHA256SUMS` in the release.

```
certutil -hashfile v50-fingerprint-fp2-install.zip SHA256
```

On Linux, use `sha256sum v50-fingerprint-fp2-install.zip`.

### Steps

1. Open a command window in the folder with the zip and run this. The phone restarts into recovery.

   ```
   adb reboot sideload
   ```

2. When the phone shows the sideload screen, run:

   ```
   adb sideload v50-fingerprint-fp2-install.zip
   ```

3. If the phone says "Signature verification failed", choose **Yes**. It appears because the zip is not signed for this recovery.
4. Look at the phone's screen.
   - `Done. Reboot system.` means it is installed. Choose **Reboot system now**.
   - `ERROR` means it was not installed. See [If it does not work](#if-it-does-not-work).
   - Do not choose **Factory reset** or **Format data**. They erase your data.
5. Wait about a minute after the phone starts. In the security section of Settings, set a screen lock such as a PIN, then enrol a fingerprint.
6. Turn the screen off and check that the sensor on the back unlocks the phone.

### After a ROM update

A ROM update removes the add-on. Install the zip again the same way.

## If it does not work

**The installer shows `ERROR`.** It removes the files it was adding. To see the cause, choose **Advanced → Enable ADB** in recovery before you reboot, and save the log:

```
adb pull /tmp/v50-fingerprint.log
```

`the ROM already has ...` or `the ROM already declares ...` means your ROM already includes fingerprint support and does not need this zip.

**It installed, but Settings shows no fingerprint option.** Read the log (on Linux, use `grep -iE "fingerprint|gf_hal|goodix"` instead of `findstr`):

```
adb logcat -b all -d | findstr /i "fingerprint gf_hal goodix"
```

- `fingerprint module opened`: the sensor opened.
- `fingerprint module did not open; reporting no sensor`: the sensor could not be opened. On another ROM, the command below must list both `tee_device` and `fingerprint_device`. If it does not, the add-on cannot work on that ROM.

  ```
  adb shell grep -E "hal_fingerprint_default.*(tee_device|fingerprint_device)" /vendor/etc/selinux/vendor_sepolicy.cil
  ```

Before you post a log in [Issues](https://github.com/WestSun7/lg-v50-rom-guide/issues), check it for personal information.

## Uninstall

```
adb reboot sideload
adb sideload v50-fingerprint-fp2-uninstall.zip
```

**The uninstall zip has not been run on a phone yet.** If it fails, install your ROM zip again without erasing data. That can also remove other add-ons you installed. If the phone does not start, enter recovery with the buttons and follow the same steps.

## Test results

| Item | Result |
|---|---|
| Enrolling and unlocking | Works |
| Unlocking after a reboot | Works |
| Matching speed | About 0.1 s, 10 of 10 matched, not counting the time the screen takes to turn on |
| Installing over the earlier test version (fp1) | Works; this is how the tested phone was installed |
| First install without fp1 | Not tested on a phone |
| Uninstall zip | Not tested on a phone |
| Other models or ROM builds | Not tested |
| Fingerprint prompts in apps, such as banking apps | No record of a check |

### Test environment

| Item | Value |
|---|---|
| Test date | 2026-12-31 |
| Phone | LG V50 ThinQ, LM-V500N (`flashlmdd`) |
| ROM | [LineageOS 24.0, unofficial, by pipecitooficial, 2026-12-30 hotfix](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) |

### Known issue

The ROM's SELinux rules stop the secure-world service (`qseecomd`) from writing to `/mnt/vendor/persist-lg/goodix`. No visible effect so far. This zip does not change SELinux rules.

## What it installs

The ROM has LG's fingerprint libraries but lacks the service that connects them to Android. The zip adds five new files to `/vendor` on the active slot. It changes no existing file and contains no LG files.

| Path (`/vendor`) | Purpose |
|---|---|
| `bin/hw/android.hardware.biometrics.fingerprint-service.lineage` | Fingerprint service |
| `etc/init/android.hardware.biometrics.fingerprint-service.lineage.rc` | Starts the service at boot |
| `etc/vintf/manifest/android.hardware.biometrics.fingerprint-service.lineage.xml` | Declares the fingerprint HAL |
| `etc/permissions/android.hardware.fingerprint.xml` | Declares the fingerprint feature |
| `etc/v50-fingerprint-addon` | Install marker |

### Differences from LineageOS

- If the sensor does not open, it tries up to three times and then reports that there is no sensor.
- It sets the version of the authentication token used for enrolling, and rejects malformed tokens.
- It keeps the sensor off during a lockout after too many failed attempts.
- The sensor position defaults to `rear`.

The full difference is in [changes-from-upstream.patch](changes-from-upstream.patch).

## Build

You need Linux, the Android NDK (r30 for the release), `aidl` from Android SDK build-tools 37, and four LineageOS repositories on the `lineage-24.0` branch, checked out in one folder under these names:

| Folder | Repository |
|---|---|
| `hi` | [android_hardware_interfaces](https://github.com/LineageOS/android_hardware_interfaces/tree/lineage-24.0) |
| `fn` | [android_frameworks_native](https://github.com/LineageOS/android_frameworks_native/tree/lineage-24.0) |
| `hh` | [android_hardware_libhardware](https://github.com/LineageOS/android_hardware_libhardware/tree/lineage-24.0) |
| `sc` | [android_system_core](https://github.com/LineageOS/android_system_core/tree/lineage-24.0) |

```
NDK=<ndk> AIDL=<build-tools>/aidl AOSP=<folder above> bash build.sh out
bash zip/pack.sh out/android.hardware.biometrics.fingerprint-service.lineage zip/upstream/feature.xml out fp2
```

## License

[Apache License 2.0](LICENSE). Sources are listed in [NOTICE.md](NOTICE.md). This is an unofficial project with no connection to LG, Goodix or LineageOS. You install it at your own risk.
