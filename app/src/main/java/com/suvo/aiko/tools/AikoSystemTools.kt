package com.suvo.aiko.tools

import android.content.Context
import android.net.Uri
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.dex.AikoClassHeaderScanner
import com.suvo.aiko.ssh.AikoSshAuth
import com.suvo.aiko.ssh.AikoSshOpenOptions
import com.suvo.aiko.ssh.AikoSshShellAdapterFactory
import com.suvo.aiko.system.AikoDocumentPathResolver
import com.suvo.aiko.system.AikoFileProbe
import com.suvo.aiko.system.AikoNotificationChannel
import com.suvo.aiko.system.AikoNotificationManager
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import java.io.File

object AikoSystemTools {

    fun registerAll(registry: ToolRegistry, ctx: Context) {
        val appCtx = ctx.applicationContext
        registry.register(sshExecTool())
        registry.register(resolveDocumentUriTool(appCtx))
        registry.register(probeFileAccessTool())
        registry.register(postNotificationTool(appCtx))
        registry.register(scanClassHeadersTool())
    }

    private fun sshExecTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("ssh_exec")
            .description("Runs a command on a remote host over SSH using password or private key auth.")
            .schema(
                """{"type":"object","properties":{
                    "host":{"type":"string","description":"Remote SSH hostname or IP"},
                    "port":{"type":"integer","description":"SSH port (default 22)"},
                    "username":{"type":"string","description":"SSH username"},
                    "password":{"type":"string","description":"SSH password"},
                    "private_key_path":{"type":"string","description":"Optional path to private key file"},
                    "command":{"type":"string","description":"Shell command to execute"}
                },"required":["host","username","command"]}"""
            )
            .risk(RiskLevel.HIGH)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val host = inv.str("host").trim()
            val user = inv.str("username").trim()
            val command = inv.str("command").trim()
            val port = inv.args.optInt("port", 22)
            val password = inv.str("password")
            val keyPath = inv.str("private_key_path").trim()
            if (host.isEmpty() || user.isEmpty() || command.isEmpty()) {
                return ToolResult.fail("host, username, and command are required")
            }
            val auth = if (keyPath.isNotEmpty()) {
                AikoSshAuth.PrivateKey(keyPath)
            } else {
                AikoSshAuth.Password(password)
            }
            val opts = AikoSshOpenOptions(host = host, port = port, username = user, auth = auth)
            return runCatching {
                val res = runBlocking { AikoSshShellAdapterFactory().execCommand(opts, command) }
                val summary = buildString {
                    append("exit=").append(res.exitCode)
                    if (res.stdout.isNotBlank()) append("\n").append(res.stdout.trim())
                    if (res.stderr.isNotBlank()) append("\n[stderr]\n").append(res.stderr.trim())
                }
                ToolResult.ok(summary, J.obj("exit_code", res.exitCode, "stdout", res.stdout, "stderr", res.stderr))
            }.getOrElse { err ->
                ToolResult.fail("SSH failed: ${err.message ?: err.javaClass.simpleName}")
            }
        }
    }

    private fun resolveDocumentUriTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("resolve_document_uri")
            .description("Resolves an Android content:// SAF or MediaStore document URI to a filesystem path and checks access.")
            .schema(
                """{"type":"object","properties":{
                    "uri":{"type":"string","description":"Android content:// URI"}
                },"required":["uri"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val raw = inv.str("uri").trim()
            if (raw.isEmpty()) return ToolResult.fail("uri is required")
            val resolved = AikoDocumentPathResolver.resolve(Uri.parse(raw), ctx.contentResolver)
                ?: return ToolResult.fail("Unable to resolve URI: $raw")
            val access = AikoFileProbe.probe(resolved)
            return ToolResult.ok(
                "$resolved (${access.name})",
                J.obj("path", resolved, "reachability", access.name)
            )
        }
    }

    private fun probeFileAccessTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("probe_file_access")
            .description("Checks whether a local path is Reachable, Missing, or PermissionDenied from the app process.")
            .schema(
                """{"type":"object","properties":{
                    "path":{"type":"string","description":"Absolute filesystem path"}
                },"required":["path"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val path = inv.str("path").trim()
            if (path.isEmpty()) return ToolResult.fail("path is required")
            val state = AikoFileProbe.probe(path)
            return ToolResult.ok("$path -> ${state.name}", J.obj("path", path, "reachability", state.name))
        }
    }

    private fun postNotificationTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("post_notification")
            .description("Posts a local Android notification via AikoNotificationManager.")
            .schema(
                """{"type":"object","properties":{
                    "title":{"type":"string","description":"Notification title"},
                    "body":{"type":"string","description":"Notification message body"},
                    "channel":{"type":"string","description":"alerts, agent_runs, reminders, or system"}
                },"required":["title","body"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val title = inv.str("title").trim()
            val body = inv.str("body").trim()
            if (title.isEmpty() || body.isEmpty()) return ToolResult.fail("title and body are required")
            val channel = when (inv.str("channel").trim().lowercase()) {
                "agent_runs" -> AikoNotificationChannel.AGENT_RUNS
                "reminders" -> AikoNotificationChannel.REMINDERS
                "system" -> AikoNotificationChannel.SYSTEM
                else -> AikoNotificationChannel.ALERTS
            }
            val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt().coerceAtLeast(1000)
            val posted = AikoNotificationManager.get(ctx).post(channel, id, title, body)
            return if (posted) {
                ToolResult.ok("Posted notification #$id on ${channel.id}", J.obj("id", id, "channel", channel.id))
            } else {
                ToolResult.fail("Notification permission not granted")
            }
        }
    }

    private fun scanClassHeadersTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("scan_class_headers")
            .description("Scans compiled JVM .class files in a directory and lists class headers and matching interface entries.")
            .schema(
                """{"type":"object","properties":{
                    "dir":{"type":"string","description":"Directory containing .class files"},
                    "target_interface":{"type":"string","description":"Optional internal interface name (slash-separated)"}
                },"required":["dir"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val dir = File(inv.str("dir").trim())
            if (!dir.isDirectory) return ToolResult.fail("Directory not found: ${dir.path}")
            val classFiles = dir.walkTopDown().filter { it.isFile && it.extension == "class" }.toList()
            if (classFiles.isEmpty()) return ToolResult.ok("No .class files found in ${dir.path}", J.obj("count", 0))
            val target = inv.str("target_interface").trim().ifEmpty { AikoClassHeaderScanner.DEFAULT_HOOK_INTERFACE }
            val entries = AikoClassHeaderScanner.findEntryClasses(classFiles, target)
            val headersArr = JSONArray()
            classFiles.take(50).forEach { file ->
                runCatching {
                    val h = AikoClassHeaderScanner.readHeader(file)
                    headersArr.put(
                        J.obj(
                            "name", h.internalName.replace('/', '.'),
                            "super", h.superName.orEmpty().replace('/', '.'),
                            "public", h.isPublic,
                            "abstract", h.isAbstract
                        )
                    )
                }
            }
            return ToolResult.ok(
                "Scanned ${classFiles.size} .class files; matching entries: ${entries.size}",
                J.obj("count", classFiles.size, "entries", JSONArray(entries), "headers", headersArr)
            )
        }
    }
}
