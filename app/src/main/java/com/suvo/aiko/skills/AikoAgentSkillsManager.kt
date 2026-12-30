package com.suvo.aiko.skills

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class AikoAgentSkill(
    val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean = true,
    val path: String = ""
)

object AikoAgentSkillsManager {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "aiko_skills").apply { mkdirs() }

    private fun stateFile(ctx: Context): File = File(rootDir(ctx), ".enabled_state.json")

    private fun readEnabledMap(ctx: Context): MutableMap<String, Boolean> {
        val file = stateFile(ctx)
        if (!file.isFile) return LinkedHashMap()
        return runCatching {
            json.decodeFromString<Map<String, Boolean>>(file.readText()).toMutableMap()
        }.getOrElse { LinkedHashMap() }
    }

    private fun writeEnabledMap(ctx: Context, map: Map<String, Boolean>) {
        stateFile(ctx).writeText(json.encodeToString(map))
    }

    fun list(ctx: Context): List<AikoAgentSkill> {
        val enabledMap = readEnabledMap(ctx)
        val dirs = rootDir(ctx).listFiles { f -> f.isDirectory && !f.name.startsWith(".") } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val skillFile = File(dir, "SKILL.md")
            if (!skillFile.isFile) return@mapNotNull null
            val (name, desc) = parseFrontmatter(skillFile.readText(), dir.name)
            AikoAgentSkill(
                id = dir.name,
                name = name,
                description = desc,
                enabled = enabledMap[dir.name] ?: true,
                path = skillFile.absolutePath
            )
        }.sortedBy { it.name.lowercase() }
    }

    fun readContent(ctx: Context, id: String): String? {
        val safeId = sanitizeId(id) ?: return null
        val file = File(File(rootDir(ctx), safeId), "SKILL.md")
        return if (file.isFile) file.readText() else null
    }

    fun save(ctx: Context, name: String, description: String, body: String): Result<AikoAgentSkill> = runCatching {
        val safeId = sanitizeId(name) ?: error("Invalid skill name")
        val dir = File(rootDir(ctx), safeId).apply { mkdirs() }
        val skillFile = File(dir, "SKILL.md")
        val content = buildString {
            appendLine("---")
            appendLine("name: ${name.trim()}")
            appendLine("description: ${description.trim()}")
            appendLine("---")
            appendLine()
            append(body.trim())
            appendLine()
        }
        skillFile.writeText(content)
        val map = readEnabledMap(ctx)
        if (safeId !in map) {
            map[safeId] = true
            writeEnabledMap(ctx, map)
        }
        AikoAgentSkill(
            id = safeId,
            name = name.trim(),
            description = description.trim(),
            enabled = map[safeId] ?: true,
            path = skillFile.absolutePath
        )
    }

    fun setEnabled(ctx: Context, id: String, enabled: Boolean): Boolean {
        val safeId = sanitizeId(id) ?: return false
        val dir = File(rootDir(ctx), safeId)
        if (!dir.isDirectory) return false
        val map = readEnabledMap(ctx)
        map[safeId] = enabled
        writeEnabledMap(ctx, map)
        return true
    }

    fun delete(ctx: Context, id: String): Boolean {
        val safeId = sanitizeId(id) ?: return false
        val dir = File(rootDir(ctx), safeId)
        if (!dir.isDirectory) return false
        val removed = dir.deleteRecursively()
        if (removed) {
            val map = readEnabledMap(ctx)
            map.remove(safeId)
            writeEnabledMap(ctx, map)
        }
        return removed
    }

    private fun sanitizeId(raw: String): String? {
        val slug = raw.trim().lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-')
        return slug.takeIf { it.isNotEmpty() && !it.contains("..") }
    }

    private fun parseFrontmatter(text: String, fallbackName: String): Pair<String, String> {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != "---") return fallbackName to ""
        var name = fallbackName
        var desc = ""
        for (i in 1 until lines.size) {
            val line = lines[i].trim()
            if (line == "---") break
            if (line.startsWith("name:", ignoreCase = true)) {
                name = line.substringAfter(':').trim().trim('"', '\'')
            } else if (line.startsWith("description:", ignoreCase = true)) {
                desc = line.substringAfter(':').trim().trim('"', '\'')
            }
        }
        return name.ifBlank { fallbackName } to desc
    }
}
