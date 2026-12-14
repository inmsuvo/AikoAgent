package com.suvo.aiko.core;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Canonical native JSON Schema tool definitions for OpenAI (tools[]),
 * Anthropic (tools[] with input_schema), and Gemini (functionDeclarations[]).
 */
public final class AikoToolSchemas {
    private AikoToolSchemas() {}

    private static JSONObject prop(String type, String desc) throws Exception {
        return new JSONObject().put("type", type).put("description", desc);
    }

    private static JSONObject schema(JSONObject props, String... required) throws Exception {
        JSONObject s = new JSONObject()
            .put("type", "object")
            .put("properties", props == null ? new JSONObject() : props);
        if (required != null && required.length > 0) {
            JSONArray req = new JSONArray();
            for (String r : required) req.put(r);
            s.put("required", req);
        }
        return s;
    }

    private static void addTool(JSONArray defs, String name, String desc, JSONObject params) throws Exception {
        defs.put(new JSONObject()
            .put("name", name)
            .put("description", desc)
            .put("parameters", params));
    }

    public static JSONArray buildCanonicalDefs() {
        JSONArray defs = new JSONArray();
        try {
            addTool(defs, "read_ui_tree", "Read pruned Accessibility UI hierarchy from active Virtual Display or screen.", schema(null));
            addTool(defs, "capture_screen", "Capture 540px JPEG screenshot of the Virtual Display for visual inspection.", schema(null));
            addTool(defs, "launch_app", "Launch an Android app inside the isolated Virtual Display.",
                schema(new JSONObject().put("package", prop("string", "Android package name, e.g. com.whatsapp")), "package"));
            addTool(defs, "find_and_click", "Find a UI node by visible text or content description and click it.",
                schema(new JSONObject().put("query", prop("string", "Button or element text to click")), "query"));
            addTool(defs, "find_and_type", "Directly set text (supports Unicode/Hindi/Bengali) into a focused or matched EditText node.",
                schema(new JSONObject()
                    .put("query", prop("string", "Hint/label of input field (or empty for focused node)"))
                    .put("text", prop("string", "Text to input")), "text"));
            addTool(defs, "scroll_ui", "Scroll the active Virtual Display container forward or backward.",
                schema(new JSONObject().put("direction", prop("string", "forward or backward")), "direction"));
            addTool(defs, "tap_xy", "Tap exact (x, y) coordinates on the Virtual Display.",
                schema(new JSONObject().put("x", prop("integer", "X pixel")).put("y", prop("integer", "Y pixel")), "x", "y"));
            addTool(defs, "long_press_xy", "Long-press (x, y) coordinates on the Virtual Display.",
                schema(new JSONObject().put("x", prop("integer", "X pixel")).put("y", prop("integer", "Y pixel")).put("ms", prop("integer", "Duration ms")), "x", "y"));
            addTool(defs, "swipe_xy", "Swipe from (x1, y1) to (x2, y2) on the Virtual Display.",
                schema(new JSONObject()
                    .put("x1", prop("integer", "Start X")).put("y1", prop("integer", "Start Y"))
                    .put("x2", prop("integer", "End X")).put("y2", prop("integer", "End Y"))
                    .put("ms", prop("integer", "Duration ms")), "x1", "y1", "x2", "y2"));
            addTool(defs, "type_text", "Type text into the Virtual Display (supports Unicode via clipboard paste fallback).",
                schema(new JSONObject().put("text", prop("string", "Text to type")), "text"));
            addTool(defs, "press_key", "Send an Android keycode (4=Back, 3=Home, 66=Enter, 187=Recents).",
                schema(new JSONObject().put("keycode", prop("integer", "Android KeyEvent keycode")), "keycode"));
            addTool(defs, "wait_for_settle", "Wait until Virtual Display frames settle or timeout elapses.",
                schema(new JSONObject().put("ms", prop("integer", "Max wait milliseconds"))));
            addTool(defs, "todo_write", "Update the structured multi-step Task Plan visible in Chat.",
                schema(new JSONObject().put("items", new JSONObject()
                    .put("type", "array")
                    .put("description", "List of {title, status} objects where status is pending, in_progress, or completed")
                    .put("items", new JSONObject().put("type", "object").put("properties",
                        new JSONObject().put("title", prop("string", "Task title")).put("status", prop("string", "pending|in_progress|completed"))))), "items"));
            addTool(defs, "list_files", "List files in aiko_workspace.", schema(null));
            addTool(defs, "glob_files", "Find workspace files matching wildcard pattern (e.g. *.kt).",
                schema(new JSONObject().put("pattern", prop("string", "Glob pattern")), "pattern"));
            addTool(defs, "grep_files", "Search regex/text across workspace files returning filename:line matches.",
                schema(new JSONObject().put("pattern", prop("string", "Regex or text pattern")), "pattern"));
            addTool(defs, "read_file", "Read a file from aiko_workspace.",
                schema(new JSONObject().put("name", prop("string", "File name")), "name"));
            addTool(defs, "write_file", "Write or overwrite a file in aiko_workspace (auto-checkpoints previous version).",
                schema(new JSONObject().put("name", prop("string", "File name")).put("content", prop("string", "Full file content")), "name", "content"));
            addTool(defs, "edit_file", "Surgically replace old_text with new_text in a workspace file (auto-checkpoints).",
                schema(new JSONObject()
                    .put("name", prop("string", "File name"))
                    .put("old_text", prop("string", "Exact substring to replace"))
                    .put("new_text", prop("string", "Replacement text")), "name", "old_text", "new_text"));
            addTool(defs, "delete_file", "Delete a workspace file (auto-checkpoints before deletion).",
                schema(new JSONObject().put("name", prop("string", "File name")), "name"));
            addTool(defs, "restore_checkpoint", "Restore a workspace file from a saved checkpoint ID.",
                schema(new JSONObject().put("id", prop("string", "Checkpoint ID (or empty for latest)"))));
            addTool(defs, "run_shell", "Execute an approval-gated shell command inside aiko_workspace.",
                schema(new JSONObject().put("cmd", prop("string", "Shell command")), "cmd"));
            addTool(defs, "web_search", "Search the live web and return top results with URLs.",
                schema(new JSONObject().put("query", prop("string", "Search query")), "query"));
            addTool(defs, "web_fetch", "Fetch and extract clean text from an HTTP/HTTPS URL.",
                schema(new JSONObject().put("url", prop("string", "Full URL")), "url"));
            addTool(defs, "delegate_bot", "Delegate a focused subtask to another specialized bot (@coder, @researcher, @operator, @guardian).",
                schema(new JSONObject().put("handle", prop("string", "Target bot handle")).put("task", prop("string", "Self-contained subtask")), "handle", "task"));
            addTool(defs, "delegate_parallel", "Run up to 3 isolated sub-agent tasks concurrently and merge their outputs.",
                schema(new JSONObject().put("tasks", new JSONObject()
                    .put("type", "array")
                    .put("description", "Array of {handle, task} objects")
                    .put("items", new JSONObject().put("type", "object").put("properties",
                        new JSONObject().put("handle", prop("string", "Bot handle")).put("task", prop("string", "Subtask"))))), "tasks"));
            addTool(defs, "ask_user", "Pause and ask the user an interactive multiple-choice question in Chat.",
                schema(new JSONObject()
                    .put("question", prop("string", "Question to ask"))
                    .put("options", new JSONObject().put("type", "array").put("items", prop("string", "Option text"))), "question", "options"));
            addTool(defs, "schedule_routine", "Create and schedule a recurring autonomous background routine via WorkManager.",
                schema(new JSONObject()
                    .put("title", prop("string", "Routine title"))
                    .put("prompt", prop("string", "Task prompt to execute"))
                    .put("interval_minutes", prop("integer", "Interval in minutes (min 15)")), "title", "prompt"));
            addTool(defs, "save_skill", "Save a reusable procedural skill auto-retrieved on future similar tasks.",
                schema(new JSONObject()
                    .put("name", prop("string", "Skill name"))
                    .put("trigger", prop("string", "When to trigger"))
                    .put("procedure", prop("string", "Step-by-step procedure")), "name", "procedure"));
            addTool(defs, "list_skills", "List all learned procedural skills.", schema(null));
            addTool(defs, "save_memory", "Save a durable fact or preference to Companion Memory (indexed in SQLite FTS5).",
                schema(new JSONObject()
                    .put("category", prop("string", "Category"))
                    .put("title", prop("string", "Short title"))
                    .put("content", prop("string", "Memory detail")), "title", "content"));
            addTool(defs, "search_memory", "Search Companion Memory via SQLite FTS5 + C++17 BM25.",
                schema(new JSONObject().put("query", prop("string", "Search query")), "query"));
            addTool(defs, "search_sessions", "Full-text search across all past DM and Group chat sessions via SQLite FTS5.",
                schema(new JSONObject().put("query", prop("string", "Search query")), "query"));
            addTool(defs, "mcp_call", "Call a tool on an external MCP JSON-RPC 2.0 server.",
                schema(new JSONObject()
                    .put("url", prop("string", "MCP server URL"))
                    .put("token", prop("string", "Optional bearer token"))
                    .put("name", prop("string", "MCP tool name"))
                    .put("args", new JSONObject().put("type", "object").put("description", "Tool arguments")), "url", "name"));
        } catch (Throwable ignored) {}
        return defs;
    }

    public static JSONArray toOpenAiTools() {
        JSONArray defs = buildCanonicalDefs();
        JSONArray out = new JSONArray();
        for (int i = 0; i < defs.length(); i++) {
            try {
                JSONObject d = defs.getJSONObject(i);
                out.put(new JSONObject()
                    .put("type", "function")
                    .put("function", new JSONObject()
                        .put("name", d.getString("name"))
                        .put("description", d.getString("description"))
                        .put("parameters", d.getJSONObject("parameters"))));
            } catch (Throwable ignored) {}
        }
        return out;
    }

    public static JSONArray toAnthropicTools() {
        JSONArray defs = buildCanonicalDefs();
        JSONArray out = new JSONArray();
        for (int i = 0; i < defs.length(); i++) {
            try {
                JSONObject d = defs.getJSONObject(i);
                out.put(new JSONObject()
                    .put("name", d.getString("name"))
                    .put("description", d.getString("description"))
                    .put("input_schema", d.getJSONObject("parameters")));
            } catch (Throwable ignored) {}
        }
        return out;
    }

    public static JSONArray toGeminiTools() {
        JSONArray defs = buildCanonicalDefs();
        JSONArray out = new JSONArray();
        try {
            out.put(new JSONObject().put("functionDeclarations", defs));
        } catch (Throwable ignored) {}
        return out;
    }
}
