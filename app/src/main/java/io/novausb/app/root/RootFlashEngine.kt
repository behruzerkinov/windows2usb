package io.novausb.app.root

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

enum class FsFormat(val id: String, val label: String, val hint: String) {
    EXFAT("exfat", "exFAT", "Best for >4 GB ISOs"),
    NTFS("ntfs", "NTFS", "Windows & >4 GB ESD"),
    FAT32("vfat", "FAT32", "Universal (4 GB max)"),
    EXT4("ext4", "ext4", "Linux native"),
}

enum class PartTable(val id: String, val label: String, val hint: String) {
    GPT("gpt", "GPT", "UEFI (modern PCs)"),
    MBR("mbr", "MBR", "BIOS / Legacy + UEFI"),
}

data class BlockDisk(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val model: String,
) {
    val sizeText: String
        get() {
            val gb = sizeBytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) "%.1f GB".format(gb) else "${sizeBytes / (1024 * 1024)} MB"
        }
}

data class RootInfo(
    val hasRoot: Boolean,
    val suPath: String?,
    val uid: String?,
)

object RootFlashEngine {
    data class CmdResult(val code: Int, val output: String)

    private const val SU_TIMEOUT_MS = 8_000L
    private const val SCAN_TIMEOUT_MS = 12_000L

    private val suCandidates = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/data/adb/magisk/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
    )

    private val flashTools = listOf("sgdisk", "parted", "fdisk", "mkfs.exfat", "mkfs.ntfs", "mkfs.vfat", "mkfs.ext4", "busybox")

    suspend fun runSu(cmd: String, timeoutMs: Long = SU_TIMEOUT_MS): CmdResult = withContext(Dispatchers.IO) {
        var proc: Process? = null
        val wrapped = "export PATH=\"\$PATH:/system/bin:/system/xbin:/sbin:/data/data/com.termux/files/usr/bin\"; $cmd"
        val result = withTimeoutOrNull(timeoutMs) {
            try {
                proc = ProcessBuilder("su", "-c", wrapped)
                    .redirectErrorStream(true)
                    .start()
                val out = BufferedReader(InputStreamReader(proc!!.inputStream)).use { it.readText() }
                val code = proc!!.waitFor()
                CmdResult(code, out.trim())
            } catch (e: Exception) {
                CmdResult(-1, e.message ?: "su failed")
            }
        }
        if (result == null) {
            runCatching { proc?.destroy() }
            CmdResult(-2, "su timed out")
        } else {
            result
        }
    }

    suspend fun hasRoot(): Boolean = inspectRoot().hasRoot

    /** Real root check: app uid, known su binaries, then `id -u` through su. */
    suspend fun inspectRoot(): RootInfo = withContext(Dispatchers.IO) {
        val uid = runSu("id -u").takeIf { it.code == 0 }?.output?.trim()
        if (uid == "0") {
            val suPath = suCandidates.firstOrNull { File(it).exists() } ?: "su"
            return@withContext RootInfo(true, suPath, uid)
        }
        val suPath = suCandidates.firstOrNull { File(it).exists() }
        RootInfo(false, suPath, uid)
    }

    suspend fun installedTools(): List<String> {
        val script = flashTools.joinToString("; ") { t ->
            "command -v $t >/dev/null 2>&1 && echo $t"
        }
        val r = runSu(script)
        if (r.code != 0) return emptyList()
        return r.output.lines().map { it.trim() }.filter { it in flashTools }.distinct()
    }

    /**
     * Detects ONLY real external USB OTG block disks.
     * Strictly requires `/usb` in the resolved sysfs path, excludes UFS/MMC/loop/dm,
     * and skips any block device mounted on a system-critical path.
     */
    suspend fun listUsbDisks(): List<BlockDisk> {
        val script = """
            mounts=$(cat /proc/mounts 2>/dev/null || true)
            for d in /sys/block/sd*; do
              [ -e "${'$'}d" ] || continue
              name=$(basename "${'$'}d")
              real=$(readlink -f "${'$'}d" 2>/dev/null || echo "")
              case "${'$'}real" in
                *ufs*|*ufshc*|*mmc*|*loop*|*dm-*) continue ;;
              esac
              case "${'$'}real" in
                *usb*) ;;
                *) continue ;;
              esac
              if echo "${'$'}mounts" | grep -qE "^/dev/block/${'$'}name[0-9]*[[:space:]]+(/|/system|/vendor|/product|/odm|/apex|/data|/metadata|/boot|/recovery|/cache)([[:space:]]|/)"; then
                continue
              fi
              sectors=$(cat "${'$'}d/size" 2>/dev/null || echo 0)
              [ "${'$'}sectors" -gt 204800 ] || continue
              vendor=$(cat "${'$'}d/device/vendor" 2>/dev/null | tr -d '\n' | sed 's/^ *//;s/ *$//')
              model=$(cat "${'$'}d/device/model" 2>/dev/null | tr -d '\n' | sed 's/^ *//;s/ *$//')
              full=$(echo "${'$'}vendor ${'$'}model" | sed 's/^ *//;s/ *$//')
              [ -n "${'$'}full" ] || full="USB Drive"
              echo "/dev/block/${'$'}name|${'$'}name|${'$'}sectors|${'$'}full"
            done
        """.trimIndent()
        val r = runSu(script, SCAN_TIMEOUT_MS)
        val parsed = parseDisks(r.output)
        if (parsed.isNotEmpty()) return parsed
        return scanSysfsDirect()
    }

    /** Same scan without root. Works when sysfs block entries are world-readable. */
    private fun scanSysfsDirect(): List<BlockDisk> {
        return runCatching {
            val mounts = File("/proc/mounts").readTextOrNull().orEmpty()
            val criticalRegex = Regex("""^/dev/block/(sd[a-z]+)[0-9]*\s+(?:/|/system|/vendor|/product|/odm|/apex|/data|/metadata|/boot|/recovery|/cache)(?:\s|/)""", RegexOption.MULTILINE)
            val criticalDisks = criticalRegex.findAll(mounts).map { it.groupValues[1] }.toSet()
            val blocks = File("/sys/block").listFiles() ?: return emptyList()
            blocks.filter { it.name.startsWith("sd") && it.name !in criticalDisks }.mapNotNull { d ->
                val real = runCatching { d.canonicalPath }.getOrDefault("")
                if (real.contains("ufs") || real.contains("ufshc") || real.contains("mmc")) return@mapNotNull null
                if (!real.contains("usb")) return@mapNotNull null
                val sectors = File(d, "size").readTextOrNull()?.trim()?.toLongOrNull() ?: 0L
                val bytes = sectors * 512L
                if (bytes <= 104_857_600L) return@mapNotNull null
                val vendor = File(d, "device/vendor").readTextOrNull()?.trim().orEmpty()
                val model = File(d, "device/model").readTextOrNull()?.trim().orEmpty()
                BlockDisk(
                    path = "/dev/block/${d.name}",
                    name = d.name,
                    sizeBytes = bytes,
                    model = "$vendor $model".trim().ifBlank { "USB Drive" },
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun File.readTextOrNull(): String? = runCatching { if (exists()) readText() else null }.getOrNull()

    private fun parseDisks(output: String): List<BlockDisk> =
        output.lineSequence()
            .mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 4) return@mapNotNull null
                val sectors = p[2].toLongOrNull() ?: 0L
                val size = sectors * 512L
                if (size <= 104_857_600L) return@mapNotNull null
                BlockDisk(
                    path = p[0],
                    name = p[1],
                    sizeBytes = size,
                    model = p[3].trim().ifBlank { "USB Drive" },
                )
            }
            .toList()

    /** Windows 11 bypass XML: skips TPM, Secure Boot, RAM, and forces local account. */
    fun bypassXml(arch: String = "amd64"): String = """
        <?xml version="1.0" encoding="utf-8"?>
        <unattend xmlns="urn:schemas-microsoft-com:unattend">
          <settings pass="windowsPE">
            <component name="Microsoft-Windows-Setup" processorArchitecture="$arch" publicKeyToken="31bf3856ad364e35" language="neutral" versionScope="nonSxS">
              <UserData><AcceptEula>true</AcceptEula><ProductKey><Key /></ProductKey></UserData>
              <RunSynchronous>
                <RunSynchronousCommand wcm:action="add" xmlns:wcm="http://schemas.microsoft.com/WMIConfig/2002/State"><Order>1</Order><Path>reg add HKLM\SYSTEM\Setup\LabConfig /v BypassTPMCheck /t REG_DWORD /d 1 /f</Path></RunSynchronousCommand>
                <RunSynchronousCommand wcm:action="add" xmlns:wcm="http://schemas.microsoft.com/WMIConfig/2002/State"><Order>2</Order><Path>reg add HKLM\SYSTEM\Setup\LabConfig /v BypassSecureBootCheck /t REG_DWORD /d 1 /f</Path></RunSynchronousCommand>
                <RunSynchronousCommand wcm:action="add" xmlns:wcm="http://schemas.microsoft.com/WMIConfig/2002/State"><Order>3</Order><Path>reg add HKLM\SYSTEM\Setup\LabConfig /v BypassRAMCheck /t REG_DWORD /d 1 /f</Path></RunSynchronousCommand>
              </RunSynchronous>
            </component>
          </settings>
          <settings pass="specialize">
            <component name="Microsoft-Windows-Deployment" processorArchitecture="$arch" publicKeyToken="31bf3856ad364e35" language="neutral" versionScope="nonSxS">
              <RunSynchronous>
                <RunSynchronousCommand wcm:action="add" xmlns:wcm="http://schemas.microsoft.com/WMIConfig/2002/State"><Order>1</Order><Path>reg add HKLM\SOFTWARE\Microsoft\Windows\CurrentVersion\OOBE /v BypassNRO /t REG_DWORD /d 1 /f</Path></RunSynchronousCommand>
              </RunSynchronous>
            </component>
          </settings>
          <settings pass="oobeSystem">
            <component name="Microsoft-Windows-Shell-Setup" processorArchitecture="$arch" publicKeyToken="31bf3856ad364e35" language="neutral" versionScope="nonSxS">
              <OOBE><HideOnlineAccountScreens>true</HideOnlineAccountScreens></OOBE>
            </component>
          </settings>
        </unattend>
    """.trimIndent()

    /**
     * Full root format + ISO flash:
     * 1) Unmount existing partitions
     * 2) Wipe & create GPT or MBR partition table
     * 3) Wait for the new partition node
     * 4) Format partition to FAT32, exFAT, NTFS, or ext4 (supports >4 GB install.esd!)
     * 5) Optionally copy ISO contents + inject Windows 11 bypass XML
     */
    suspend fun formatAndFlash(
        ctx: Context,
        disk: BlockDisk,
        isoUri: Uri?,
        fs: FsFormat,
        table: PartTable,
        label: String,
        ddMode: Boolean,
        win11Bypass: Boolean,
        onLog: (String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeLabel = label.ifBlank { "NOVAUSB" }.uppercase().take(11)
            val part = "${disk.path}1"

            onLog("Checking root access...")
            if (!hasRoot()) error("Root (su) is required to format to ${fs.label}")

            onLog("Unmounting ${disk.name}...")
            runSu("umount ${disk.path}* 2>/dev/null || true")

            if (ddMode && isoUri != null) {
                val tmpIso = copyUriToCache(ctx, isoUri, onLog)
                onLog("Writing raw image (DD mode) to ${disk.path}...")
                val r = runSu("dd if='${tmpIso.absolutePath}' of='${disk.path}' bs=4M conv=fsync 2>&1", 300_000L)
                tmpIso.delete()
                if (r.code != 0) error("DD write failed: ${r.output}")
                onLog("Syncing disk...")
                runSu("sync")
                return@runCatching
            }

            onLog("Wiping old partition table on ${disk.path}...")
            runSu("dd if=/dev/zero of='${disk.path}' bs=1048576 count=1 conv=fsync 2>/dev/null || true", 30_000L)

            onLog("Creating ${table.label} partition table on ${disk.path}...")
            if (table == PartTable.MBR) {
                val totalSectors = disk.sizeBytes / 512L
                val mbrFile = File(ctx.cacheDir, "mbr.bin")
                writeMbr(mbrFile, totalSectors, fs)
                val dr = runSu("dd if='${mbrFile.absolutePath}' of='${disk.path}' bs=512 count=1 conv=fsync 2>&1", 30_000L)
                mbrFile.delete()
                if (dr.code != 0) error("MBR write failed:\n${dr.output}")
            } else {
                val gptCmd = """
                    if command -v sgdisk >/dev/null 2>&1; then
                      sgdisk --zap-all '${disk.path}' >/dev/null 2>&1 || true
                      sgdisk --new=1:0:0 --typecode=1:0700 --change-name=1:'$safeLabel' '${disk.path}'
                    elif command -v parted >/dev/null 2>&1; then
                      parted -s '${disk.path}' mklabel gpt mkpart primary 1MiB 100%
                    else
                      echo 'NO_GPT_TOOL'; exit 127
                    fi
                """.trimIndent()
                val pr = runSu(gptCmd, 30_000L)
                if (pr.code != 0) {
                    onLog("GPT tool unavailable (${pr.output.lines().firstOrNull().orEmpty()}); writing MBR fallback...")
                    val totalSectors = disk.sizeBytes / 512L
                    val mbrFile = File(ctx.cacheDir, "mbr.bin")
                    writeMbr(mbrFile, totalSectors, fs)
                    val dr = runSu("dd if='${mbrFile.absolutePath}' of='${disk.path}' bs=512 count=1 conv=fsync 2>&1", 30_000L)
                    mbrFile.delete()
                    if (dr.code != 0) error("Partitioning failed:\n${dr.output}")
                }
            }

            runSu("blockdev --rereadpt '${disk.path}' 2>/dev/null || partprobe '${disk.path}' 2>/dev/null || sleep 2")
            onLog("Waiting for partition $part...")
            if (!waitForPartition(part, onLog)) {
                error("Partition $part did not appear. Replug the USB drive and try again.")
            }

            onLog("Formatting $part as ${fs.label} ($safeLabel)...")
            val mkfsCmd = when (fs) {
                FsFormat.EXFAT -> "(command -v mkfs.exfat >/dev/null && mkfs.exfat -n '$safeLabel' '$part') || (command -v mkexfatfs >/dev/null && mkexfatfs -n '$safeLabel' '$part')"
                FsFormat.NTFS -> "(command -v mkfs.ntfs >/dev/null && mkfs.ntfs -f -L '$safeLabel' '$part') || (command -v mkntfs >/dev/null && mkntfs -f -L '$safeLabel' '$part')"
                FsFormat.FAT32 -> "(command -v mkfs.vfat >/dev/null && mkfs.vfat -F 32 -n '$safeLabel' '$part') || (command -v mkfs.fat >/dev/null && mkfs.fat -F 32 -n '$safeLabel' '$part')"
                FsFormat.EXT4 -> "mkfs.ext4 -F -L '$safeLabel' '$part'"
            }
            val mr = runSu(mkfsCmd, 120_000L)
            if (mr.code != 0) {
                error("mkfs for ${fs.label} failed or tool not installed.\n${mr.output}")
            }

            if (isoUri != null) {
                val tmpIso = copyUriToCache(ctx, isoUri, onLog)
                val mntIso = "/data/local/tmp/novausb_iso"
                val mntUsb = "/data/local/tmp/novausb_usb"
                onLog("Mounting ISO and USB partition...")
                runSu("mkdir -p '$mntIso' '$mntUsb'")
                val mountIso = runSu("mount -o loop,ro '${tmpIso.absolutePath}' '$mntIso'")
                val mountUsbCmd = when (fs) {
                    FsFormat.NTFS -> "mount -t ntfs3 '$part' '$mntUsb' || mount.ntfs-3g '$part' '$mntUsb' || mount '$part' '$mntUsb'"
                    FsFormat.EXFAT -> "mount -t exfat '$part' '$mntUsb' || mount '$part' '$mntUsb'"
                    else -> "mount '$part' '$mntUsb'"
                }
                val mountUsb = runSu(mountUsbCmd)
                if (mountIso.code != 0 || mountUsb.code != 0) {
                    runSu("umount '$mntIso' 2>/dev/null; umount '$mntUsb' 2>/dev/null")
                    tmpIso.delete()
                    error("Mount failed:\nISO: ${mountIso.output}\nUSB: ${mountUsb.output}")
                }
                onLog("Copying ISO files (supports >4 GB install.esd on ${fs.label})...")
                val cp = runSu("cp -r '$mntIso/.' '$mntUsb/'", 900_000L)
                if (win11Bypass) {
                    onLog("Injecting Windows 11 bypass (autounattend.xml)...")
                    val xmlFile = File(ctx.cacheDir, "autounattend.xml")
                    xmlFile.writeText(bypassXml())
                    runSu("cp '${xmlFile.absolutePath}' '$mntUsb/autounattend.xml'")
                    xmlFile.delete()
                }
                onLog("Syncing and unmounting...")
                runSu("sync && umount '$mntIso' && umount '$mntUsb' && rmdir '$mntIso' '$mntUsb'")
                tmpIso.delete()
                if (cp.code != 0) error("Copy failed: ${cp.output}")
            }

            onLog("Done! Drive formatted to ${fs.label} and ready.")
        }
    }

    /** Polls up to 12 seconds for the kernel to create the partition node. */
    private suspend fun waitForPartition(part: String, onLog: (String) -> Unit): Boolean {
        repeat(24) { i ->
            val exists = runSu("[ -b '$part' ] && echo yes").output.contains("yes")
            if (exists) return true
            if (i == 8) onLog("Still waiting for $part...")
            kotlinx.coroutines.delay(500)
        }
        return false
    }

    private fun writeMbr(file: File, totalSectors: Long, fs: FsFormat) {
        val mbr = ByteArray(512)
        val partType: Byte = when (fs) {
            FsFormat.FAT32 -> 0x0C
            FsFormat.EXT4 -> 0x83.toByte()
            FsFormat.NTFS, FsFormat.EXFAT -> 0x07
        }
        val startLba = 2048L
        val countLba = (totalSectors - startLba).coerceIn(1L, 0xFFFFFFFFL)
        val off = 446
        mbr[off] = 0x80.toByte()
        mbr[off + 1] = 0x00
        mbr[off + 2] = 0x02
        mbr[off + 3] = 0x00
        mbr[off + 4] = partType
        mbr[off + 5] = 0xFE.toByte()
        mbr[off + 6] = 0xFF.toByte()
        mbr[off + 7] = 0xFF.toByte()
        for (i in 0..3) {
            mbr[off + 8 + i] = ((startLba ushr (i * 8)) and 0xFF).toByte()
            mbr[off + 12 + i] = ((countLba ushr (i * 8)) and 0xFF).toByte()
        }
        mbr[510] = 0x55
        mbr[511] = 0xAA.toByte()
        file.writeBytes(mbr)
    }

    private fun copyUriToCache(ctx: Context, uri: Uri, onLog: (String) -> Unit): File {
        onLog("Staging ISO image...")
        val out = File(ctx.cacheDir, "staged.iso")
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output, 1048576) }
        } ?: error("Could not read selected ISO file")
        return out
    }
}
