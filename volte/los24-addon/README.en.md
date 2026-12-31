# VoLTE add-on for LG V50 (LineageOS 24)

[한국어](README.md) | **English**

| | |
|---|---|
| **How to install** | **[Install steps in lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md#install)** |
| **Download** | **[a17.4 release](https://github.com/WestSun7/lg-v50-volte/releases/tag/a17.4)** (test build) |
| If it does not work | [What to try for each symptom](INSTALL.en.md) |
| What works, test results | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md#what-works-and-how-it-was-tested) |

Calls, texts and picture messages (MMS) work over LTE on one KT MVNO line. SKT and LG U+ are untested. **Emergency calls may not connect**, so keep another phone at hand and never test with an emergency number.

## How it was solved

Calls over LTE need an app that handles VoLTE (IMS), and LineageOS does not have LG's own. That is why LTE data worked but calls did not.

1. We picked an open-source app with a record of working calls on the V50, and fixed it to compile on Android 17.
2. We signed it with AOSP's public test key, the same key as the ROM, so that it gets system permissions.
3. We made it the default IMS app and turned VoLTE on.
4. The kernel does not run KernelSU modules at boot, so a recovery zip writes the app straight into the system.
5. On KT, we then fixed texts, hanging up, declined calls, ringback and long calls one by one.

The cause of each problem is in [docs/05-volte.md](../../docs/05-volte.md) (Korean), and the source is in [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte).

## Versions

| Version | Changes |
|---|---|
| a17.4 | Fixes missing the other side's hang-up after a registration refresh during a call |
| a17.3 (not published) | Fixes the other side staying connected after we hang up, declined calls showing dialling, and the missing ringback tone |
| a17.2 (not published) | Texts are on by default for KT. Stricter checks in the install and uninstall zips |
| a17.1 | First version. **It has none of the fixes above. The other side may stay connected after you hang up, which could be billed, so please move to a17.4** |

Install it straight over an older version. You can remove the setting for texts you turned on in a17.1 with `adb shell settings delete global joan_sms_over_ims`. Texts over IMS are also on for LG U+, and off on SKT as the upstream developer advises.

Credits and licence are in [NOTICE](../NOTICE.md).
