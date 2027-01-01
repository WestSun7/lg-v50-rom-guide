# LG V50 ThinQ ROM guide

[한국어](README.md) | **English**

Everything we know about running LineageOS 24.0 on the LG V50 ThinQ (`flashlmdd`): links to the VoLTE, fingerprint and kernel downloads, known issues, and technical notes for the AI or developer who builds the next version. Current as of 2027-01-01.

## Install VoLTE

A zip that makes calls and texts work on an LM-V500N running LineageOS 24.0. No root needed.

1. **[Download](https://github.com/WestSun7/lg-v50-volte/releases/tag/a17.4)**
2. **[Install steps](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md#install)**
3. If it does not work, [what to try for each symptom](volte/los24-addon/INSTALL.en.md)

## Install fingerprint support

A zip that adds the fingerprint support missing from the ROM. No root needed.

1. **[Download](https://github.com/WestSun7/lg-v50-fingerprint/releases/tag/fp2)**
2. **[Install steps](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md#install)**
3. If it does not work, [what to check](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md#if-it-does-not-work)

A ROM update removes both the VoLTE and the fingerprint add-on, so install both again afterwards.

## Install the kernel (optional)

The [PityKernel fork](https://github.com/WestSun7/PityKernel) is an unofficial version of PityKernel by Pipe (pipecitooficial). It fixes `ksud` not starting at boot and the install zip losing files. VoLTE and fingerprint do not need it.

| Version | Status |
|---|---|
| [v1.4-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.4-fork.1) | In use on the V50 |
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | Pre-release with EROFS turned on. Tested on a PC only, not yet on a V50 |

## Other tasks

| You want to | Go to |
|---|---|
| Install the ROM | Follow the steps in the [ROM developer's XDA thread](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/), after reading the [known issues](#known-issues) |
| See the VoLTE source and test results | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md) |
| See the fingerprint source and test results | [lg-v50-fingerprint](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md) |
| See how VoLTE was solved | [How it was solved](volte/los24-addon/README.en.md#how-it-was-solved) |
| Hand ROM or kernel work to an AI | Paste [the prompt below](#handing-work-to-an-ai) |

## What works now

Checked on one phone with one KT MVNO line. The VoLTE and fingerprint results are with the zips above installed.

| Feature | Status |
|---|---|
| LineageOS 24.0 boots, LTE data | Works |
| VoLTE calls, texts, picture messages (MMS) | Work on KT. SKT and LG U+ are untested |
| Emergency calls | **May not connect.** The VoLTE app does not handle them. Never test with an emergency number |
| Google apps | MindTheGapps 17.0.0 has a problem on this ROM (see below) |
| Fingerprint enrolment and unlock | Works, also after a reboot |
| Banking apps | Do not work. All four we tried showed a rooting message and closed. Not solved yet |
| Bluetooth calls, camera | No record |

Test setup: LM-V500N, [unofficial LineageOS 24.0, 2026-12-30 hotfix](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) by pipecitooficial (Android 17), [PityKernel v1.4](https://github.com/pipeprogamer89/PityKernel) and [v1.4-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.4-fork.1) (`4.14.357`), KernelSU-Next 3.4.2, VoLTE app a17.4, fingerprint fp2. The full list is in [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md).

## Known issues

Android 17 runs on the V50 thanks to the developers of this ROM and its kernel. We met the issues below on the 2026-12-30 ROM and PityKernel v1.4.

- **Setup can hang after installing MindTheGapps 17.0.0.** The kernel has EROFS turned off, so Play services goes missing. It is on in PityKernel v1.5 and v1.5-fork.1, but we have not tried MindTheGapps on either.
- **The manager apps may be missing after installing the PityKernel v1.4 zip.** The files it writes to `/data` are not kept. **Fixed in v1.4-fork.1.**
- **KernelSU modules do not run at boot on PityKernel v1.4.** **Fixed in v1.4-fork.1.**
- **The signal icon stays at one bar.** Only the display is wrong; the real signal was good.
- **Some boots take about 19 s longer.** Roughly every other boot, on both v1.4 and v1.4-fork.1.
- **The phone sometimes comes up on 3G after a boot.** VoLTE does not work until it returns to LTE. Turning airplane mode on and off fixed it.

Causes and checks are in [09 Known issues](docs/09-known-issues.md) (Korean).

## Handing work to an AI

> Read AGENTS.md in https://github.com/WestSun7/lg-v50-rom-guide first, check the current state in docs/00-status.md, then start the work.

Our own ROM and kernel builds are **paused** and have never been booted. The plans and research are kept as they were, for restarting the work or building a later version such as LineageOS 24.2 or 25.

### Plan for our own builds

| Part | Base | Added | Details |
|---|---|---|---|
| ROM | LineageOS `lineage-24.0` | V50 device trees ported from 22.2, TheMuppets blobs | [04](docs/04-rom-port.md) |
| Kernel | Linux 4.14.357 OpenELA for the V50 (`rainbowdashh`, `lineage-23.2`) | Backports from LineageOS SM8150 24.0 kernels, KernelSU-Next `legacy`, SUSFS | [03](docs/03-kernel.md) |
| Manager app | Our own | Root permission control, SUSFS settings | [07](docs/07-root-banking.md) |
| VoLTE | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte) (done, in use) | | [05](docs/05-volte.md) |

### Documents (in Korean)

| Document | Contents |
|---|---|
| [00 Current status](docs/00-status.md) | Setup in use, stopped work, how to restart |
| [01 Device](docs/01-device.md) | Hardware, partitions, bootloader |
| [02 Sources and commits](docs/02-sources.md) | Repositories, branches, commits checked |
| [03 Kernel](docs/03-kernel.md) | What Android 17 needs, backports, KernelSU, SUSFS |
| [04 ROM port](docs/04-rom-port.md) | Device tree changes, blobs, building |
| [05 VoLTE](docs/05-volte.md) | How it works, problems fixed on KT, carrier differences |
| [06 Slow display](docs/06-display-lag.md) | Candidates for the 30Hz-like lag, how to measure |
| [07 Root and banking apps](docs/07-root-banking.md) | Limits of root hiding, manager app plan |
| [08 Moving to a new version](docs/08-new-version.md) | What to check first for 24.2 or 25 |
| [09 Known issues](docs/09-known-issues.md) | Problems met on the ROM and kernel in use |

Files used for building are in [manifests/](manifests), [scripts/](scripts) and [volte/](volte).

## Notice

You flash at your own risk. This is unofficial and not affiliated with LG, LineageOS or any carrier. Linked projects have their own licences. Credits and licence for the VoLTE files are in [NOTICE](volte/NOTICE.md).
