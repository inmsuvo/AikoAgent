package com.suvo.aiko.workspace

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

@Serializable
data class AikoProjectCheckpointSummary(
    val id: String,
    val label: String,
    val projectPath: String,
    val createdAt: Long,
    val kind: String = "manual",
    val fileCount: Int = 0,
    val totalBytes: Long = 0L
)

@Serializable
data class AikoCheckpointFileChange(
    val path: String,
    val change: String,
    val sizeBytes: Long = 0L
)

data class AikoCheckpointRestoreResult(
    val checkpointId: String,
    val undoCheckpointId: String?,
    val restoredCount: Int,
    val deletedCount: Int
)

object AikoProjectCheckpoints {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private const val MAX_FILE_BYTES = 10L * 1024L * 1024L

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "project_checkpoints").apply { mkdirs() }

    private fun checkpointDir(ctx: Context, id: String): File = File(rootDir(ctx), id)

    fun create(
        ctx: Context,
        projectDir: File,
        label: String = "",
        kind: String = "manual"
    ): Result<AikoProjectCheckpointSummary> = runCatching {
        require(projectDir.isDirectory) { "Project directory not found: ${projectDir.path}" }
        val id = UUID.randomUUID().toString().take(12)
        val dest = checkpointDir(ctx, id).apply { mkdirs() }
        val filesRoot = File(dest, "files").apply { mkdirs() }
        val hashes = LinkedHashMap<String, String>()
        var count = 0
        var totalBytes = 0L

        projectDir.walkTopDown()
            .onEnter { dir -> dir.name !in IGNORED_DIRS }
            .filter { it.isFile && it.length() <= MAX_FILE_BYTES }
            .forEach { file ->
                val rel = file.relativeTo(projectDir).path.replace('\\', '/')
                val out = File(filesRoot, rel)
                out.parentFile?.mkdirs()
                file.copyTo(out, overwrite = true)
                hashes[rel] = sha256(file)
                count++
                totalBytes += file.length()
            }

        val summary = AikoProjectCheckpointSummary(
            id = id,
            label = label.ifBlank { "Snapshot ($count files)" },
            projectPath = projectDir.absolutePath,
            createdAt = System.currentTimeMillis(),
            kind = kind,
            fileCount = count,
            totalBytes = totalBytes
        )
        File(dest, "meta.json").writeText(json.encodeToString(summary))
        File(dest, "hashes.json").writeText(json.encodeToString(hashes))
        summary
    }

    fun list(ctx: Context, projectDir: File? = null): List<AikoProjectCheckpointSummary> {
        val dirs = rootDir(ctx).listFiles { f -> f.isDirectory } ?: return emptyList()
        val targetPath = projectDir?.absolutePath
        return dirs.mapNotNull { dir ->
            val meta = File(dir, "meta.json")
            if (!meta.isFile) return@mapNotNull null
            runCatching { json.decodeFromString<AikoProjectCheckpointSummary>(meta.readText()) }.getOrNull()
        }
            .filter { targetPath == null || it.projectPath == targetPath }
            .sortedByDescending { it.createdAt }
    }

    fun previewRestore(ctx: Context, checkpointId: String): Result<List<AikoCheckpointFileChange>> = runCatching {
        val dir = checkpointDir(ctx, checkpointId)
        val metaFile = File(dir, "meta.json")
        val hashesFile = File(dir, "hashes.json")
        require(metaFile.isFile && hashesFile.isFile) { "Checkpoint not found: $checkpointId" }
        val meta = json.decodeFromString<AikoProjectCheckpointSummary>(metaFile.readText())
        val savedHashes = json.decodeFromString<Map<String, String>>(hashesFile.readText())
        val projectDir = File(meta.projectPath)
        val currentFiles = LinkedHashMap<String, File>()

        if (projectDir.isDirectory) {
            projectDir.walkTopDown()
                .onEnter { d -> d.name !in IGNORED_DIRS }
                .filter { it.isFile && it.length() <= MAX_FILE_BYTES }
                .forEach { f -> currentFiles[f.relativeTo(projectDir).path.replace('\\', '/')] = f }
        }

        val changes = mutableListOf<AikoCheckpointFileChange>()
        savedHashes.forEach { (rel, savedHash) ->
            val cur = currentFiles[rel]
            when {
                cur == null -> changes += AikoCheckpointFileChange(rel, "recreated", 0L)
                sha256(cur) != savedHash -> changes += AikoCheckpointFileChange(rel, "modified", cur.length())
            }
        }
        currentFiles.forEach { (rel, cur) ->
            if (rel !in savedHashes) {
                changes += AikoCheckpointFileChange(rel, "deleted", cur.length())
            }
        }
        changes.sortedBy { it.path }
    }

    fun restore(
        ctx: Context,
        checkpointId: String,
        createPreRestoreUndo: Boolean = true
    ): Result<AikoCheckpointRestoreResult> = runCatching {
        val dir = checkpointDir(ctx, checkpointId)
        val meta = json.decodeFromString<AikoProjectCheckpointSummary>(File(dir, "meta.json").readText())
        val savedHashes = json.decodeFromString<Map<String, String>>(File(dir, "hashes.json").readText())
        val filesRoot = File(dir, "files")
        val projectDir = File(meta.projectPath).apply { mkdirs() }

        val undoId = if (createPreRestoreUndo) {
            create(ctx, projectDir, label = "Before restore ($checkpointId)", kind = "pre-restore")
                .getOrNull()?.id
        } else {
            null
        }

        var deleted = 0
        projectDir.walkTopDown()
            .onEnter { d -> d.name !in IGNORED_DIRS }
            .filter { it.isFile && it.length() <= MAX_FILE_BYTES }
            .toList()
            .forEach { cur ->
                val rel = cur.relativeTo(projectDir).path.replace('\\', '/')
                if (rel !in savedHashes) {
                    if (cur.delete()) deleted++
                }
            }

        var restored = 0
        savedHashes.keys.forEach { rel ->
            val src = File(filesRoot, rel)
            if (src.isFile) {
                val dst = File(projectDir, rel)
                dst.parentFile?.mkdirs()
                src.copyTo(dst, overwrite = true)
                restored++
            }
        }

        AikoCheckpointRestoreResult(
            checkpointId = checkpointId,
            undoCheckpointId = undoId,
            restoredCount = restored,
            deletedCount = deleted
        )
    }

    fun delete(ctx: Context, checkpointId: String): Boolean {
        val dir = checkpointDir(ctx, checkpointId)
        return dir.exists() && dir.deleteRecursively()
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private val IGNORED_DIRS = setOf(".git", "build", ".gradle", "node_modules", "__pycache__")
}
