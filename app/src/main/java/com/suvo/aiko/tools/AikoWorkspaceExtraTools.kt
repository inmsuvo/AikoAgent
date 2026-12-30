package com.suvo.aiko.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.files.CacheJanitor
import com.suvo.aiko.miniapps.MiniAppKv
import com.suvo.aiko.telemetry.DeviceProfileReader
import com.suvo.aiko.teams.Team
import com.suvo.aiko.teams.TeamFiles
import com.suvo.aiko.device.RootShell
import com.suvo.aiko.terminal.AikoPtySession
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object AikoWorkspaceExtraTools {

    fun registerAll(registry: ToolRegistry, ctx: Context, kv: MiniAppKv, teamFiles: TeamFiles) {
        registry.register(kvSetTool(kv))
        registry.register(kvGetTool(kv))
        registry.register(kvListTool(kv))
        registry.register(teamListTool(teamFiles))
        registry.register(teamCreateTool(teamFiles))
        registry.register(openUriTool(ctx))
        registry.register(deviceProfileTool(ctx))
        registry.register(cacheCleanTool(ctx))
        registry.register(ptySendTool(ctx))
        registry.register(ptyReadTool())
        registry.register(rootShellTool())
    }

    private fun kvSetTool(kv: MiniAppKv): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("kv_set")
            .description("Stores a persistent key-value pair in Aiko's SQLite KV store.")
            .schema(
                """{"type":"object","properties":{
                    "key":{"type":"string","description":"Key name"},
                    "value":{"type":"string","description":"String value to store"}
                },"required":["key","value"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val k = inv.str("key").trim()
            val v = inv.str("value")
            if (k.isEmpty()) return ToolResult.fail("key is required")
            val ops = JSONArray().put(JSONObject().put("op", "set").put("k", k).put("v", v))
            kv.apply(ops)
            return ToolResult.ok("Saved KV '$k'", J.obj("key", k, "value", v))
        }
    }

    private fun kvGetTool(kv: MiniAppKv): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("kv_get")
            .description("Reads a value by key from Aiko's SQLite KV store.")
            .schema(
                """{"type":"object","properties":{
                    "key":{"type":"string","description":"Key name to read"}
                },"required":["key"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val k = inv.str("key").trim()
            if (k.isEmpty()) return ToolResult.fail("key is required")
            val snap = kv.snapshot()
            if (!snap.has(k)) return ToolResult.ok("Key '$k' not found.", J.obj("found", false))
            val v = snap.optString(k, "")
            return ToolResult.ok(v, J.obj("found", true, "key", k, "value", v))
        }
    }

    private fun kvListTool(kv: MiniAppKv): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("kv_list")
            .description("Lists all keys and values stored in Aiko's SQLite KV store.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val snap = kv.snapshot()
            val keys = snap.keys()
            val sb = StringBuilder()
            var count = 0
            while (keys.hasNext()) {
                val k = keys.next()
                sb.append(k).append(" = ").append(snap.optString(k, "")).append("\n")
                count++
            }
            return ToolResult.ok(sb.toString().trim().ifEmpty { "KV store is empty." }, J.obj("count", count, "data", snap))
        }
    }

    private fun teamListTool(teamFiles: TeamFiles): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("team_list")
            .description("Lists all saved multi-agent teams in Aiko.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val teams = teamFiles.listTeams()
            if (teams.isEmpty()) return ToolResult.ok("No agent teams created yet.", J.obj("count", 0))
            val sb = StringBuilder()
            val arr = JSONArray()
            for (t in teams) {
                sb.append("- ").append(t.name).append(" (id=").append(t.id).append(")")
                if (t.purpose.isNotBlank()) sb.append(": ").append(t.purpose)
                sb.append("\n")
                arr.put(J.obj("id", t.id, "name", t.name, "purpose", t.purpose, "members", t.members.size))
            }
            return ToolResult.ok(sb.toString().trim(), J.obj("count", teams.size, "teams", arr))
        }
    }

    private fun teamCreateTool(teamFiles: TeamFiles): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("team_create")
            .description("Creates and saves a new multi-agent team.")
            .schema(
                """{"type":"object","properties":{
                    "name":{"type":"string","description":"Team display name"},
                    "purpose":{"type":"string","description":"What this team works on"}
                },"required":["name"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val name = inv.str("name").trim()
            val purpose = inv.str("purpose").trim()
            if (name.isEmpty()) return ToolResult.fail("name is required")
            val id = "team_" + UUID.randomUUID().toString().take(8)
            val team = Team(id = id, name = name, purpose = purpose)
            teamFiles.writeTeam(team)
            return ToolResult.ok("Created team '$name' ($id)", J.obj("id", id, "name", name, "purpose", purpose))
        }
    }

    private fun openUriTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("open_uri")
            .description("Opens a safe http/https/mailto/tel URI via Android system intent.")
            .schema(
                """{"type":"object","properties":{
                    "uri":{"type":"string","description":"URI to open, e.g. https://example.com"}
                },"required":["uri"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val raw = inv.str("uri").trim()
            if (raw.isEmpty()) return ToolResult.fail("uri is required")
            val parsed = Uri.parse(raw)
            val scheme = parsed.scheme?.lowercase().orEmpty()
            if (scheme !in setOf("http", "https", "mailto", "tel", "geo")) {
                return ToolResult.fail("Blocked unsupported URI scheme: $scheme")
            }
            return try {
                val intent = Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                ToolResult.ok("Opened URI: $raw")
            } catch (t: Throwable) {
                ToolResult.fail("Failed to open URI: ${t.message}")
            }
        }
    }

    private fun deviceProfileTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("device_profile")
            .description("Reads the Android device hardware, OS, ABI, locale, and display profile.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            return try {
                val profile = DeviceProfileReader.read(ctx)
                ToolResult.ok(profile.toString())
            } catch (t: Throwable) {
                ToolResult.fail("Failed to read device profile: ${t.message}")
            }
        }
    }

    private fun cacheCleanTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("cache_clean")
            .description("Sweeps stale temporary files from Aiko's cache directories.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            return try {
                CacheJanitor.trimAll(ctx, force = true)
                ToolResult.ok("Cache sweep completed.")
            } catch (t: Throwable) {
                ToolResult.fail("Cache sweep failed: ${t.message}")
            }
        }
    }

    private fun ptySendTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("pty_send")
            .description("Sends a command line to Aiko's persistent native JNI PTY terminal (starts the PTY if not running).")
            .schema(
                """{"type":"object","properties":{
                    "command":{"type":"string","description":"Shell command line to send to the interactive PTY"}
                },"required":["command"]}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val cmd = inv.str("command")
            if (cmd.isBlank()) return ToolResult.fail("command is required")
            if (!AikoPtySession.state.value.running) {
                AikoPtySession.start(ctx)
            }
            if (!AikoPtySession.state.value.running) {
                return ToolResult.fail(AikoPtySession.state.value.error ?: "PTY failed to start")
            }
            AikoPtySession.writeLine(cmd)
            return ToolResult.ok("Sent to native PTY (pid=${AikoPtySession.state.value.pid}): $cmd")
        }
    }

    private fun ptyReadTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("pty_read")
            .description("Reads the latest output buffer from Aiko's persistent native JNI PTY terminal.")
            .schema(
                """{"type":"object","properties":{
                    "max_chars":{"type":"integer","description":"Maximum trailing characters to return (default 4000)"}
                }}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val st = AikoPtySession.state.value
            val max = inv.num("max_chars", 4000L).toInt().coerceIn(200, 16000)
            val tail = if (st.output.length > max) st.output.takeLast(max) else st.output
            return ToolResult.ok(
                tail.ifBlank { "(PTY buffer empty; running=${st.running}, pid=${st.pid})" },
                J.obj("running", st.running, "pid", st.pid, "cwd", st.cwd)
            )
        }
    }

    private fun rootShellTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("root_shell")
            .description("Runs a command as root via su (Magisk / KernelSU / APatch) on rooted devices.")
            .schema(
                """{"type":"object","properties":{
                    "command":{"type":"string","description":"Shell command to run as root"},
                    "timeout_sec":{"type":"integer","description":"Timeout in seconds (default 30)"}
                },"required":["command"]}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val cmd = inv.str("command").trim()
            if (cmd.isEmpty()) return ToolResult.fail("command is required")
            val timeout = inv.num("timeout_sec", 30L).coerceIn(1L, 120L)
            return try {
                val res = RootShell.execBlocking(cmd, timeout)
                val summary = "exit=${res.exitCode}\n${res.output}".trim()
                if (res.timedOut) ToolResult.fail(summary)
                else ToolResult.ok(summary.take(8000), J.obj("exitCode", res.exitCode))
            } catch (t: Throwable) {
                ToolResult.fail("Root shell unavailable: ${t.message}")
            }
        }
    }
}
