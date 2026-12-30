package com.suvo.aiko.offline

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class OfflineModelKind { LLM, STT, WAKE }

data class OfflineModelSpec(
    val id: String,
    val name: String,
    val kind: OfflineModelKind,
    val fileName: String,
    val downloadUrl: String,
    val approxSizeMb: Int,
)

data class OfflineModelState(
    val spec: OfflineModelSpec,
    val installed: Boolean,
    val sizeBytes: Long,
    val path: String,
)

object AikoOfflineModelManager {
    val catalog: List<OfflineModelSpec> = listOf(
        OfflineModelSpec(
            id = "qwen2.5-0.5b-q4",
            name = "Qwen 2.5 0.5B Instruct (Q4 GGUF)",
            kind = OfflineModelKind.LLM,
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            approxSizeMb = 490,
        ),
        OfflineModelSpec(
            id = "whisper-tiny-en",
            name = "Whisper Tiny EN (GGML)",
            kind = OfflineModelKind.STT,
            fileName = "ggml-tiny.en.bin",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.en.bin",
            approxSizeMb = 75,
        ),
        OfflineModelSpec(
            id = "vosk-small-en",
            name = "Vosk Small EN-US 0.15 (ZIP)",
            kind = OfflineModelKind.WAKE,
            fileName = "vosk-model-small-en-us-0.15.zip",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            approxSizeMb = 40,
        ),
    )

    fun modelsDir(ctx: Context): File =
        File(ctx.applicationContext.filesDir, "offline_models").apply { mkdirs() }

    fun fileFor(ctx: Context, spec: OfflineModelSpec): File = File(modelsDir(ctx), spec.fileName)

    fun listStates(ctx: Context): List<OfflineModelState> = catalog.map { spec ->
        val f = fileFor(ctx, spec)
        OfflineModelState(
            spec = spec,
            installed = f.isFile && f.length() > 0L,
            sizeBytes = if (f.isFile) f.length() else 0L,
            path = f.absolutePath,
        )
    }

    suspend fun download(
        ctx: Context,
        modelId: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Result<OfflineModelState> = withContext(Dispatchers.IO) {
        runCatching {
            val spec = catalog.firstOrNull { it.id == modelId }
                ?: throw IllegalArgumentException("Unknown model id: $modelId")
            val target = fileFor(ctx, spec)
            val part = File(modelsDir(ctx), "${spec.fileName}.part")
            val existing = if (part.isFile) part.length() else 0L

            val conn = (URL(spec.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Aiko-Android/1.0")
                if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
            }
            val code = conn.responseCode
            val resuming = code == 206 && existing > 0L
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Download failed: HTTP $code")
            }

            val contentLen = conn.contentLengthLong
            val total = if (contentLen > 0L) (if (resuming) existing + contentLen else contentLen) else -1L

            BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
                FileOutputStream(part, resuming).use { out ->
                    val buf = ByteArray(32 * 1024)
                    var written = if (resuming) existing else 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        written += n
                        onProgress(written, total)
                    }
                }
            }
            conn.disconnect()

            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            OfflineModelState(spec, true, target.length(), target.absolutePath)
        }
    }

    suspend fun sha256(ctx: Context, modelId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val spec = catalog.firstOrNull { it.id == modelId }
                ?: throw IllegalArgumentException("Unknown model id: $modelId")
            val f = fileFor(ctx, spec)
            require(f.isFile) { "Model not installed: ${spec.name}" }
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { inp ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }
    }

    fun delete(ctx: Context, modelId: String): Boolean {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return false
        val target = fileFor(ctx, spec)
        val part = File(modelsDir(ctx), "${spec.fileName}.part")
        part.delete()
        return !target.exists() || target.delete()
    }
}
