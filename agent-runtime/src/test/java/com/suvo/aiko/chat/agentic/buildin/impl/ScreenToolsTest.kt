package com.suvo.aiko.chat.agentic.buildin.impl

import com.suvo.aiko.api.screen.ActResult
import com.suvo.aiko.api.screen.CloseResult
import com.suvo.aiko.api.screen.ImageFrame
import com.suvo.aiko.api.screen.NodeInfo
import com.suvo.aiko.api.screen.OpenKind
import com.suvo.aiko.api.screen.OpenResult
import com.suvo.aiko.api.screen.Rect
import com.suvo.aiko.api.screen.Screen
import com.suvo.aiko.api.screen.ScreenAction
import com.suvo.aiko.api.screen.ScreenId
import com.suvo.aiko.api.screen.ScreenInfo
import com.suvo.aiko.api.screen.ScreenKind
import com.suvo.aiko.api.screen.ScreenSnapshot
import com.suvo.aiko.api.screen.Screens
import com.suvo.aiko.api.screen.SemanticToken
import com.suvo.aiko.api.screen.SemanticType
import com.suvo.aiko.api.screen.ShowResult
import com.suvo.aiko.api.screen.ShowTarget
import com.suvo.aiko.api.screen.Target
import com.suvo.aiko.api.screen.VirtualDisplayOrientation
import com.suvo.aiko.chat.agentic.AgentTenantContext
import com.suvo.aiko.chat.agentic.buildin.BuiltinToolRegistry
import com.suvo.aiko.chat.agentic.buildin.BuiltinToolRequest
import com.suvo.aiko.chat.agentic.buildin.RawJsonBuiltinTool
import com.suvo.aiko.chat.agentic.buildin.TextToolResult
import com.suvo.aiko.chat.agentic.buildin.TextToolResultCodec
import com.suvo.aiko.service.ServiceRegistry
import com.suvo.aiko.service.installService
import com.suvo.aiko.xposed.api.util.ContextProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ScreenToolsTest {
    private val phone = ScreenId("phone")
    private lateinit var screen: RecordingScreen
    private lateinit var screens: RecordingScreens

    @Before
    fun setUp() {
        ServiceRegistry.clearForTest()
        ContextProvider.clearForTest()
        screen = RecordingScreen(phone, listOf(node(3, "微信"), node(4, "设置")))
        screens = RecordingScreens(screen)
        installService<Screens>(screens)
    }

    @After
    fun tearDown() {
        ServiceRegistry.clearForTest()
        ContextProvider.clearForTest()
    }

    @Test
    fun readReturnsThatScreensYaml() = runTest {
        val result = invokeOperation("""{"screen":"phone","operation":"read"}""")

        assertEquals(TextToolResult.Status.Success, result.status)
        assertEquals("tree", result.payload)
        assertEquals(1, screen.snapshots)
        assertNull(screen.action)
    }

    @Test
    fun tapTokenCallsActWithThatNode() = runTest {
        invokeOperation("""{"screen":"phone","operation":"tap","token":"abc_2"}""")

        assertEquals(
            ScreenAction.Tap(Target.Node(SemanticToken("abc", 2))),
            screen.action,
        )
    }

    @Test
    fun tapPointCallsActWithThoseCoordinates() = runTest {
        invokeOperation("""{"screen":"phone","operation":"tap","x":12,"y":34}""")

        assertEquals(ScreenAction.Tap(Target.Point(12, 34)), screen.action)
    }

    @Test
    fun historyBackIsForwarded() = runTest {
        invokeOperation("""{"screen":"phone","operation":"history_back"}""")

        assertEquals(ScreenAction.History(forward = false), screen.action)
    }

    @Test
    fun searchFiltersSnapshotAndDoesNotAct() = runTest {
        val result = invokeOperation(
            """{"screen":"phone","operation":"search","keywords":["微信"]}""",
        )

        assertEquals(TextToolResult.Status.Success, result.status)
        assertTrue(result.payload.contains("3\t微信"))
        assertTrue(!result.payload.contains("设置"))
        assertNull(screen.action)
    }

    @Test
    fun unknownScreenDoesNotCallTheBackend() = runTest {
        val result = invokeOperation("""{"screen":"missing","operation":"read"}""")

        assertEquals(SCREEN_UNKNOWN, result.code)
        assertEquals(0, screen.snapshots)
    }

    @Test
    fun screenBelongingToAnotherSessionIsRejectedWithGuidance() = runTest {
        screens.screenOwnerConversationId = "conv-source"
        val result = kotlinx.coroutines.withContext(
            AgentTenantContext(
                tenantId = "test-tenant",
                conversationId = "conv-forked",
            ),
        ) {
            invokeOperation("""{"screen":"phone","operation":"read"}""")
        }

        assertEquals(SCREEN_UNAVAILABLE_IN_SESSION, result.code)
        assertTrue(result.message?.contains("operation='open'") == true)
        assertEquals(0, screen.snapshots)
    }

    @Test
    fun openGlobalUriIsPassedThrough() = runTest {
        val result = invokeText(
            "open",
            """{"kind":"global","screen":"phone","uri":"https://example.com"}""",
        )

        assertEquals(TextToolResult.Status.Success, result.status)
        assertEquals(ShowTarget.Uri("https://example.com"), screen.shown)
    }

    @Test
    fun openGlobalPackageNameIsPassedThrough() = runTest {
        val result = invokeText(
            "open",
            """{"kind":"global","screen":"phone","package_name":"com.tencent.mm"}""",
        )

        assertEquals(TextToolResult.Status.Success, result.status)
        assertEquals(ShowTarget.PackageName("com.tencent.mm"), screen.shown)
    }

    @Test
    fun openInAppPreviewIsPassedThroughWithoutScreen() = runTest {
        val result = invokeText(
            "open",
            """{"kind":"in_app_preview","url":"/data/user/0/app/files/report.html"}""",
        )

        assertEquals(TextToolResult.Status.Success, result.status)
        assertEquals(ShowTarget.InAppPreview("/data/user/0/app/files/report.html"), screen.shown)
    }

    @Test
    fun openGlobalRequiresScreen() = runTest {
        val result = invokeText(
            "open",
            """{"kind":"global","package_name":"com.tencent.mm"}""",
        )

        assertEquals(SCREEN_INVALID_ARGUMENTS, result.code)
        assertNull(screen.shown)
    }

    @Test
    fun twoOpenGlobalIdentifiersAreRejected() = runTest {
        val result = invokeText(
            "open",
            """{"kind":"global","screen":"phone","package_name":"com.tencent.mm","uri":"https://example.com"}""",
        )

        assertEquals(SCREEN_INVALID_ARGUMENTS, result.code)
        assertNull(screen.shown)
    }

    @Test
    fun openForwardsKind() = runTest {
        val result = invokeText("screens", """{"operation":"open","kind":"virtual_display"}""")

        assertEquals(OpenKind.VirtualDisplay, screens.opened)
        assertEquals(VirtualDisplayOrientation.Portrait, screens.openedOrientation)
        assertTrue(result.payload.startsWith("vd-1\t"))
    }

    @Test
    fun openForwardsLandscapeOrientation() = runTest {
        invokeText(
            "screens",
            """{"operation":"open","kind":"virtual_display","orientation":"landscape"}""",
        )

        assertEquals(VirtualDisplayOrientation.Landscape, screens.openedOrientation)
    }

    @Test
    fun missingServiceFailsTheCall() = runTest {
        ServiceRegistry.clearForTest()

        val result = invokeOperation("""{"screen":"phone","operation":"read"}""")

        assertEquals(SCREEN_SERVICE_UNAVAILABLE, result.code)
        assertEquals(0, screen.snapshots)
    }

    @Test
    fun screenshotAsksThatScreenForItsFrame() = runTest {
        val tool = BuiltinToolRegistry.default().find("screenshot")
            ?: error("screenshot is not registered")
        val result = tool.invoke(
            BuiltinToolRequest("screenshot", """{"screen":"phone"}"""),
        )

        assertEquals(1, screen.images)
        assertEquals("CODEC_UNAVAILABLE", result.code)
    }

    private suspend fun invokeOperation(json: String): TextToolResult {
        return invokeText("screen_operation", json)
    }

    private suspend fun invokeText(name: String, json: String): TextToolResult {
        val tool = BuiltinToolRegistry.default().find(name) as RawJsonBuiltinTool
        return tool.invokeRawJson(BuiltinToolRequest(name, json)).decoded()
    }

    private fun String.decoded(): TextToolResult {
        return TextToolResultCodec.decode(this)
            ?: error("tool result did not decode")
    }

    private fun node(index: Int, text: String): NodeInfo {
        return NodeInfo(
            index = index,
            semanticType = SemanticType.BUTTON,
            text = text,
            contentDesc = "",
            bounds = Rect(0, 0, 1, 1),
            isClickable = true,
            isLongClickable = false,
            isEditable = false,
            isScrollable = false,
            isChecked = false,
            children = emptyList(),
        )
    }

    private class RecordingScreen(
        override val id: ScreenId,
        private val nodes: List<NodeInfo>,
    ) : Screen {
        override val kind: ScreenKind = ScreenKind.Phone
        var snapshots: Int = 0
        var images: Int = 0
        var action: ScreenAction? = null
        var shown: ShowTarget? = null

        private val snap = ScreenSnapshot(
            screen = id,
            version = "v1",
            width = 100,
            height = 200,
            url = null,
            nodes = nodes,
            yaml = "tree",
        )

        override suspend fun snapshot(): ScreenSnapshot {
            snapshots += 1
            return snap
        }

        override suspend fun image(): ImageFrame {
            images += 1
            return ImageFrame(id, 100, 200, byteArrayOf(1))
        }

        override suspend fun act(action: ScreenAction): ActResult {
            this.action = action
            return ActResult.Done(snap, tabs = null)
        }

        override suspend fun show(target: ShowTarget): ShowResult {
            shown = target
            return ShowResult.Shown("opened")
        }
    }

    private class RecordingScreens(
        private val screen: RecordingScreen,
        var screenOwnerConversationId: String? = null,
    ) : Screens {
        var opened: OpenKind? = null
        var openedOrientation: VirtualDisplayOrientation? = null

        override fun list(callerConversationId: String?): List<ScreenInfo> {
            return listOf(ScreenInfo(screen.id, screen.kind, 100, 200))
        }

        override fun get(id: ScreenId, callerConversationId: String?): Screen? {
            if (id != screen.id) return null
            if (screenOwnerConversationId != null && callerConversationId != null && screenOwnerConversationId != callerConversationId) {
                return null
            }
            return screen
        }

        override suspend fun open(
            kind: OpenKind,
            ownerConversationId: String?,
            orientation: VirtualDisplayOrientation,
        ): OpenResult {
            opened = kind
            openedOrientation = orientation
            return OpenResult.Opened(
                ScreenInfo(ScreenId("vd-1"), ScreenKind.VirtualDisplay, 1080, 2400),
            )
        }

        override suspend fun close(id: ScreenId, callerConversationId: String?): CloseResult = CloseResult.Closed
    }
}
