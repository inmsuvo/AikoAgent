package com.suvo.aiko.core;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import com.suvo.aiko.core.AikoModels.*;
import com.suvo.aiko.ui.MainActivity;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BriefRoutineEngine {
    public static final String CHANNEL_BRIEFS = "aiko_briefs_channel";
    private final LlmClient llm = new LlmClient();
    private final AikoAgentOrchestrator orchestrator = new AikoAgentOrchestrator();

    public BriefArtifact generateMorningBrief() {
        return generateMorningBrief(null);
    }

    public BriefArtifact generateMorningBrief(Context ctx) {
        AikoStorage store = AikoStorage.get();
        List<MemoryEntry> mems = store.getMemories();
        List<StandingRule> rules = store.getRules();

        StringBuilder ctxText = new StringBuilder();
        ctxText.append("Generate a concise, practical Morning Brief for today (")
               .append(new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date()))
               .append(").\n\nMemories:\n");
        if (mems.isEmpty()) ctxText.append("- (No saved memories yet)\n");
        for (MemoryEntry m : mems) {
            ctxText.append("- [").append(m.category).append("] ").append(m.title).append(": ").append(m.content).append('\n');
        }
        ctxText.append("\nActive Standing Rules:\n");
        for (StandingRule r : rules) {
            if (r.enabled) ctxText.append("- ").append(r.title).append(": ").append(r.instruction).append('\n');
        }

        String body;
        LlmProviderConfig cfg = store.getActiveLlmConfig();
        if (cfg != null && !cfg.apiKey.trim().isEmpty()) {
            try {
                body = llm.complete(cfg, "You are Aiko Analyst. Produce a clean bulleted Morning Brief.", Collections.emptyList(), ctxText.toString());
            } catch (Throwable t) {
                body = buildOfflineBrief(mems, rules, "LLM error (" + t.getMessage() + ") — offline brief generated.");
            }
        } else {
            body = buildOfflineBrief(mems, rules, "Add an API key in Studio -> Models & API Keys for AI-synthesized briefs.");
        }

        BriefArtifact artifact = new BriefArtifact(
            "br_" + UUID.randomUUID().toString().substring(0, 8),
            "Morning Brief · " + new SimpleDateFormat("MMM d, HH:mm", Locale.US).format(new Date()),
            body,
            false,
            System.currentTimeMillis()
        );
        store.addBrief(artifact);
        store.recordAudit("Aiko Brief", "GENERATE_BRIEF", artifact.title, "COMPLETED");
        if (ctx != null) {
            postNotification(ctx, artifact.title, body);
        }
        return artifact;
    }

    /**
     * Generates a real LLM-powered Living Companion Check-In grounded in the user's
     * saved memories, active project, recent chronicle entries, and open task tracker items.
     */
    public ChronicleEntry generateCompanionCheckIn(Context ctx) {
        AikoStorage store = AikoStorage.get();
        List<MemoryEntry> mems = store.getMemories();
        List<ChronicleEntry> recentChronicle = store.getChronicle();
        List<AgentTodo> todos = store.getAgentTodos();
        AikoProject activePrj = store.getActiveProject();

        StringBuilder prompt = new StringBuilder();
        prompt.append("Date/Time: ")
              .append(new SimpleDateFormat("EEE, MMM d · HH:mm", Locale.US).format(new Date()))
              .append("\nActive Project: ")
              .append(activePrj != null ? (activePrj.name + " — " + activePrj.instructions) : "General")
              .append("\n\nRecent Memories:\n");
        for (int i = 0; i < Math.min(8, mems.size()); i++) {
            MemoryEntry m = mems.get(i);
            prompt.append("- [").append(m.category).append("] ").append(m.title).append(": ").append(m.content).append('\n');
        }
        if (!todos.isEmpty()) {
            prompt.append("\nCurrent Task Plan:\n");
            for (AgentTodo td : todos) {
                prompt.append("- [").append(td.status).append("] ").append(td.title).append('\n');
            }
        }
        if (!recentChronicle.isEmpty()) {
            prompt.append("\nPrevious Chronicle Notes:\n");
            for (int i = 0; i < Math.min(4, recentChronicle.size()); i++) {
                prompt.append("- ").append(recentChronicle.get(i).summary).append('\n');
            }
        }
        prompt.append("\nWrite a warm, sharp 2-3 sentence proactive Companion Check-In referencing their real ongoing work/memories and suggesting one concrete next step.");

        String summary;
        LlmProviderConfig cfg = store.getActiveLlmConfig();
        if (cfg != null && !cfg.apiKey.trim().isEmpty()) {
            try {
                summary = llm.complete(
                    cfg,
                    "You are Aiko, an observant personal AI companion. Be concise, grounded in the user's real context, never generic or cheesy.",
                    Collections.emptyList(),
                    prompt.toString()
                ).trim();
            } catch (Throwable t) {
                summary = buildOfflineCheckIn(activePrj, mems, "LLM unavailable (" + t.getMessage() + ")");
            }
        } else {
            summary = buildOfflineCheckIn(activePrj, mems, "Configure an API key in Studio -> Models for live AI check-ins");
        }

        ChronicleEntry entry = new ChronicleEntry(
            "chr_" + UUID.randomUUID().toString().substring(0, 8),
            "Check-In",
            summary,
            System.currentTimeMillis()
        );
        store.addChronicleEntry(entry);
        store.recordAudit("Aiko Companion", "CHECK_IN", activePrj != null ? activePrj.name : "General", "COMPLETED");
        if (ctx != null) {
            postNotification(ctx, "Aiko Check-In", summary);
        }
        return entry;
    }

    private String buildOfflineCheckIn(AikoProject prj, List<MemoryEntry> mems, String note) {
        String scope = prj != null ? prj.name : "General";
        String latest = mems.isEmpty() ? "no saved memories yet" : mems.get(0).title;
        return "[Offline Check-In · " + scope + "] Tracking " + mems.size()
            + " memories (latest: " + latest + "). " + note + ".";
    }

    public BriefArtifact runRoutine(RoutineItem routine) {
        return runRoutine(null, routine);
    }

    /**
     * Executes a scheduled routine autonomously — when Context is available, routes through
     * AikoAgentOrchestrator so the scheduled task can run apps inside the Virtual Display,
     * inspect UI / Vision screenshots, use workspace files & MCP tools, and respect guardrails.
     */
    public BriefArtifact runRoutine(Context ctx, RoutineItem routine) {
        AikoStorage store = AikoStorage.get();
        LlmProviderConfig cfg = store.getActiveLlmConfig();
        String body;
        if (cfg != null && !cfg.apiKey.trim().isEmpty()) {
            try {
                if (ctx != null) {
                    BotProfile operator = store.getBot("aiko_operator");
                    if (operator == null) operator = store.getBot("aiko_core");
                    ChatMessage result = orchestrator.executeTurn(
                        ctx.getApplicationContext(),
                        operator,
                        Collections.emptyList(),
                        "[Scheduled Background Task: " + routine.title + "]\n" + routine.prompt,
                        null,
                        new AtomicBoolean(false)
                    );
                    body = result.content;
                } else {
                    body = llm.complete(cfg, "You are Aiko executing a scheduled routine concisely.", Collections.emptyList(), routine.prompt);
                }
            } catch (Throwable t) {
                body = "Routine \"" + routine.title + "\" failed: " + t.getMessage();
            }
        } else {
            body = "Routine \"" + routine.title + "\" ran locally.\nPrompt: " + routine.prompt + "\n\nConfigure an API key in Studio -> Models & API Keys for live autonomous execution.";
        }
        store.markRoutineRan(routine.id);
        BriefArtifact artifact = new BriefArtifact(
            "rt_out_" + UUID.randomUUID().toString().substring(0, 8),
            routine.title + " · " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date()),
            body,
            false,
            System.currentTimeMillis()
        );
        store.addBrief(artifact);
        store.recordAudit("Aiko Routine", "RUN_ROUTINE_AGENT", routine.title, "COMPLETED");
        if (ctx != null) {
            postNotification(ctx, artifact.title, body);
        }
        return artifact;
    }

    public static void postNotification(Context ctx, String title, String body) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                    return;
                }
            }
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                    CHANNEL_BRIEFS,
                    "Aiko Briefs & Routines",
                    NotificationManager.IMPORTANCE_DEFAULT
                );
                ch.setDescription("Proactive Morning Briefs and scheduled agent check-ins");
                nm.createNotificationChannel(ch);
            }
            Intent launch = new Intent(ctx, MainActivity.class);
            launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(
                ctx, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            String preview = body == null ? "" : (body.length() > 220 ? body.substring(0, 220) + "…" : body);
            NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_BRIEFS)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(preview)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(preview))
                .setContentIntent(pi)
                .setAutoCancel(true);
            nm.notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), b.build());
        } catch (Throwable ignored) {}
    }

    private String buildOfflineBrief(List<MemoryEntry> mems, List<StandingRule> rules, String note) {
        StringBuilder sb = new StringBuilder();
        sb.append(note).append("\n\n");
        sb.append("Pinned & Saved Memories (").append(mems.size()).append("):\n");
        for (int i = 0; i < Math.min(5, mems.size()); i++) {
            sb.append("• ").append(mems.get(i).title).append(" — ").append(mems.get(i).content).append('\n');
        }
        int activeRules = 0;
        for (StandingRule r : rules) if (r.enabled) activeRules++;
        sb.append("\nActive Standing Rules: ").append(activeRules);
        return sb.toString();
    }
}
