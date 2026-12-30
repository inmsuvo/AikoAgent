package com.suvo.aiko.xposed

import android.content.Context
import com.suvo.aiko.zcore.FileHookDexTransport
import com.suvo.aiko.zcore.HookEvent
import com.suvo.aiko.zcore.HookEventCodec
import com.suvo.aiko.zcore.HookTransportContract
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class HookBundleEntry(
    val id: String,
    val targetPackage: String,
    val entryClass: String,
    val dexPath: String,
    val sha256: String,
    val enabled: Boolean,
    val updatedAtMs: Long,
)

object AikoDynamicHookStore {
    private const val REGISTRY_FILE = "hook_bundles.json"
    private const val EVENTS_FILE = "hook_events.jsonl"

    fun hooksRoot(ctx: Context): File =
        File(ctx.applicationContext.filesDir, HookTransportContract.LOCAL_HOOKS_ROOT_DIR).apply { mkdirs() }

    fun transport(ctx: Context): FileHookDexTransport = FileHookDexTransport(hooksRoot(ctx))

    fun listBundles(ctx: Context): List<HookBundleEntry> {
        val file = File(hooksRoot(ctx), REGISTRY_FILE)
        if (!file.isFile) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                HookBundleEntry(
                    id = o.optString("id"),
                    targetPackage = o.optString("targetPackage"),
                    entryClass = o.optString("entryClass"),
                    dexPath = o.optString("dexPath"),
                    sha256 = o.optString("sha256"),
                    enabled = o.optBoolean("enabled", true),
                    updatedAtMs = o.optLong("updatedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun registerDexBundle(
        ctx: Context,
        id: String,
        targetPackage: String,
        entryClass: String,
        dexFile: File,
    ): Result<HookBundleEntry> = runCatching {
        require(id.isNotBlank()) { "Hook bundle id is required" }
        require(targetPackage.isNotBlank()) { "targetPackage is required" }
        require(entryClass.isNotBlank()) { "entryClass is required" }
        require(dexFile.isFile) { "DEX file not found: ${dexFile.absolutePath}" }
        val bytes = dexFile.readBytes()
        require(isValidDexMagic(bytes)) { "Invalid DEX magic header in ${dexFile.name}" }

        val sha = sha256Hex(bytes)
        val bundleDir = File(hooksRoot(ctx), id).apply { mkdirs() }
        val storedDex = File(bundleDir, HookTransportContract.LOCAL_DEX_FILE)
        storedDex.writeBytes(bytes)
        writeManifest(bundleDir, id, entryClass, sha, bytes.size.toLong())

        val entry = HookBundleEntry(
            id = id,
            targetPackage = targetPackage,
            entryClass = entryClass,
            dexPath = storedDex.absolutePath,
            sha256 = sha,
            enabled = true,
            updatedAtMs = System.currentTimeMillis(),
        )
        val current = listBundles(ctx).filterNot { it.id == id } + entry
        saveBundles(ctx, current)
        entry
    }

    fun setEnabled(ctx: Context, id: String, enabled: Boolean): Boolean {
        val current = listBundles(ctx)
        val target = current.firstOrNull { it.id == id } ?: return false
        val updated = current.map { if (it.id == id) it.copy(enabled = enabled, updatedAtMs = System.currentTimeMillis()) else it }
        saveBundles(ctx, updated)
        val bundleDir = File(hooksRoot(ctx), id)
        val manifest = File(bundleDir, HookTransportContract.LOCAL_MANIFEST_FILE)
        if (enabled) {
            val dex = File(target.dexPath)
            if (dex.isFile) writeManifest(bundleDir, target.id, target.entryClass, target.sha256, dex.length())
        } else {
            manifest.delete()
        }
        return true
    }

    fun removeBundle(ctx: Context, id: String): Boolean {
        val current = listBundles(ctx)
        if (current.none { it.id == id }) return false
        File(hooksRoot(ctx), id).deleteRecursively()
        saveBundles(ctx, current.filterNot { it.id == id })
        return true
    }

    fun recentEvents(ctx: Context, limit: Int = 50): List<HookEvent> {
        val file = File(hooksRoot(ctx), EVENTS_FILE)
        if (!file.isFile) return emptyList()
        return runCatching {
            file.readLines()
                .takeLast(limit.coerceIn(1, 200))
                .mapNotNull { line -> runCatching { HookEventCodec.decodeSingle(line) }.getOrNull() }
        }.getOrDefault(emptyList())
    }

    fun isValidDexMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        return bytes[0] == 'd'.code.toByte() &&
            bytes[1] == 'e'.code.toByte() &&
            bytes[2] == 'x'.code.toByte() &&
            bytes[3] == '\n'.code.toByte() &&
            bytes[7] == 0.toByte()
    }

    private fun writeManifest(dir: File, id: String, entryClass: String, sha256: String, sizeBytes: Long) {
        dir.mkdirs()
        File(dir, HookTransportContract.LOCAL_MANIFEST_FILE).writeText(
            "bundle_id=$id\nentry_class=$entryClass\nsha256=$sha256\ndex_size=$sizeBytes\ninclude_sub_processes=false\n"
        )
    }

    private fun saveBundles(ctx: Context, entries: List<HookBundleEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("targetPackage", e.targetPackage)
                    .put("entryClass", e.entryClass)
                    .put("dexPath", e.dexPath)
                    .put("sha256", e.sha256)
                    .put("enabled", e.enabled)
                    .put("updatedAtMs", e.updatedAtMs)
            )
        }
        File(hooksRoot(ctx), REGISTRY_FILE).writeText(arr.toString(2))
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
