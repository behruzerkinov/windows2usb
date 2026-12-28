package io.novausb.app.root

import java.io.File

/**
 * Rufus-style ISO writer for the Android root shell.
 *
 * - The ISO is attached with `losetup` and mounted with an explicit `-t iso9660`
 *   (or `udf`). Android Toybox `mount` does not auto-detect the type and has no
 *   working `-o loop`.
 * - The USB partition is mounted with an explicit filesystem type, because
 *   Toybox `mount` also needs `-t` here.
 * - Windows ISOs are copied file by file (Rufus "ISO image mode"), not with dd.
 *   Files over 4 GB are an error on FAT32; if `wimlib-imagex` is installed the
 *   `install.wim` is split into <4 GB `.swm` parts, like Rufus does.
 */
object IsoWriter {
    private const val MNT_ISO = "/data/local/tmp/novausb_iso"
    private const val MNT_USB = "/data/local/tmp/novausb_usb"
    private const val ERR_FILE = "/data/local/tmp/novausb_mount_err"

    data class IsoMount(val ok: Boolean, val loop: String?, val error: String)

    /** Mounts the staged ISO read-only. Returns the loop device name on success. */
    suspend fun mountIso(iso: File): IsoMount {
        val script = """
            ISO='${iso.absolutePath}'
            MNT='$MNT_ISO'
            mkdir -p "${'$'}MNT"
            LOOP=""
            if command -v losetup >/dev/null 2>&1; then
              USED=$(losetup -a 2>/dev/null || true)
              for i in 0 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20 21 22 23; do
                DEV="/dev/block/loop${'$'}i"
                if [ ! -b "${'$'}DEV" ]; then
                  mknod "${'$'}DEV" b 7 "${'$'}i" 2>/dev/null || continue
                fi
                case "${'$'}USED" in *"${'$'}DEV:"*) continue ;; esac
                if losetup -r "${'$'}DEV" "${'$'}ISO" 2>/dev/null || losetup "${'$'}DEV" "${'$'}ISO" 2>/dev/null; then
                  LOOP="${'$'}DEV"
                  break
                fi
              done
            fi
            : > '$ERR_FILE'
            if [ -n "${'$'}LOOP" ]; then
              if mount -t iso9660 -o ro "${'$'}LOOP" "${'$'}MNT" 2>>'$ERR_FILE' || mount -t udf -o ro "${'$'}LOOP" "${'$'}MNT" 2>>'$ERR_FILE'; then
                echo "MOUNTED:${'$'}LOOP"
                exit 0
              fi
              losetup -d "${'$'}LOOP" 2>/dev/null
            fi
            if mount -t iso9660 -o ro,loop "${'$'}ISO" "${'$'}MNT" 2>>'$ERR_FILE' || mount -t udf -o ro,loop "${'$'}ISO" "${'$'}MNT" 2>>'$ERR_FILE'; then
              echo "MOUNTED:loop"
              exit 0
            fi
            echo "ISO mount failed: $(tr '\n' ' ' < '$ERR_FILE' 2>/dev/null)"
            exit 1
        """.trimIndent()
        val r = RootFlashEngine.runSu(script, 30_000L)
        val loop = r.output.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("MOUNTED:") }
            ?.removePrefix("MOUNTED:")
        val err = r.output.lineSequence().firstOrNull { it.startsWith("ISO mount failed") } ?: r.output
        return if (r.code == 0 && loop != null) IsoMount(true, loop, "") else IsoMount(false, null, err)
    }

    /** Mounts the USB partition with an explicit filesystem type and fallbacks. */
    suspend fun mountUsb(part: String, fs: FsFormat): RootFlashEngine.CmdResult {
        val tries = when (fs) {
            FsFormat.NTFS -> """
                mount -t ntfs3 -o rw '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
                mount -t ntfs -o rw '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
                if command -v mount.ntfs-3g >/dev/null 2>&1; then mount.ntfs-3g '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0; fi
                if [ -x /system/bin/mount.ntfs-3g ]; then /system/bin/mount.ntfs-3g '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0; fi
                echo "No NTFS driver on this kernel and ntfs-3g is not installed. Use exFAT or FAT32." >>'$ERR_FILE'
            """.trimIndent()

            FsFormat.EXFAT -> """
                mount -t exfat -o rw '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
                if command -v mount.exfat-fuse >/dev/null 2>&1; then mount.exfat-fuse '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0; fi
            """.trimIndent()

            FsFormat.FAT32 -> """
                mount -t vfat -o rw '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
                mount -t vfat -o rw,utf8=1 '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
            """.trimIndent()

            FsFormat.EXT4 -> """
                mount -t ext4 -o rw '$part' '$MNT_USB' 2>>'$ERR_FILE' && exit 0
            """.trimIndent()
        }
        val script = """
            MNT='$MNT_USB'
            mkdir -p "${'$'}MNT"
            chmod 0777 "${'$'}MNT" 2>/dev/null || true
            : > '$ERR_FILE'
            $tries
            echo "USB mount failed: $(tr '\n' ' ' < '$ERR_FILE' 2>/dev/null)"
            exit 1
        """.trimIndent()
        return RootFlashEngine.runSu(script, 30_000L)
    }

    private suspend fun detach(loop: String?) {
        val d = if (loop != null && loop.startsWith("/")) "losetup -d '$loop' 2>/dev/null;" else ""
        RootFlashEngine.runSu(
            "umount '$MNT_USB' 2>/dev/null; umount '$MNT_ISO' 2>/dev/null; $d rmdir '$MNT_USB' '$MNT_ISO' 2>/dev/null; true",
        )
    }

    private suspend fun isWindowsIso(): Boolean {
        val script = """
            for p in sources/install.wim sources/install.esd sources/install.swm Sources/install.wim bootmgr efi/microsoft/boot/bcd; do
              if [ -e '$MNT_ISO/${'$'}p' ]; then echo WINDOWS; exit 0; fi
            done
            echo OTHER
        """.trimIndent()
        return RootFlashEngine.runSu(script).output.contains("WINDOWS")
    }

    /**
     * Copies the mounted ISO contents to the mounted USB partition.
     * Fails when a Windows image cannot fit, with a clear message.
     */
    suspend fun copyToUsb(
        iso: File,
        part: String,
        fs: FsFormat,
        win11Bypass: Boolean,
        onLog: (String) -> Unit,
    ) {
        val isoMnt = mountIso(iso)
        if (!isoMnt.ok) {
            detach(null)
            error(isoMnt.error)
        }
        val usbMnt = mountUsb(part, fs)
        if (usbMnt.code != 0) {
            detach(isoMnt.loop)
            error(usbMnt.output.substringAfter("USB mount failed:", "USB mount failed").trim())
        }

        try {
            val windows = isWindowsIso()
            if (windows) {
                onLog("Windows ISO detected. Copying files (Rufus style, not DD)...")
                if (fs == FsFormat.NTFS) {
                    onLog("Note: UEFI boot from NTFS needs firmware NTFS support or a UEFI:NTFS loader.")
                } else if (fs == FsFormat.EXFAT) {
                    onLog("Note: some UEFI firmware cannot boot from exFAT. FAT32 or NTFS is safer.")
                }
            } else {
                onLog("Copying ISO files to USB...")
            }

            // Files over the FAT32 4 GiB - 1 byte limit.
            if (fs == FsFormat.FAT32) {
                val big = RootFlashEngine.runSu(
                    "find '$MNT_ISO' -type f -size +8388607 2>/dev/null | head -5",
                ).output.lines().map { it.trim() }.filter { it.startsWith("/") }
                for (f in big) {
                    if (f.endsWith(".wim", ignoreCase = true)) {
                        val split = splitWim(f)
                        if (split == null) {
                            error(
                                "File '${f.substringAfterLast('/')}' is bigger than 4 GB. " +
                                    "FAT32 cannot store files over 4 GB. Pick exFAT or NTFS, or install " +
                                    "wimlib-imagex in Termux to split install.wim.",
                            )
                        }
                        onLog("Split ${f.substringAfterLast('/')} into <4 GB .swm parts (${split.substringAfterLast('/')}).")
                    } else {
                        error(
                            "File '${f.substringAfterLast('/')}' is bigger than 4 GB. " +
                                "FAT32 cannot store files over 4 GB. Pick exFAT or NTFS.",
                        )
                    }
                }
            }

            val cp = RootFlashEngine.runSu("cp -r '$MNT_ISO/.' '$MNT_USB/' 2>&1", 3_600_000L)
            if (cp.code != 0) error("Copy failed: ${cp.output.takeLast(400)}")

            if (win11Bypass) {
                onLog("Injecting Windows 11 bypass (autounattend.xml)...")
                val xml = File("/data/local/tmp/novausb_autounattend.xml")
                val cpXml = RootFlashEngine.runSu(
                    "cat > '${xml.absolutePath}' <<'NOVAEOF'\n${RootFlashEngine.bypassXml()}\nNOVAEOF\n" +
                        "cp '${xml.absolutePath}' '$MNT_USB/autounattend.xml' && rm -f '${xml.absolutePath}'",
                )
                if (cpXml.code != 0) onLog("Warn: bypass XML could not be written: ${cpXml.output}")
            }
            onLog("Syncing and unmounting...")
        } finally {
            RootFlashEngine.runSu("sync")
            detach(isoMnt.loop)
        }
    }

    /** Splits a large .wim into .swm parts with wimlib-imagex. Returns the first part or null. */
    private suspend fun splitWim(wim: String): String? {
        val out = wim.substringBeforeLast('.') + ".swm"
        val base = wim.substringBeforeLast('.')
        val script = """
            command -v wimlib-imagex >/dev/null 2>&1 || exit 3
            rm -f '$out' '${base}'[0-9]*.swm
            wimlib-imagex split '$wim' '$out' 3800 >/dev/null 2>&1 || exit 1
            [ -f '$out' ] || exit 1
            rm -f '$wim'
            echo SPLIT_OK
        """.trimIndent()
        val r = RootFlashEngine.runSu(script, 1_800_000L)
        return if (r.output.contains("SPLIT_OK")) out else null
    }
}
