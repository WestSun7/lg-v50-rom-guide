# VoLTE add-on for LG V50 (LineageOS 24)

[한국어](README.md) | **English**

Recovery zip that adds VoLTE to LineageOS 24.0 on the LG V50 ThinQ (LM-V500N). No root needed.

| | |
|---|---|
| Install zip | [v50-volte-los24-install.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-install.zip) |
| Uninstall zip | [v50-volte-los24-uninstall.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-uninstall.zip) |
| How to install | **[Steps below](#install)** |
| Checksums | [SHA256SUMS](SHA256SUMS) |

## What has been tested (2026-12-31)

One combination only: LM-V500N, LineageOS 24.0 by pipecitooficial (2026-12-30), PityKernel v1.4, one line on a KT MVNO SIM (450-08).

| Carrier | This zip | Upstream app on LineageOS 22.2 |
|---|---|---|
| KT (MVNO) | **Calls and texts work over LTE.** Hanging up has a [known issue](#known-issues-kt-2026-12-31). Texts work once the setting in step 7 below is on. MMS and long standby are not recorded | No record |
| LG U+ | Not tested | Calls and SMS worked |
| SKT | Not tested | Registered, but outgoing calls were refused |

The app also carries settings for carriers outside Korea. None of them has been tried with this zip.

## Known issues (KT, 2026-12-31)

**A fixed version is being made.** If you are not in a hurry, wait for it.

1. **After you hang up a call you made, the other side may stay connected, and you could be billed for it.** Until this is fixed, have the other person hang up too. The message that ends the call (BYE) carries its route in the wrong order, so KT's server rejects it with `481`. Confirmed on a17.1, the version you can download now.
2. **No ringback tone while dialling.** Sound is normal once the other side answers. Seen on the test version a17.2; not checked on a17.1.
3. **If the other side declines, the screen keeps showing dialling for about 24 seconds.** Seen on the test version a17.2; not checked on a17.1.

## Before you install

- **Emergency calls may not connect.** The app does not handle them. Keep another phone at hand, and never test with an emergency number.
- It only suits **ROMs signed with AOSP's public test keys**, not official LineageOS or ROMs signed with their own keys. Anyone can sign with those keys, so such ROMs are less secure.
- It is built for Android 17 (SDK 37) and refuses older versions.
- The uninstall zip has not been tried on a phone. Have the ROM zip and a backup ready.
- Install it again after every ROM update.
- On the ROM tested, the signal icon may stay at one bar. This is a display problem in the ROM, which lacks `android.hardware.radio-service.lge`, and does not come from this zip. The real signal was good at the time (RSRP -85 dBm).
- Do not add it to a ROM that already ships another IMS app, such as `generic-ims`.

## Install

Read [Before you install](#before-you-install) above first. You need adb on a PC and USB debugging turned on.

1. Download the install and uninstall zips. Keep your ROM zip and its `boot.img` on the PC too, in case something goes wrong, and back up anything important.
2. Check the download. The output of `certutil -hashfile v50-volte-los24-install.zip SHA256` (Windows) or `sha256sum v50-volte-los24-install.zip` (Linux) must match [SHA256SUMS](SHA256SUMS).
3. Set the preferred network to **LTE**. With 3G only, VoLTE cannot register.
4. Run these in the folder that holds the zip. If a signature warning appears, choose to continue on the phone.

```
adb reboot sideload
adb sideload v50-volte-los24-install.zip
```

5. When the phone shows `Done. Reboot system.`, reboot. If it shows `ERROR`, **do not reboot**: save the log with `adb pull /tmp/joan-volte.log` and find the cause first.
6. After rebooting, grant the app its permissions. **Without the microphone permission the other side cannot hear you.** Open **joan IMS** from the app list and allow them, or run this on the PC:

```
adb shell pm grant org.joan.ims android.permission.RECORD_AUDIO
adb shell pm grant org.joan.ims android.permission.READ_PHONE_STATE
adb shell pm grant org.joan.ims android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.joan.ims android.permission.ACCESS_BACKGROUND_LOCATION
```

7. **On KT and KT MVNOs, turn on the setting for texts.** Without it calls work but texts do not arrive. It survives a reboot. The app turns it on by itself for LG U+. Leave it off on SKT, as the upstream developer advises.

```
adb shell settings put global joan_sms_over_ims 1
```

8. Turn airplane mode on and off and wait a few minutes. VoLTE is on when the output below shows `volte_gate` as `applied` and `registered` as `true`.

```
adb shell content query --uri content://org.joan.ims.state
```

9. With an ordinary mobile number, check an outgoing call, an incoming call, sound both ways and SMS. Never test with an emergency number.

**To remove it**, run `adb reboot sideload`, then `adb sideload v50-volte-los24-uninstall.zip`. That zip has not been tried yet; if it fails, install the ROM zip again. Remove the step 7 setting separately with `adb shell settings delete global joan_sms_over_ims`.

Troubleshooting and the list of changed files are in [INSTALL.en.md](INSTALL.en.md).

## How it was solved

**Cause.** Calls over LTE need an app that handles VoLTE (IMS). On stock firmware that is LG's own `com.lge.ims`, which LineageOS does not have. So the phone tested had LTE data but no calls, while calls worked with the network set to 3G only, which does not need the app.

**Fix.**

1. **Choosing an app.** We picked the V50 branch of the open-source [joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage). It has a record of working LG U+ calls on a V50 with LineageOS 22.2, and needs no files from LG firmware.
2. **Adapting it to Android 17.** Upstream builds against hand-written API definitions, and the code did not compile against the real Android 17 API. We fixed the differences ([0001](../patches/v50-ims/0001-ims-service-Compile-against-the-real-Android-17-tele.patch)).
3. **Correcting KT's settings.** SIMs on 450-04 were given LG U+ settings ([0003](../patches/v50-ims/0003-ims-service-Give-KT-s-450-04-the-KT-profile.patch)). The SIM tested is on 450-08, which already got KT's settings, so this fix has not been checked with a real SIM.
4. **Getting system permissions.** The app only receives the permissions it needs if it is signed with the same key as the ROM. We confirmed that the target ROM uses AOSP's public test key and signed the app with it.
5. **Turning VoLTE on.** Two overlays make this the default IMS app and mark the device as VoLTE capable. The app itself switches on the carrier setting that allows VoLTE when it runs.
6. **Installing from recovery.** PityKernel v1.4 on the phone tested does not run KernelSU modules at boot, so the zip writes to the system partitions directly instead. That is also why no root is needed ([0004](../patches/v50-ims/0004-Package-for-LineageOS-24-as-a-recovery-add-on.patch)).
7. **Turning on texts for KT.** At first calls worked but texts did not arrive. By default the app receives texts over IMS only on LG U+ (450-06) and leaves other carriers to the older path. On the KT line tested, nothing arrived over that path. After setting `joan_sms_over_ims` to 1 and turning airplane mode on and off, the waiting texts came in within seconds.

**Result.** The app authenticated to KT's server with the SIM (AKAv1-MD5), set up an encrypted connection (IPsec) and registered. Calls and texts work over LTE. KT's APN and the kernel's IPsec support were already there and were used as they are.

Carrier differences and the options we ruled out are in [docs/05-volte.md](../../docs/05-volte.md) (Korean).

## Credits and licence

Based on [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) (original work by [ShapeShifter499](https://github.com/ShapeShifter499/joan-volte-lineage)), adapted for Android 17. Apache-2.0. See [NOTICE](../NOTICE.md) for what was changed and [patches](../patches/v50-ims) for the source changes. You install it at your own risk.
