package com.suvo.aiko.app.telemetry

import com.suvo.aiko.app.ui.nav.McpServerDetailPage
import com.suvo.aiko.app.ui.nav.SettingsDetailPage
import com.suvo.aiko.app.ui.nav.ViewerPage
import com.suvo.aiko.app.ui.nav.VirtualDisplayPage
import com.suvo.aiko.app.ui.nav.AikoSettingsGroup
import com.suvo.aiko.app.ui.viewer.ViewerContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TelemetryEnvSnapshotTest {
    @Test
    fun `classifies official, local, relay, and unknown endpoints`() {
        assertEquals("official", TelemetryEnvSnapshot.classifyEndpointKind("https://api.deepseek.com/v1"))
        assertEquals("official", TelemetryEnvSnapshot.classifyEndpointKind("https://cn.deepseek.com/v1"))
        assertEquals("local", TelemetryEnvSnapshot.classifyEndpointKind("http://127.0.0.1:11434/v1"))
        assertEquals("local", TelemetryEnvSnapshot.classifyEndpointKind("http://[::1]:11434/v1"))
        assertEquals("local", TelemetryEnvSnapshot.classifyEndpointKind("http://[fd00::1]:11434/v1"))
        assertEquals("local", TelemetryEnvSnapshot.classifyEndpointKind("http://192.168.1.20:8080"))
        assertEquals("relay", TelemetryEnvSnapshot.classifyEndpointKind("https://my-proxy.example.com/v1"))
        assertEquals("relay", TelemetryEnvSnapshot.classifyEndpointKind("https://fc-proxy.example.com/v1"))
        assertEquals("relay", TelemetryEnvSnapshot.classifyEndpointKind("https://fdapi.io/v1"))
        assertEquals("unknown", TelemetryEnvSnapshot.classifyEndpointKind("  "))
    }

    @Test
    fun `page telemetry name strips dynamic user arguments`() {
        assertEquals("Settings_Mcp", SettingsDetailPage(AikoSettingsGroup.Mcp).toTelemetryName())
        assertEquals(
            "McpServerDetailPage",
            McpServerDetailPage(serverName = "secret-mcp", serverIndex = 0, isCreating = false).toTelemetryName(),
        )
        assertEquals(
            "ViewerPage",
            ViewerPage(ViewerContent.Web(url = "https://secret.example.com?token=123")).toTelemetryName(),
        )
        assertFalse(
            VirtualDisplayPage(conversationId = "conv-secret-123").toTelemetryName().contains("conv-secret"),
        )
    }
}
