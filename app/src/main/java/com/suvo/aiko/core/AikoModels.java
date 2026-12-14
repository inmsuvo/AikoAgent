package com.suvo.aiko.core;

import java.util.ArrayList;
import java.util.List;

public final class AikoModels {
    private AikoModels() {}

    public enum ThemeMode {
        SYSTEM, LIGHT, DARK
    }

    public enum UiStyle {
        LIQUID_GLASS, MATERIAL, FLAT_MINIMAL
    }

    public enum AppPolicyMode {
        ALLOW, ASK, BLOCK
    }

    public enum AgentMode {
        ACT, PLAN, ACCEPT_EDITS, AUTO
    }

    public static final class BotProfile {
        public final String id;
        public final String name;
        public final String handle;
        public final String tagline;
        public final String systemPrompt;
        public final long accentHex;
        public final boolean pinned;
        public final boolean builtIn;
        public final String linkedConfigId;

        public BotProfile(
            String id, String name, String handle, String tagline,
            String systemPrompt, long accentHex, boolean pinned, boolean builtIn, String linkedConfigId
        ) {
            this.id = id;
            this.name = name;
            this.handle = handle;
            this.tagline = tagline;
            this.systemPrompt = systemPrompt;
            this.accentHex = accentHex;
            this.pinned = pinned;
            this.builtIn = builtIn;
            this.linkedConfigId = linkedConfigId == null ? "" : linkedConfigId;
        }
    }

    public static final class ChatMessage {
        public final String id;
        public final String senderId;
        public final String senderName;
        public final String senderHandle;
        public final boolean isUser;
        public final String content;
        public final long accentHex;
        public final boolean isError;
        public final long timestampMs;

        public ChatMessage(
            String id, String senderId, String senderName, String senderHandle,
            boolean isUser, String content, long accentHex, boolean isError, long timestampMs
        ) {
            this.id = id;
            this.senderId = senderId;
            this.senderName = senderName;
            this.senderHandle = senderHandle;
            this.isUser = isUser;
            this.content = content;
            this.accentHex = accentHex;
            this.isError = isError;
            this.timestampMs = timestampMs;
        }
    }

    public static final class BotGroup {
        public final String id;
        public final String title;
        public final String description;
        public final List<String> memberBotIds;

        public BotGroup(String id, String title, String description, List<String> memberBotIds) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.memberBotIds = new ArrayList<>(memberBotIds);
        }
    }

    public static final class LlmProviderConfig {
        public final String id;
        public final String name;
        public final String providerId;
        public final String protocol; // "openai", "anthropic", "gemini"
        public final String endpoint;
        public final String apiKey;
        public final String model;
        public final long updatedAtMs;

        public LlmProviderConfig(
            String id, String name, String providerId, String protocol,
            String endpoint, String apiKey, String model, long updatedAtMs
        ) {
            this.id = id;
            this.name = name;
            this.providerId = providerId;
            this.protocol = protocol;
            this.endpoint = endpoint;
            this.apiKey = apiKey;
            this.model = model;
            this.updatedAtMs = updatedAtMs;
        }
    }

    public static final class MemoryEntry {
        public final String id;
        public final String category;
        public final String title;
        public final String content;
        public final boolean pinned;
        public final long updatedAtMs;

        public MemoryEntry(String id, String category, String title, String content, boolean pinned, long updatedAtMs) {
            this.id = id;
            this.category = category;
            this.title = title;
            this.content = content;
            this.pinned = pinned;
            this.updatedAtMs = updatedAtMs;
        }
    }

    public static final class StandingRule {
        public final String id;
        public final String title;
        public final String trigger;
        public final String instruction;
        public final boolean enabled;

        public StandingRule(String id, String title, String trigger, String instruction, boolean enabled) {
            this.id = id;
            this.title = title;
            this.trigger = trigger;
            this.instruction = instruction;
            this.enabled = enabled;
        }
    }

    public static final class RoutineItem {
        public final String id;
        public final String title;
        public final String prompt;
        public final int intervalMinutes;
        public final boolean enabled;
        public final long lastRunMs;

        public RoutineItem(String id, String title, String prompt, int intervalMinutes, boolean enabled, long lastRunMs) {
            this.id = id;
            this.title = title;
            this.prompt = prompt;
            this.intervalMinutes = intervalMinutes;
            this.enabled = enabled;
            this.lastRunMs = lastRunMs;
        }
    }

    public static final class BriefArtifact {
        public final String id;
        public final String title;
        public final String body;
        public final boolean pinned;
        public final long createdAtMs;

        public BriefArtifact(String id, String title, String body, boolean pinned, long createdAtMs) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.pinned = pinned;
            this.createdAtMs = createdAtMs;
        }
    }

    public static final class DemoStep {
        public final String packageName;
        public final String actionType;
        public final String targetLabel;
        public final String textValue;
        public final long timestampMs;

        public DemoStep(String packageName, String actionType, String targetLabel, String textValue, long timestampMs) {
            this.packageName = packageName;
            this.actionType = actionType;
            this.targetLabel = targetLabel;
            this.textValue = textValue;
            this.timestampMs = timestampMs;
        }
    }

    public static final class DemoPlaybook {
        public final String id;
        public final String title;
        public final List<DemoStep> steps;
        public final long createdAtMs;

        public DemoPlaybook(String id, String title, List<DemoStep> steps, long createdAtMs) {
            this.id = id;
            this.title = title;
            this.steps = new ArrayList<>(steps);
            this.createdAtMs = createdAtMs;
        }

        public String toReplayPrompt() {
            StringBuilder sb = new StringBuilder();
            sb.append("Replay Teach-by-Demo playbook \"").append(title).append("\" step-by-step on Virtual Display:\n");
            for (int i = 0; i < steps.size(); i++) {
                DemoStep s = steps.get(i);
                sb.append(i + 1).append(". [").append(s.packageName).append("] ")
                  .append(s.actionType).append(" -> ").append(s.targetLabel);
                if (!s.textValue.isEmpty()) sb.append(" (text=\"").append(s.textValue).append("\")");
                sb.append('\n');
            }
            return sb.toString();
        }
    }

    public static final class SafetyConfig {
        public final boolean confirmPhoneActions;
        public final boolean blockFinancialApps;
        public final boolean requireVirtualDisplayOnly;
        public final boolean devCodeMode;

        public SafetyConfig(
            boolean confirmPhoneActions,
            boolean blockFinancialApps,
            boolean requireVirtualDisplayOnly,
            boolean devCodeMode
        ) {
            this.confirmPhoneActions = confirmPhoneActions;
            this.blockFinancialApps = blockFinancialApps;
            this.requireVirtualDisplayOnly = requireVirtualDisplayOnly;
            this.devCodeMode = devCodeMode;
        }
    }

    public static final class AuditRecord {
        public final String id;
        public final String actor;
        public final String action;
        public final String target;
        public final String verdict;
        public final long timestampMs;

        public AuditRecord(String id, String actor, String action, String target, String verdict, long timestampMs) {
            this.id = id;
            this.actor = actor;
            this.action = action;
            this.target = target;
            this.verdict = verdict;
            this.timestampMs = timestampMs;
        }
    }

    public static final class ApprovalRequest {
        public final String id;
        public final String botName;
        public final String toolName;
        public final String commandSummary;

        public ApprovalRequest(String id, String botName, String toolName, String commandSummary) {
            this.id = id;
            this.botName = botName;
            this.toolName = toolName;
            this.commandSummary = commandSummary;
        }
    }

    public static final class McpServerConfig {
        public final String id;
        public final String name;
        public final String endpointUrl;
        public final String bearerToken;

        public McpServerConfig(String id, String name, String endpointUrl, String bearerToken) {
            this.id = id;
            this.name = name;
            this.endpointUrl = endpointUrl == null ? "" : endpointUrl;
            this.bearerToken = bearerToken == null ? "" : bearerToken;
        }
    }

    public static final class AgentSkill {
        public final String id;
        public final String name;
        public final String triggerHint;
        public final String procedure;
        public final long updatedAtMs;

        public AgentSkill(String id, String name, String triggerHint, String procedure, long updatedAtMs) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.triggerHint = triggerHint == null ? "" : triggerHint;
            this.procedure = procedure == null ? "" : procedure;
            this.updatedAtMs = updatedAtMs;
        }
    }

    public static final class AgentTodo {
        public final String id;
        public final String title;
        public final String status; // "pending", "in_progress", "completed"

        public AgentTodo(String id, String title, String status) {
            this.id = id;
            this.title = title == null ? "" : title;
            this.status = status == null ? "pending" : status;
        }
    }

    public static final class AgentHook {
        public final String id;
        public final String phase;       // "PRE_TOOL" or "POST_TOOL"
        public final String toolPattern; // substring or regex matched against toolName + args
        public final String action;      // "BLOCK" or "LOG"
        public final String message;
        public final boolean enabled;

        public AgentHook(String id, String phase, String toolPattern, String action, String message, boolean enabled) {
            this.id = id;
            this.phase = phase == null ? "PRE_TOOL" : phase;
            this.toolPattern = toolPattern == null ? "" : toolPattern;
            this.action = action == null ? "LOG" : action;
            this.message = message == null ? "" : message;
            this.enabled = enabled;
        }
    }

    public static final class WorkspaceCheckpoint {
        public final String id;
        public final String label;
        public final String fileName;
        public final String backupContent;
        public final long createdAtMs;

        public WorkspaceCheckpoint(String id, String label, String fileName, String backupContent, long createdAtMs) {
            this.id = id;
            this.label = label == null ? "" : label;
            this.fileName = fileName == null ? "" : fileName;
            this.backupContent = backupContent == null ? "" : backupContent;
            this.createdAtMs = createdAtMs;
        }
    }

    public static final class UserQuestionRequest {
        public final String id;
        public final String botName;
        public final String question;
        public final List<String> options;

        public UserQuestionRequest(String id, String botName, String question, List<String> options) {
            this.id = id;
            this.botName = botName == null ? "Aiko" : botName;
            this.question = question == null ? "" : question;
            this.options = options == null ? new ArrayList<>() : new ArrayList<>(options);
        }
    }

    public static final class GatewayConfig {
        public final String telegramBotToken;
        public final String allowedChatId;
        public final String webhookUrl;
        public final boolean enabled;

        public GatewayConfig(String telegramBotToken, String allowedChatId, String webhookUrl, boolean enabled) {
            this.telegramBotToken = telegramBotToken == null ? "" : telegramBotToken.trim();
            this.allowedChatId = allowedChatId == null ? "" : allowedChatId.trim();
            this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
            this.enabled = enabled;
        }
    }

    public static final class AikoProject {
        public final String id;
        public final String name;
        public final String instructions;
        public final String knowledgeNotes;
        public final long updatedAtMs;

        public AikoProject(String id, String name, String instructions, String knowledgeNotes, long updatedAtMs) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.instructions = instructions == null ? "" : instructions;
            this.knowledgeNotes = knowledgeNotes == null ? "" : knowledgeNotes;
            this.updatedAtMs = updatedAtMs;
        }
    }

    public static final class ChronicleEntry {
        public final String id;
        public final String tag;
        public final String summary;
        public final long timestampMs;

        public ChronicleEntry(String id, String tag, String summary, long timestampMs) {
            this.id = id;
            this.tag = tag == null ? "Note" : tag;
            this.summary = summary == null ? "" : summary;
            this.timestampMs = timestampMs;
        }
    }
}
