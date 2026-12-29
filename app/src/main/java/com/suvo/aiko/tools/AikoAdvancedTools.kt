package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.apkscan.Decompiler
import com.suvo.aiko.appalert.AppInfoReader
import com.suvo.aiko.connectors.Connector
import com.suvo.aiko.connectors.ConnectorRepo
import com.suvo.aiko.connectors.EmailClient
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import java.io.File

object AikoAdvancedTools {

    fun registerAll(
        registry: ToolRegistry,
        ctx: Context,
        connectors: ConnectorRepo,
        onLaunchOnVirtualDisplay: (String) -> String
    ) {
        registry.register(apkInspectTool(ctx))
        registry.register(apkDecompileTool(ctx))
        registry.register(emailListTool(connectors))
        registry.register(emailSendTool(connectors))
        registry.register(virtualDisplayLaunchTool(onLaunchOnVirtualDisplay))
    }

    private fun apkInspectTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("apk_inspect")
            .description("Inspects an installed Android app's APK path, SHA-256, SDK targets, permissions, and component counts.")
            .schema(
                """{"type":"object","properties":{
                    "packageName":{"type":"string","description":"Installed Android package name"}
                },"required":["packageName"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val pkg = inv.str("packageName").trim()
            if (pkg.isEmpty()) return ToolResult.fail("packageName is required")
            val info = AppInfoReader.read(ctx, pkg)
                ?: return ToolResult.fail("Package not found: $pkg")
            return ToolResult.ok(
                info.describe(),
                J.obj(
                    "package", info.pkg,
                    "label", info.label,
                    "version", info.version,
                    "sha256", info.sha256,
                    "apkPath", info.apkPath,
                    "apkBytes", info.apkBytes
                )
            )
        }
    }

    private fun apkDecompileTool(ctx: Context): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("apk_decompile")
            .description("Lists classes or decompiles a Java class from an installed app's APK using Jadx.")
            .schema(
                """{"type":"object","properties":{
                    "packageName":{"type":"string","description":"Installed Android package name"},
                    "className":{"type":"string","description":"Full class name to decompile (omit to list classes)"},
                    "filter":{"type":"string","description":"Substring filter when listing class names"}
                },"required":["packageName"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .timeoutMs(45_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val pkg = inv.str("packageName").trim()
            if (pkg.isEmpty()) return ToolResult.fail("packageName is required")
            val info = AppInfoReader.read(ctx, pkg)
                ?: return ToolResult.fail("Package not found: $pkg")
            val apk = File(info.apkPath)
            if (!apk.exists()) return ToolResult.fail("APK file not accessible: ${info.apkPath}")
            val workDir = File(ctx.cacheDir, "jadx_work").apply { mkdirs() }
            val dec = Decompiler.open(apk, workDir)
            val cls = inv.str("className").trim()
            if (cls.isEmpty()) {
                val filter = inv.str("filter").trim().lowercase()
                val names = dec.classNames().filter { filter.isEmpty() || it.lowercase().contains(filter) }
                val preview = names.take(80).joinToString("\n")
                return ToolResult.ok(
                    "Total matching classes: ${names.size}\n$preview",
                    J.obj("total", names.size, "package", pkg)
                )
            }
            if (!dec.has(cls)) return ToolResult.fail("Class not found in APK: $cls")
            val src = dec.source(cls)
            val clipped = if (src.length > 16_000) src.substring(0, 16_000) + "\n// ...[truncated]" else src
            return ToolResult.ok(clipped, J.obj("className", cls, "chars", src.length))
        }
    }

    private fun emailListTool(connectors: ConnectorRepo): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("email_list")
            .description("Lists recent emails from a configured IMAP email connector.")
            .schema(
                """{"type":"object","properties":{
                    "connector":{"type":"string","description":"Connector name or ID (defaults to first email connector)"},
                    "folder":{"type":"string","description":"Folder name (default INBOX)"},
                    "limit":{"type":"integer","description":"Max messages (default 10)"},
                    "unreadOnly":{"type":"boolean"}
                }}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .timeoutMs(25_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val target = inv.str("connector").trim()
            val conn = if (target.isNotEmpty()) {
                connectors.find(target)
            } else {
                connectors.list().firstOrNull { it.type == Connector.EMAIL }
            } ?: return ToolResult.fail("No email connector configured in Settings.")
            val folder = inv.str("folder", "INBOX").ifBlank { "INBOX" }
            val limit = inv.num("limit", 10L).coerceIn(1L, 30L).toInt()
            val unreadOnly = inv.bool("unreadOnly", false)
            val items = EmailClient(conn).list(folder, limit, unreadOnly)
            return ToolResult.ok(items.toString(2), J.obj("count", items.length(), "folder", folder))
        }
    }

    private fun emailSendTool(connectors: ConnectorRepo): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("email_send")
            .description("Sends an email via a configured SMTP email connector.")
            .schema(
                """{"type":"object","properties":{
                    "connector":{"type":"string"},
                    "to":{"type":"string"},
                    "subject":{"type":"string"},
                    "body":{"type":"string"}
                },"required":["to","subject","body"]}"""
            )
            .risk(RiskLevel.HIGH)
            .timeoutMs(30_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val target = inv.str("connector").trim()
            val conn = if (target.isNotEmpty()) {
                connectors.find(target)
            } else {
                connectors.list().firstOrNull { it.type == Connector.EMAIL }
            } ?: return ToolResult.fail("No email connector configured in Settings.")
            val res = EmailClient(conn).send(
                inv.str("to"), "", "", inv.str("subject"), inv.str("body"), false, null, null, -1L
            )
            return ToolResult.ok(res)
        }
    }

    private fun virtualDisplayLaunchTool(onLaunch: (String) -> String): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("virtual_display_launch")
            .description("Launches an Android app by package name inside Aiko's Shizuku Virtual Display.")
            .schema(
                """{"type":"object","properties":{
                    "packageName":{"type":"string","description":"Android package name to launch on the virtual display"}
                },"required":["packageName"]}"""
            )
            .risk(RiskLevel.MEDIUM)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val pkg = inv.str("packageName").trim()
            if (pkg.isEmpty()) return ToolResult.fail("packageName is required")
            val msg = onLaunch(pkg)
            return if (msg.startsWith("OK:")) ToolResult.ok(msg) else ToolResult.fail(msg)
        }
    }
}
