# VoLTE add-on for LG V50 (LineageOS 24)

[한국어](README.md) | **English**

Recovery zip that adds VoLTE to LineageOS 24.0 on the LG V50 ThinQ (LM-V500N). No root needed.

| | |
|---|---|
| Install zip | [v50-volte-los24-install.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-install.zip) |
| Uninstall zip | [v50-volte-los24-uninstall.zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-uninstall.zip) |
| How to install | **[INSTALL.en.md](INSTALL.en.md)** |
| Checksums | [SHA256SUMS](SHA256SUMS) |

## What has been tested (2026-12-31)

One combination only: LM-V500N, LineageOS 24.0 by pipecitooficial (2026-12-30), PityKernel v1.4, a KT MVNO SIM.

| Carrier | This zip | Upstream app on LineageOS 22.2 |
|---|---|---|
| KT (MVNO) | Installs, boots, registers for VoLTE on LTE. The user reports it works well; no itemised call test results yet | No record |
| LG U+ | Not tested | Calls and SMS worked |
| SKT | Not tested | Registered, but outgoing calls were refused |

The app also carries settings for carriers outside Korea. None of them has been tried with this zip.

## Before you install

- **Emergency calls may not connect.** The app does not handle them. Keep another phone at hand, and never test with an emergency number.
- It only suits **ROMs signed with AOSP's public test keys**, not official LineageOS or ROMs signed with their own keys. Anyone can sign with those keys, so such ROMs are less secure.
- It is built for Android 17 (SDK 37) and refuses older versions.
- The uninstall zip has not been tried on a phone. Have the ROM zip and a backup ready.
- Install it again after every ROM update.
- Do not add it to a ROM that already ships another IMS app, such as `generic-ims`.

## Credits and licence

Based on [b1ink301/joan-volte-lineage](https://github.com/b1ink301/joan-volte-lineage) (original work by [ShapeShifter499](https://github.com/ShapeShifter499/joan-volte-lineage)), adapted for Android 17. Apache-2.0. See [NOTICE](../NOTICE.md) for what was changed and [patches](../patches/v50-ims) for the source changes. You install it at your own risk.
