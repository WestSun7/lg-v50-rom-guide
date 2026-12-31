# Installing VoLTE on the V50 (LineageOS 24.0)

[한국어](INSTALL.md) | **English** | [About and downloads](README.en.md)

For: LM-V500N, LineageOS 24.0 by pipecitooficial (2026-12-30), PityKernel v1.4.

With that setup and a KT MVNO SIM, installing, booting, VoLTE registration, calls and texts were confirmed (2026-12-31). SKT and LG U+ have not been tested on this ROM, and no version of the uninstall zip has ever been run. Results for each item are in the [README](README.en.md#what-has-been-tested-2026-12-31).

- `v50-volte-los24-a17.4-install.zip`: install
- `v50-volte-los24-a17.4-uninstall.zip`: uninstall

Check the downloads with `sha256sum -c SHA256SUMS`.

## What it changes

It installs an open-source IMS app ([joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage), Apache-2.0) as a system app in place of LG's own. It writes only to `system` and `product` in the active slot, and leaves the kernel, vendor and your data alone. No root needed.

| Location | Files |
|---|---|
| `/system/priv-app/JoanIms/` | The IMS app, `org.joan.ims` |
| `/system/etc/permissions/`, `default-permissions/` | App permissions, IMS feature declaration |
| `/product/overlay/` | Sets the default IMS app and allows VoLTE on the device |

The target ROM is signed with AOSP's public test keys, so the app is too. Do not use it on a ROM signed with other keys. If you have an older version, install straight over it. A ROM update removes the app, so install it again afterwards.

## Install

1. Have the ROM zip, `boot.img` and the uninstall zip ready on a PC, and back up anything important.
2. Set the preferred network to **LTE**. With 3G only, VoLTE cannot register.
3. Run `adb reboot sideload`, then `adb sideload v50-volte-los24-a17.4-install.zip`. If a signature warning appears, choose to continue on the phone.
4. **Before** rebooting, save the log if adb works in recovery: `adb pull /tmp/joan-volte.log`. You must see `Done. Reboot system.` If you see `ERROR`, do not reboot; read the log first.
5. After rebooting, grant the permissions. **Without the microphone permission the other side cannot hear you.**

```
adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
```

Without a PC, open **joan IMS** once from the app list and allow them there.

6. Turn airplane mode on and off, then check that the status bar shows **LTE**. If it stays on 3G or H, do it once more. VoLTE does not register while the phone is on 3G.

## Check

```
adb shell cmd overlay lookup com.android.phone com.android.phone:string/config_ims_mmtel_package   # org.joan.ims
adb shell cmd overlay lookup android android:bool/config_device_volte_available                    # true
adb shell content query --uri content://org.joan.ims.state
```

You are registered when the state shows `volte_gate` as `applied` and `registered` as `true`. It can take a few minutes. Then test, with an ordinary mobile number: an outgoing call, an incoming call, sound both ways, SMS, and an incoming call after the screen has been off for 10 minutes or more. Never test with an emergency number.

## If it does not work

Save the records first. **They contain your phone number and subscriber details, so do not post them publicly.**

```
adb shell content query --uri content://org.joan.ims.state > state.txt
adb shell content read --uri content://org.joan.ims.state/trace > trace.txt
adb shell content read --uri content://org.joan.ims.state/capture > capture.txt
adb logcat -b all -d > logcat.txt
```

Change one thing at a time, then turn airplane mode on and off. To undo a setting: `adb shell settings delete global <name>`.

| Symptom | Try |
|---|---|
| Stops after a 401 with no `Security-Server` | `adb shell settings put global joan_allow_no_ipsec 1` |
| Registered, but outgoing calls are refused (380, 403 and so on) | Ask your carrier about VoLTE on this line and which phone model it has on record |
| After a reboot only 3G or H shows and `registered` is `false` | Turn airplane mode on and off, and check again once LTE shows |
| Ringback overlaps or sounds wrong | `adb shell settings put global joan_early_media 0` (Android's tone only) |
| Dialled number format looks wrong | `adb shell settings put global joan_dial_format 3` |
| Texts do not arrive on KT | Check that `trace` shows `sms over ims=on`. If not, `adb shell settings put global joan_sms_over_ims 1` |
| The app is there but `content query` fails | Look for `org.joan.ims` and `avc: denied` in logcat |

If you need calls meanwhile, set the network to **3G only**. This worked on a KT MVNO SIM. It does not work on LG U+, which has no 3G voice network.

## Emergency calls

The app does not handle emergency calls and leaves them to 3G. The phone tested did not fall back from LTE to 3G by itself, so **emergency calls may not connect**. Keep another phone at hand.

## Undo

Run `adb reboot sideload`, then `adb sideload v50-volte-los24-a17.4-uninstall.zip`. If the phone does not boot, enter recovery with the buttons and sideload the same zip. If that fails, sideload the ROM zip again. Remove any `joan_*` settings you changed with the command above.

## Build it yourself

Apply [patches/v50-ims](../patches/v50-ims) (0001 to 0007) with `git am` to upstream commit `d2802993e668`, then run `scripts/build-los24-zips.sh` in that source tree. Its arguments are listed at the top of the script.
