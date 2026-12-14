package com.suvo.aiko.chat.agentic.buildin

import com.suvo.aiko.chat.agentic.buildin.impl.AppPatchBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.CodeModeBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.EditFileBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ExecutePythonBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.FindInstalledAppsBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.LoadSkillBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.MemoryBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.NotifyBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.OpenBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.PyMetaToolsBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ScreenOperationBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ScreensBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ScreenshotBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ShellBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.SshBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.ViewImageBuiltin
import com.suvo.aiko.chat.agentic.buildin.impl.WriteFileBuiltin

class BuiltinToolRegistry(
    private val tools: List<BuiltinTool>,
) {
    fun all(): List<BuiltinTool> = tools

    fun find(name: String): BuiltinTool? {
        return tools.firstOrNull { it.name == name }
    }

    companion object {
        val defaultNames: Set<String> by lazy {
            default().all().mapTo(HashSet()) { it.name }
        }

        fun default(): BuiltinToolRegistry = BuiltinToolRegistry(
            listOf(
                CodeModeBuiltin(),
                ExecutePythonBuiltin(),
                WriteFileBuiltin(),
                EditFileBuiltin(),
                PyMetaToolsBuiltin(),
                MemoryBuiltin(),
                NotifyBuiltin(),
                LoadSkillBuiltin(),
                AppPatchBuiltin(),
                ShellBuiltin(),
                SshBuiltin(),
                FindInstalledAppsBuiltin(),
                ScreenOperationBuiltin(),
                ScreenshotBuiltin(),
                OpenBuiltin(),
                ScreensBuiltin(),
                ViewImageBuiltin(),
            )
        )
    }
}
