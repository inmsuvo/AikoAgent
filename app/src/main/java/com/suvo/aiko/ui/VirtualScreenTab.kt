package com.suvo.aiko.ui

import android.content.Intent
import android.provider.Settings
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun VirtualScreenTab(
    state: AikoUiState,
    onRequestShizuku: () -> Unit,
    onAttachSurface: (android.view.Surface, Int, Int, Int) -> Unit,
    onReleaseDisplay: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleTakeover: () -> Unit,
    onDispatchTouch: (android.view.MotionEvent) -> Unit
) {
    val context = LocalContext.current
    var pkgInput by remember { mutableStateOf("com.android.chrome") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AikoDesign.BgCanvas)
            .padding(AikoDesign.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(AikoDesign.SpaceSm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Virtual Display", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill("Shizuku", state.shizukuReady)
                StatusPill("A11y", state.a11yReady)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!state.shizukuReady) {
                Button(onClick = onRequestShizuku) {
                    Text("Grant Shizuku", color = AikoDesign.BgCanvas)
                }
            }
            if (!state.a11yReady) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) {
                    Text("Enable A11y")
                }
            }
            OutlinedButton(
                onClick = onToggleTakeover,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (state.userTakeover) AikoDesign.AccentWarn else AikoDesign.TextPrimary
                )
            ) {
                Text(if (state.userTakeover) "Hand Back to Aiko" else "Take Over")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = pkgInput,
                onValueChange = { pkgInput = it },
                modifier = Modifier.weight(1f),
                label = { Text("Package name") },
                singleLine = true
            )
            Button(onClick = { onLaunchApp(pkgInput.trim()) }) {
                Text("Launch", color = AikoDesign.BgCanvas)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(AikoDesign.RadiusMd))
                .background(AikoDesign.BgSurface)
                .border(
                    1.dp,
                    if (state.userTakeover) AikoDesign.AccentWarn else AikoDesign.BorderSubtle,
                    RoundedCornerShape(AikoDesign.RadiusMd)
                )
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        setOnTouchListener { _, event ->
                            onDispatchTouch(event)
                            true
                        }
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                val w = if (width > 0) width else 720
                                val h = if (height > 0) height else 1280
                                val dpi = ctx.resources.displayMetrics.densityDpi
                                onAttachSurface(holder.surface, w, h, dpi)
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) {}

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                onReleaseDisplay()
                            }
                        })
                    }
                }
            )
        }

        if (state.lastStatusBanner.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(state.lastStatusBanner, style = MaterialTheme.typography.labelSmall, color = AikoDesign.AccentPrimary)
        }
    }
}
