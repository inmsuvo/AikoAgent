package com.suvo.aiko.tools

import com.suvo.aiko.core.tools.RiskLevel
import com.suvo.aiko.core.tools.Tool
import com.suvo.aiko.core.tools.ToolInvocation
import com.suvo.aiko.core.tools.ToolRegistry
import com.suvo.aiko.core.tools.ToolResult
import com.suvo.aiko.core.tools.ToolSpec
import com.suvo.aiko.notes.NoteKind
import com.suvo.aiko.notes.NotesRepository
import org.json.JSONArray

object AikoNotesTools {

    fun registerAll(registry: ToolRegistry) {
        registry.register(notesListTool())
        registry.register(notesCreateTool())
        registry.register(notesUpdateTool())
        registry.register(notesDeleteTool())
    }

    private fun notesListTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("notes_list")
            .description("Lists saved Aiko notes and todo lists.")
            .schema("""{"type":"object","properties":{}}""")
            .risk(RiskLevel.READ_ONLY)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val all = NotesRepository.notes.value
            if (all.isEmpty()) return ToolResult.ok("No notes saved.", J.obj("count", 0))
            val arr = JSONArray()
            val sb = StringBuilder()
            for (n in all) {
                arr.put(J.obj("id", n.id, "title", n.title, "kind", n.kind.id, "pinned", n.pinned))
                sb.append("[").append(n.id).append("] ")
                if (n.pinned) sb.append("(pinned) ")
                sb.append(n.title.ifBlank { "Untitled" })
                if (n.text.isNotBlank()) sb.append(" — ").append(n.text.take(120))
                sb.append("\n")
            }
            return ToolResult.ok(sb.toString().trim(), J.obj("count", all.size, "notes", arr))
        }
    }

    private fun notesCreateTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("notes_create")
            .description("Creates a new persistent note in Aiko.")
            .schema(
                """{"type":"object","properties":{
                    "title":{"type":"string","description":"Note title"},
                    "text":{"type":"string","description":"Note body text"},
                    "pinned":{"type":"boolean"}
                },"required":["title"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val title = inv.str("title").trim()
            val text = inv.str("text")
            if (title.isEmpty() && text.isBlank()) return ToolResult.fail("title or text is required")
            val note = NotesRepository.create(
                kind = NoteKind.NOTE,
                title = title,
                text = text,
                pinned = inv.bool("pinned", false)
            )
            return ToolResult.ok("Created note ${note.id}: ${note.title}", J.obj("id", note.id))
        }
    }

    private fun notesUpdateTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("notes_update")
            .description("Updates an existing Aiko note by ID.")
            .schema(
                """{"type":"object","properties":{
                    "id":{"type":"string","description":"Note ID"},
                    "title":{"type":"string"},
                    "text":{"type":"string"},
                    "pinned":{"type":"boolean"}
                },"required":["id"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val id = inv.str("id").trim()
            if (id.isEmpty()) return ToolResult.fail("id is required")
            val updated = NotesRepository.update(id) { existing ->
                existing.copy(
                    title = if (inv.args.has("title")) inv.str("title") else existing.title,
                    text = if (inv.args.has("text")) inv.str("text") else existing.text,
                    pinned = if (inv.args.has("pinned")) inv.bool("pinned", existing.pinned) else existing.pinned
                )
            } ?: return ToolResult.fail("Note not found: $id")
            return ToolResult.ok("Updated note ${updated.id}", J.obj("id", updated.id))
        }
    }

    private fun notesDeleteTool(): Tool = object : Tool {
        override fun spec(): ToolSpec = ToolSpec.builder("notes_delete")
            .description("Deletes an Aiko note by ID.")
            .schema(
                """{"type":"object","properties":{
                    "id":{"type":"string","description":"Note ID"}
                },"required":["id"]}"""
            )
            .risk(RiskLevel.LOW)
            .build()

        override fun execute(inv: ToolInvocation): ToolResult {
            val id = inv.str("id").trim()
            if (id.isEmpty()) return ToolResult.fail("id is required")
            val removed = NotesRepository.delete(id) ?: return ToolResult.fail("Note not found: $id")
            return ToolResult.ok("Deleted note ${removed.id}")
        }
    }
}
