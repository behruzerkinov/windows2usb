# Changelog

## v0.2

Release build: `NovaUSB 0.2` (versionCode 2).

### Drive scan

- Scans `/sys/block` through the root shell first, then falls back to the same
  sysfs files with plain app access, so a drive is found even when root is
  missing or denied.
- Filters internal UFS, eMMC and `mmcblk0` storage. Only removable USB and SD
  disks are listed.
- Reads model, vendor, size, transport and mount point for each disk.
- Waits for the new partition node after `blockdev --rereadpt`, so formatting
  no longer fails on slow drives.
- Every root shell call has a timeout. A root manager dialog can no longer
  freeze the scan.

### Root

- Real root detection: app uid, known su binaries, then `id -u` through `su`.
- New Root page with su path, user id, last check time and installed flash
  tools (`sgdisk`, `parted`, `mkfs.*`, `busybox`).
- "Recheck root" opens a modal with a staged progress timeline and spring
  animations.

### UI

- Full MIUIX-style monochrome redesign. Black and white only.
- Three pages (Flash, Root, Settings) in a horizontal pager. Swipe left and
  right, iOS style, with a sliding bottom bar.
- Theme section in Settings: System, Light, Dark and Pitch black.
- Spring motion on every press, card, dialog and tab. Haptic feedback on each
  action.
- High refresh rate support: the window asks for the fastest display mode, up
  to 120 Hz.
- Confirm dialog before a drive is erased, and a progress dialog with an
  optional job log.
- Settings: haptics, high refresh rate, scan on open, confirm before erase,
  keep the screen awake, show the job log.
- Original creator `behruzerkinov` is thanked at the bottom of Settings, with
  the GitHub profile picture and links.

## v0.1

- First build: GPT/MBR, exFAT/NTFS/FAT32/ext4, DD mode, Windows 11 bypass.
