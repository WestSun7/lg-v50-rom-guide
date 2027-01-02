# LG V50 ThinQ ROM guide

[한국어](README.md) | **English**

Everything we know about running LineageOS 24.0 on the LG V50 ThinQ (`flashlmdd`): all-in-one add-on downloads (VoLTE, fingerprint, camera/screenshot mute, rear 5G logo LED off, bootloader orange warning bypass), install guides, kernel info, known issues, and technical notes for the AI or developer who builds the next version. Current as of 2027-01-02.

## Downloads at a glance (Releases)

All add-on zips and helper tools are bundled in the **[Latest all-in-one Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest)**.

| Feature | File in Releases | Install method | Root | Revert / Uninstall |
|---|---|---|---|---|
| **VoLTE** (calls, SMS, MMS) | `v50-volte-los24-a17.4-install.zip` | Recovery `adb sideload` | Not needed | `v50-volte-los24-a17.4-uninstall.zip` |
| **Fingerprint** | `v50-fingerprint-fp2-install.zip` | Recovery `adb sideload` | Not needed | `v50-fingerprint-fp2-uninstall.zip` |
| **Camera & screenshot mute** | `V50-camera-screenshot-mute-v1.0.zip` | KernelSU Manager module | Needed | Disable/remove module & reboot |
| **Rear 5G logo LED off** | `V50-5G-logo-light-off-v1.0.zip` | KernelSU Manager module | Needed | Disable/remove module & reboot |
| **Bootloader orange warning off** | `V50-bootwarn-off-v1.0.zip` + `patch_boot_qem.py` | KernelSU module + 1-byte `boot_a` patch | Needed | Disable/remove module or `restore.ps1` |

> **Note:** A ROM update removes both the VoLTE and fingerprint add-ons, so install both again afterwards. If you update your kernel (`boot.img`) while using `bootwarn-off`, re-run `patch_boot_qem.py` on the new `boot.img`.

---

## 1. Install VoLTE (no root needed)

Recovery zip that makes LTE calls, SMS and MMS work on an LM-V500N running LineageOS 24.0. Only for Android 17 ROMs signed with AOSP's public test keys (not official LineageOS).

- **Download:** `v50-volte-los24-a17.4-install.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) or [lg-v50-volte a17.4](https://github.com/WestSun7/lg-v50-volte/releases/tag/a17.4)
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

- More details: [Full install steps](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md#install) · [Symptom troubleshooting](volte/los24-addon/INSTALL.en.md) · [How it was solved](volte/los24-addon/README.en.md#how-it-was-solved)

---

## 2. Install fingerprint support (no root needed)

Recovery zip that adds the fingerprint support missing from the ROM. No data is erased.

- **Download:** `v50-fingerprint-fp2-install.zip` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) or [lg-v50-fingerprint fp2](https://github.com/WestSun7/lg-v50-fingerprint/releases/tag/fp2)

### Install steps

1. From the folder with the zip:
   ```bash
   adb reboot sideload
   adb sideload v50-fingerprint-fp2-install.zip
   ```
2. If a signature warning appears on the phone, choose **Yes**.
3. When you see `Done. Reboot system.`, choose **Reboot system now**.
4. In Settings → Security, set a PIN and enrol a fingerprint.

- More details: [Full install steps](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md#install) · [If it does not work](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md#if-it-does-not-work)

---

## 3. Install the kernel (optional, includes root)

The [PityKernel fork](https://github.com/WestSun7/PityKernel) is an unofficial version of PityKernel v1.5 by Pipe (pipecitooficial). It fixes the install zip losing files and adds English and Korean to the Manager app. VoLTE and fingerprint do not need it, while the KernelSU modules in sections 4–6 require a KernelSU-enabled kernel.

| Version | Status |
|---|---|
| [v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) | EROFS is turned on. **Checked on one V50** (2027-01-01): boot, automatic app install, outgoing VoLTE calls, texts, fingerprint |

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

## 6. Bootloader orange warning bypass (KernelSU module + 1-byte `boot_a` patch)

Skips the **"Your device software cannot be checked for corruption. Lock the bootloader."** orange screen and 5-second pause without touching signed `abl_a` or RSA-signed `raw_resources_a`. Uses the `LinuxLoader.efi` (`0x499c`) `ftm` QEM flag (`0x3000` = `0x01`) while neutralizing side effects via a 1-byte kernel `__setup` patch (`androidboot.mode=` → `androidboot.modx=`, keeping `unified_bootmode_setup -> A_N` normal mode) and `post-fs-data.sh` (`resetprop -n ro.bootmode unknown`, preventing LG `factory` USB mode).

- **Download:** `V50-bootwarn-off-v1.0.zip`, `patch_boot_qem.py`, `restore.ps1` from [Latest Release](https://github.com/WestSun7/lg-v50-rom-guide/releases/latest) or [bootwarn-off-v1.0 release](https://github.com/WestSun7/lg-v50-rom-guide/releases/tag/bootwarn-off-v1.0) ([Technical guide](addons/bootwarn-off/README.md))

### Install steps (slot `_a`)

1. **Back up `boot_a` and `ftm` first** (PC, PowerShell + Python 3):
   ```powershell
   python -c "import subprocess; open('boot_a_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/boot_a bs=4096 2>/dev/null']))"
   python -c "import subprocess; open('ftm_orig.img','wb').write(subprocess.check_output(['adb','exec-out','su','-c','dd if=/dev/block/by-name/ftm bs=4096 2>/dev/null']))"
   ```
2. **Install the KernelSU module first** (so USB does not switch to LG `factory` mode):
   - Install `V50-bootwarn-off-v1.0.zip` in KernelSU Manager.
3. **Apply the 1-byte patch to `boot_a` and flash**:
   ```powershell
   python patch_boot_qem.py boot_a_orig.img boot_a_no_qem.img
   adb push boot_a_no_qem.img /data/local/tmp/boot_a_no_qem.img
   "dd if=/data/local/tmp/boot_a_no_qem.img of=/dev/block/by-name/boot_a bs=4096; sync; rm -f /data/local/tmp/boot_a_no_qem.img" | adb shell su
   ```
4. **Reboot**:
   - On the first boot, `post-fs-data.sh` writes `0x01` to `ftm` offset `0x3000`; the warning is skipped starting on the next boot.
   - To skip it on the very first reboot, run before rebooting:
     ```powershell
     "printf '\001' | dd of=/dev/block/by-name/ftm bs=1 seek=12288 count=1 conv=notrunc; sync" | adb shell su
     ```
- **Caveats:** Plugging in a charger while powered off boots straight into Android instead of off-mode charging (`chargerlogo`). The QEM boot path boots `boot_a`; disable the module or run `restore.ps1` before switching to slot `_b`.
- **Revert:** Disable or remove the module in KernelSU Manager and reboot (`ftm` automatically reverts to `0x00`), or run `restore.ps1` from PC to also restore `boot_a_orig.img`.

---

## Other tasks

| You want to | Go to |
|---|---|
| Install the ROM | Follow the steps in the [ROM developer's XDA thread](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/), after reading the [known issues](#known-issues) |
| See the VoLTE source and test results | [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md) |
| See the fingerprint source and test results | [lg-v50-fingerprint](https://github.com/WestSun7/lg-v50-fingerprint/blob/main/README.en.md) |
| See KernelSU add-on sources | [addons/](addons) (`camera-mute`, `logo-light-off`, `bootwarn-off`) |
| See how VoLTE was solved | [How it was solved](volte/los24-addon/README.en.md#how-it-was-solved) |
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
| Bootloader orange warning bypass | Works (`v50_bootwarn_off` + `patch_boot_qem.py`); verified `A_N` normal bootmode and normal USB/ADB |
| Banking apps | Do not work. All four we tried showed a rooting message and closed. Not solved yet |
| Bluetooth calls | No record |

Test setup: LM-V500N, [unofficial LineageOS 24.0, 2026-12-30 hotfix](https://xdaforums.com/t/rom-unofficial-17-flashlmdd-lineageos-24-0-hotfix-2026-12-30-lg-v50-thinq-5g.4815583/) by pipecitooficial (Android 17), [PityKernel v1.5-fork.1](https://github.com/WestSun7/PityKernel/releases/tag/v1.5-fork.1) (`4.14.357-openela-PityKernel+`, with NikGapps core), KernelSU-Next, VoLTE app a17.4, fingerprint fp2, camera mute v1.0, 5G logo LED off v1.0, bootloader warning off v1.0. The full list is in [lg-v50-volte](https://github.com/WestSun7/lg-v50-volte/blob/main/README.en.md).

## Known issues

Android 17 runs on the V50 thanks to the developers of this ROM and its kernel. We met the issues below on the 2026-12-30 ROM and PityKernel v1.4.

- **Setup can hang after installing MindTheGapps 17.0.0.** The kernel has EROFS turned off, so Play services goes missing. It is on in PityKernel v1.5 and v1.5-fork.1, but we have not tried MindTheGapps on either.
- **The manager apps may be missing after installing the PityKernel v1.4 zip.** The files it writes to `/data` are not kept. Fixed in the fork.
- **KernelSU modules do not run at boot on PityKernel v1.4.** Fixed in v1.5 and in the fork.
- **The signal icon stays at one bar.** Only the display is wrong; the real signal was good.
- **Some boots take about 19 s longer.** Roughly every other boot, on both v1.4 and the earlier fork.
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

Files used for building are in [manifests/](manifests), [scripts/](scripts), [volte/](volte), and KernelSU add-on sources are in [addons/](addons).

## Notice

You flash at your own risk. This is unofficial and not affiliated with LG, LineageOS or any carrier. Linked projects have their own licences. Credits and licence for the VoLTE files are in [NOTICE](volte/NOTICE.md).
