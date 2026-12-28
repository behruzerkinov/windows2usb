# NovaUSB

[![Release](https://img.shields.io/github/v/release/behruzerkinov/windows2usb?style=flat-square&color=0A66FF&label=Release)](https://github.com/behruzerkinov/windows2usb/releases/latest)
[![Download APK](https://img.shields.io/badge/Download-NovaUSB--v5.apk-0A66FF?style=flat-square&logo=android&logoColor=white)](https://github.com/behruzerkinov/windows2usb/releases/latest/download/NovaUSB-v5.apk)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(Root)-1E293B?style=flat-square&logo=android&logoColor=3DDC84)](https://github.com/behruzerkinov/windows2usb)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](app/src/main/java/io/novausb/app/ui/NovaUsbApp.kt)

Root-powered Android USB formatter and bootable ISO creator built with Kotlin and Jetpack Compose.

---

## Capabilities

| Feature | Details |
| :--- | :--- |
| **File Systems** | `exFAT`, `NTFS`, `FAT32`, `ext4` — supports `install.esd` and `install.wim` files larger than 4 GB |
| **Partition Tables** | `GPT` (UEFI) and `MBR` (Legacy BIOS / UEFI) |
| **ISO Flashing** | Standard file-copy mode and raw `DD` image mode for hybrid Linux ISOs |
| **Windows 11 Bypass** | Optional `autounattend.xml` injection (skips TPM, Secure Boot, RAM, and Microsoft account checks) |
| **Drive Safety** | Filters `/sys/block/sd*` strictly for external USB OTG devices; internal UFS/MMC storage is excluded |
| **Workflow** | 4-step guided UI (`Drive` → `ISO` → `Options` → `Flash`) with Monet monochrome adaptive icon |

---

## Quick Links

- **[Latest Release & Changelog](https://github.com/behruzerkinov/windows2usb/releases/latest)**
- **[Direct APK Download (`NovaUSB-v5.apk`)](https://github.com/behruzerkinov/windows2usb/releases/latest/download/NovaUSB-v5.apk)**
- **[Report an Issue](https://github.com/behruzerkinov/windows2usb/issues/new)**

---

## Requirements

- Android 8.0 (API 26) or newer
- Root access (`su` via Magisk, KernelSU, or APatch)
- USB OTG adapter and external USB flash drive
- Standard block/filesystem utilities available in root environment (`sgdisk`/`parted`/`fdisk`, `mkfs.exfat`, `mkfs.ntfs`, `mkfs.vfat`, `mkfs.ext4`)

---

## Architecture

```text
app/src/main/java/io/novausb/app/
├── MainActivity.kt               # Edge-to-edge Compose host
├── root/
│   └── RootFlashEngine.kt        # USB OTG & fallback discovery, GPT/MBR, mkfs, DD, Win11 bypass
└── ui/
    ├── Theme.kt                  # Dedicated dark/light color system & typography
    ├── NovaUsbApp.kt             # Swipe pager host, dialogs, and navigation
    ├── FlashWizard.kt            # 4-step interactive flash & format wizard
    ├── FlashOptions.kt           # Rufus-style partition, filesystem, and bypass controls
    ├── RootPage.kt               # Root environment diagnostics & tool availability check
    ├── SettingsPage.kt           # Preferences, feature switches, and project info
    ├── SettingsStore.kt          # Persistent SharedPreferences store
    └── Common.kt                 # Shared UI components
```

---

## Build from Source

```bash
git clone https://github.com/behruzerkinov/windows2usb.git
cd windows2usb
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleRelease
```

The signed APK is output to `app/build/outputs/apk/release/app-release.apk`.
