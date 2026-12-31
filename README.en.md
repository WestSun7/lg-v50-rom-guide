# LG V50 ThinQ ROM guide

[한국어](README.md) | **English**

## VoLTE add-on

A zip that adds VoLTE to LineageOS 24.0 on the LM-V500N. Calls and texts work over LTE on a KT MVNO SIM. **After you hang up a call you made, the other side may stay connected and you could be billed. See the [known issues](volte/los24-addon/README.en.md#known-issues-kt-2026-12-31); a fixed version is being made.** On KT you need to run [one command for texts](volte/los24-addon/README.en.md#install) after installing. LG U+ and SKT are untested. **Read the [warnings](volte/los24-addon/README.en.md#before-you-install) before downloading. Emergency calls may not connect.**

- **[How to install](volte/los24-addon/README.en.md#install)**, [how it was solved](volte/los24-addon/README.en.md#how-it-was-solved)
- [Download the install zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-install.zip) / [Download the uninstall zip](https://github.com/WestSun7/lg-v50-rom-guide/raw/main/volte/los24-addon/v50-volte-los24-uninstall.zip)
- [Test results](volte/los24-addon/README.en.md), [credits and licence](volte/NOTICE.md)

## About this repository

Notes for building custom ROMs and kernels for the LG V50 ThinQ (`flashlmdd`, LM-V500N / LM-V500EM), written mainly so that an AI such as Claude, Gemini or ChatGPT can pick up the work without repeating the research. The date is 2026-12-31 and the target is LineageOS 24.0 (Android 17).

**Our own ROM and kernel builds are stopped and have never been booted.** The phone currently runs a LineageOS 24.0 build made by another developer.

To hand work to an AI, start with:

> Read AGENTS.md in https://github.com/WestSun7/lg-v50-rom-guide first, then continue from docs/00-status.md.

## What each part is built from

| Part | Base | Added |
|---|---|---|
| ROM | LineageOS `lineage-24.0` | V50 device trees ported from 22.2, TheMuppets blobs |
| Kernel | Linux 4.14.357 OpenELA for the V50 (`rainbowdashh`, `lineage-23.2`) | Backports from LineageOS SM8150 24.0 kernels, KernelSU-Next `legacy`, SUSFS |
| Manager app | Our own (not started) | Root permission control, SUSFS settings |
| VoLTE | `b1ink301/joan-volte-lineage`, `v50-korea` | Four patches for Android 17 |

## Documents (in Korean)

- [00 Current status and next steps](docs/00-status.md)
- [01 Device facts](docs/01-device.md)
- [02 Source repositories and commits](docs/02-sources.md)
- [03 Kernel](docs/03-kernel.md)
- [04 ROM porting and building](docs/04-rom-port.md)
- [05 VoLTE](docs/05-volte.md)
- [06 Slow, 30Hz-like animations](docs/06-display-lag.md)
- [07 Root hiding, banking apps, manager app](docs/07-root-banking.md)
- [08 Moving to a new Android version](docs/08-new-version.md)

Ready-to-use files are in [manifests/](manifests), [scripts/](scripts) and [volte/](volte).

You flash at your own risk. This is unofficial and not affiliated with LG, LineageOS or any carrier. Linked projects have their own licences.
