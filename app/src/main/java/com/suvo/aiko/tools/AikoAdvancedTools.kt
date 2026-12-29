package com.suvo.aiko.tools

import android.content.Context
import com.suvo.aiko.apkscan.Decompiler
import com.suvo.aiko.appalert.AppInfoReader
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import java.io.File

object AikoAdvancedTools {

    fun registerAll(registry: ToolRegistry, ctx: Context) {
        registry.register(apkInspectTool(ctx))
        registry.register(apkDecompileTool(ctx))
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
}
