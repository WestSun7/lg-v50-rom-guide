# LG V50 VoLTE (LineageOS 24)

[한국어](README.md) | **English**

Source of an IMS app that gives the LG V50 ThinQ (LM-V500N) VoLTE calls and texts on LineageOS 24.0 (Android 17). It uses no LG or Qualcomm apps.

> **Based on [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage), adapted for the LG V50 and LineageOS 24.** That repository comes from the original work for the LG V30, [ShapeShifter499/joan-volte-lineage](https://github.com/ShapeShifter499/joan-volte-lineage). This version is not made or endorsed by the original authors; please don't take its problems to them. Their description is in [README.upstream.md](README.upstream.md).

**Download:** [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) · **[Install steps](#install)** · [What works](#what-works-and-how-it-was-tested)

> **Emergency calls may not connect.** The app does not handle them and leaves them to 3G. Keep another phone at hand, and never test with an emergency number.

## Install

No root is needed and no data is erased. Install it straight over an older version.

### What you need

- An LG V50 ThinQ (LM-V500N) with the LineageOS 24.0 listed under [Test environment](#test-environment). The ROM must be Android 17 and signed with AOSP's public test keys. Official LineageOS will not work.
- LineageOS recovery
- A PC, a USB cable and [adb](https://developer.android.com/tools/releases/platform-tools), with **USB debugging** turned on in the phone
- `v50-volte-los24-a17.4-install.zip` and `v50-volte-los24-a17.4-uninstall.zip` from the [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)
- Your ROM zip and `boot.img` in case something goes wrong, and a backup of anything important

Check the download. The result must match `SHA256SUMS` in the release.

```
certutil -hashfile v50-volte-los24-a17.4-install.zip SHA256
```

On Linux, use `sha256sum v50-volte-los24-a17.4-install.zip`.

### Steps

1. Set the phone's preferred network type to **LTE**. It cannot register on 3G.
2. In the folder with the zip, run:

   ```
   adb reboot sideload
   adb sideload v50-volte-los24-a17.4-install.zip
   ```

3. If the phone says "Signature verification failed", choose **Yes**. It appears because the zip is not signed for this recovery.
4. Look at the phone's screen.
   - `Done. Reboot system.` means it is installed. Choose **Reboot system now**.
   - If you see `ERROR`, **do not reboot.** Choose **Advanced → Enable ADB**, save the log with `adb pull /tmp/joan-volte.log`, and look for the cause.
   - Do not choose **Factory reset** or **Format data**. They erase your data.
5. Open **joan IMS** from the app list and allow every permission. **Without the microphone permission the other side hears nothing.** You can also do it from the PC:

   ```
   adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
   adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
   adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
   adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
   adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
   ```

6. Turn airplane mode on and off.

### Check that it works

When the status bar shows **LTE**, read the state from the PC:

```
adb shell content query --uri content://org.joan.ims.state
```

`registered` = `true` and `volte_gate` = `applied` mean it is registered. This can take a few minutes. Then make and receive a call with another phone, listen on both sides, and exchange texts. **Never test with an emergency number.**

### If LTE is not shown or it does not register

- If the status bar shows 3G or H, turn airplane mode on and off. This happened once after a reboot, and that fixed it.
- Check that the preferred network type is LTE and that **joan IMS** has all its permissions.
- If you urgently need to call on KT, set the preferred network type to 3G. Calls worked over 3G on the tested line.
- [TROUBLESHOOTING.en.md](TROUBLESHOOTING.en.md) lists what to try for each symptom.

### After a ROM update

A ROM update removes this app. Install the zip again the same way.

### Uninstall

```
adb reboot sideload
adb sideload v50-volte-los24-a17.4-uninstall.zip
```

**The uninstall zip has never been run.** If it fails, install the ROM zip again. If the phone does not boot, enter recovery with the buttons and follow the same steps.

## What works, and how it was tested

Tested on **one phone and one KT MVNO line**. Other phones, ROMs and lines may differ.

### Test environment

| Item | Value |
|---|---|
| Test date | 2026-12-31 |
| Phone | LG V50 ThinQ, LM-V500N (`flashlmdd`). The tested phone reports itself as `LM-G850N` |
| ROM | [LineageOS 24.0, unofficial, by pipecitooficial, 2026-12-30 hotfix](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) |
| LineageOS version | `24.0-20261230-UNOFFICIAL-flashlmdd` |
| Build number | `CP2A.260605.016 test-keys` (`1798644668`) |
| Android | 17 (API 37) |
| Security patch | 2026-12-01 (vendor 2022-08-01) |
| Kernel | [PityKernel v1.4](https://github.com/pipeprogamer89/PityKernel), `4.14.357-openela-PityKernel+` |
| Root | KernelSU-Next v3.4.2-405 (not needed by this app) |
| Baseband | `5.3.c1-00109-SM8150_GENFUSION_PACK-8.354299.2` |
| Carrier | One KT MVNO line (MCC/MNC 450-08) |
| Network | LTE, IMS over IPv4 with IPsec |
| Google apps | None |
| VoLTE app | `0.4.0-alpha75-kr14-a17.4`; `a17.3` for the rows marked a17.3 |

### Results

| Feature | Result | Version tested |
|---|---|---|
| VoLTE registration | Works. Registers with KT using SIM authentication (AKAv1-MD5) and IPsec | a17.4 |
| Registration after a reboot | Works. Came up on LTE and registered about 2 seconds later | a17.4 |
| Automatic re-registration | Works. About every 8 minutes (479 s), both idle and during a call | a17.4 |
| Making a call | Works | a17.4 |
| Receiving a call | Works. Starts ringing 0.25 to 0.3 s after the call reaches the phone | a17.4 |
| Long call | Works. 11 min 30 s with one re-registration during the call, 0% loss in received audio | a17.4 |
| The other side hangs up | Works. Ends at once, also in the long call | a17.4 |
| Hanging up a received call | Works | a17.4 |
| Hanging up a call you made | Works. It ends for the other side too | a17.3 |
| Hanging up before an answer | Works, both while ringing and during an announcement | a17.4 |
| Ringback tone | Heard | a17.3 |
| The other side declines | KT's announcement plays. Not seen: whether the call ends by itself after the announcement | a17.3 |
| Receiving a call in standby | Works. Rang at once after about 30 minutes of deep sleep, unplugged with the screen off | a17.4 |
| Receiving a text | Works | a17.4 |
| Sending a text | Works | a17.3 |
| Receiving a picture message (MMS) | Works. One message of about 700 KB, over LTE | a17.4 |
| Sending a picture message (MMS) | Works. One message of about 700 KB, over LTE, accepted by the carrier | a17.4 |

Calls use the AMR-WB codec.

## Not tested, or known not to work

| Item | Status |
|---|---|
| Emergency calls | Not implemented in the app. Whether they work over 3G could not be tested |
| Phone on 3G after a boot | **Does not register.** Happened in 1 of 5 logged boots; turning airplane mode on and off fixed it. Cause unknown |
| Late ringing after idle | One call rang a few seconds late (an estimate). The delay seems to come before the call reached the phone |
| SKT | Not tested. In upstream's LineageOS 22.2 notes it registers, but outgoing calls are refused |
| LG U+ | Not tested. In upstream's LineageOS 22.2 notes calls and texts work |
| Other KT lines | Not tested |
| Receiving a text in deep sleep | Not tested |
| Bluetooth calls | Not tested |
| Uninstall zip | Never run |

It works properly only on Android 17 ROMs signed with AOSP's public test keys, not on official LineageOS.

## Changes from upstream

- Compiles against the real Android 17 telephony API
- Builds entirely from Soong, plus a script that makes install and uninstall zips for LineageOS 24
- Corrects the route order in calls you make, so that hanging up and declines reach the other side and the carrier
- Plays a ringback tone and the carrier's announcements
- Keeps the receiving port across re-registrations, so a long call no longer misses the other side hanging up
- Turns SMS over IMS on by default for KT (450-02, 04, 08) and treats 450-04 as KT

[V50-CHANGES.md](V50-CHANGES.md) lists the files. Files that were changed carry a notice saying so.

## Building

### Install zips

You need bash, JDK 17 or newer, `zip`, Python 3, and the Android SDK's `platforms/android-37` and `build-tools/37.0.0`.

```
scripts/build-los24-zips.sh <sdk> <system.jar> <platform.pk8> <platform.x509.pem> <out dir>
```

- `<system.jar>`: `37/system/android.jar` from AOSP's `prebuilts/sdk`
- `platform.pk8`, `platform.x509.pem`: the public test key from AOSP's `build/make/target/product/security`. It must be the key the ROM is signed with.

The a17.4 zips in the release were built from `a17.4` and the source is now merged into `addons/volte/`. `main` adds documentation and change notices after it, so zips built from `main` have different checksums.

### Inside a ROM

Put this folder (`addons/volte/`) at `vendor/lge/joan-ims/` and run `rom-integration/apply.sh` (or add one line to the device makefile). A full ROM built this way has not been tested on a phone.

```
$(call inherit-product, vendor/lge/joan-ims/joan-ims.mk)
```

## How it was solved

Calls over LTE need an app that handles VoLTE (IMS), and LineageOS does not have LG's own — which is why LTE data worked while calls did not.

1. Picked an open-source app with a record of working calls on the V50 and fixed it to compile on Android 17.
2. Signed it with AOSP's public test key (the same key as the ROM) so it gets system permissions.
3. Made it the default IMS app and turned VoLTE on.
4. Packaged it as a recovery zip writing directly into the system partition so it works even without root/KernelSU modules.
5. Fixed KT texts, hanging up, declined calls, ringback, and long-call re-registration one by one.

The cause of each problem is in [docs/05-volte.md](../../docs/05-volte.md) (Korean).

### Versions

| Version | Changes |
|---|---|
| `a17.4` | Fixes missing the other side's hang-up after a registration refresh during a call |
| `a17.3` (not published) | Fixes the other side staying connected after we hang up, declined calls showing dialling, and the missing ringback tone |
| `a17.2` (not published) | Texts are on by default for KT. Stricter checks in the install and uninstall zips |
| `a17.1` | First version (**none of the fixes above; please move to `a17.4`**) |

## License

[Apache License 2.0](LICENSE) (full credits and change notices in [NOTICE.md](../../NOTICE.md)). Upstream's licence and copyright notices are kept. This is an unofficial project, not affiliated with LG, any carrier or LineageOS.
