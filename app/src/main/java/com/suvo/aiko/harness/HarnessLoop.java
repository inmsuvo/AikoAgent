package com.suvo.aiko.harness;

import com.suvo.aiko.nativebridge.AikoNativeEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class HarnessLoop {

    public interface Listener {
        void onStateChanged();
        void onPendingApprovalsChanged(List<AgentModel.PendingApproval> pending);
    }

    private static final int DEFAULT_MAX_ITERATIONS = 16;
    private static final int SUBAGENT_MAX_ITERATIONS = 6;
    private static final int PROTECT_LAST_N = 12;

    private final MemoryStore memoryStore;
    private final SentinelPolicyEngine policyEngine;
    private final LlmRouter llmRouter;
    private final ToolRegistry toolRegistry;
    private final ExecutorService loopExecutor = Executors.newCachedThreadPool();
    private final ExecutorService toolPool = Executors.newFixedThreadPool(4);
    private final Map<String, CompletableFuture<AgentModel.ApprovalChoice>> approvalWaiters = new ConcurrentHashMap<>();
    private final Map<String, AgentModel.PendingApproval> pendingApprovals = new ConcurrentHashMap<>();
    private Listener listener;

    public HarnessLoop(
        MemoryStore memoryStore,
        SentinelPolicyEngine policyEngine,
        LlmRouter llmRouter,
        ToolRegistry toolRegistry
    ) {
        this.memoryStore = memoryStore;
        this.policyEngine = policyEngine;
        this.llmRouter = llmRouter;
        this.toolRegistry = toolRegistry;
        this.toolRegistry.setDelegationHandler(this::runSubagentDelegation);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public List<AgentModel.PendingApproval> getPendingApprovals() {
        return new ArrayList<>(pendingApprovals.values());
    }

    public void resolveApproval(String approvalId, AgentModel.ApprovalChoice choice) {
        AgentModel.PendingApproval item = pendingApprovals.remove(approvalId);
        if (item != null && choice == AgentModel.ApprovalChoice.ALWAYS_ALLOW) {
            policyEngine.addStandingRule(
                item.toolName,
                "*",
                AgentModel.PolicyDecision.ALLOW,
                "Always allow " + item.toolName
            );
        }
        CompletableFuture<AgentModel.ApprovalChoice> waiter = approvalWaiters.remove(approvalId);
        if (waiter != null) {
            waiter.complete(choice);
        }
        notifyApprovals();
    }

    public void sendUserMessageAsync(String botId, String userText, boolean useFastModel) {
        loopExecutor.execute(() -> runTurn(botId, userText, useFastModel, DEFAULT_MAX_ITERATIONS));
    }

    public String runTurn(String botId, String userText, boolean useFastModel, int maxIterations) {
        AgentModel.BotProfile bot = memoryStore.getBot(botId);
        memoryStore.appendMessage(new AgentModel.AgentMessage(botId, AgentModel.Role.USER, userText, null, null, null));
        notifyState();

        String lastReply = "";
        for (int iter = 0; iter < maxIterations; iter++) {
            List<AgentModel.AgentMessage> history = compactIfNeeded(botId, memoryStore.getMessages(botId));
            String systemPrompt = assembleSystemPrompt(bot, userText);

            LlmRouter.LlmResponse resp = llmRouter.invoke(
                memoryStore.getProviderConfig(),
                useFastModel,
                systemPrompt,
                history,
                toolRegistry.getOpenAiToolSchemas()
            );

            if (resp.error != null) {
                memoryStore.appendMessage(new AgentModel.AgentMessage(
                    botId, AgentModel.Role.ASSISTANT, resp.error, null, null, null
                ));
                memoryStore.recordAudit(botId, "llm_error", resp.error, "ERROR");
                notifyState();
                return resp.error;
            }

            memoryStore.appendMessage(new AgentModel.AgentMessage(
                botId, AgentModel.Role.ASSISTANT, resp.text, null, null, resp.toolCalls
            ));
            lastReply = resp.text;
            notifyState();

            if (resp.toolCalls.isEmpty()) {
                return lastReply;
            }

            List<String> results = executeToolBatch(botId, resp.toolCalls);
            for (int i = 0; i < resp.toolCalls.size(); i++) {
                AgentModel.ToolCall tc = resp.toolCalls.get(i);
                memoryStore.appendMessage(new AgentModel.AgentMessage(
                    botId, AgentModel.Role.TOOL, results.get(i), tc.id, tc.name, null
                ));
            }
            notifyState();
        }
        return lastReply.isEmpty() ? "Iteration budget reached." : lastReply;
    }

    private String runSubagentDelegation(String targetBotId, String instruction) {
        memoryStore.recordAudit(targetBotId, "delegate_task", instruction, "STARTED");
        String result = runTurn(targetBotId, "[Delegated Task] " + instruction, true, SUBAGENT_MAX_ITERATIONS);
        memoryStore.recordAudit(targetBotId, "delegate_task", instruction, "COMPLETED");
        return result;
    }

    private List<String> executeToolBatch(String botId, List<AgentModel.ToolCall> calls) {
        if (calls.size() == 1) {
            List<String> single = new ArrayList<>();
            single.add(executeSingleToolWithGate(botId, calls.get(0)));
            return single;
        }

        List<Future<String>> futures = new ArrayList<>();
        for (AgentModel.ToolCall tc : calls) {
            futures.add(toolPool.submit(() -> executeSingleToolWithGate(botId, tc)));
        }

        List<String> ordered = new ArrayList<>(calls.size());
        for (Future<String> f : futures) {
            try {
                ordered.add(f.get(120, TimeUnit.SECONDS));
            } catch (Exception e) {
                ordered.add("Tool execution failed: " + e.getMessage());
            }
        }
        return ordered;
    }

    private String executeSingleToolWithGate(String botId, AgentModel.ToolCall call) {
        AgentModel.PolicyDecision decision = policyEngine.evaluate(call.name, call.argumentsJson);
        if (decision == AgentModel.PolicyDecision.DENY) {
            memoryStore.recordAudit(botId, call.name, call.argumentsJson, "DENIED_BY_SENTINEL");
            return "Blocked by Sentinel safety policy.";
        }

        if (decision == AgentModel.PolicyDecision.ASK) {
            String approvalId = UUID.randomUUID().toString();
            AgentModel.PendingApproval approval = new AgentModel.PendingApproval(
                approvalId,
                botId,
                call.name,
                call.name,
                call.argumentsJson,
                policyEngine.buildRecommendation(call.name, call.argumentsJson)
            );
            CompletableFuture<AgentModel.ApprovalChoice> waiter = new CompletableFuture<>();
            pendingApprovals.put(approvalId, approval);
            approvalWaiters.put(approvalId, waiter);
            notifyApprovals();

            try {
                AgentModel.ApprovalChoice choice = waiter.get(10, TimeUnit.MINUTES);
                if (choice == AgentModel.ApprovalChoice.DENY) {
                    memoryStore.recordAudit(botId, call.name, call.argumentsJson, "USER_DENIED");
                    return "User denied this action.";
                }
            } catch (Exception e) {
                pendingApprovals.remove(approvalId);
                approvalWaiters.remove(approvalId);
                notifyApprovals();
                memoryStore.recordAudit(botId, call.name, call.argumentsJson, "APPROVAL_TIMEOUT");
                return "Approval timed out.";
            }
        }

        String out = toolRegistry.execute(botId, call);
        memoryStore.recordAudit(botId, call.name, call.argumentsJson, "OK");
        return out;
    }

    private List<AgentModel.AgentMessage> compactIfNeeded(String botId, List<AgentModel.AgentMessage> msgs) {
        if (msgs.size() <= PROTECT_LAST_N + 2) return msgs;
        int n = msgs.size();
        int[] tokens = new int[n];
        int[] roles = new int[n];
        for (int i = 0; i < n; i++) {
            tokens[i] = AikoNativeEngine.estimateTokens(msgs.get(i).content);
            roles[i] = msgs.get(i).role.code;
        }
        int cutoff = AikoNativeEngine.computeCompactionCutoff(
            tokens,
            roles,
            memoryStore.getProviderConfig().maxContextTokens,
            PROTECT_LAST_N
        );
        if (cutoff <= 0 || cutoff >= n) return msgs;

        StringBuilder summary = new StringBuilder("[Compacted Earlier Context]\n");
        for (int i = 0; i < cutoff; i++) {
            AgentModel.AgentMessage m = msgs.get(i);
            String snippet = m.content.length() > 100 ? m.content.substring(0, 100) + "..." : m.content;
            summary.append("- ").append(m.role.name()).append(": ").append(snippet).append("\n");
        }

        List<AgentModel.AgentMessage> compacted = new ArrayList<>();
        compacted.add(new AgentModel.AgentMessage(botId, AgentModel.Role.USER, summary.toString(), null, null, null));
        for (int i = cutoff; i < n; i++) {
            compacted.add(msgs.get(i));
        }
        memoryStore.replaceMessages(botId, compacted);
        return compacted;
    }

    private String assembleSystemPrompt(AgentModel.BotProfile bot, String query) {
        StringBuilder sb = new StringBuilder();
        sb.append(bot.systemPrompt).append("\n\n");

        List<AgentModel.MemoryEntry> relevant = memoryStore.searchMemories(query, bot.id, 6);
        if (!relevant.isEmpty()) {
            sb.append("[MEMORY]\n");
            for (AgentModel.MemoryEntry m : relevant) {
                sb.append("- (").append(m.tier.name()).append(") ").append(m.content).append("\n");
            }
            sb.append("\n");
        }

        List<AgentModel.SkillRecord> skills = memoryStore.getSkills();
        if (!skills.isEmpty()) {
            sb.append("[LEARNED SKILLS]\n");
            int limit = Math.min(4, skills.size());
            for (int i = 0; i < limit; i++) {
                AgentModel.SkillRecord s = skills.get(i);
                sb.append("- ").append(s.name).append(": ").append(s.markdownProcedure).append("\n");
            }
        }
        return sb.toString();
    }

    private void notifyState() {
        Listener l = listener;
        if (l != null) l.onStateChanged();
    }

    private void notifyApprovals() {
        Listener l = listener;
        if (l != null) l.onPendingApprovalsChanged(getPendingApprovals());
    }
}
