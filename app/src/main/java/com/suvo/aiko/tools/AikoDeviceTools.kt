package com.suvo.aiko.tools

import android.content.Context
import android.content.Intent
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.device.accessibility.AgentAccessibilityService
import com.suvo.aiko.screen.DisplayNodeExtractor
import com.suvo.aiko.screen.DisplayNodeTable
import com.suvo.aiko.screen.TreeFormatter
import com.suvo.aiko.runtime.EditEngine
import com.suvo.aiko.device.accessibility.ScreenActions
import com.suvo.aiko.device.accessibility.ScreenReader
import com.suvo.aiko.device.shizuku.ShizukuManager
import com.suvo.aiko.files.Workspace
import com.suvo.aiko.terminal.LocalShellBackend
import org.json.JSONArray
import java.io.File

object AikoDeviceTools {

    fun registerAll(
        registry: ToolRegistry,
        ctx: Context,
        shizuku: ShizukuManager,
        localShell: LocalShellBackend,
        workspace: Workspace
    ) {
        registry.register(screenReadTool(ctx))
        registry.register(screenTapTool(ctx))
        registry.register(screenSwipeTool(ctx))
        registry.register(screenTypeTool(ctx))
        registry.register(screenGlobalTool(ctx))
        registry.register(shizukuShellTool(shizuku))
        registry.register(localShellTool(localShell))
        registry.register(fileReadTool(workspace))
        registry.register(fileWriteTool(workspace))
        registry.register(fileListTool(workspace))
        registry.register(listAppsTool(ctx))
        registry.register(openAppTool(ctx))
        registry.register(semanticScreenTreeTool(ctx))
        registry.register(fileEditTool(workspace))
    }

    private fun screenReadTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_read")
            .description("Reads the active Android UI tree via AccessibilityService and returns interactive elements with IDs and bounds.")
            .schema(
                """{"type":"object","properties":{
                    "maxElements":{"type":"integer","description":"Maximum UI nodes to return (default 80)"},
                    "includeAll":{"type":"boolean","description":"Include non-interactive nodes"}
                }}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not enabled. Turn on Aiko in Android Accessibility settings.")
            val maxEl = inv.num("maxElements", 80L).coerceIn(10L, 250L).toInt()
            val includeAll = inv.bool("includeAll", false)
            val snap = ScreenReader.read(svc, ctx.resources.displayMetrics, maxEl, includeAll)
            return ToolResult.ok(snap.json.toString(), snap.json)
        }
    }

    private fun screenTapTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_tap")
            .description("Taps a UI element by elementId, text, or screen (x, y) coordinates.")
            .schema(
                """{"type":"object","properties":{
                    "elementId":{"type":"string","description":"Element ID from screen_read"},
                    "text":{"type":"string","description":"Visible text or contentDescription to tap"},
                    "x":{"type":"integer","description":"X coordinate in pixels"},
                    "y":{"type":"integer","description":"Y coordinate in pixels"},
                    "longPress":{"type":"boolean","description":"Perform long press instead of tap"}
                }}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not enabled.")
            val actions = ScreenActions(svc, ctx.resources.displayMetrics)
            val elementId = inv.str("elementId").trim()
            val text = inv.str("text").trim()
            val longPress = inv.bool("longPress", false)
            val outcome = if (elementId.isNotEmpty() || text.isNotEmpty()) {
                val node = actions.find(elementId, text)
                    ?: return ToolResult.fail("Element not found on screen.")
                actions.tap(node, longPress)
            } else {
                val x = inv.num("x", -1L).toInt()
                val y = inv.num("y", -1L).toInt()
                if (x < 0 || y < 0) return ToolResult.fail("Provide elementId, text, or valid (x, y).")
                actions.gestureTap(x, y, if (longPress) 700L else 80L)
            }
            return if (outcome.ok) ToolResult.ok(outcome.message) else ToolResult.fail(outcome.message)
        }
    }

    private fun screenSwipeTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_swipe")
            .description("Swipes between two screen coordinates (x1, y1) -> (x2, y2).")
            .schema(
                """{"type":"object","properties":{
                    "x1":{"type":"integer"},"y1":{"type":"integer"},
                    "x2":{"type":"integer"},"y2":{"type":"integer"},
                    "durationMs":{"type":"integer","description":"Swipe duration in ms (default 300)"}
                },"required":["x1","y1","x2","y2"]}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not enabled.")
            val actions = ScreenActions(svc, ctx.resources.displayMetrics)
            val out = actions.swipe(
                inv.num("x1", 0L).toInt(),
                inv.num("y1", 0L).toInt(),
                inv.num("x2", 0L).toInt(),
                inv.num("y2", 0L).toInt(),
                inv.num("durationMs", 300L).coerceIn(50L, 2000L)
            )
            return if (out.ok) ToolResult.ok(out.message) else ToolResult.fail(out.message)
        }
    }

    private fun screenTypeTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_type")
            .description("Types text into a target input node found by elementId or text.")
            .schema(
                """{"type":"object","properties":{
                    "elementId":{"type":"string"},
                    "targetText":{"type":"string"},
                    "text":{"type":"string","description":"Text to enter"},
                    "append":{"type":"boolean"}
                },"required":["text"]}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not enabled.")
            val actions = ScreenActions(svc, ctx.resources.displayMetrics)
            val node = actions.find(inv.str("elementId"), inv.str("targetText"))
                ?: return ToolResult.fail("Input element not found.")
            val out = actions.type(node, inv.str("text"), inv.bool("append", false))
            return if (out.ok) ToolResult.ok(out.message) else ToolResult.fail(out.message)
        }
    }

    private fun screenGlobalTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_global")
            .description("Triggers a global Android navigation action: back, home, recents, notifications, quick_settings.")
            .schema(
                """{"type":"object","properties":{
                    "action":{"type":"string","description":"back, home, recents, notifications, or quick_settings"}
                },"required":["action"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not enabled.")
            val actions = ScreenActions(svc, ctx.resources.displayMetrics)
            val out = actions.global(inv.str("action"))
            return if (out.ok) ToolResult.ok(out.message) else ToolResult.fail(out.message)
        }
    }

    private fun shizukuShellTool(shizuku: ShizukuManager): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("shizuku_shell")
            .description("Runs a privileged ADB/root shell command via Shizuku.")
            .schema(
                """{"type":"object","properties":{
                    "command":{"type":"string","description":"Shell command to execute"},
                    "timeoutMs":{"type":"integer","description":"Timeout in ms (default 20000)"}
                },"required":["command"]}"""
            )
            .risk(RiskLevel.HIGH)
            .timeoutMs(30_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val cmd = inv.str("command").trim()
            if (cmd.isEmpty()) return ToolResult.fail("command is required")
            val reason = shizuku.unavailableReason()
            if (reason != null) return ToolResult.fail(reason)
            val res = shizuku.run(cmd, null, inv.num("timeoutMs", 20_000L).coerceIn(1000L, 60_000L), inv.cancel)
            val json = res.toJson(8000)
            val summary = buildString {
                append("exit=").append(res.exitCode)
                if (res.stdout.isNotBlank()) append("\n").append(res.stdout.take(4000))
                if (res.stderr.isNotBlank()) append("\n[stderr]\n").append(res.stderr.take(2000))
            }
            return if (res.ok()) ToolResult.ok(summary, json) else ToolResult.fail(summary, json)
        }
    }

    private fun localShellTool(localShell: LocalShellBackend): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("local_shell")
            .description("Runs a sandboxed Android app shell command in Aiko's workspace directory.")
            .schema(
                """{"type":"object","properties":{
                    "command":{"type":"string","description":"Shell command to run"},
                    "timeoutMs":{"type":"integer","description":"Timeout in ms (default 15000)"}
                },"required":["command"]}"""
            )
            .risk(RiskLevel.MEDIUM)
            .timeoutMs(25_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val cmd = inv.str("command").trim()
            if (cmd.isEmpty()) return ToolResult.fail("command is required")
            val res = localShell.run(cmd, null, inv.num("timeoutMs", 15_000L).coerceIn(1000L, 60_000L), inv.cancel)
            val json = res.toJson(8000)
            val summary = buildString {
                append("exit=").append(res.exitCode)
                if (res.stdout.isNotBlank()) append("\n").append(res.stdout.take(4000))
                if (res.stderr.isNotBlank()) append("\n[stderr]\n").append(res.stderr.take(2000))
            }
            return if (res.ok()) ToolResult.ok(summary, json) else ToolResult.fail(summary, json)
        }
    }

    private fun fileReadTool(workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("file_read")
            .description("Reads a text file from Aiko's workspace with line numbers.")
            .schema(
                """{"type":"object","properties":{
                    "path":{"type":"string","description":"Relative path inside workspace"},
                    "maxChars":{"type":"integer","description":"Max characters (default 12000)"}
                },"required":["path"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val rel = inv.str("path").trim()
            if (rel.isEmpty()) return ToolResult.fail("path is required")
            val file = workspace.resolve(rel)
            if (!file.exists() || !file.isFile) return ToolResult.fail("File not found: $rel")
            val maxChars = inv.num("maxChars", 12_000L).coerceIn(200L, 40_000L).toInt()
            val raw = file.readText(Charsets.UTF_8)
            val clipped = if (raw.length > maxChars) raw.substring(0, maxChars) + "\n...[truncated]" else raw
            val numbered = clipped.lines().mapIndexed { idx, line -> "${idx + 1}: $line" }.joinToString("\n")
            return ToolResult.ok(numbered, J.obj("path", workspace.relative(file), "bytes", file.length()))
        }
    }

    private fun fileWriteTool(workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("file_write")
            .description("Writes or appends UTF-8 text to a file in Aiko's workspace.")
            .schema(
                """{"type":"object","properties":{
                    "path":{"type":"string","description":"Relative path inside workspace"},
                    "content":{"type":"string","description":"Text content to write"},
                    "append":{"type":"boolean"}
                },"required":["path","content"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val rel = inv.str("path").trim()
            if (rel.isEmpty()) return ToolResult.fail("path is required")
            val file = workspace.resolve(rel)
            file.parentFile?.mkdirs()
            val content = inv.str("content")
            if (inv.bool("append", false)) {
                file.appendText(content, Charsets.UTF_8)
            } else {
                file.writeText(content, Charsets.UTF_8)
            }
            return ToolResult.ok("Wrote ${file.length()} bytes to ${workspace.relative(file)}")
        }
    }

    private fun fileListTool(workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("file_list")
            .description("Lists files and directories inside Aiko's workspace.")
            .schema(
                """{"type":"object","properties":{
                    "path":{"type":"string","description":"Relative directory path (empty for root)"}
                }}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val rel = inv.str("path").trim()
            val dir = if (rel.isEmpty()) workspace.root() else workspace.resolve(rel)
            if (!dir.exists() || !dir.isDirectory) return ToolResult.fail("Directory not found: $rel")
            val entries = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: emptyList()
            val arr = JSONArray()
            val sb = StringBuilder()
            for (f in entries) {
                val type = if (f.isDirectory) "dir" else "file"
                arr.put(J.obj("name", f.name, "type", type, "bytes", if (f.isFile) f.length() else 0L))
                sb.append(if (f.isDirectory) "[D] " else "[F] ").append(f.name)
                if (f.isFile) sb.append(" (").append(f.length()).append(" B)")
                sb.append("\n")
            }
            return ToolResult.ok(sb.toString().trim().ifEmpty { "(empty directory)" }, J.obj("items", arr))
        }
    }

    private fun listAppsTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("list_apps")
            .description("Lists launchable Android apps installed on the device.")
            .schema(
                """{"type":"object","properties":{
                    "query":{"type":"string","description":"Optional filter by app name or package"}
                }}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val q = inv.str("query").trim().lowercase()
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, 0)
            val items = JSONArray()
            val sb = StringBuilder()
            var count = 0
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                val label = ri.loadLabel(pm).toString()
                if (q.isNotEmpty() && !label.lowercase().contains(q) && !pkg.lowercase().contains(q)) continue
                count++
                items.put(J.obj("label", label, "package", pkg))
                if (count <= 60) sb.append(label).append(" — ").append(pkg).append("\n")
            }
            return ToolResult.ok(sb.toString().trim().ifEmpty { "No matching apps found." }, J.obj("count", count, "apps", items))
        }
    }

    private fun openAppTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("open_app")
            .description("Launches an installed Android app by package name.")
            .schema(
                """{"type":"object","properties":{
                    "packageName":{"type":"string","description":"Android package name, e.g. com.android.settings"}
                },"required":["packageName"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val pkg = inv.str("packageName").trim()
            if (pkg.isEmpty()) return ToolResult.fail("packageName is required")
            val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
                ?: return ToolResult.fail("App not found or has no launcher activity: $pkg")
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launch)
            return ToolResult.ok("Opened $pkg")
        }
    }

    private val semanticNodeTable = DisplayNodeTable()

    private fun semanticScreenTreeTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("screen_tree_semantic")
            .description("Extracts a pruned, token-compact semantic YAML accessibility tree of the current screen with indexed clickable node references.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val svc = AgentAccessibilityService.get()
                ?: return ToolResult.fail("Accessibility service is not connected. Enable Aiko Accessibility in Settings.")
            val root = svc.root()
                ?: return ToolResult.fail("No active window root available right now.")
            val dm = ctx.resources.displayMetrics
            val version = semanticNodeTable.mintVersion()
            val pkg = svc.foregroundPackage().orEmpty().ifBlank { "unknown" }
            val extracted = DisplayNodeExtractor.extract(
                root = root,
                screenWidth = dm.widthPixels,
                screenHeight = dm.heightPixels,
                appPackage = pkg,
                version = version
            )
            semanticNodeTable.remember(version, extracted.nodes)
            val yaml = TreeFormatter.toYaml(
                root = extracted.root,
                screenWidth = dm.widthPixels,
                screenHeight = dm.heightPixels,
                appPackage = pkg,
                version = version,
                totalNodesCount = extracted.nodes.size,
                depthExceeded = extracted.depthExceeded
            )
            return ToolResult.ok(yaml, J.obj("version", version, "nodeCount", extracted.nodes.size, "package", pkg))
        }
    }

    private fun fileEditTool(workspace: Workspace): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("file_edit")
            .description("Applies a surgical text replacement to a workspace file using exact or fuzzy whitespace-normalized matching, returning a unified diff.")
            .schema(
                """{"type":"object","properties":{
                    "path":{"type":"string","description":"Relative path inside workspace"},
                    "oldText":{"type":"string","description":"Exact or near-exact block to replace"},
                    "newText":{"type":"string","description":"Replacement text"}
                },"required":["path","oldText","newText"]}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val rel = inv.str("path").trim()
            val oldText = inv.str("oldText")
            val newText = inv.str("newText")
            if (rel.isEmpty()) return ToolResult.fail("path is required")
            val file = workspace.resolve(rel)
            if (!file.exists() || !file.isFile) return ToolResult.fail("File not found: $rel")
            return try {
                val original = EditEngine.normalizeToLF(file.readText(Charsets.UTF_8))
                val applied = EditEngine.apply(original, listOf(EditEngine.Edit(oldText, newText)), rel)
                file.writeText(applied.newContent, Charsets.UTF_8)
                val diff = EditEngine.displayDiff(applied)
                ToolResult.ok("Edited $rel:
$diff", J.obj("path", rel, "replacements", applied.replacements.size))
            } catch (e: EditEngine.EditFailure) {
                ToolResult.fail("${e.code}: ${e.message}")
            } catch (t: Throwable) {
                ToolResult.fail("Edit failed: ${t.message}")
            }
        }
    }
}
