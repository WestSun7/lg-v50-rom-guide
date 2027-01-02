# LG V50 ThinQ ROM guide

[한국어](README.md) | **English**

Everything we know about running LineageOS 24.0 on the LG V50 ThinQ (`flashlmdd`): all-in-one add-on downloads (VoLTE, fingerprint, camera/screenshot mute, rear 5G logo LED off), kernel-integrated bootloader warning bypass ([PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2)), install guides, known issues, and technical notes for the AI or developer who builds the next version. Current as of 2027-01-02.

## Downloads at a glance (Releases)

Add-on zips are bundled in the **[Latest all-in-one Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)**, and the kernel is in **[PityKernel Fork Releases](https://github.com/WestSun7/PityKernel/releases/latest)**.

| Feature | File in Releases | Install method | Root | Revert / Uninstall |
|---|---|---|---|---|
| **VoLTE** (calls, SMS, MMS) | `v50-volte-los24-a17.4-install.zip` | Recovery `adb sideload` | Not needed | `v50-volte-los24-a17.4-uninstall.zip` |
| **Fingerprint** | `v50-fingerprint-fp2-install.zip` | Recovery `adb sideload` | Not needed | `v50-fingerprint-fp2-uninstall.zip` |
| **Kernel** (KernelSU-Next · EROFS · bootloader warning bypass) | [`PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip`](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) | Recovery `adb sideload` | Included | `fastboot flash boot_a/b` stock `boot.img` |
| **Camera & screenshot mute** | `V50-camera-screenshot-mute-v1.0.zip` | KernelSU Manager module | Needed | Disable/remove module & reboot |
| **Rear 5G logo LED off** | `V50-5G-logo-light-off-v1.0.zip` | KernelSU Manager module | Needed | Disable/remove module & reboot |
| **Skip bootloader orange warning** (5 s pause) | Built into `PityKernel v1.5-fork.2` (no module needed) | Install kernel + one-time `ftm` command ([Section 6](#6-skip-unlocked-bootloader-orange-warning-optional-with-pitykernel-v15-fork2)) | Needed once | Zero `ftm` offset `12288` |

> **Note:** A ROM update removes both the VoLTE and fingerprint add-ons, so install both again afterwards.

---

## 1. Install VoLTE (no root needed)

Recovery zip that makes LTE calls, SMS and MMS work on an LM-V500N running LineageOS 24.0. Only for Android 17 ROMs signed with AOSP's public test keys (not official LineageOS).

- **Download:** `v50-volte-los24-a17.4-install.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)
- **Warning:** **Emergency calls may not connect.** The app does not handle them and leaves them to 3G. Never test with an emergency number.

### Install steps

1. From the folder with the zip:
   ```bash
   adb reboot sideload
   adb sideload v50-volte-los24-a17.4-install.zip
   ```
2. If a signature warning appears on the phone, choose **Yes**.
3. Reboot when you see `Done. Reboot system.` (If you see `ERROR`, do not reboot.)
4. Open **joan IMS**, allow its permissions (microphone above all), then toggle airplane mode on and off.
5. If LTE does not appear in the status bar, toggle airplane mode once more.

- More details: [Full install steps](addons/volte/README.en.md#install) · [Symptom troubleshooting](addons/volte/TROUBLESHOOTING.en.md) · [How it was solved](addons/volte/README.en.md#how-it-was-solved)

---

## 2. Install fingerprint support (no root needed)

Recovery zip that adds the fingerprint support missing from the ROM. No data is erased.

- **Download:** `v50-fingerprint-fp2-install.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)

### Install steps

1. From the folder with the zip:
   ```bash
   adb reboot sideload
   adb sideload v50-fingerprint-fp2-install.zip
   ```
2. If a signature warning appears on the phone, choose **Yes**.
3. When you see `Done. Reboot system.`, choose **Reboot system now**.
4. In Settings → Security, set a PIN and enrol a fingerprint.

- More details: [Full install steps](addons/fingerprint/README.en.md#install) · [If it does not work](addons/fingerprint/README.en.md#if-it-does-not-work)

---

## 3. Install the kernel (optional, includes root & bootloader warning bypass)

The [PityKernel fork](https://github.com/WestSun7/PityKernel) is an unofficial version of PityKernel v1.5 by Pipe (pipecitooficial). It fixes the install zip losing files, adds English and Korean to the Manager app, and as of `v1.5-fork.2` **natively supports the FTM `QEM=1` bootloader orange warning bypass inside the kernel**. VoLTE and fingerprint do not need it, while the KernelSU modules in sections 4–5 and the bootloader warning bypass in section 6 require it.

| Version | Status |
|---|---|
| **[v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) (recommended)** | Everything in `v1.5-fork.1` + **native FTM `QEM=1` bootloader warning bypass** (`smem.c`, `devices_lge.c`, `cmdline.c` patched — USB/LTE/VoLTE work without any extra module). **Checked on one V50** (2027-01-02): boot, `SMEM_ID_VENDOR0` cleared, USB ADB, KT LTE data & IMS connected |
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | EROFS is turned on. **Checked on one V50** (2027-01-01): boot, automatic app install, outgoing VoLTE calls, texts, fingerprint |

### Kernel install steps

1. Keep your ROM's stock `boot.img` on the PC (needed to revert).
2. Download `PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip` from [PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2).
3. Run on the PC:
   ```bash
   adb reboot sideload
   adb sideload PityKernel-v1.5-fork.2-flashlmdd-LineageOS-24.0.zip
   ```
4. Reboot and unlock; KernelSU-Next and PityKernel Manager install automatically about a minute later (can also be flashed directly over `v1.5-fork.1`).

---

## 4. Camera & screenshot mute (KernelSU module)

Mutes camera shutter, focus, video record start/stop, and screenshot sounds by bind-mounting a silent audio file from `tmpfs` in `post-fs-data.sh`. No metamodule needed.

- **Download:** `V50-camera-screenshot-mute-v1.0.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) or [camerasound release](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/camerasound) ([Source](addons/camera-mute/README.md))
- **Install:** KernelSU Manager → **Modules** → **Install** → select `V50-camera-screenshot-mute-v1.0.zip` and reboot.
- **Revert:** Disable or remove the module in KernelSU Manager and reboot.

---

## 5. Rear 5G logo LED off (KernelSU module)

Turns off the rear 5G logo LED (`/sys/devices/virtual/lg_rgb_led/use_patterns/setting`) that otherwise stays on after boot.

- **Download:** `V50-5G-logo-light-off-v1.0.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) or [lightoff release](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/lightoff) ([Source](addons/logo-light-off/README.md))
- **Install:** KernelSU Manager → **Modules** → **Install** → select `V50-5G-logo-light-off-v1.0.zip` and reboot.
- **Revert:** Disable or remove the module in KernelSU Manager and reboot.

---

## 6. Skip unlocked-bootloader orange warning (optional, with `PityKernel v1.5-fork.2`)

Skips the `"Your device software cannot be checked for corruption"` orange warning screen and its 5-second pause at boot.
[`PityKernel v1.5-fork.2`](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) handles all three side effects of `ftm` `QEM=1` directly in the kernel (`SMEM_ID_VENDOR0` modem QEM flag, kernel bootmode, and `/proc/cmdline` `qem_56k`), so **no KernelSU module is required**.

### Prerequisite
- **`PityKernel v1.5-fork.2` or newer must be installed first.** Running this on an unpatched kernel will switch USB to `factory` mode and block LTE registration.

### Enable (one-time)

1. Install **`PityKernel v1.5-fork.2`** (Section 3) and confirm it boots normally.
2. Back up `ftm` (recommended):
   ```bash
   adb shell su -c "dd if=/dev/block/by-name/ftm of=/sdcard/ftm_backup.img bs=4096"
   ```
3. Set `ftm` offset `12288` (`0x3000`) to `0x01` once and reboot:
   ```bash
   adb shell su -c "printf '\001' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc && sync"
   adb reboot
   ```
4. Verify after boot (optional):
   ```bash
   adb shell su -c "dmesg | grep -E 'ignoring qem_56k|cleared LGE SMEM_ID_VENDOR0|BOOTMOD:'"
   ```
   You should see `cleared LGE SMEM_ID_VENDOR0 qem (1 -> 0, sz=28)` and `->A_N`.

### Disable / Revert (required before ROM updates or unpatched kernels)

```bash
adb shell su -c "dd if=/dev/zero of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc && sync"
adb reboot
```

> **Notes:**
> - **Always zero `ftm` before flashing a LineageOS update or any unpatched `boot.img`.** Otherwise an unpatched kernel will enter USB `factory` mode and leave the modem out of service (recover by re-flashing `PityKernel v1.5-fork.2` or zeroing `ftm` from recovery/root).
> - While `QEM=1` is set, plugging in a charger while powered off boots straight into Android instead of showing the off-mode charging screen, and ABL boots slot `boot_a` (LG `LinuxLoader.efi` behavior).

---

## Other tasks

| You want to | Go to |
|---|---|
| Install the ROM | Follow the steps in the [ROM developer's XDA thread](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/), after reading the [known issues](#known-issues) |
| See the VoLTE source and test results | [addons/volte/](addons/volte/README.en.md) |
| See the fingerprint source and test results | [addons/fingerprint/](addons/fingerprint/README.en.md) |
| See KernelSU add-on sources | [addons/](addons) (`camera-mute`, `logo-light-off`) |
| See how VoLTE was solved | [How it was solved](addons/volte/README.en.md#how-it-was-solved) |
| Hand ROM or kernel work to an AI | Paste [the prompt below](#handing-work-to-an-ai) |

## What works now

Checked on one phone (LM-V500N) with one KT MVNO line. The add-on results are with the zips above installed.

| Feature | Status |
|---|---|
| LineageOS 24.0 boots, LTE data | Works |
| VoLTE calls, texts, picture messages (MMS) | Work on KT. SKT and LG U+ are untested |
| Emergency calls | **May not connect.** The VoLTE app does not handle them. Never test with an emergency number |
| Google apps | MindTheGapps 17.0.0 has a problem on this ROM (see below); NikGapps core in use |
| Fingerprint enrolment and unlock | Works, also after a reboot |
| Camera/screenshot mute & 5G logo LED off | Work (`v50_camera_mute`, `v50_logo_light_off`) |
| Skip bootloader orange warning (5 s pause) | Works (built into [PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) + one-time `ftm` `QEM=1`, no module needed; USB & KT LTE/IMS normal) |
| Banking apps | Do not work. All four we tried showed a rooting message and closed. Not solved yet |
| Bluetooth calls | No record |

Test setup: LM-V500N, [unofficial LineageOS 24.0, 2026-12-30 hotfix](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) by pipecitooficial (Android 17), [PityKernel v1.5-fork.2](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.2) (`4.14.357-openela-PityKernel+`, with NikGapps core), KernelSU-Next, VoLTE app a17.4, fingerprint fp2, camera mute v1.0, 5G logo LED off v1.0. The full list is in [addons/volte/README.en.md](addons/volte/README.en.md).

## Known issues

Android 17 runs on the V50 thanks to the developers of this ROM and its kernel. We met the issues below on the 2026-12-30 ROM and PityKernel v1.4.

- **Setup can hang after installing MindTheGapps 17.0.0.** The kernel has EROFS turned off, so Play services goes missing. It is on in PityKernel v1.5 and the fork (`v1.5-fork.1`, `v1.5-fork.2`), but we have not tried MindTheGapps on them.
- **The manager apps may be missing after installing the PityKernel v1.4 zip.** The files it writes to `/data` are not kept. Fixed in the fork.
- **KernelSU modules do not run at boot on PityKernel v1.4.** Fixed in v1.5 and in the fork.
- **The signal icon stays at one bar.** Only the display is wrong; the real signal was good.
- **Some boots take about 19 s longer.** Roughly every other boot, on both v1.4 and the fork.
- **The phone sometimes comes up on 3G after a boot.** VoLTE does not work until it returns to LTE. Turning airplane mode on and off fixed it.
- **Skipping the unlocked-bootloader orange warning (5 s pause) requires `PityKernel v1.5-fork.2`.** On an unpatched kernel, setting `ftm` QEM=1 alone causes ABL to write `qem=1` into SMEM `ID_VENDOR0` (blocking LTE) and switches USB to `factory` mode. `PityKernel v1.5-fork.2` clears SMEM and strips `qem_56k` directly in the kernel (see [Section 6](#6-skip-unlocked-bootloader-orange-warning-optional-with-pitykernel-v15-fork2)).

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
| VoLTE | [addons/volte/](addons/volte/README.en.md) (done, in use) | | [05](docs/05-volte.md) |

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

Files used for building are in [manifests/](manifests) and [scripts/](scripts); all add-on sources and VoLTE ROM integration patches are in [addons/](addons).

## License & Notice

Documentation, scripts, manifests, and all add-on sources under `addons/` in this repository are licensed under the **[Apache License 2.0](LICENSE)**. Full per-component credits, upstream references, and modification notices are in **[NOTICE.md](NOTICE.md)**.

You flash at your own risk. This is an unofficial project not affiliated with LG, Qualcomm, Goodix, LineageOS, or any carrier. Linked external projects (such as [PityKernel](https://github.com/WestSun7/PityKernel) — GPL-2.0/GPL-3.0) carry their own licences.
