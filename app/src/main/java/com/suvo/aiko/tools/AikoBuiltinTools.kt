package com.suvo.aiko.tools

import com.suvo.aiko.core.memory.MemoryCategory
import com.suvo.aiko.core.memory.MemoryEntry
import com.suvo.aiko.core.memory.MemoryRanker
import com.suvo.aiko.core.memory.MemoryStore
import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.core.util.HtmlText
import com.suvo.aiko.data.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object AikoBuiltinTools {

    fun registerAll(registry: ToolRegistry, memory: MemoryStore, settings: Settings) {
        registry.register(deviceTimeTool())
        registry.register(httpGetTool(settings))
        registry.register(webSearchTool(settings))
        registry.register(memorySaveTool(memory))
        registry.register(memorySearchTool(memory))
        registry.register(memoryDeleteTool(memory))
    }

    private fun deviceTimeTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("device_time")
            .description("Returns the current local date, time, timezone, and epoch milliseconds on the phone.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val now = Date()
            val tz = TimeZone.getDefault()
            val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(now)
            val readable = SimpleDateFormat("EEEE, MMM d, yyyy HH:mm:ss", Locale.US).format(now)
            val data = J.obj(
                "iso", iso,
                "readable", readable,
                "timezone", tz.id,
                "epochMs", now.time
            )
            return ToolResult.ok("$readable (${tz.id})", data)
        }
    }

    private fun httpGetTool(settings: Settings): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("http_get")
            .description("Fetches a web page or JSON endpoint over HTTP/HTTPS and returns extracted text.")
            .schema(
                """{"type":"object","properties":{
                    "url":{"type":"string","description":"HTTP or HTTPS URL to fetch"},
                    "maxChars":{"type":"integer","description":"Maximum text characters to return (default 8000)"}
                },"required":["url"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .timeoutMs(25_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val url = inv.str("url").trim()
            if (url.isEmpty()) return ToolResult.fail("url is required")
            val maxChars = inv.num("maxChars", 8000L).coerceIn(500L, 24_000L).toInt()
            val allowLan = settings.bool(Settings.ALLOW_LAN_WEB, false)
            val res = Http.get(url, null, 1_500_000, 20_000, allowLan, inv.cancel)
            val raw = res.text()
            val isHtml = res.contentType.contains("html", ignoreCase = true) || raw.trimStart().startsWith("<")
            val body = if (isHtml) {
                val page = HtmlText.extract(raw, res.finalUrl.ifEmpty { url }, maxChars)
                buildString {
                    if (page.title.isNotEmpty()) append("Title: ").append(page.title).append("\n\n")
                    append(page.text)
                }
            } else {
                if (raw.length > maxChars) raw.substring(0, maxChars) + "\n...[truncated]" else raw
            }
            val data = J.obj("status", res.code, "url", res.finalUrl, "contentType", res.contentType)
            return if (res.code in 200..299) {
                ToolResult.ok(body.ifEmpty { "(empty response)" }, data)
            } else {
                ToolResult.fail("HTTP ${res.code}: ${body.take(400)}", data)
            }
        }
    }

    private fun webSearchTool(settings: Settings): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("web_search")
            .description("Searches the web via DuckDuckGo HTML and returns top links and snippets.")
            .schema(
                """{"type":"object","properties":{
                    "query":{"type":"string","description":"Search query"},
                    "limit":{"type":"integer","description":"Number of results (default 6, max 10)"}
                },"required":["query"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .timeoutMs(25_000L)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val query = inv.str("query").trim()
            if (query.isEmpty()) return ToolResult.fail("query is required")
            val limit = inv.num("limit", 6L).coerceIn(1L, 10L).toInt()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://html.duckduckgo.com/html/?q=$encoded"
            val allowLan = settings.bool(Settings.ALLOW_LAN_WEB, false)
            val res = Http.get(url, null, 800_000, 20_000, allowLan, inv.cancel)
            if (res.code !in 200..299) return ToolResult.fail("Search failed: HTTP ${res.code}")

            val page = HtmlText.extract(res.text(), url, 8000)
            val items = JSONArray()
            val sb = StringBuilder()
            var added = 0
            for (link in page.links) {
                if (added >= limit) break
                val title = link.getOrNull(0)?.trim().orEmpty()
                val href = link.getOrNull(1)?.trim().orEmpty()
                if (title.length < 3 || href.isEmpty() || href.contains("duckduckgo.com")) continue
                added++
                items.put(J.obj("title", title, "url", href))
                sb.append(added).append(". ").append(title).append("\n   ").append(href).append("\n")
            }
            val text = if (added > 0) sb.toString().trim() else page.text.take(4000)
            return ToolResult.ok(text, J.obj("query", query, "results", items))
        }
    }

    private fun memorySaveTool(memory: MemoryStore): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("memory_save")
            .description("Saves an enduring fact, user preference, or project note into Aiko's SQLite memory.")
            .schema(
                """{"type":"object","properties":{
                    "content":{"type":"string","description":"Fact or preference to remember"},
                    "category":{"type":"string","description":"FACT, PREFERENCE, PROFILE, PROJECT, or LESSON"},
                    "importance":{"type":"integer","description":"1 to 5 (default 3)"}
                },"required":["content"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val content = inv.str("content").trim()
            if (content.isEmpty()) return ToolResult.fail("content is required")
            val entry = MemoryEntry().apply {
                this.content = content
                this.category = MemoryCategory.parse(inv.str("category", "FACT"), MemoryCategory.FACT)
                this.importance = inv.num("importance", 3L).coerceIn(1L, 5L).toInt()
                this.source = "agent"
            }
            val saved = memory.add(entry)
            return ToolResult.ok("Saved memory #${saved.id}", J.obj("id", saved.id, "category", saved.category.name))
        }
    }

    private fun memorySearchTool(memory: MemoryStore): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("memory_search")
            .description("Searches Aiko's saved SQLite memories by keyword.")
            .schema(
                """{"type":"object","properties":{
                    "query":{"type":"string","description":"Keywords to search"},
                    "limit":{"type":"integer","description":"Max results (default 6)"}
                },"required":["query"]}"""
            )
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val query = inv.str("query").trim()
            val limit = inv.num("limit", 6L).coerceIn(1L, 20L).toInt()
            val candidates = memory.searchCandidates(query, null, 40)
            val ranked = MemoryRanker().rank(query, candidates, limit, System.currentTimeMillis())
            if (ranked.isEmpty()) return ToolResult.ok("No matching memories found.", J.obj("count", 0))
            val arr = JSONArray()
            val sb = StringBuilder()
            for (s in ranked) {
                arr.put(s.entry.toJson())
                sb.append("#").append(s.entry.id).append(" [").append(s.entry.category.name).append("] ")
                    .append(s.entry.content).append("\n")
            }
            return ToolResult.ok(sb.toString().trim(), J.obj("count", ranked.size, "items", arr))
        }
    }

    private fun memoryDeleteTool(memory: MemoryStore): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("memory_delete")
            .description("Deletes a saved memory by its numeric ID.")
            .schema(
                """{"type":"object","properties":{
                    "id":{"type":"integer","description":"Memory ID to delete"}
                },"required":["id"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val id = inv.num("id", -1L)
            if (id <= 0L) return ToolResult.fail("valid id is required")
            val deleted = memory.delete(id)
            return if (deleted) ToolResult.ok("Deleted memory #$id") else ToolResult.fail("Memory #$id not found")
        }
    }
}
