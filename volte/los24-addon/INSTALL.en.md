# V50 VoLTE: troubleshooting

[한국어](INSTALL.md) | **English**

**The install steps are in [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md#install).** This page lists what to try for each symptom and which files change.

## If it does not work

| Symptom | Try |
|---|---|
| After a reboot only 3G or H shows and `registered` is `false` | Turn airplane mode on and off, and check again once LTE shows |
| The other side cannot hear you | Check the microphone permission of the joan IMS app |
| Registered, but outgoing calls are refused (380, 403 and so on) | Ask your carrier about VoLTE on this line and which phone model it has on record |
| Texts do not arrive on KT | `adb shell settings put global joan_sms_over_ims 1` |
| Ringback overlaps or sounds wrong | `adb shell settings put global joan_early_media 0` |
| Stops after a 401 with no `Security-Server` | `adb shell settings put global joan_allow_no_ipsec 1` |
| Dialled number format looks wrong | `adb shell settings put global joan_dial_format 3` |
| The app is there but the state command fails | Look for `org.joan.ims` and `avc: denied` in logcat |

Change one thing at a time, then turn airplane mode on and off. Undo a setting with `adb shell settings delete global <name>`. If you need calls right away, set the network to **3G only**. This worked on a KT MVNO SIM; it does not work on LG U+, which has no 3G voice network.

Save records like this. **They contain your phone number and subscriber details, so do not post them publicly.**

```
adb shell content query --uri content://org.joan.ims.state > state.txt
adb shell content read --uri content://org.joan.ims.state/trace > trace.txt
adb shell content read --uri content://org.joan.ims.state/capture > capture.txt
adb logcat -b all -d > logcat.txt
```

## What it changes

It writes only to `system` and `product` in the active slot, and leaves the kernel, vendor and your data alone.

| Location | Files |
|---|---|
| `/system/priv-app/JoanIms/` | The IMS app, `org.joan.ims` |
| `/system/etc/permissions/`, `default-permissions/` | App permissions, IMS feature declaration |
| `/product/overlay/` | Sets the default IMS app and allows VoLTE on the device |
