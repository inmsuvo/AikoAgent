package com.suvo.aiko.harness;

import com.suvo.aiko.phoneuse.AikoAccessibilityService;
import com.suvo.aiko.phoneuse.ShellPointerDriver;
import com.suvo.aiko.phoneuse.VirtualDisplayController;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

public final class ToolRegistry {

    public interface DelegationHandler {
        String delegate(String targetBotId, String instruction);
    }

    private final MemoryStore memoryStore;
    private final VirtualDisplayController virtualDisplay;
    private final ShellPointerDriver pointerDriver;
    private final OkHttpClient httpClient;
    private DelegationHandler delegationHandler;

    public ToolRegistry(
        MemoryStore memoryStore,
        VirtualDisplayController virtualDisplay,
        ShellPointerDriver pointerDriver
    ) {
        this.memoryStore = memoryStore;
        this.virtualDisplay = virtualDisplay;
        this.pointerDriver = pointerDriver;
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();
    }

    public void setDelegationHandler(DelegationHandler handler) {
        this.delegationHandler = handler;
    }

    public JSONArray getOpenAiToolSchemas() {
        JSONArray tools = new JSONArray();
        try {
            tools.put(schema("phone_snapshot", "Read compact accessibility UI tree from virtual or main display.",
                new String[]{"display_id"}, new String[]{"integer"}));
            tools.put(schema("phone_launch_app", "Launch an Android app on the background virtual display.",
                new String[]{"package_name"}, new String[]{"string"}));
            tools.put(schema("phone_tap", "Tap coordinates on the active virtual display.",
                new String[]{"x", "y"}, new String[]{"integer", "integer"}));
            tools.put(schema("phone_swipe", "Swipe between two coordinates on the virtual display.",
                new String[]{"x1", "y1", "x2", "y2", "duration_ms"},
                new String[]{"integer", "integer", "integer", "integer", "integer"}));
            tools.put(schema("phone_type", "Type text into the focused input on the virtual display.",
                new String[]{"text"}, new String[]{"string"}));
            tools.put(schema("shell_exec", "Run a shell command via Shizuku, Root, or local user shell.",
                new String[]{"command"}, new String[]{"string"}));
            tools.put(schema("memory_write", "Save a persistent memory fact (GLOBAL, USER, or BOT tier).",
                new String[]{"tier", "content"}, new String[]{"string", "string"}));
            tools.put(schema("memory_search", "Search 3-tier memory using native BM25 ranker.",
                new String[]{"query"}, new String[]{"string"}));
            tools.put(schema("skill_save", "Save a reusable Markdown skill learned from a completed task.",
                new String[]{"name", "procedure"}, new String[]{"string", "string"}));
            tools.put(schema("schedule_routine", "Create a recurring background routine.",
                new String[]{"title", "prompt", "interval_minutes"},
                new String[]{"string", "string", "integer"}));
            tools.put(schema("delegate_task", "Delegate a sub-task to a specialist bot (bot_dev, bot_social, bot_personal).",
                new String[]{"bot_id", "instruction"}, new String[]{"string", "string"}));
            tools.put(schema("web_fetch", "Fetch text content from a URL.",
                new String[]{"url"}, new String[]{"string"}));
        } catch (Exception ignored) {
        }
        return tools;
    }

    public String execute(String botId, AgentModel.ToolCall call) {
        try {
            JSONObject args = new JSONObject(call.argumentsJson);
            switch (call.name) {
                case "phone_snapshot": {
                    int displayId = args.optInt("display_id", virtualDisplay.getActiveDisplayId());
                    String tree = AikoAccessibilityService.capturePrunedTree(displayId, 80);
                    return tree.isEmpty() ? "No accessibility nodes available. Enable Aiko Accessibility Service." : tree;
                }
                case "phone_launch_app": {
                    String pkg = args.getString("package_name");
                    int id = virtualDisplay.getActiveDisplayId();
                    if (id <= 0) return "Virtual display is not active. Open Live Screen tab to start it.";
                    VirtualDisplayController.StartResult res = virtualDisplay.startApp(id, pkg);
                    return "launch_result=" + res.name() + " displayId=" + id;
                }
                case "phone_tap": {
                    int id = virtualDisplay.getActiveDisplayId();
                    boolean ok = pointerDriver.tap(id, args.getInt("x"), args.getInt("y"));
                    return ok ? "Tapped successfully on display " + id : "Tap failed on display " + id;
                }
                case "phone_swipe": {
                    int id = virtualDisplay.getActiveDisplayId();
                    boolean ok = pointerDriver.swipe(
                        id,
                        args.getInt("x1"), args.getInt("y1"),
                        args.getInt("x2"), args.getInt("y2"),
                        args.optLong("duration_ms", 300L)
                    );
                    return ok ? "Swiped successfully on display " + id : "Swipe failed";
                }
                case "phone_type": {
                    int id = virtualDisplay.getActiveDisplayId();
                    boolean ok = pointerDriver.inputText(id, args.getString("text"));
                    return ok ? "Typed text on display " + id : "Type failed";
                }
                case "shell_exec": {
                    return runShell(args.getString("command"));
                }
                case "memory_write": {
                    String tierStr = args.optString("tier", "USER").toUpperCase();
                    AgentModel.MemoryTier tier;
                    try {
                        tier = AgentModel.MemoryTier.valueOf(tierStr);
                    } catch (Exception e) {
                        tier = AgentModel.MemoryTier.USER;
                    }
                    memoryStore.writeMemory(tier, botId, args.getString("content"), 1.0f);
                    return "Saved to " + tier.name() + " memory.";
                }
                case "memory_search": {
                    List<AgentModel.MemoryEntry> hits = memoryStore.searchMemories(args.getString("query"), botId, 6);
                    if (hits.isEmpty()) return "No matching memories found.";
                    StringBuilder sb = new StringBuilder();
                    for (AgentModel.MemoryEntry m : hits) {
                        sb.append("[").append(m.tier.name()).append("] ").append(m.content).append("\n");
                    }
                    return sb.toString();
                }
                case "skill_save": {
                    memoryStore.saveSkill(args.getString("name"), args.getString("procedure"), false);
                    return "Skill saved: " + args.getString("name");
                }
                case "schedule_routine": {
                    AgentModel.RoutineTask task = new AgentModel.RoutineTask(
                        UUID.randomUUID().toString(),
                        args.getString("title"),
                        botId,
                        args.getString("prompt"),
                        Math.max(15, args.optInt("interval_minutes", 60)),
                        true,
                        false,
                        "Scheduled",
                        0L
                    );
                    memoryStore.upsertRoutine(task);
                    return "Scheduled routine: " + task.title;
                }
                case "delegate_task": {
                    if (delegationHandler == null) return "Delegation handler unavailable.";
                    return delegationHandler.delegate(args.getString("bot_id"), args.getString("instruction"));
                }
                case "web_fetch": {
                    Request req = new Request.Builder()
                        .url(args.getString("url"))
                        .header("User-Agent", "AikoAgentOS/1.0")
                        .build();
                    try (Response resp = httpClient.newCall(req).execute()) {
                        String body = resp.body() != null ? resp.body().string() : "";
                        return body.length() > 3500 ? body.substring(0, 3500) + "..." : body;
                    }
                }
                default:
                    return "Unknown tool: " + call.name;
            }
        } catch (Exception e) {
            return "Tool error (" + call.name + "): " + e.getMessage();
        }
    }

    private String runShell(String command) {
        try {
            Process proc = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null && out.length() < 4000) {
                    out.append(line).append("\n");
                }
            }
            proc.waitFor(15, TimeUnit.SECONDS);
            return out.length() == 0 ? "(no output, exit=" + proc.exitValue() + ")" : out.toString();
        } catch (Exception e) {
            return "Shell exec error: " + e.getMessage();
        }
    }

    private JSONObject schema(String name, String desc, String[] propNames, String[] propTypes) throws Exception {
        JSONObject props = new JSONObject();
        JSONArray req = new JSONArray();
        for (int i = 0; i < propNames.length; i++) {
            props.put(propNames[i], new JSONObject().put("type", propTypes[i]));
            req.put(propNames[i]);
        }
        JSONObject params = new JSONObject()
            .put("type", "object")
            .put("properties", props)
            .put("required", req);
        return new JSONObject()
            .put("type", "function")
            .put("function", new JSONObject()
                .put("name", name)
                .put("description", desc)
                .put("parameters", params));
    }
}
