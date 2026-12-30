package com.suvo.aiko.engine

import android.content.Context
import android.util.Base64
import android.util.Base64InputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Collections

class AikoInlineMediaCache(
    ctx: Context,
    private val maxFileBytes: Long = 16L * 1024L * 1024L
) {
    private val rootDir = File(ctx.applicationContext.cacheDir, "inline_media")

    private class Known(val head: String, val tail: String, val file: File)

    private val known = Collections.synchronizedMap(object : LinkedHashMap<Long, Known>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Known>?) = size > 512
    })

    fun uri(file: File): String = "file://${file.absolutePath}"

    fun fileFor(base64: String, mime: String?): File? = fileFor(base64, 0, mime)

    fun storedDataUri(dataUri: String): String {
        if (!dataUri.startsWith("data:")) return dataUri
        val comma = dataUri.take(264).indexOf(";base64,")
        if (comma in 5..256) {
            fileFor(dataUri, comma + 8, dataUri.substring(5, comma))?.let { return uri(it) }
        }
        return dataUri.takeIf { it.length <= MAX_FALLBACK_CHARS }.orEmpty()
    }

    private fun fileFor(text: String, start: Int, mime: String?): File? {
        val length = text.length - start
        if (length <= 0 || length > maxFileBytes * 2 + 4) return null
        val key = (text.length.toLong() shl 32) or (text.hashCode().toLong() and 0xffffffffL)
        val head = text.substring(start, minOf(start + EDGE, text.length))
        val tail = text.takeLast(EDGE)
        val extension = extensionOf(mime)
        known[key]?.let {
            if (it.head == head && it.tail == tail && it.file.extension == extension && it.file.isFile) {
                return it.file
            }
        }
        val file = store(extension) { Base64InputStream(EncodedInput(text, start), Base64.DEFAULT) } ?: return null
        known[key] = Known(head, tail, file)
        return file
    }

    private fun store(extension: String, source: () -> InputStream): File? {
        return try {
            rootDir.mkdirs()
            val part = File.createTempFile("inline-", ".part", rootDir)
            try {
                val digest = MessageDigest.getInstance("SHA-1")
                var size = 0L
                source().use { input ->
                    part.outputStream().use { output ->
                        val chunk = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(chunk)
                            if (n < 0) break
                            size += n
                            if (size > maxFileBytes) return null
                            digest.update(chunk, 0, n)
                            output.write(chunk, 0, n)
                        }
                    }
                }
                if (size == 0L) return null
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                val file = File(rootDir, "$hash.$extension")
                if (!file.exists()) {
                    if (!part.renameTo(file)) {
                        part.copyTo(file, overwrite = true)
                    }
                }
                file
            } finally {
                part.delete()
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun extensionOf(mime: String?): String {
        val m = mime?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return when (m) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/svg+xml" -> "svg"
            "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac" -> "m4a"
            "audio/mpeg" -> "mp3"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg" -> "ogg"
            "application/pdf" -> "pdf"
            else -> "bin"
        }
    }

    private class EncodedInput(private val text: String, private var index: Int) : InputStream() {
        override fun read(): Int {
            while (index < text.length) {
                val c = text[index++]
                if (c != '\r' && c != '\n' && c != ' ' && c != '\t') return c.code
            }
            return -1
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            for (i in 0 until len) {
                val c = read()
                if (c < 0) return if (i == 0) -1 else i
                b[off + i] = c.toByte()
            }
            return len
        }
    }

    private companion object {
        const val EDGE = 48
        const val MAX_FALLBACK_CHARS = 256 * 1024
    }
}
