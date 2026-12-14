package com.suvo.aiko.harness;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AgentModel {

    private AgentModel() {}

    public enum ProviderType {
        ANTHROPIC,
        GEMINI,
        OPENAI_COMPAT
    }

    public enum Role {
        SYSTEM(0),
        USER(1),
        ASSISTANT(2),
        TOOL(3);

        public final int code;
        Role(int code) { this.code = code; }
    }

    public enum MemoryTier {
        GLOBAL,
        USER,
        BOT
    }

    public enum PolicyDecision {
        ALLOW,
        ASK,
        DENY
    }

    public enum ApprovalChoice {
        ALLOW_ONCE,
        ALWAYS_ALLOW,
        DENY
    }

    public static final class ProviderConfig {
        public ProviderType providerType;
        public String baseUrl;
        public String apiKey;
        public String fastModel;
        public String reasoningModel;
        public int maxContextTokens;

        public ProviderConfig(
            ProviderType providerType,
            String baseUrl,
            String apiKey,
            String fastModel,
            String reasoningModel,
            int maxContextTokens
        ) {
            this.providerType = providerType;
            this.baseUrl = baseUrl;
            this.apiKey = apiKey;
            this.fastModel = fastModel;
            this.reasoningModel = reasoningModel;
            this.maxContextTokens = maxContextTokens;
        }
    }

    public static final class BotProfile {
        public final String id;
        public final String name;
        public final String roleTag;
        public final String systemPrompt;
        public final boolean pinned;
        public final boolean proactiveEnabled;
        public String lastPreview;
        public long lastActiveMs;

        public BotProfile(
            String id,
            String name,
            String roleTag,
            String systemPrompt,
            boolean pinned,
            boolean proactiveEnabled,
            String lastPreview
        ) {
            this.id = id;
            this.name = name;
            this.roleTag = roleTag;
            this.systemPrompt = systemPrompt;
            this.pinned = pinned;
            this.proactiveEnabled = proactiveEnabled;
            this.lastPreview = lastPreview;
            this.lastActiveMs = System.currentTimeMillis();
        }
    }

    public static final class ToolCall {
        public final String id;
        public final String name;
        public final String argumentsJson;

        public ToolCall(String id, String name, String argumentsJson) {
            this.id = id == null || id.isEmpty() ? UUID.randomUUID().toString() : id;
            this.name = name;
            this.argumentsJson = argumentsJson == null ? "{}" : argumentsJson;
        }
    }

    public static final class AgentMessage {
        public final String id;
        public final String botId;
        public final Role role;
        public final String content;
        public final String toolCallId;
        public final String toolName;
        public final List<ToolCall> toolCalls;
        public final long timestampMs;

        public AgentMessage(
            String botId,
            Role role,
            String content,
            String toolCallId,
            String toolName,
            List<ToolCall> toolCalls
        ) {
            this.id = UUID.randomUUID().toString();
            this.botId = botId;
            this.role = role;
            this.content = content == null ? "" : content;
            this.toolCallId = toolCallId;
            this.toolName = toolName;
            this.toolCalls = toolCalls == null ? new ArrayList<>() : toolCalls;
            this.timestampMs = System.currentTimeMillis();
        }
    }

    public static final class PendingApproval {
        public final String id;
        public final String botId;
        public final String toolName;
        public final String targetSummary;
        public final String payloadPreview;
        public final String recommendation;
        public final long createdAtMs;

        public PendingApproval(
            String id,
            String botId,
            String toolName,
            String targetSummary,
            String payloadPreview,
            String recommendation
        ) {
            this.id = id;
            this.botId = botId;
            this.toolName = toolName;
            this.targetSummary = targetSummary;
            this.payloadPreview = payloadPreview;
            this.recommendation = recommendation;
            this.createdAtMs = System.currentTimeMillis();
        }
    }

    public static final class RoutineTask {
        public final String id;
        public final String title;
        public final String botId;
        public final String prompt;
        public final int intervalMinutes;
        public final boolean enabled;
        public final boolean userMarkedComplete;
        public final String statusText;
        public final long lastRunMs;

        public RoutineTask(
            String id,
            String title,
            String botId,
            String prompt,
            int intervalMinutes,
            boolean enabled,
            boolean userMarkedComplete,
            String statusText,
            long lastRunMs
        ) {
            this.id = id;
            this.title = title;
            this.botId = botId;
            this.prompt = prompt;
            this.intervalMinutes = intervalMinutes;
            this.enabled = enabled;
            this.userMarkedComplete = userMarkedComplete;
            this.statusText = statusText;
            this.lastRunMs = lastRunMs;
        }
    }

    public static final class MemoryEntry {
        public final String id;
        public final MemoryTier tier;
        public final String scopeId;
        public final String content;
        public final long timestampMs;
        public final float weight;

        public MemoryEntry(String id, MemoryTier tier, String scopeId, String content, long timestampMs, float weight) {
            this.id = id;
            this.tier = tier;
            this.scopeId = scopeId;
            this.content = content;
            this.timestampMs = timestampMs;
            this.weight = weight;
        }
    }

    public static final class StandingRule {
        public final String id;
        public final String toolName;
        public final String scopePattern;
        public final PolicyDecision decision;
        public final String label;

        public StandingRule(String id, String toolName, String scopePattern, PolicyDecision decision, String label) {
            this.id = id;
            this.toolName = toolName;
            this.scopePattern = scopePattern;
            this.decision = decision;
            this.label = label;
        }
    }

    public static final class AuditEntry {
        public final String id;
        public final String botId;
        public final String action;
        public final String detail;
        public final String outcome;
        public final long timestampMs;

        public AuditEntry(String botId, String action, String detail, String outcome) {
            this.id = UUID.randomUUID().toString();
            this.botId = botId;
            this.action = action;
            this.detail = detail;
            this.outcome = outcome;
            this.timestampMs = System.currentTimeMillis();
        }
    }

    public static final class SkillRecord {
        public final String id;
        public final String name;
        public final String markdownProcedure;
        public final boolean fromDemo;
        public final long updatedAtMs;

        public SkillRecord(String id, String name, String markdownProcedure, boolean fromDemo, long updatedAtMs) {
            this.id = id;
            this.name = name;
            this.markdownProcedure = markdownProcedure;
            this.fromDemo = fromDemo;
            this.updatedAtMs = updatedAtMs;
        }
    }
}
