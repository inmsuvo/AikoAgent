package com.suvo.aiko.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suvo.aiko.R

class AikoCrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val report = runCatching { AikoCrashHandler.reportFile(this).readText() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { AikoCrashScrubber.scrub(this, it) }
            ?: getString(R.string.crash_no_report)

        val errorLine = report.substringAfter("\n\n", report)
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        setContent {
            val scheme = if (isSystemInDarkTheme()) {
                darkColorScheme(
                    surface = Color(0xFF0B1020),
                    surfaceContainer = Color(0xFF151C32),
                    primary = Color(0xFF38BDF8),
                    onPrimary = Color(0xFF00263A)
                )
            } else {
                lightColorScheme(
                    surface = Color(0xFFF6F8FC),
                    surfaceContainer = Color.White,
                    primary = Color(0xFF0284C7),
                    onPrimary = Color.White
                )
            }

            MaterialTheme(colorScheme = scheme) {
                Scaffold(containerColor = scheme.surface) { pad ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(pad)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = getString(R.string.crash_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (errorLine.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = errorLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { restartApp() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Restart") }
                            OutlinedButton(
                                onClick = { copyReport(report) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Copy") }
                            OutlinedButton(
                                onClick = { shareReport(report) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Share") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = report,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun copyReport(text: String) {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Aiko crash report", text))
        Toast.makeText(this, getString(R.string.crash_copied), Toast.LENGTH_SHORT).show()
    }

    private fun shareReport(text: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Aiko crash report")
            .putExtra(Intent.EXTRA_TEXT, text)
        runCatching {
            startActivity(Intent.createChooser(intent, getString(R.string.crash_share_title)))
        }.onFailure {
            Toast.makeText(this, getString(R.string.crash_share_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun restartApp() {
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        finishAndRemoveTask()
    }
}
