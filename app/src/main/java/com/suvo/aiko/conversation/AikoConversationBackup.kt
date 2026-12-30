package com.suvo.aiko.conversation

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@Serializable
data class AikoBackupManifest(
    val formatVersion: Int = 1,
    val app: String = "Aiko",
    val createdAt: Long = System.currentTimeMillis(),
    val conversationCount: Int = 0,
    val checkpointCount: Int = 0
)

@Serializable
data class AikoBackupPayload(
    val manifest: AikoBackupManifest,
    val conversations: List<AikoConversationSummary>,
    val turnsByConversation: Map<String, List<AikoTurnRecord>>,
    val checkpoints: List<AikoCheckpoint>
)

data class AikoBackupInspectResult(
    val file: File,
    val ok: Boolean,
    val message: String,
    val conversationCount: Int = 0,
    val checkpointCount: Int = 0
)

object AikoConversationBackup {

    private const val MANIFEST_ENTRY = "manifest.json"
    private const val PAYLOAD_ENTRY = "conversations.json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun backupDir(ctx: Context): File {
        return File(ctx.filesDir, "backups").apply { mkdirs() }
    }

    fun listBackups(ctx: Context): List<File> {
        return backupDir(ctx)
            .listFiles { f -> f.isFile && f.name.endsWith(".zip") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun exportZip(ctx: Context): Result<File> = runCatching {
        val db = AikoConversationDb.get(ctx)
        val summaries = db.listAll()
        val turnsMap = LinkedHashMap<String, List<AikoTurnRecord>>()
        val allCheckpoints = mutableListOf<AikoCheckpoint>()

        summaries.forEach { s ->
            turnsMap[s.id] = db.getTurns(s.id)
            allCheckpoints += db.listCheckpoints(s.id)
        }

        val manifest = AikoBackupManifest(
            conversationCount = summaries.size,
            checkpointCount = allCheckpoints.size
        )
        val payload = AikoBackupPayload(
            manifest = manifest,
            conversations = summaries,
            turnsByConversation = turnsMap,
            checkpoints = allCheckpoints
        )

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(backupDir(ctx), "aiko_backup_$stamp.zip")
        writeZip(
            outFile,
            listOf(
                MANIFEST_ENTRY to json.encodeToString(manifest).toByteArray(Charsets.UTF_8),
                PAYLOAD_ENTRY to json.encodeToString(payload).toByteArray(Charsets.UTF_8)
            )
        )
        outFile
    }

    fun inspectZip(file: File): AikoBackupInspectResult {
        if (!file.isFile) {
            return AikoBackupInspectResult(file, false, "Backup file not found")
        }
        val entries = readZip(file)
            ?: return AikoBackupInspectResult(file, false, "Invalid or unsafe ZIP archive")
        val raw = entries[MANIFEST_ENTRY]?.toString(Charsets.UTF_8)
            ?: return AikoBackupInspectResult(file, false, "Missing manifest.json")
        val manifest = runCatching { json.decodeFromString<AikoBackupManifest>(raw) }.getOrNull()
            ?: return AikoBackupInspectResult(file, false, "Corrupted manifest.json")
        return AikoBackupInspectResult(
            file = file,
            ok = true,
            message = "v${manifest.formatVersion} • ${manifest.conversationCount} chats • ${manifest.checkpointCount} checkpoints",
            conversationCount = manifest.conversationCount,
            checkpointCount = manifest.checkpointCount
        )
    }

    fun restoreZip(ctx: Context, file: File): Result<Int> = runCatching {
        val entries = readZip(file) ?: error("Invalid or unsafe ZIP archive")
        val raw = entries[PAYLOAD_ENTRY]?.toString(Charsets.UTF_8)
            ?: error("Missing conversations.json")
        val payload = json.decodeFromString<AikoBackupPayload>(raw)
        AikoConversationDb.get(ctx).importSnapshot(
            summaries = payload.conversations,
            turnsByConv = payload.turnsByConversation,
            checkpoints = payload.checkpoints
        )
    }

    internal fun unsafeZipPath(name: String): Boolean {
        if (name.startsWith("/") || name.startsWith("\\")) return true
        return name.split('/', '\\').any { it == ".." }
    }

    private fun writeZip(file: File, entries: List<Pair<String, ByteArray>>) {
        file.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(file))).use { zip ->
            entries.forEach { (name, bytes) ->
                check(!unsafeZipPath(name)) { "Unsafe zip path: $name" }
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun readZip(file: File): Map<String, ByteArray>? {
        return runCatching {
            ZipFile(file).use { opened ->
                val names = mutableListOf<String>()
                val e = opened.entries()
                while (e.hasMoreElements()) {
                    names += e.nextElement().name
                }
                if (names.any { unsafeZipPath(it) }) return null
                val out = LinkedHashMap<String, ByteArray>()
                names.forEach { name ->
                    val entry = opened.getEntry(name) ?: return@forEach
                    out[name] = opened.getInputStream(entry).use { it.readBytes() }
                }
                out
            }
        }.getOrNull()
    }
}
