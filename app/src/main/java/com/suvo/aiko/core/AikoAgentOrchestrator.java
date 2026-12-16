package com.suvo.aiko.core;

import android.content.Context;
import com.suvo.aiko.core.AikoModels.*;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AikoAgentOrchestrator {
    public interface TurnCallbacks {
        void onStreamDelta(String accumulatedText);
        void onToolStatus(String toolLabel);
        default void onToolStep(String toolName, String summary, String status, String resultPreview, long durationMs) {}
        CompletableFuture<Boolean> requestApproval(ApprovalRequest request);
        default CompletableFuture<String> requestUserQuestion(UserQuestionRequest request) { return null; }
    }

    private static final Pattern TOOL_BLOCK = Pattern.compile("```tool\\s*(\\{[\\s\\S]*?\\})\\s*```");
    private static final Pattern DDG_RESULT = Pattern.compile(
        "<a[^>]+class=\"result__a\"[^>]+href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>"
    );
    private static final Set<String> FINANCIAL_KEYWORDS = new HashSet<>(Arrays.asList(
        "pay", "bank", "upi", "gpay", "phonepe", "paytm", "wallet", "stripe", "razorpay"
    ));
    private static final String[] DANGEROUS_SHELL_PATTERNS = new String[]{
        "rm -rf /", "mkfs", "dd if=", ":(){", "reboot", "su -c"
    };
    private static final Set<String> MUTATING_TOOLS = new HashSet<>(Arrays.asList(
        "launch_app", "tap_xy", "find_and_click", "find_and_type", "scroll_ui", "long_press_xy",
        "swipe_xy", "type_text", "press_key", "run_shell",
        "write_file", "edit_file", "delete_file"
    ));
    private static final Set<String> FILE_MUTATING_TOOLS = new HashSet<>(Arrays.asList(
        "write_file", "edit_file", "delete_file"
    ));
    private static final Pattern AT_FILE_REF = Pattern.compile("@([A-Za-z0-9_.-]+\\.[A-Za-z0-9]+)");
    private static final Pattern AT_URL_REF = Pattern.compile("@(https?://[^\\s]+)");
    private final ExecutorService parallelPool = Executors.newFixedThreadPool(3);
    private final ExecutorService distillPool = Executors.newSingleThreadExecutor();

    private final LlmClient llm = new LlmClient();
    private final McpClient mcp = new McpClient();
    private final OkHttpClient webHttp = new OkHttpClient.Builder()
        .addInterceptor(AikoNetworkInspector.get())
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build();

    public String buildSystemPrompt(Context appContext, BotProfile bot, String userPrompt) {
        AikoStorage store = AikoStorage.get();
        StringBuilder sb = new StringBuilder();
        sb.append(bot.systemPrompt);

        AgentMode mode = store.getAgentMode();
        if (mode == AgentMode.PLAN) {
            sb.append("\n[Agent Mode: PLAN (Read-Only)]: Inspect files, UI, memory, and web freely, then output a clear numbered execution plan. Mutating tools are blocked until the user switches to ACT or AUTO.");
        } else if (mode == AgentMode.ACCEPT_EDITS) {
            sb.append("\n[Agent Mode: ACCEPT_EDITS]: Workspace file edits auto-approve; phone/shell actions still require user approval.");
        } else if (mode == AgentMode.AUTO) {
            sb.append("\n[Agent Mode: AUTO]: Execute multi-step plans autonomously. Always update todo_write on multi-step tasks and save reusable workflows with save_skill.");
        } else {
            sb.append("\n[Agent Mode: ACT]: Execute tools step by step with user approval on sensitive actions. Use todo_write for multi-step plans.");
        }

        SafetyConfig safety = store.getSafetyConfig();
        if (safety.devCodeMode) {
            sb.append("\n[Dev/Code Mode Active]: Prefer surgical edit_file diffs, grep_files/glob_files inspection, exact file paths, and concise technical answers.");
        }
        if (store.isDeepThinkEnabled()) {
            sb.append("\n[Extended Thinking ON]: Reason carefully inside <think>...</think> tags before giving your crisp final answer.");
        }
        if (store.isDeepSearchEnabled()) {
            sb.append("\n[DeepSearch ON]: Use web_search and web_fetch across multiple sources to verify facts before answering, and include source URLs.");
        }
        AikoProject activeProj = store.getActiveProject();
        if (activeProj != null) {
            sb.append("\n\n[Active Project: ").append(activeProj.name).append("]\n");
            if (!activeProj.instructions.isEmpty()) sb.append("Instructions: ").append(activeProj.instructions).append('\n');
            if (!activeProj.knowledgeNotes.isEmpty()) sb.append("Project Knowledge: ").append(activeProj.knowledgeNotes).append('\n');
        }

        sb.append("\n\nAvailable Android OS, Harness, Code, Web, Delegation, Cron, Skill, Memory & MCP Tools (emit ONLY when needed, one JSON block per turn):\n")
          .append("```tool\n{\"tool\":\"read_ui_tree\"}\n```\n")
          .append("```tool\n{\"tool\":\"capture_screen\"}\n```\n")
          .append("```tool\n{\"tool\":\"launch_app\",\"package\":\"com.example.app\"}\n```\n")
          .append("```tool\n{\"tool\":\"find_and_click\",\"query\":\"Send\"}\n```\n")
          .append("```tool\n{\"tool\":\"find_and_type\",\"query\":\"Message\",\"text\":\"Namaste\"}\n```\n")
          .append("```tool\n{\"tool\":\"scroll_ui\",\"direction\":\"forward\"}\n```\n")
          .append("```tool\n{\"tool\":\"tap_xy\",\"x\":360,\"y\":640}\n```\n")
          .append("```tool\n{\"tool\":\"long_press_xy\",\"x\":360,\"y\":640}\n```\n")
          .append("```tool\n{\"tool\":\"wait_for_settle\",\"ms\":1500}\n```\n")
          .append("```tool\n{\"tool\":\"swipe_xy\",\"x1\":360,\"y1\":1000,\"x2\":360,\"y2\":300,\"ms\":300}\n```\n")
          .append("```tool\n{\"tool\":\"type_text\",\"text\":\"hello\"}\n```\n")
          .append("```tool\n{\"tool\":\"press_key\",\"keycode\":4}\n```\n")
          .append("```tool\n{\"tool\":\"todo_write\",\"items\":[{\"title\":\"Step 1\",\"status\":\"in_progress\"},{\"title\":\"Step 2\",\"status\":\"pending\"}]}\n```\n")
          .append("```tool\n{\"tool\":\"list_files\"}\n```\n")
          .append("```tool\n{\"tool\":\"create_mini_app\",\"id\":\"my_app\",\"name\":\"My App\",\"description\":\"Short desc\",\"html\":\"<!doctype html>...\"}\n```\n")
          .append("```tool\n{\"tool\":\"note_write\",\"title\":\"Note Title\",\"body\":\"Note text\",\"isTodo\":false}\n```\n")
          .append("```tool\n{\"tool\":\"note_list\"}\n```\n")
          .append("```tool\n{\"tool\":\"glob_files\",\"pattern\":\"*.kt\"}\n```\n")
          .append("```tool\n{\"tool\":\"grep_files\",\"pattern\":\"TODO\"}\n```\n")
          .append("```tool\n{\"tool\":\"read_file\",\"name\":\"notes.txt\"}\n```\n")
          .append("```tool\n{\"tool\":\"write_file\",\"name\":\"notes.txt\",\"content\":\"hello\"}\n```\n")
          .append("```tool\n{\"tool\":\"edit_file\",\"name\":\"notes.txt\",\"old_text\":\"hello\",\"new_text\":\"world\"}\n```\n")
          .append("```tool\n{\"tool\":\"delete_file\",\"name\":\"notes.txt\"}\n```\n")
          .append("```tool\n{\"tool\":\"restore_checkpoint\",\"id\":\"cp_xxxx\"}\n```\n")
          .append("```tool\n{\"tool\":\"run_shell\",\"cmd\":\"ls -la\"}\n```\n")
          .append("```tool\n{\"tool\":\"web_search\",\"query\":\"latest android compose release\"}\n```\n")
          .append("```tool\n{\"tool\":\"web_fetch\",\"url\":\"https://example.com\"}\n```\n")
          .append("```tool\n{\"tool\":\"delegate_bot\",\"handle\":\"@coder\",\"task\":\"Review this logic\"}\n```\n")
          .append("```tool\n{\"tool\":\"delegate_parallel\",\"tasks\":[{\"handle\":\"@researcher\",\"task\":\"Research A\"},{\"handle\":\"@coder\",\"task\":\"Draft B\"}]}\n```\n")
          .append("```tool\n{\"tool\":\"ask_user\",\"question\":\"Which option do you prefer?\",\"options\":[\"Option A\",\"Option B\"]}\n```\n")
          .append("```tool\n{\"tool\":\"schedule_routine\",\"title\":\"Daily Digest\",\"prompt\":\"Summarize workspace updates\",\"interval_minutes\":1440}\n```\n")
          .append("```tool\n{\"tool\":\"save_skill\",\"name\":\"skill_name\",\"trigger\":\"when user asks X\",\"procedure\":\"step 1...\"}\n```\n")
          .append("```tool\n{\"tool\":\"list_skills\"}\n```\n")
          .append("```tool\n{\"tool\":\"save_memory\",\"category\":\"Fact\",\"title\":\"Title\",\"content\":\"Detail\"}\n```\n")
          .append("```tool\n{\"tool\":\"search_memory\",\"query\":\"topic\"}\n```\n")
          .append("```tool\n{\"tool\":\"search_sessions\",\"query\":\"keyword\"}\n```\n")
          .append("```tool\n{\"tool\":\"mcp_call\",\"url\":\"https://mcp.example/rpc\",\"token\":\"\",\"name\":\"tool_name\",\"args\":{}}\n```\n")
          .append("After a tool returns an observation, continue reasoning or give your final concise answer.");

        List<McpServerConfig> mcps = store.getMcpServers();
        if (!mcps.isEmpty()) {
            sb.append("\n\nConfigured MCP Servers:\n");
            for (McpServerConfig mc : mcps) {
                sb.append("- ").append(mc.name).append(" -> ").append(mc.endpointUrl).append('\n');
            }
        }

        if (appContext != null) {
            String ctxBundle = AikoSecurityGuard.buildSafeContextBundle(appContext);
            if (!ctxBundle.isEmpty()) {
                sb.append("\n\nWorkspace Identity & Context Files:").append(ctxBundle);
            }
        }

        List<StandingRule> rules = store.getRules();
        StringBuilder ruleBlock = new StringBuilder();
        for (StandingRule r : rules) {
            if (r.enabled) {
                ruleBlock.append("- ").append(r.title).append(": ").append(r.instruction).append('\n');
            }
        }
        if (ruleBlock.length() > 0) {
            sb.append("\n\nActive Standing Rules:\n").append(ruleBlock);
        }

        // Auto-inject top matching self-improving Procedural Skills via C++17 BM25
        List<AgentSkill> skills = store.getAgentSkills();
        if (!skills.isEmpty()) {
            String[] sDocs = new String[skills.size()];
            for (int i = 0; i < skills.size(); i++) {
                sDocs[i] = skills.get(i).name + " " + skills.get(i).triggerHint + " " + skills.get(i).procedure;
            }
            int[] topSkills = AikoNativeCore.rankMemoriesBm25(userPrompt, sDocs, 3);
            if (topSkills.length > 0) {
                sb.append("\n\nLearned Reusable Skills (BM25 C++17):\n");
                for (int idx : topSkills) {
                    if (idx >= 0 && idx < skills.size()) {
                        AgentSkill sk = skills.get(idx);
                        sb.append("- [").append(sk.name).append("] (").append(sk.triggerHint).append("): ")
                          .append(sk.procedure).append('\n');
                    }
                }
            }
        }

        List<MemoryEntry> mems = store.getMemories();
        if (!mems.isEmpty()) {
            String[] docs = new String[mems.size()];
            for (int i = 0; i < mems.size(); i++) {
                docs[i] = mems.get(i).title + " " + mems.get(i).content;
            }
            int[] topIdx = AikoNativeCore.rankMemoriesBm25(userPrompt, docs, 4);
            if (topIdx.length > 0) {
                sb.append("\n\nRelevant Companion Memory (BM25 C++17):\n");
                for (int idx : topIdx) {
                    if (idx >= 0 && idx < mems.size()) {
                        MemoryEntry m = mems.get(idx);
                        sb.append("- ").append(m.title).append(": ").append(m.content).append('\n');
                    }
                }
            }
        }
        return sb.toString();
    }

    public List<ChatMessage> compactMessages(BotProfile bot, List<ChatMessage> messages, int tokenBudget) {
        if (messages == null || messages.size() <= 6) {
            return messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        }
        int[] estTokens = new int[messages.size()];
        for (int i = 0; i < messages.size(); i++) {
            estTokens[i] = Math.max(8, messages.get(i).content.length() / 4);
        }
        int cut = AikoNativeCore.computeCompactionCutoff(estTokens, tokenBudget);
        if (cut <= 0 || cut >= messages.size() - 2) {
            return new ArrayList<>(messages);
        }
        StringBuilder summary = new StringBuilder("[Compacted Earlier Context — ")
            .append(cut).append(" messages condensed]:\n");
        for (int i = 0; i < cut; i++) {
            ChatMessage m = messages.get(i);
            String snippet = m.content.replace('\n', ' ').trim();
            if (snippet.length() > 140) snippet = snippet.substring(0, 140) + "...";
            summary.append("- ").append(m.isUser ? "User" : m.senderName).append(": ").append(snippet).append('\n');
        }
        List<ChatMessage> compacted = new ArrayList<>();
        compacted.add(new ChatMessage(
            "cmp_" + UUID.randomUUID().toString().substring(0, 8),
            bot.id, bot.name, bot.handle, false,
            summary.toString().trim(), bot.accentHex, false, System.currentTimeMillis()
        ));
        compacted.addAll(messages.subList(cut, messages.size()));
        return compacted;
    }

    public List<BotProfile> resolveGroupTargets(BotGroup group, String message) {
        AikoStorage store = AikoStorage.get();
        List<BotProfile> members = new ArrayList<>();
        for (String id : group.memberBotIds) {
            BotProfile b = store.getBot(id);
            if (b != null) members.add(b);
        }
        if (members.isEmpty()) return Collections.singletonList(store.getBot("aiko_core"));

        String lower = message.toLowerCase();
        List<BotProfile> mentioned = new ArrayList<>();
        for (BotProfile b : members) {
            if (lower.contains(b.handle.toLowerCase())) mentioned.add(b);
        }
        return mentioned.isEmpty() ? members : mentioned;
    }

    public ChatMessage executeTurn(
        Context appContext,
        BotProfile bot,
        List<ChatMessage> history,
        String userPrompt,
        TurnCallbacks callbacks,
        AtomicBoolean cancelled
    ) {
        return executeTurn(appContext, bot, history, userPrompt, null, callbacks, cancelled);
    }

    public ChatMessage executeTurn(
        Context appContext,
        BotProfile bot,
        List<ChatMessage> history,
        String userPrompt,
        String attachedImageB64,
        TurnCallbacks callbacks,
        AtomicBoolean cancelled
    ) {
        return executeTurnInternal(appContext, bot, history, userPrompt, attachedImageB64, callbacks, cancelled, 0);
    }

    private ChatMessage executeTurnInternal(
        Context appContext,
        BotProfile bot,
        List<ChatMessage> history,
        String userPrompt,
        String initialImageB64,
        TurnCallbacks callbacks,
        AtomicBoolean cancelled,
        int depth
    ) {
        AikoStorage store = AikoStorage.get();
        LlmProviderConfig cfg = resolveConfig(bot, store);

        // Auto-compact long histories via C++17 token budget cutoff
        List<ChatMessage> workingHistory = compactMessages(bot, history, 3200);
        String currentPrompt = expandContextReferences(appContext, bot.name, userPrompt);
        String pendingVisionJpeg = initialImageB64;
        String finalReply = "";
        JSONArray executedSteps = new JSONArray();

        try {
            String sys = buildSystemPrompt(appContext, bot, currentPrompt);

            // Up to 10 autonomous ReAct + Vision + Harness + Code + Delegation + Skill + MCP steps
            for (int step = 0; step < 10; step++) {
                if (cancelled != null && cancelled.get()) break;

                String imageForStep = pendingVisionJpeg;
                pendingVisionJpeg = null;

                LlmClient.LlmTurnResult turn = completeWithFailover(
                    store, cfg, sys, workingHistory, currentPrompt, imageForStep, callbacks, cancelled, depth
                );
                String response = turn.text;
                if (!response.isEmpty()) finalReply = response;

                List<LlmClient.NativeToolCall> callsToRun = new ArrayList<>(turn.toolCalls);
                if (callsToRun.isEmpty()) {
                    Matcher m = TOOL_BLOCK.matcher(response);
                    if (m.find()) {
                        JSONObject toolJson = new JSONObject(m.group(1));
                        String tName = toolJson.optString("tool", "");
                        if (!tName.isEmpty()) {
                            callsToRun.add(new LlmClient.NativeToolCall("regex_" + step, tName, toolJson));
                        }
                    }
                }

                if (callsToRun.isEmpty()) {
                    break;
                }

                StringBuilder obsBundle = new StringBuilder();
                StringBuilder callSummary = new StringBuilder();
                for (LlmClient.NativeToolCall call : callsToRun) {
                    String toolName = call.name;
                    String argPreview = summarizeToolArgs(call.arguments);
                    long t0 = System.currentTimeMillis();
                    if (callbacks != null && depth == 0) {
                        callbacks.onToolStatus(argPreview.isEmpty() ? toolName : (toolName + " · " + argPreview));
                        callbacks.onToolStep(toolName, argPreview, "running", "", 0L);
                    }
                    String observation;
                    if ("capture_screen".equals(toolName)) {
                        String b64 = VirtualDisplayController.get().captureScreenBase64Jpeg(appContext);
                        if (b64 != null && !b64.isEmpty()) {
                            pendingVisionJpeg = b64;
                            observation = "Captured Virtual Display screenshot (540px JPEG attached to this turn for visual inspection).";
                        } else {
                            observation = "Screenshot capture unavailable (ensure Virtual Display or Shizuku is active).";
                        }
                    } else {
                        observation = executeToolWithGuardrails(appContext, bot, toolName, call.arguments, callbacks, cancelled, depth);
                    }
                    long durMs = Math.max(1L, System.currentTimeMillis() - t0);
                    String obsLow = observation == null ? "" : observation.toLowerCase();
                    String stepStatus = (obsLow.startsWith("blocked") || obsLow.startsWith("denied"))
                        ? "blocked"
                        : ((obsLow.startsWith("error") || obsLow.contains("failed") || obsLow.contains("unavailable")) ? "error" : "ok");
                    String obsShort = observation == null ? "" : observation.replace("\n", " ").trim();
                    if (obsShort.length() > 140) obsShort = obsShort.substring(0, 140) + "…";
                    if (depth == 0) {
                        try {
                            JSONObject stepObj = new JSONObject();
                            stepObj.put("tool", toolName);
                            stepObj.put("args", argPreview);
                            stepObj.put("status", stepStatus);
                            stepObj.put("result", obsShort);
                            stepObj.put("ms", durMs);
                            executedSteps.put(stepObj);
                        } catch (Throwable ignored) {}
                        if (callbacks != null) {
                            callbacks.onToolStep(toolName, argPreview, stepStatus, obsShort, durMs);
                        }
                    }
                    obsBundle.append("[Tool Observation: ").append(toolName).append("]\n").append(observation).append("\n\n");
                    callSummary.append("Called ").append(toolName).append("(").append(call.arguments.toString()).append(")\n");
                }
                if (callbacks != null && depth == 0) callbacks.onToolStatus("");

                workingHistory.add(new ChatMessage(
                    "tmp_u_" + step, "user", "You", "@you", true, currentPrompt, 0xFF4F8CFFL, false, System.currentTimeMillis()
                ));
                String assistantStepMsg = response.isEmpty() ? callSummary.toString().trim() : response;
                workingHistory.add(new ChatMessage(
                    "tmp_a_" + step, bot.id, bot.name, bot.handle, false, assistantStepMsg, bot.accentHex, false, System.currentTimeMillis()
                ));
                currentPrompt = obsBundle.toString().trim()
                    + "\nContinue if another step is needed, or provide the final concise response.";
            }

            if (depth == 0) {
                autoDistillCompanionMemoryAsync(store, cfg, userPrompt, finalReply);
            }
            String bodyOut = finalReply.isEmpty() ? "(Empty response)" : finalReply;
            if (depth == 0 && executedSteps.length() > 0) {
                bodyOut = "<aiko_steps>" + executedSteps.toString() + "</aiko_steps>\n" + bodyOut;
            }
            return new ChatMessage(
                "msg_" + UUID.randomUUID().toString().substring(0, 8),
                bot.id, bot.name, bot.handle, false,
                bodyOut,
                bot.accentHex, false, System.currentTimeMillis()
            );
        } catch (Throwable t) {
            return new ChatMessage(
                "err_" + UUID.randomUUID().toString().substring(0, 8),
                bot.id, bot.name, bot.handle, false,
                t.getMessage() != null ? t.getMessage() : "Request failed",
                bot.accentHex, true, System.currentTimeMillis()
            );
        }
    }

    private static String summarizeToolArgs(JSONObject args) {
        if (args == null || args.length() == 0) return "";
        String[] keys = new String[]{"package", "query", "text", "url", "cmd", "path", "title", "direction", "keycode"};
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            if (args.has(k)) {
                String v = String.valueOf(args.opt(k)).replace("\n", " ").trim();
                if (!v.isEmpty()) {
                    if (v.length() > 42) v = v.substring(0, 42) + "…";
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(v);
                }
            }
        }
        if (sb.length() == 0 && args.has("x") && args.has("y")) {
            sb.append("(").append(args.optInt("x")).append(",").append(args.optInt("y")).append(")");
        }
        return sb.toString();
    }

    private String evaluateHooks(String phase, BotProfile bot, String toolName, String argsRaw) {
        AikoStorage store = AikoStorage.get();
        String haystack = (toolName + " " + argsRaw).toLowerCase();
        for (AgentHook h : store.getAgentHooks()) {
            if (!h.enabled || !phase.equalsIgnoreCase(h.phase)) continue;
            if (h.toolPattern.isEmpty()) continue;
            boolean matched = false;
            try {
                matched = Pattern.compile(h.toolPattern, Pattern.CASE_INSENSITIVE).matcher(haystack).find();
            } catch (Throwable ignored) {
                matched = haystack.contains(h.toolPattern.toLowerCase());
            }
            if (!matched) continue;
            if ("BLOCK".equalsIgnoreCase(h.action)) {
                store.recordAudit(bot.name, "HOOK_BLOCK:" + toolName, h.toolPattern, "BLOCKED");
                return "BLOCKED by " + phase + " hook (" + h.toolPattern + "): "
                    + (h.message.isEmpty() ? "Disallowed by user hook." : h.message);
            } else {
                store.recordAudit(bot.name, "HOOK_LOG:" + toolName, h.message.isEmpty() ? h.toolPattern : h.message, "LOGGED");
            }
        }
        return null;
    }

    private String executeToolWithGuardrails(
        Context ctx, BotProfile bot, String toolName, JSONObject args,
        TurnCallbacks callbacks, AtomicBoolean cancelled, int depth
    ) {
        AikoStorage store = AikoStorage.get();
        SafetyConfig safety = store.getSafetyConfig();
        VirtualDisplayController vd = VirtualDisplayController.get();
        boolean isMutating = MUTATING_TOOLS.contains(toolName);

        // 1. PLAN Mode blocks all mutating tools
        if (store.getAgentMode() == AgentMode.PLAN && isMutating) {
            store.recordAudit(bot.name, "PLAN_MODE_GUARD", toolName, "BLOCKED");
            return "BLOCKED: Agent is in PLAN (read-only) mode. Present your plan and ask the user to switch to ACT or AUTO.";
        }

        // 2. PRE_TOOL Harness Hooks
        String preBlock = evaluateHooks("PRE_TOOL", bot, toolName, args.toString());
        if (preBlock != null) return preBlock;

        // 3. Financial app blocklist & per-app policy on launch_app
        if ("launch_app".equals(toolName)) {
            String pkg = args.optString("package", "").trim();
            if (safety.blockFinancialApps) {
                String low = pkg.toLowerCase();
                for (String kw : FINANCIAL_KEYWORDS) {
                    if (low.contains(kw)) {
                        store.recordAudit(bot.name, "BLOCK_FINANCIAL", pkg, "BLOCKED");
                        return "BLOCKED by Safety Guardrail: Financial app (" + pkg + ") is restricted.";
                    }
                }
            }
            AppPolicyMode policy = store.getAppPolicy(pkg);
            if (policy == AppPolicyMode.BLOCK) {
                store.recordAudit(bot.name, "APP_POLICY", pkg, "BLOCKED");
                return "BLOCKED by Per-App Policy for " + pkg;
            }
        }

        // 4. Block dangerous shell commands before approval
        if ("run_shell".equals(toolName)) {
            String cmdLow = args.optString("cmd", "").toLowerCase();
            for (String bad : DANGEROUS_SHELL_PATTERNS) {
                if (cmdLow.contains(bad)) {
                    store.recordAudit(bot.name, "BLOCK_SHELL", cmdLow, "BLOCKED");
                    return "BLOCKED by Safety Guardrail: Destructive shell command denied.";
                }
            }
        }

        // 5. Approval Gate: ACT asks on all mutating; ACCEPT_EDITS auto-approves workspace files; AUTO auto-approves non-blocked
        AgentMode curMode = store.getAgentMode();
        boolean autoApprovedFile = (curMode == AgentMode.ACCEPT_EDITS && FILE_MUTATING_TOOLS.contains(toolName));
        boolean needsApproval = isMutating && safety.confirmPhoneActions
            && curMode != AgentMode.AUTO && !autoApprovedFile && callbacks != null;

        if (needsApproval) {
            ApprovalRequest req = new ApprovalRequest(
                "apr_" + UUID.randomUUID().toString().substring(0, 8),
                bot.name, toolName, args.toString()
            );
            try {
                boolean approved = Boolean.TRUE.equals(callbacks.requestApproval(req).get());
                store.recordAudit(bot.name, "TOOL_APPROVAL:" + toolName, args.toString(), approved ? "APPROVED" : "DENIED");
                if (!approved) return "DENIED by user approval guardrail.";
            } catch (Throwable t) {
                return "Approval interrupted: " + t.getMessage();
            }
        }

        String result;
        switch (toolName) {
            case "read_ui_tree": {
                String tree = AikoAccessibilityService.capturePrunedUiTree(60);
                result = tree.isEmpty() ? "Accessibility UI tree empty (verify Aiko Accessibility is ON)." : tree;
                break;
            }
            case "launch_app":
                result = vd.launchAppOnVirtualDisplay(ctx, args.optString("package", ""));
                break;
            case "find_and_click":
                result = AikoAccessibilityService.findAndClick(args.optString("query", ""));
                break;
            case "find_and_type":
                result = AikoAccessibilityService.findAndSetText(args.optString("query", ""), args.optString("text", ""));
                break;
            case "scroll_ui":
                result = AikoAccessibilityService.scrollUi(args.optString("direction", "forward"));
                break;
            case "long_press_xy":
                result = vd.dispatchLongPress(args.optInt("x", 360), args.optInt("y", 640), args.optInt("ms", 750));
                break;
            case "wait_for_settle":
                result = vd.waitForScreenSettle(args.optInt("ms", 1500));
                break;
            case "tap_xy":
                result = vd.dispatchTap(args.optInt("x", 360), args.optInt("y", 640));
                break;
            case "swipe_xy":
                result = vd.dispatchSwipe(
                    args.optInt("x1", 360), args.optInt("y1", 900),
                    args.optInt("x2", 360), args.optInt("y2", 300),
                    args.optInt("ms", 300)
                );
                break;
            case "type_text":
                result = vd.dispatchText(ctx, args.optString("text", ""));
                break;
            case "press_key":
                result = vd.dispatchKeyEvent(args.optInt("keycode", 4));
                break;
            case "todo_write":
                result = updateTodoList(args.optJSONArray("items"));
                break;
            case "list_files":
                result = listWorkspaceFiles(ctx);
                break;
            case "glob_files":
                result = globWorkspaceFiles(ctx, args.optString("pattern", "*"));
                break;
            case "grep_files":
                result = grepWorkspaceFiles(ctx, args.optString("pattern", ""));
                break;
            case "read_file":
                result = readWorkspaceFile(ctx, args.optString("name", ""));
                break;
            case "write_file":
                result = writeWorkspaceFile(ctx, bot.name, args.optString("name", ""), args.optString("content", ""));
                break;
            case "edit_file":
                result = editWorkspaceFile(
                    ctx, bot.name,
                    args.optString("name", ""),
                    args.optString("old_text", ""),
                    args.optString("new_text", "")
                );
                break;
            case "delete_file":
                result = deleteWorkspaceFile(ctx, bot.name, args.optString("name", ""));
                break;
            case "restore_checkpoint":
                result = restoreWorkspaceCheckpoint(ctx, bot.name, args.optString("id", ""));
                break;
            case "run_shell":
                result = runWorkspaceShell(ctx, bot.name, args.optString("cmd", ""));
                break;
            case "web_search":
                result = searchWeb(bot.name, args.optString("query", ""));
                break;
            case "web_fetch":
                result = fetchWebPage(bot.name, args.optString("url", ""));
                break;
            case "delegate_bot":
                result = delegateToSubBot(ctx, bot, args.optString("handle", ""), args.optString("task", ""), callbacks, cancelled, depth);
                break;
            case "delegate_parallel":
                result = delegateParallel(ctx, bot, args.optJSONArray("tasks"), callbacks, cancelled, depth);
                break;
            case "ask_user": {
                if (callbacks == null) {
                    result = "Interactive ask_user unavailable in background mode; proceed with best judgment.";
                } else {
                    String q = args.optString("question", "").trim();
                    JSONArray optsArr = args.optJSONArray("options");
                    List<String> opts = new ArrayList<>();
                    if (optsArr != null) {
                        for (int i = 0; i < optsArr.length(); i++) {
                            String v = optsArr.optString(i, "").trim();
                            if (!v.isEmpty()) opts.add(v);
                        }
                    }
                    if (opts.isEmpty()) { opts.add("Proceed"); opts.add("Cancel"); }
                    UserQuestionRequest uq = new UserQuestionRequest(
                        "ask_" + UUID.randomUUID().toString().substring(0, 8), bot.name, q, opts
                    );
                    try {
                        CompletableFuture<String> fut = callbacks.requestUserQuestion(uq);
                        result = (fut == null) ? "User question skipped." : ("User selected: " + fut.get());
                    } catch (Throwable t) {
                        result = "User question interrupted: " + t.getMessage();
                    }
                }
                break;
            }
            case "schedule_routine": {
                String rTitle = args.optString("title", "Scheduled Task").trim();
                String rPrompt = args.optString("prompt", "").trim();
                int interval = Math.max(15, args.optInt("interval_minutes", 60));
                if (rPrompt.isEmpty()) {
                    result = "Missing prompt for schedule_routine.";
                } else {
                    store.addRoutine(new RoutineItem(
                        "rtn_" + UUID.randomUUID().toString().substring(0, 8),
                        rTitle, rPrompt, interval, true, 0L
                    ));
                    RoutineScheduler.start(ctx);
                    store.recordAudit(bot.name, "SCHEDULE_ROUTINE", rTitle + " (" + interval + "m)", "EXECUTED");
                    result = "Scheduled autonomous routine \"" + rTitle + "\" every " + interval + " min via WorkManager.";
                }
                break;
            }
            case "save_skill": {
                String sName = args.optString("name", "").trim();
                String sTrig = args.optString("trigger", "").trim();
                String sProc = args.optString("procedure", "").trim();
                String skThreat = AikoSecurityGuard.scanForPromptInjection(sName + " " + sTrig + " " + sProc);
                if (skThreat != null) {
                    store.recordAudit(bot.name, "BLOCK_SKILL_INJECTION", sName, "BLOCKED");
                    result = "BLOCKED by Security Guard: " + skThreat;
                } else if (sName.isEmpty() || sProc.isEmpty()) {
                    result = "Skill name and procedure are required.";
                } else {
                    store.upsertAgentSkill(new AgentSkill(
                        "sk_" + UUID.randomUUID().toString().substring(0, 8),
                        sName, sTrig, sProc, System.currentTimeMillis()
                    ));
                    store.recordAudit(bot.name, "SAVE_SKILL", sName, "EXECUTED");
                    result = "Saved reusable skill: " + sName;
                }
                break;
            }
            case "list_skills": {
                List<AgentSkill> sks = store.getAgentSkills();
                if (sks.isEmpty()) {
                    result = "(No saved skills yet)";
                } else {
                    StringBuilder sb = new StringBuilder();
                    for (AgentSkill sk : sks) {
                        sb.append("- ").append(sk.name).append(" [").append(sk.triggerHint).append("]: ")
                          .append(sk.procedure).append('\n');
                    }
                    result = sb.toString().trim();
                }
                break;
            }
            case "save_memory": {
                String mTitle = args.optString("title", "Saved Fact");
                String mContent = args.optString("content", "");
                String memThreat = AikoSecurityGuard.scanForPromptInjection(mTitle + " " + mContent);
                if (memThreat != null) {
                    store.recordAudit(bot.name, "BLOCK_MEM_INJECTION", mTitle, "BLOCKED");
                    result = "BLOCKED by Security Guard: " + memThreat;
                    break;
                }
                store.addMemory(new MemoryEntry(
                    "mem_" + UUID.randomUUID().toString().substring(0, 8),
                    args.optString("category", "Agent"),
                    args.optString("title", "Saved Fact"),
                    args.optString("content", ""),
                    false,
                    System.currentTimeMillis()
                ));
                result = "Saved to Companion Memory.";
                break;
            }
            case "search_memory": {
                String q = args.optString("query", "").trim();
                if (q.isEmpty()) {
                    result = "(No matching memories)";
                    break;
                }
                AikoDatabase db = AikoDatabase.get();
                List<String> ftsHits = db != null ? db.searchMemories(q, 6) : Collections.emptyList();
                if (!ftsHits.isEmpty()) {
                    result = String.join("\n", ftsHits);
                    break;
                }
                List<MemoryEntry> mems = store.getMemories();
                if (mems.isEmpty()) {
                    result = "(No matching memories)";
                } else {
                    String[] docs = new String[mems.size()];
                    for (int i = 0; i < mems.size(); i++) docs[i] = mems.get(i).title + " " + mems.get(i).content;
                    int[] idxs = AikoNativeCore.rankMemoriesBm25(q, docs, 5);
                    StringBuilder sb = new StringBuilder();
                    for (int idx : idxs) {
                        if (idx >= 0 && idx < mems.size()) {
                            MemoryEntry m = mems.get(idx);
                            sb.append("- [").append(m.category).append("] ").append(m.title).append(": ").append(m.content).append('\n');
                        }
                    }
                    result = sb.length() == 0 ? "(No matching memories)" : sb.toString().trim();
                }
                break;
            }
            case "search_sessions":
                result = searchPastSessions(args.optString("query", ""));
                break;
            case "mcp_call": {
                try {
                    String url = args.optString("url", "");
                    String token = args.optString("token", "");
                    String name = args.optString("name", "");
                    JSONObject mcpArgs = args.optJSONObject("args");
                    result = mcp.callTool(url, token, name, mcpArgs);
                    store.recordAudit(bot.name, "MCP_CALL", name + " @ " + url, "EXECUTED");
                } catch (Throwable t) {
                    result = "MCP call failed: " + t.getMessage();
                }
                break;
            }
            case "create_mini_app": {
                result = AikoMiniAppsEngine.get().createOrUpdateApp(
                    ctx,
                    args.optString("id", "custom_app"),
                    args.optString("name", "Custom App"),
                    args.optString("description", "Built by Aiko"),
                    args.optString("html", "<h1>Hello Aiko</h1>")
                );
                store.recordAudit(bot.name, "MINI_APP", args.optString("name", "Custom App"), "EXECUTED");
                break;
            }
            case "note_write": {
                AikoWorkspaceEngine.NoteItem ni = AikoWorkspaceEngine.get().upsertNote(
                    ctx, "", args.optString("title", "Note"), args.optString("body", ""),
                    false, args.optBoolean("isTodo", false), false
                );
                result = "Saved note '" + ni.title + "' (" + ni.id + ").";
                break;
            }
            case "note_list": {
                List<AikoWorkspaceEngine.NoteItem> notes = AikoWorkspaceEngine.get().getNotes(ctx);
                if (notes.isEmpty()) {
                    result = "(No saved notes)";
                } else {
                    StringBuilder sb = new StringBuilder();
                    for (AikoWorkspaceEngine.NoteItem ni : notes) {
                        sb.append(ni.isTodo ? (ni.done ? "[x] " : "[ ] ") : "- ")
                          .append(ni.title).append(": ").append(ni.body).append('\n');
                    }
                    result = sb.toString().trim();
                }
                break;
            }
            default:
                result = "Unknown tool: " + toolName;
                break;
        }

        // 6. POST_TOOL Harness Hooks + Secret Redaction
        evaluateHooks("POST_TOOL", bot, toolName, args.toString());
        return AikoSecurityGuard.redactSecrets(result);
    }

    private String updateTodoList(JSONArray items) {
        if (items == null) return "Missing items array for todo_write.";
        List<AgentTodo> list = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            String title = o.optString("title", "").trim();
            if (title.isEmpty()) continue;
            String st = o.optString("status", "pending").trim().toLowerCase();
            if (!st.equals("pending") && !st.equals("in_progress") && !st.equals("completed")) st = "pending";
            list.add(new AgentTodo("td_" + i, title, st));
        }
        AikoStorage.get().setAgentTodos(list);
        return "Updated task tracker (" + list.size() + " items).";
    }

    private String searchPastSessions(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) return "Missing search query.";
        AikoDatabase db = AikoDatabase.get();
        if (db != null) {
            List<String> ftsHits = db.searchMessages(q, 10);
            if (!ftsHits.isEmpty()) return String.join("\n", ftsHits);
        }
        AikoStorage store = AikoStorage.get();
        StringBuilder sb = new StringBuilder();
        int hits = 0;
        for (BotProfile b : store.getBots()) {
            for (ChatMessage m : store.getDmMessages(b.id)) {
                if (m.content.toLowerCase().contains(q)) {
                    String snip = m.content.replace('\n', ' ');
                    if (snip.length() > 180) snip = snip.substring(0, 180) + "...";
                    sb.append("- [DM ").append(b.handle).append("] ").append(m.senderName).append(": ").append(snip).append('\n');
                    if (++hits >= 8) break;
                }
            }
            if (hits >= 8) break;
        }
        for (BotGroup g : store.getGroups()) {
            if (hits >= 10) break;
            for (ChatMessage m : store.getGroupMessages(g.id)) {
                if (m.content.toLowerCase().contains(q)) {
                    String snip = m.content.replace('\n', ' ');
                    if (snip.length() > 180) snip = snip.substring(0, 180) + "...";
                    sb.append("- [Group ").append(g.title).append("] ").append(m.senderName).append(": ").append(snip).append('\n');
                    if (++hits >= 10) break;
                }
            }
        }
        return hits == 0 ? "(No matching past session messages)" : sb.toString().trim();
    }

    private String delegateToSubBot(
        Context ctx, BotProfile caller, String handle, String task,
        TurnCallbacks callbacks, AtomicBoolean cancelled, int depth
    ) {
        if (depth >= 2) return "Delegation depth limit reached.";
        if (task == null || task.trim().isEmpty()) return "Missing task for sub-agent delegation.";
        AikoStorage store = AikoStorage.get();
        BotProfile target = null;
        String needle = handle == null ? "" : handle.trim().toLowerCase();
        for (BotProfile b : store.getBots()) {
            if (b.handle.equalsIgnoreCase(needle) || b.id.equalsIgnoreCase(needle) || b.name.equalsIgnoreCase(needle)) {
                target = b;
                break;
            }
        }
        if (target == null) return "Sub-agent not found: " + handle;
        store.recordAudit(caller.name, "DELEGATE_BOT", target.handle + ": " + task, "EXECUTED");
        ChatMessage res = executeTurnInternal(ctx, target, Collections.emptyList(), task, null, callbacks, cancelled, depth + 1);
        return "[" + target.name + " " + target.handle + "]:\n" + res.content;
    }

    private String searchWeb(String actor, String query) {
        if (query == null || query.trim().isEmpty()) return "Missing search query.";
        try {
            String encoded = URLEncoder.encode(query.trim(), "UTF-8");
            Request req = new Request.Builder()
                .url("https://html.duckduckgo.com/html/?q=" + encoded)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                .get()
                .build();
            try (Response resp = webHttp.newCall(req).execute()) {
                String html = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) return "Search HTTP " + resp.code();
                Matcher m = DDG_RESULT.matcher(html);
                StringBuilder sb = new StringBuilder();
                int count = 0;
                while (m.find() && count < 6) {
                    String href = m.group(1);
                    String title = m.group(2).replaceAll("<[^>]+>", "").replaceAll("\\s+", " ").trim();
                    sb.append(count + 1).append(". ").append(title).append("\n   ").append(href).append('\n');
                    count++;
                }
                AikoStorage.get().recordAudit(actor, "WEB_SEARCH", query, "EXECUTED");
                return count == 0 ? "No search results parsed for: " + query : sb.toString().trim();
            }
        } catch (Throwable t) {
            return "Web search failed: " + t.getMessage();
        }
    }

    private String fetchWebPage(String actor, String url) {
        if (url == null || (!url.startsWith("https://") && !url.startsWith("http://"))) {
            return "Invalid URL (must start with http:// or https://).";
        }
        try {
            Request req = new Request.Builder()
                .url(url.trim())
                .header("User-Agent", "AikoAgentOS/1.0 (Android)")
                .get()
                .build();
            try (Response resp = webHttp.newCall(req).execute()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) return "HTTP " + resp.code() + " fetching " + url;
                String cleaned = raw
                    .replaceAll("(?is)<script.*?</script>", " ")
                    .replaceAll("(?is)<style.*?</style>", " ")
                    .replaceAll("<[^>]+>", " ")
                    .replaceAll("\\s+", " ")
                    .trim();
                AikoStorage.get().recordAudit(actor, "WEB_FETCH", url, "EXECUTED");
                return cleaned.length() > 3800 ? cleaned.substring(0, 3800) + "...(truncated)" : cleaned;
            }
        } catch (Throwable t) {
            return "Web fetch failed: " + t.getMessage();
        }
    }

    private String runWorkspaceShell(Context ctx, String actor, String cmd) {
        if (cmd == null || cmd.trim().isEmpty()) return "Empty shell command.";
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", cmd);
            pb.directory(workspaceDir(ctx));
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null && out.length() < 3500) {
                    out.append(line).append('\n');
                }
            }
            proc.waitFor(15, TimeUnit.SECONDS);
            AikoStorage.get().recordAudit(actor, "RUN_SHELL", cmd, "EXECUTED");
            String res = out.toString().trim();
            return res.isEmpty() ? "(exit=" + proc.exitValue() + ")" : res;
        } catch (Throwable t) {
            return "Shell execution failed: " + t.getMessage();
        }
    }

    private File workspaceDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "aiko_workspace");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private String sanitizeName(String raw) {
        if (raw == null) return "";
        return raw.replace("..", "").replace("/", "_").replace("\\", "_").trim();
    }

    private void saveCheckpointIfExists(Context ctx, String safeName, String label) {
        File f = new File(workspaceDir(ctx), safeName);
        if (!f.exists() || !f.isFile()) return;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] data = new byte[(int) Math.min(f.length(), 65536)];
            int n = fis.read(data);
            String prev = n <= 0 ? "" : new String(data, 0, n, StandardCharsets.UTF_8);
            AikoStorage.get().addCheckpoint(new WorkspaceCheckpoint(
                "cp_" + UUID.randomUUID().toString().substring(0, 8),
                label, safeName, prev, System.currentTimeMillis()
            ));
        } catch (Throwable ignored) {}
    }

    private String listWorkspaceFiles(Context ctx) {
        File[] files = workspaceDir(ctx).listFiles();
        if (files == null || files.length == 0) return "(Workspace empty)";
        StringBuilder sb = new StringBuilder();
        for (File f : files) {
            sb.append("- ").append(f.getName()).append(" (").append(f.length()).append(" bytes)\n");
        }
        return sb.toString().trim();
    }

    private String globWorkspaceFiles(Context ctx, String pattern) {
        File[] files = workspaceDir(ctx).listFiles();
        if (files == null || files.length == 0) return "(Workspace empty)";
        String regex = "^" + Pattern.quote(pattern == null ? "*" : pattern)
            .replace("\\*", "\\E.*\\Q").replace("\\?", "\\E.\\Q") + "$";
        Pattern p = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
        StringBuilder sb = new StringBuilder();
        for (File f : files) {
            if (p.matcher(f.getName()).matches()) {
                sb.append("- ").append(f.getName()).append(" (").append(f.length()).append(" B)\n");
            }
        }
        return sb.length() == 0 ? "(No files matching " + pattern + ")" : sb.toString().trim();
    }

    private String grepWorkspaceFiles(Context ctx, String pattern) {
        if (pattern == null || pattern.trim().isEmpty()) return "Missing grep pattern.";
        File[] files = workspaceDir(ctx).listFiles();
        if (files == null || files.length == 0) return "(Workspace empty)";
        Pattern p;
        try {
            p = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
        } catch (Throwable t) {
            p = Pattern.compile(Pattern.quote(pattern), Pattern.CASE_INSENSITIVE);
        }
        StringBuilder sb = new StringBuilder();
        int matches = 0;
        for (File f : files) {
            if (!f.isFile() || f.length() > 131072) continue;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                String line;
                int ln = 0;
                while ((line = br.readLine()) != null) {
                    ln++;
                    if (p.matcher(line).find()) {
                        sb.append(f.getName()).append(':').append(ln).append(": ").append(line.trim()).append('\n');
                        if (++matches >= 40) break;
                    }
                }
            } catch (Throwable ignored) {}
            if (matches >= 40) break;
        }
        return matches == 0 ? "(No matches for " + pattern + ")" : sb.toString().trim();
    }

    private String readWorkspaceFile(Context ctx, String name) {
        String safe = sanitizeName(name);
        if (safe.isEmpty()) return "Missing file name.";
        File f = new File(workspaceDir(ctx), safe);
        if (!f.exists()) return "File not found: " + safe;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] data = new byte[(int) Math.min(f.length(), 32768)];
            int n = fis.read(data);
            return n <= 0 ? "" : new String(data, 0, n, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "Read failed: " + t.getMessage();
        }
    }

    private String writeWorkspaceFile(Context ctx, String actor, String name, String content) {
        String safe = sanitizeName(name);
        if (safe.isEmpty()) return "Missing file name.";
        saveCheckpointIfExists(ctx, safe, "Before write_file");
        File f = new File(workspaceDir(ctx), safe);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            AikoStorage.get().recordAudit(actor, "WRITE_FILE", safe, "EXECUTED");
            return "Wrote " + safe + " (" + f.length() + " bytes)";
        } catch (Throwable t) {
            return "Write failed: " + t.getMessage();
        }
    }

    private String editWorkspaceFile(Context ctx, String actor, String name, String oldText, String newText) {
        String safe = sanitizeName(name);
        if (safe.isEmpty() || oldText == null || oldText.isEmpty()) return "Missing file name or old_text.";
        File f = new File(workspaceDir(ctx), safe);
        if (!f.exists()) return "File not found: " + safe;
        try {
            String current = readWorkspaceFile(ctx, safe);
            int idx = current.indexOf(oldText);
            if (idx < 0) return "edit_file failed: old_text not found in " + safe;
            saveCheckpointIfExists(ctx, safe, "Before edit_file");
            String updated = current.substring(0, idx) + (newText == null ? "" : newText) + current.substring(idx + oldText.length());
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(updated.getBytes(StandardCharsets.UTF_8));
            }
            AikoStorage.get().recordAudit(actor, "EDIT_FILE", safe, "EXECUTED");
            return "Edited " + safe + " (checkpoint saved).";
        } catch (Throwable t) {
            return "edit_file failed: " + t.getMessage();
        }
    }

    private String deleteWorkspaceFile(Context ctx, String actor, String name) {
        String safe = sanitizeName(name);
        if (safe.isEmpty()) return "Missing file name.";
        File f = new File(workspaceDir(ctx), safe);
        if (!f.exists()) return "File not found: " + safe;
        saveCheckpointIfExists(ctx, safe, "Before delete_file");
        boolean ok = f.delete();
        AikoStorage.get().recordAudit(actor, "DELETE_FILE", safe, ok ? "EXECUTED" : "FAILED");
        return ok ? "Deleted " + safe + " (checkpoint saved)." : "Failed to delete " + safe;
    }

    public String restoreWorkspaceCheckpoint(Context ctx, String actor, String checkpointId) {
        AikoStorage store = AikoStorage.get();
        WorkspaceCheckpoint cp = (checkpointId == null || checkpointId.trim().isEmpty())
            ? (store.getCheckpoints().isEmpty() ? null : store.getCheckpoints().get(0))
            : store.getCheckpointById(checkpointId.trim());
        if (cp == null) return "Checkpoint not found.";
        File f = new File(workspaceDir(ctx), cp.fileName);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(cp.backupContent.getBytes(StandardCharsets.UTF_8));
            store.recordAudit(actor, "RESTORE_CHECKPOINT", cp.fileName + " (" + cp.id + ")", "EXECUTED");
            return "Restored " + cp.fileName + " from checkpoint " + cp.id + ".";
        } catch (Throwable t) {
            return "Restore failed: " + t.getMessage();
        }
    }

    private LlmClient.LlmTurnResult completeWithFailover(
        AikoStorage store, LlmProviderConfig primary, String sys, List<ChatMessage> history,
        String prompt, String imageB64, TurnCallbacks callbacks, AtomicBoolean cancelled, int depth
    ) throws Exception {
        List<LlmProviderConfig> candidates = new ArrayList<>();
        if (primary != null) candidates.add(primary);
        for (LlmProviderConfig alt : store.getLlmConfigs()) {
            if (primary == null || !alt.id.equals(primary.id)) {
                if (alt.apiKey != null && !alt.apiKey.isEmpty()) candidates.add(alt);
            }
        }
        Exception lastErr = null;
        for (int i = 0; i < candidates.size(); i++) {
            LlmProviderConfig c = candidates.get(i);
            try {
                if (i > 0 && callbacks != null && depth == 0) {
                    callbacks.onToolStatus("Failover -> " + c.name);
                }
                LlmClient.LlmTurnResult turn = llm.streamCompleteWithTools(
                    c, sys, history, prompt, imageB64, true,
                    (chunk, acc) -> {
                        if (callbacks != null && depth == 0) callbacks.onStreamDelta(acc);
                    },
                    cancelled
                );
                long pToks = turn.promptTokens > 0L ? turn.promptTokens : Math.max(10L, (sys.length() + prompt.length()) / 4L);
                long cToks = turn.completionTokens > 0L ? turn.completionTokens : Math.max(5L, turn.text.length() / 4L);
                store.recordTokenUsage(pToks, cToks);
                return turn;
            } catch (Exception e) {
                lastErr = e;
                if (cancelled != null && cancelled.get()) throw e;
            }
        }
        if (lastErr != null) throw lastErr;
        throw new IllegalStateException("No LLM provider configured. Open Models to add an API key.");
    }

    private String expandContextReferences(Context ctx, String actor, String prompt) {
        if (ctx == null || prompt == null || !prompt.contains("@")) return prompt;
        StringBuilder extra = new StringBuilder();
        Matcher fm = AT_FILE_REF.matcher(prompt);
        int count = 0;
        while (fm.find() && count < 3) {
            String fname = sanitizeName(fm.group(1));
            File f = new File(workspaceDir(ctx), fname);
            if (f.exists() && f.isFile()) {
                extra.append("\n\n[Attached @").append(fname).append("]:\n")
                     .append(readWorkspaceFile(ctx, fname));
                count++;
            }
        }
        Matcher um = AT_URL_REF.matcher(prompt);
        if (um.find()) {
            String url = um.group(1);
            extra.append("\n\n[Attached @").append(url).append("]:\n")
                 .append(fetchWebPage(actor, url));
        }
        return extra.length() == 0 ? prompt : (prompt + extra);
    }

    private String delegateParallel(
        Context ctx, BotProfile caller, JSONArray tasks,
        TurnCallbacks callbacks, AtomicBoolean cancelled, int depth
    ) {
        if (depth >= 2) return "Delegation depth limit reached.";
        if (tasks == null || tasks.length() == 0) return "Missing tasks array for delegate_parallel.";
        int limit = Math.min(3, tasks.length());
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            final String h = t.optString("handle", "@aiko");
            final String desc = t.optString("task", "");
            futures.add(parallelPool.submit(() -> delegateToSubBot(ctx, caller, h, desc, callbacks, cancelled, depth)));
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < futures.size(); i++) {
            try {
                sb.append(futures.get(i).get(45, TimeUnit.SECONDS)).append("\n\n");
            } catch (Throwable t) {
                sb.append("[Sub-agent #").append(i + 1).append(" failed: ").append(t.getMessage()).append("]\n\n");
            }
        }
        return sb.toString().trim();
    }

    private void autoDistillCompanionMemoryAsync(AikoStorage store, LlmProviderConfig cfg, String userPrompt, String assistantReply) {
        if (userPrompt == null || userPrompt.trim().length() < 16) return;
        if (AikoSecurityGuard.scanForPromptInjection(userPrompt) != null) return;
        if (cfg == null || cfg.apiKey == null || cfg.apiKey.trim().isEmpty()) return;

        final String uText = userPrompt.length() > 600 ? userPrompt.substring(0, 600) : userPrompt;
        final String aText = assistantReply == null ? "" : (assistantReply.length() > 400 ? assistantReply.substring(0, 400) : assistantReply);
        distillPool.execute(() -> {
            try {
                String extractorSys = "You are a strict personal memory distiller. Decide if the user's message reveals a durable personal fact, preference, ongoing project, or goal worth remembering long-term. "
                    + "Reply ONLY with compact JSON: {\"save\":true,\"category\":\"Preference|Project|Goal|Fact\",\"title\":\"3-6 word title\",\"content\":\"1 crisp sentence\"} "
                    + "or {\"save\":false} if ephemeral/small-talk.";
                String raw = llm.complete(cfg, extractorSys, Collections.emptyList(), "User: " + uText + "\nAssistant: " + aText);
                int s = raw.indexOf('{');
                int e = raw.lastIndexOf('}');
                if (s < 0 || e <= s) return;
                JSONObject obj = new JSONObject(raw.substring(s, e + 1));
                if (!obj.optBoolean("save", false)) return;
                String cat = obj.optString("category", "Companion").trim();
                String title = obj.optString("title", "").trim();
                String content = obj.optString("content", "").trim();
                if (title.isEmpty() || content.isEmpty()) return;
                if (AikoSecurityGuard.scanForPromptInjection(title + " " + content) != null) return;
                store.addMemory(new MemoryEntry(
                    "mem_" + UUID.randomUUID().toString().substring(0, 8),
                    cat, title, content, false, System.currentTimeMillis()
                ));
                store.addChronicleEntry(new ChronicleEntry(
                    "chr_" + UUID.randomUUID().toString().substring(0, 8),
                    cat, title + " — " + content, System.currentTimeMillis()
                ));
            } catch (Throwable ignored) {}
        });
    }

    private LlmProviderConfig resolveConfig(BotProfile bot, AikoStorage store) {
        if (!bot.linkedConfigId.isEmpty()) {
            for (LlmProviderConfig c : store.getLlmConfigs()) {
                if (c.id.equals(bot.linkedConfigId)) return c;
            }
        }
        return store.getActiveLlmConfig();
    }
}
