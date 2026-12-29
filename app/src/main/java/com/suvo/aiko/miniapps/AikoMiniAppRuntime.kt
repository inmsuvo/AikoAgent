package com.suvo.aiko.miniapps

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.suvo.aiko.telemetry.DeviceProfileReader
import com.suvo.aiko.terminal.AikoPtySession
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * JavaScript bridge exposed as `window.Aiko` inside Mini App WebViews.
 */
class AikoMiniAppJsBridge(private val context: Context) {
    private val kv by lazy { MiniAppKv(File(context.filesDir, "miniapp_kv.db")) }

    @JavascriptInterface
    fun kvGet(key: String): String {
        val snap = kv.snapshot()
        return snap.optString(key, "")
    }

    @JavascriptInterface
    fun kvSet(key: String, value: String): Boolean {
        return try {
            val ops = JSONArray().put(JSONObject().put("op", "set").put("k", key).put("v", value))
            kv.apply(ops)
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JavascriptInterface
    fun kvListJson(): String = kv.snapshot().toString()

    @JavascriptInterface
    fun deviceProfile(): String = runCatching { DeviceProfileReader.read(context).toString() }.getOrElse { "{}" }

    @JavascriptInterface
    fun sendPty(command: String): Boolean {
        if (!AikoPtySession.state.value.running) {
            AikoPtySession.start(context)
        }
        if (!AikoPtySession.state.value.running) return false
        AikoPtySession.writeLine(command)
        return true
    }
}

private const val DEFAULT_MINI_APP_HTML = """<!doctype html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<style>
  body { margin:0; padding:12px; font-family:sans-serif; background:#10141b; color:#e6edf3; }
  button { background:#3b82f6; color:#fff; border:0; padding:8px 12px; border-radius:8px; margin-right:6px; }
  pre { background:#0b0e14; padding:8px; border-radius:8px; font-size:11px; overflow:auto; }
</style>
</head>
<body>
  <h4 style="margin:0 0 8px 0;">Aiko Mini App Runtime</h4>
  <button onclick="saveNote()">Save KV</button>
  <button onclick="loadKv()">Read KV</button>
  <pre id="out">Tap a button to test window.Aiko bridge...</pre>
  <script>
    function saveNote() {
      var ok = window.Aiko.kvSet('miniapp_ping', new Date().toISOString());
      document.getElementById('out').textContent = 'kvSet ok=' + ok;
    }
    function loadKv() {
      document.getElementById('out').textContent = window.Aiko.kvListJson();
    }
  </script>
</body>
</html>"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AikoMiniAppRuntimeCard() {
    val ctx = LocalContext.current
    var htmlSource by rememberSaveable { mutableStateOf(DEFAULT_MINI_APP_HTML) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    val bridge = remember(ctx) { AikoMiniAppJsBridge(ctx.applicationContext) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Mini Apps WebView Runtime (F15)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Sandboxed HTML/JS runtime with window.Aiko bridge (SQLite KV, Device Profile, Native PTY).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { reloadNonce++ }) { Text("Run / Reload") }
                OutlinedButton(onClick = { showEditor = !showEditor }) {
                    Text(if (showEditor) "Hide HTML" else "Edit HTML")
                }
            }

            if (showEditor) {
                OutlinedTextField(
                    value = htmlSource,
                    onValueChange = { htmlSource = it },
                    label = { Text("Mini App HTML/JS") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                factory = { viewCtx ->
                    WebView(viewCtx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        addJavascriptInterface(bridge, "Aiko")
                        loadDataWithBaseURL("https://aiko.local/", htmlSource, "text/html", "UTF-8", null)
                    }
                },
                update = { webView ->
                    if (reloadNonce >= 0) {
                        webView.loadDataWithBaseURL("https://aiko.local/", htmlSource, "text/html", "UTF-8", null)
                    }
                }
            )
        }
    }
}
