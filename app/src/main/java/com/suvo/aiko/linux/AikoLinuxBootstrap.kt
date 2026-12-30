package com.suvo.aiko.linux

import android.content.Context
import android.os.Build
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

data class LinuxRootfsStatus(
    val installed: Boolean,
    val rootPath: String,
    val arch: String,
    val release: String,
    val fileCount: Int,
    val sizeBytes: Long,
)

object AikoLinuxBootstrap {
    private const val ALPINE_BRANCH = "v3.21"
    private const val ALPINE_VERSION = "3.21.3"

    fun rootDir(ctx: Context): File = File(ctx.applicationContext.filesDir, "linux_rootfs")

    fun detectAlpineArch(): String {
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        return when {
            abi.startsWith("arm64") -> "aarch64"
            abi.startsWith("armeabi") -> "armv7"
            abi == "x86_64" -> "x86_64"
            abi == "x86" -> "x86"
            else -> "aarch64"
        }
    }

    fun downloadUrl(arch: String = detectAlpineArch()): String =
        "https://dl-cdn.alpinelinux.org/alpine/$ALPINE_BRANCH/releases/$arch/alpine-minirootfs-$ALPINE_VERSION-$arch.tar.gz"

    fun inspect(ctx: Context): LinuxRootfsStatus {
        val root = rootDir(ctx)
        val arch = detectAlpineArch()
        val busybox = File(root, "bin/busybox")
        val releaseFile = File(root, "etc/alpine-release")
        val installed = root.isDirectory && busybox.exists()
        val release = if (releaseFile.isFile) runCatching { releaseFile.readText().trim() }.getOrDefault("") else ""
        var count = 0
        var totalBytes = 0L
        if (installed) {
            root.walkTopDown().maxDepth(4).forEach { f ->
                if (f.isFile) {
                    count++
                    totalBytes += f.length()
                }
            }
        }
        return LinuxRootfsStatus(
            installed = installed,
            rootPath = root.absolutePath,
            arch = arch,
            release = release.ifEmpty { if (installed) ALPINE_VERSION else "not installed" },
            fileCount = count,
            sizeBytes = totalBytes,
        )
    }

    suspend fun install(
        ctx: Context,
        onProgress: (String) -> Unit = {},
    ): Result<LinuxRootfsStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val arch = detectAlpineArch()
            val urlStr = downloadUrl(arch)
            val root = rootDir(ctx)
            val staging = File(ctx.applicationContext.cacheDir, "aiko_rootfs_staging")
            if (staging.exists()) staging.deleteRecursively()
            staging.mkdirs()

            onProgress("Downloading Alpine $ALPINE_VERSION ($arch)...")
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "Aiko-Android/1.0")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Download failed: HTTP $code")
            }

            onProgress("Extracting rootfs...")
            conn.inputStream.use { raw ->
                GZIPInputStream(BufferedInputStream(raw, 32 * 1024)).use { gz ->
                    extractTar(gz, staging)
                }
            }
            conn.disconnect()

            val etcDir = File(staging, "etc").apply { mkdirs() }
            File(etcDir, "resolv.conf").writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
            File(staging, "tmp").mkdirs()
            File(staging, "root").mkdirs()

            if (root.exists()) root.deleteRecursively()
            if (!staging.renameTo(root)) {
                staging.copyRecursively(root, overwrite = true)
                staging.deleteRecursively()
            }

            onProgress("Alpine $ALPINE_VERSION ready.")
            inspect(ctx)
        }
    }

    suspend fun remove(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        val root = rootDir(ctx)
        if (!root.exists()) true else root.deleteRecursively()
    }

    private fun extractTar(input: InputStream, destRoot: File) {
        val rootCanonical = destRoot.canonicalPath
        val header = ByteArray(512)
        val copyBuf = ByteArray(16 * 1024)
        var pendingLongName: String? = null

        while (true) {
            if (!readFully(input, header, 512)) break
            if (header.all { it == 0.toByte() }) break

            val rawName = readTarString(header, 0, 100)
            val prefix = readTarString(header, 345, 155)
            val name = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            pendingLongName = null

            val mode = parseOctal(header, 100, 8).toInt()
            val size = parseOctal(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val linkName = readTarString(header, 157, 100)

            // GNU long filename header
            if (typeFlag == 'L') {
                val data = readExactBytes(input, size)
                pendingLongName = String(data, Charsets.UTF_8).trimEnd('\u0000')
                skipPadding(input, size)
                continue
            }

            val cleanRel = name.trimStart('/').removePrefix("./")
            if (cleanRel.isEmpty() || cleanRel == "." || cleanRel.contains("..")) {
                skipBytes(input, size)
                skipPadding(input, size)
                continue
            }

            val target = File(destRoot, cleanRel)
            val targetCanonical = target.canonicalPath
            if (targetCanonical != rootCanonical && !targetCanonical.startsWith("$rootCanonical/")) {
                skipBytes(input, size)
                skipPadding(input, size)
                continue
            }

            when (typeFlag) {
                '5' -> target.mkdirs()
                '2' -> {
                    target.parentFile?.mkdirs()
                    if (target.exists()) target.delete()
                    runCatching { Os.symlink(linkName, target.absolutePath) }
                }
                '1' -> {
                    target.parentFile?.mkdirs()
                    val src = File(destRoot, linkName.trimStart('/').removePrefix("./"))
                    if (src.exists()) {
                        if (target.exists()) target.delete()
                        runCatching { Os.link(src.absolutePath, target.absolutePath) }
                    }
                }
                '0', '\u0000' -> {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { out ->
                        var remaining = size
                        while (remaining > 0) {
                            val chunk = input.read(copyBuf, 0, minOf(copyBuf.size.toLong(), remaining).toInt())
                            if (chunk <= 0) break
                            out.write(copyBuf, 0, chunk)
                            remaining -= chunk
                        }
                    }
                    if (mode > 0) {
                        runCatching { Os.chmod(target.absolutePath, mode and 0x1FF) }
                    }
                }
                else -> skipBytes(input, size)
            }
            skipPadding(input, size)
        }
    }

    private fun readFully(input: InputStream, buf: ByteArray, len: Int): Boolean {
        var off = 0
        while (off < len) {
            val n = input.read(buf, off, len - off)
            if (n <= 0) return false
            off += n
        }
        return true
    }

    private fun readExactBytes(input: InputStream, len: Long): ByteArray {
        val out = ByteArray(len.coerceAtMost(64 * 1024).toInt())
        readFully(input, out, out.size)
        if (len > out.size) skipBytes(input, len - out.size)
        return out
    }

    private fun skipBytes(input: InputStream, count: Long) {
        var remaining = count
        val scratch = ByteArray(4096)
        while (remaining > 0) {
            val n = input.read(scratch, 0, minOf(scratch.size.toLong(), remaining).toInt())
            if (n <= 0) break
            remaining -= n
        }
    }

    private fun skipPadding(input: InputStream, size: Long) {
        val rem = size % 512L
        if (rem != 0L) skipBytes(input, 512L - rem)
    }

    private fun readTarString(buf: ByteArray, offset: Int, len: Int): String {
        var end = offset
        val max = offset + len
        while (end < max && buf[end] != 0.toByte()) end++
        return String(buf, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun parseOctal(buf: ByteArray, offset: Int, len: Int): Long {
        var value = 0L
        val max = offset + len
        var i = offset
        while (i < max && (buf[i] == ' '.code.toByte() || buf[i] == 0.toByte())) i++
        while (i < max) {
            val b = buf[i].toInt()
            if (b < '0'.code || b > '7'.code) break
            value = (value shl 3) + (b - '0'.code)
            i++
        }
        return value
    }
}
