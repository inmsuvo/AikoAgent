package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.files.Workspace
import com.suvo.aiko.github.AikoGitHubClient
import com.suvo.aiko.netcap.AikoNetApps
import com.suvo.aiko.netcap.AikoNetcapCert
import com.suvo.aiko.skills.AikoAgentSkillsManager
import com.suvo.aiko.workspace.AikoProjectCheckpoints
import kotlinx.coroutines.runBlocking
import org.json.JSONArray

object AikoRuntimeExtraTools {

    fun registerAll(registry: ToolRegistry, ctx: Context, workspace: Workspace) {
        val appCtx = ctx.applicationContext
        registry.register(checkpointCreateTool(appCtx, workspace))
        registry.register(checkpointListTool(appCtx, workspace))
        registry.register(checkpointRestoreTool(appCtx))
        registry.register(skillsManageTool(appCtx))
        registry.register(githubReposTool())
        registry.register(netcapInspectTool(appCtx))
    }

    private fun checkpointCreateTool(ctx: Context, workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("project_checkpoint_create")
            .description("Creates a local snapshot checkpoint of the Aiko workspace files for safe rollback.")
            .schema(
                """{"type":"object","properties":{
                    "label":{"type":"string","description":"Optional checkpoint label"}
                }}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val label = inv.str("label").trim()
            return AikoProjectCheckpoints.create(ctx, workspace.root(), label).fold(
                onSuccess = { s ->
                    ToolResult.ok(
                        "Created checkpoint ${s.id}: ${s.label} (${s.fileCount} files, ${s.totalBytes} B)",
                        J.obj("id", s.id, "files", s.fileCount, "bytes", s.totalBytes)
                    )
                },
                onFailure = { e -> ToolResult.fail("Checkpoint failed: ${e.message}") }
            )
        }
    }

    private fun checkpointListTool(ctx: Context, workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("project_checkpoint_list")
            .description("Lists saved workspace file checkpoints.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val list = AikoProjectCheckpoints.list(ctx, workspace.root())
            if (list.isEmpty()) return ToolResult.ok("No project checkpoints saved.", J.obj("count", 0))
            val arr = JSONArray()
            val sb = StringBuilder()
            list.forEach { s ->
                arr.put(J.obj("id", s.id, "label", s.label, "files", s.fileCount, "kind", s.kind))
                sb.append("[").append(s.id).append("] ").append(s.label)
                    .append(" (").append(s.fileCount).append(" files)\n")
            }
            return ToolResult.ok(sb.toString().trim(), J.obj("count", list.size, "checkpoints", arr))
        }
    }

    private fun checkpointRestoreTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("project_checkpoint_restore")
            .description("Previews or restores a saved workspace checkpoint by ID (automatically saves a pre-restore undo checkpoint).")
            .schema(
                """{"type":"object","properties":{
                    "id":{"type":"string","description":"Checkpoint ID"},
                    "preview_only":{"type":"boolean","description":"If true, only return file diff without restoring"}
                },"required":["id"]}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val id = inv.str("id").trim()
            if (id.isEmpty()) return ToolResult.fail("id is required")
            if (inv.bool("preview_only", false)) {
                return AikoProjectCheckpoints.previewRestore(ctx, id).fold(
                    onSuccess = { changes ->
                        val summary = if (changes.isEmpty()) {
                            "No differences from checkpoint $id"
                        } else {
                            changes.joinToString("\n") { "${it.change}: ${it.path}" }
                        }
                        ToolResult.ok(summary, J.obj("change_count", changes.size))
                    },
                    onFailure = { e -> ToolResult.fail("Preview failed: ${e.message}") }
                )
            }
            return AikoProjectCheckpoints.restore(ctx, id).fold(
                onSuccess = { res ->
                    ToolResult.ok(
                        "Restored ${res.restoredCount} files, removed ${res.deletedCount} extra files (undo id: ${res.undoCheckpointId ?: "none"})",
                        J.obj("restored", res.restoredCount, "deleted", res.deletedCount, "undo_id", res.undoCheckpointId.orEmpty())
                    )
                },
                onFailure = { e -> ToolResult.fail("Restore failed: ${e.message}") }
            )
        }
    }

    private fun skillsManageTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("skills_manage")
            .description("Lists, reads, creates, toggles, or deletes local Aiko SKILL.md agent skills.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","description":"list, read, save, toggle, or delete"},
                    "id":{"type":"string","description":"Skill ID or name"},
                    "description":{"type":"string"},
                    "body":{"type":"string"},
                    "enabled":{"type":"boolean"}
                },"required":["action"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            return when (inv.str("action").trim().lowercase()) {
                "list" -> {
                    val skills = AikoAgentSkillsManager.list(ctx)
                    if (skills.isEmpty()) return ToolResult.ok("No local skills saved.", J.obj("count", 0))
                    val text = skills.joinToString("\n") {
                        "[${it.id}] ${it.name} (${if (it.enabled) "on" else "off"}) — ${it.description}"
                    }
                    ToolResult.ok(text, J.obj("count", skills.size))
                }
                "read" -> {
                    val id = inv.str("id").trim()
                    val content = AikoAgentSkillsManager.readContent(ctx, id)
                        ?: return ToolResult.fail("Skill not found: $id")
                    ToolResult.ok(content)
                }
                "save" -> {
                    val name = inv.str("id").trim()
                    val desc = inv.str("description").trim()
                    val body = inv.str("body")
                    AikoAgentSkillsManager.save(ctx, name, desc, body).fold(
                        onSuccess = { s -> ToolResult.ok("Saved skill ${s.id}", J.obj("id", s.id)) },
                        onFailure = { e -> ToolResult.fail("Save failed: ${e.message}") }
                    )
                }
                "toggle" -> {
                    val id = inv.str("id").trim()
                    val enabled = inv.bool("enabled", true)
                    if (AikoAgentSkillsManager.setEnabled(ctx, id, enabled)) {
                        ToolResult.ok("Skill $id set to ${if (enabled) "enabled" else "disabled"}")
                    } else {
                        ToolResult.fail("Skill not found: $id")
                    }
                }
                "delete" -> {
                    val id = inv.str("id").trim()
                    if (AikoAgentSkillsManager.delete(ctx, id)) {
                        ToolResult.ok("Deleted skill $id")
                    } else {
                        ToolResult.fail("Skill not found: $id")
                    }
                }
                else -> ToolResult.fail("Unsupported action; use list, read, save, toggle, or delete")
            }
        }
    }

    private fun githubReposTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("github_repos")
            .description("Lists repositories from the authenticated GitHub account using a personal access token.")
            .schema(
                """{"type":"object","properties":{
                    "token":{"type":"string","description":"GitHub PAT"},
                    "limit":{"type":"integer","description":"Max repos (1..50)"}
                },"required":["token"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val token = inv.str("token").trim()
            if (token.isEmpty()) return ToolResult.fail("token is required")
            val limit = inv.args.optInt("limit", 20).coerceIn(1, 50)
            return AikoGitHubClient.listRepos(token, limit).fold(
                onSuccess = { repos ->
                    val arr = JSONArray()
                    val sb = StringBuilder()
                    repos.forEach { r ->
                        arr.put(J.obj("full_name", r.fullName, "private", r.isPrivate, "branch", r.defaultBranch, "stars", r.stars))
                        sb.append(r.fullName)
                        if (r.isPrivate) sb.append(" [private]")
                        if (r.language.isNotBlank()) sb.append(" • ").append(r.language)
                        sb.append("\n")
                    }
                    ToolResult.ok(sb.toString().trim().ifEmpty { "No repositories found." }, J.obj("count", repos.size, "repos", arr))
                },
                onFailure = { e -> ToolResult.fail(e.message ?: "GitHub request failed") }
            )
        }
    }

    private fun netcapInspectTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("netcap_inspect")
            .description("Inspects installed user/system app counts and local TLS CA certificate trust store status.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val apps = runBlocking { AikoNetApps.all(ctx) }
            val userCount = apps.count { !it.system }
            val sysCount = apps.count { it.system }
            val caStatus = AikoNetcapCert.statusText(ctx)
            val summary = "Apps: $userCount user, $sysCount system\nCA Trust: $caStatus"
            return ToolResult.ok(
                summary,
                J.obj("user_apps", userCount, "system_apps", sysCount, "ca_trust", AikoNetcapCert.trust(ctx).name)
            )
        }
    }
}
