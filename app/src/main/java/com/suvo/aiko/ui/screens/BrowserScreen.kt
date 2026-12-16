package com.suvo.aiko.ui.screens

import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.suvo.aiko.ui.theme.*
import java.net.URLEncoder

private data class BrowserTab(val id: Int, val title: String, val url: String)

@Composable
fun BrowserScreen(
    onBack: () -> Unit,
    onAskAikoPage: (String) -> Unit,
) {
    val c = LocalAikoPalette.current
    var tabs by remember { mutableStateOf(listOf(BrowserTab(1, "DuckDuckGo", "https://duckduckgo.com"))) }
    var activeTabId by remember { mutableIntStateOf(1) }
    var nextId by remember { mutableIntStateOf(2) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var urlInput by remember(activeTabId) { mutableStateOf(activeTab.url) }
    var showConsole by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var consoleLogs by remember { mutableStateOf(listOf<String>()) }
    var jsInput by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(trimmed, "UTF-8")
        }
        urlInput = target
        tabs = tabs.map { if (it.id == activeTab.id) it.copy(url = target) else it }
        webViewRef?.loadUrl(target)
    }

    Column(modifier = Modifier.fillMaxSize().aikoCanvas(c).imePadding().navigationBarsPadding()) {
        AikoTopBar(
            left = { AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) },
            center = { Text("Aiko Browser", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.textPrimary) },
            right = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AikoCircleIconBtn(
                        icon = Icons.Rounded.BugReport,
                        contentDescription = "JS DevTools",
                        tint = if (showConsole) c.accent else c.textPrimary,
                        onClick = { showConsole = !showConsole },
                    )
                    AikoCircleIconBtn(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Ask Aiko about page",
                        tint = c.accent,
                        onClick = {
                            val wv = webViewRef
                            if (wv != null) {
                                wv.evaluateJavascript("(document.body && document.body.innerText ? document.body.innerText.slice(0, 2200) : '')") { raw ->
                                    val clean = raw?.trim('"')?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: ""
                                    onAskAikoPage("Summarize and analyze this webpage (${wv.url}):\n\n$clean")
                                }
                            } else {
                                onAskAikoPage("Analyze ${activeTab.url}")
                            }
                        },
                    )
                }
            },
        )
        AikoDivider()

        // Tabs strip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs, key = { it.id }) { t ->
                    val sel = t.id == activeTab.id
                    AikoPill(
                        bg = if (sel) c.primaryCta else c.surfacePill,
                        onClick = {
                            activeTabId = t.id
                            webViewRef?.loadUrl(t.url)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                t.title.take(16),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) c.onPrimaryCta else c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (tabs.size > 1) {
                                Text(
                                    "✕",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) c.onPrimaryCta else c.textSecondary,
                                    modifier = Modifier.clickable {
                                        val remaining = tabs.filterNot { it.id == t.id }
                                        tabs = remaining
                                        if (activeTabId == t.id) {
                                            activeTabId = remaining.first().id
                                            webViewRef?.loadUrl(remaining.first().url)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            AikoPill(bg = c.accentContainer, onClick = {
                val nt = BrowserTab(nextId++, "New Tab", "https://duckduckgo.com")
                tabs = tabs + nt
                activeTabId = nt.id
                webViewRef?.loadUrl(nt.url)
            }) {
                Text("+ Tab", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }

        // URL & Nav bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Page Back", size = 34.dp, onClick = { webViewRef?.goBack() })
            AikoCircleIconBtn(Icons.AutoMirrored.Rounded.ArrowForward, "Page Forward", size = 34.dp, onClick = { webViewRef?.goForward() })
            Box(modifier = Modifier.weight(1f)) {
                AikoTextField(value = urlInput, onValueChange = { urlInput = it }, placeholder = "Search or enter URL…")
            }
            AikoPill(bg = c.primaryCta, onClick = { navigateTo(urlInput) }) {
                Text("Go", style = MaterialTheme.typography.labelSmall, color = c.onPrimaryCta, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            AikoCircleIconBtn(Icons.Rounded.Refresh, "Reload", size = 34.dp, onClick = { webViewRef?.reload() })
            AikoCircleIconBtn(
                icon = Icons.Rounded.Computer,
                contentDescription = "Desktop Mode",
                tint = if (desktopMode) c.accent else c.textSecondary,
                size = 34.dp,
                onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.let { wv ->
                        wv.settings.userAgentString = if (desktopMode) {
                            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                        } else null
                        wv.reload()
                    }
                },
            )
        }

        // WebView
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                val u = url ?: return
                                urlInput = u
                                val title = view?.title?.ifBlank { u } ?: u
                                tabs = tabs.map { if (it.id == activeTabId) it.copy(title = title, url = u) else it }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                                if (cm != null) {
                                    val entry = "[${cm.messageLevel()}] ${cm.message()}"
                                    consoleLogs = (consoleLogs + entry).takeLast(80)
                                }
                                return true
                            }
                        }
                        loadUrl(activeTab.url)
                        webViewRef = this
                    }
                },
            )
        }

        // Collapsible JS DevTools Console
        if (showConsole) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Color(0xFF0A0D14))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("JS DevTools Console (${consoleLogs.size})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF60A5FA), fontWeight = FontWeight.SemiBold)
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8), modifier = Modifier.clickable { consoleLogs = emptyList() })
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    items(consoleLogs) { log ->
                        Text(
                            log,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
                            color = if (log.startsWith("[ERROR]")) Color(0xFFF87171) else Color(0xFFCBD5E1),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        AikoTextField(value = jsInput, onValueChange = { jsInput = it }, placeholder = "Eval JS (e.g. document.title)…")
                    }
                    AikoPill(bg = c.accentContainer, onClick = {
                        val code = jsInput.trim()
                        if (code.isNotEmpty()) {
                            jsInput = ""
                            webViewRef?.evaluateJavascript(code) { res ->
                                consoleLogs = (consoleLogs + "> $code" + "← $res").takeLast(80)
                            }
                        }
                    }) {
                        Text("Eval", style = MaterialTheme.typography.labelSmall, color = c.accent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}
