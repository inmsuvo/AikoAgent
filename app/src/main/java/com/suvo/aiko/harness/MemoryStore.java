package com.suvo.aiko.harness;

import android.content.Context;
import com.suvo.aiko.nativebridge.AikoNativeEngine;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MemoryStore {

    private final File stateFile;
    private final List<AgentModel.BotProfile> bots = new ArrayList<>();
    private final Map<String, List<AgentModel.AgentMessage>> conversations = new HashMap<>();
    private final List<AgentModel.MemoryEntry> memories = new ArrayList<>();
    private final List<AgentModel.RoutineTask> routines = new ArrayList<>();
    private final List<AgentModel.AuditEntry> auditEntries = new ArrayList<>();
    private final List<AgentModel.SkillRecord> skills = new ArrayList<>();
    private AgentModel.ProviderConfig providerConfig;

    public MemoryStore(Context context) {
        File dir = new File(context.getFilesDir(), "aiko_state");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.stateFile = new File(dir, "state_v1.json");
        initDefaults();
        loadFromDisk();
    }

    private void initDefaults() {
        providerConfig = new AgentModel.ProviderConfig(
            AgentModel.ProviderType.GEMINI,
            "https://generativelanguage.googleapis.com",
            "",
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            128000
        );

        bots.clear();
        bots.add(new AgentModel.BotProfile(
            "aiko_main",
            "Aiko",
            "Chief of Staff",
            "You are Aiko, an always-on Android Agent OS combining Grok Bot multi-agent delegation, Claude Duet proactive clarity, Meta Muse safety, ChatGPT Dots continuity, and Zafiro virtual-display phone-use. Be concise, proactive, and always respect Sentinel approvals.",
            true,
            true,
            "Ready on virtual display & background routines"
        ));
        bots.add(new AgentModel.BotProfile(
            "bot_dev",
            "Dev Ops",
            "Coder & Shell",
            "You are Aiko's Dev Ops specialist. Handle Termux/SSH shell tasks, GitHub workflows, code reviews, and Android debugging cleanly.",
            false,
            false,
            "Termux, SSH & build automation"
        ));
        bots.add(new AgentModel.BotProfile(
            "bot_social",
            "Social Runner",
            "Virtual Phone",
            "You are Aiko's Virtual Display specialist. Operate apps on the isolated virtual display via phone_launch_app, phone_snapshot, phone_tap, and phone_swipe without disturbing the main screen.",
            false,
            true,
            "Background virtual screen app tasks"
        ));
        bots.add(new AgentModel.BotProfile(
            "bot_personal",
            "Daily Brief",
            "Proactive Muse",
            "You are Aiko's proactive personal assistant. Prepare morning briefs, track reminders, and keep personal errands organized with strict approval before sending or spending.",
            false,
            true,
            "Morning brief & personal routines"
        ));

        routines.clear();
        routines.add(new AgentModel.RoutineTask(
            "routine_morning_brief",
            "Morning Brief",
            "aiko_main",
            "Check recent memory, pending tasks, and prepare a crisp 3-bullet morning brief for the user.",
            360,
            true,
            false,
            "Scheduled every 6h",
            0L
        ));
    }

    public synchronized AgentModel.ProviderConfig getProviderConfig() {
        return providerConfig;
    }

    public synchronized void updateProviderConfig(AgentModel.ProviderConfig config) {
        if (config != null) {
            this.providerConfig = config;
            saveToDisk();
        }
    }

    public synchronized List<AgentModel.BotProfile> getBots() {
        return new ArrayList<>(bots);
    }

    public synchronized AgentModel.BotProfile getBot(String botId) {
        for (AgentModel.BotProfile b : bots) {
            if (b.id.equals(botId)) return b;
        }
        return bots.get(0);
    }

    public synchronized void addBot(AgentModel.BotProfile profile) {
        bots.add(profile);
        saveToDisk();
    }

    public synchronized List<AgentModel.AgentMessage> getMessages(String botId) {
        List<AgentModel.AgentMessage> list = conversations.get(botId);
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    public synchronized void appendMessage(AgentModel.AgentMessage msg) {
        List<AgentModel.AgentMessage> list = conversations.computeIfAbsent(msg.botId, k -> new ArrayList<>());
        list.add(msg);
        AgentModel.BotProfile bot = getBot(msg.botId);
        if (bot != null && msg.content != null && !msg.content.isEmpty()
            && (msg.role == AgentModel.Role.ASSISTANT || msg.role == AgentModel.Role.USER)) {
            bot.lastPreview = msg.content.length() > 64 ? msg.content.substring(0, 64) + "..." : msg.content;
            bot.lastActiveMs = msg.timestampMs;
        }
        saveToDisk();
    }

    public synchronized void replaceMessages(String botId, List<AgentModel.AgentMessage> updated) {
        conversations.put(botId, new ArrayList<>(updated));
        saveToDisk();
    }

    public synchronized AgentModel.MemoryEntry writeMemory(
        AgentModel.MemoryTier tier,
        String scopeId,
        String content,
        float weight
    ) {
        AgentModel.MemoryEntry entry = new AgentModel.MemoryEntry(
            UUID.randomUUID().toString(),
            tier,
            scopeId == null ? "default" : scopeId,
            content,
            System.currentTimeMillis(),
            weight <= 0f ? 1.0f : weight
        );
        memories.add(0, entry);
        if (memories.size() > 500) {
            memories.remove(memories.size() - 1);
        }
        saveToDisk();
        return entry;
    }

    public synchronized List<AgentModel.MemoryEntry> getAllMemories() {
        return new ArrayList<>(memories);
    }

    public synchronized List<AgentModel.MemoryEntry> searchMemories(String query, String botId, int topK) {
        List<AgentModel.MemoryEntry> scoped = new ArrayList<>();
        for (AgentModel.MemoryEntry m : memories) {
            if (m.tier == AgentModel.MemoryTier.GLOBAL
                || m.tier == AgentModel.MemoryTier.USER
                || (m.tier == AgentModel.MemoryTier.BOT && m.scopeId.equals(botId))) {
                scoped.add(m);
            }
        }
        if (scoped.isEmpty()) return Collections.emptyList();

        int n = scoped.size();
        String[] ids = new String[n];
        String[] tiers = new String[n];
        String[] contents = new String[n];
        long[] timestamps = new long[n];
        float[] weights = new float[n];
        Map<String, AgentModel.MemoryEntry> byId = new LinkedHashMap<>();

        for (int i = 0; i < n; i++) {
            AgentModel.MemoryEntry e = scoped.get(i);
            ids[i] = e.id;
            tiers[i] = e.tier.name();
            contents[i] = e.content;
            timestamps[i] = e.timestampMs;
            weights[i] = e.weight;
            byId.put(e.id, e);
        }

        String[] rankedIds = AikoNativeEngine.rankMemories(
            query == null ? "" : query,
            ids,
            tiers,
            contents,
            timestamps,
            weights,
            System.currentTimeMillis(),
            topK
        );

        List<AgentModel.MemoryEntry> out = new ArrayList<>();
        for (String id : rankedIds) {
            AgentModel.MemoryEntry found = byId.get(id);
            if (found != null) out.add(found);
        }
        return out;
    }

    public synchronized List<AgentModel.RoutineTask> getRoutines() {
        return new ArrayList<>(routines);
    }

    public synchronized void upsertRoutine(AgentModel.RoutineTask task) {
        routines.removeIf(r -> r.id.equals(task.id));
        routines.add(0, task);
        saveToDisk();
    }

    public synchronized void markRoutineCompletedByUser(String taskId, boolean completed) {
        for (int i = 0; i < routines.size(); i++) {
            AgentModel.RoutineTask r = routines.get(i);
            if (r.id.equals(taskId)) {
                routines.set(i, new AgentModel.RoutineTask(
                    r.id, r.title, r.botId, r.prompt, r.intervalMinutes,
                    r.enabled, completed, completed ? "Completed by user" : r.statusText, r.lastRunMs
                ));
                saveToDisk();
                return;
            }
        }
    }

    public synchronized void recordAudit(String botId, String action, String detail, String outcome) {
        auditEntries.add(0, new AgentModel.AuditEntry(botId, action, detail, outcome));
        if (auditEntries.size() > 300) {
            auditEntries.remove(auditEntries.size() - 1);
        }
        saveToDisk();
    }

    public synchronized List<AgentModel.AuditEntry> getAuditEntries() {
        return new ArrayList<>(auditEntries);
    }

    public synchronized AgentModel.SkillRecord saveSkill(String name, String markdownProcedure, boolean fromDemo) {
        AgentModel.SkillRecord rec = new AgentModel.SkillRecord(
            UUID.randomUUID().toString(),
            name,
            markdownProcedure,
            fromDemo,
            System.currentTimeMillis()
        );
        skills.removeIf(s -> s.name.equalsIgnoreCase(name));
        skills.add(0, rec);
        saveToDisk();
        return rec;
    }

    public synchronized List<AgentModel.SkillRecord> getSkills() {
        return new ArrayList<>(skills);
    }

    private void saveToDisk() {
        try {
            JSONObject root = new JSONObject();

            JSONObject p = new JSONObject();
            p.put("type", providerConfig.providerType.name());
            p.put("baseUrl", providerConfig.baseUrl);
            p.put("apiKey", providerConfig.apiKey);
            p.put("fastModel", providerConfig.fastModel);
            p.put("reasoningModel", providerConfig.reasoningModel);
            p.put("maxContextTokens", providerConfig.maxContextTokens);
            root.put("provider", p);

            JSONArray memArr = new JSONArray();
            for (AgentModel.MemoryEntry m : memories) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("tier", m.tier.name());
                o.put("scopeId", m.scopeId);
                o.put("content", m.content);
                o.put("ts", m.timestampMs);
                o.put("w", m.weight);
                memArr.put(o);
            }
            root.put("memories", memArr);

            JSONArray skArr = new JSONArray();
            for (AgentModel.SkillRecord s : skills) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("name", s.name);
                o.put("md", s.markdownProcedure);
                o.put("demo", s.fromDemo);
                o.put("ts", s.updatedAtMs);
                skArr.put(o);
            }
            root.put("skills", skArr);

            JSONArray rArr = new JSONArray();
            for (AgentModel.RoutineTask r : routines) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("title", r.title);
                o.put("botId", r.botId);
                o.put("prompt", r.prompt);
                o.put("interval", r.intervalMinutes);
                o.put("enabled", r.enabled);
                o.put("done", r.userMarkedComplete);
                o.put("status", r.statusText);
                o.put("lastRun", r.lastRunMs);
                rArr.put(o);
            }
            root.put("routines", rArr);

            try (FileOutputStream fos = new FileOutputStream(stateFile)) {
                fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
    }

    private void loadFromDisk() {
        if (!stateFile.exists()) return;
        try (FileInputStream fis = new FileInputStream(stateFile)) {
            byte[] data = new byte[(int) stateFile.length()];
            int read = fis.read(data);
            if (read <= 0) return;
            JSONObject root = new JSONObject(new String(data, 0, read, StandardCharsets.UTF_8));

            JSONObject p = root.optJSONObject("provider");
            if (p != null) {
                providerConfig = new AgentModel.ProviderConfig(
                    AgentModel.ProviderType.valueOf(p.optString("type", "GEMINI")),
                    p.optString("baseUrl", "https://generativelanguage.googleapis.com"),
                    p.optString("apiKey", ""),
                    p.optString("fastModel", "gemini-2.5-flash"),
                    p.optString("reasoningModel", "gemini-2.5-pro"),
                    p.optInt("maxContextTokens", 128000)
                );
            }

            JSONArray memArr = root.optJSONArray("memories");
            if (memArr != null) {
                memories.clear();
                for (int i = 0; i < memArr.length(); i++) {
                    JSONObject o = memArr.getJSONObject(i);
                    memories.add(new AgentModel.MemoryEntry(
                        o.getString("id"),
                        AgentModel.MemoryTier.valueOf(o.getString("tier")),
                        o.getString("scopeId"),
                        o.getString("content"),
                        o.getLong("ts"),
                        (float) o.optDouble("w", 1.0)
                    ));
                }
            }

            JSONArray skArr = root.optJSONArray("skills");
            if (skArr != null) {
                skills.clear();
                for (int i = 0; i < skArr.length(); i++) {
                    JSONObject o = skArr.getJSONObject(i);
                    skills.add(new AgentModel.SkillRecord(
                        o.getString("id"),
                        o.getString("name"),
                        o.getString("md"),
                        o.optBoolean("demo", false),
                        o.optLong("ts", System.currentTimeMillis())
                    ));
                }
            }

            JSONArray rArr = root.optJSONArray("routines");
            if (rArr != null && rArr.length() > 0) {
                routines.clear();
                for (int i = 0; i < rArr.length(); i++) {
                    JSONObject o = rArr.getJSONObject(i);
                    routines.add(new AgentModel.RoutineTask(
                        o.getString("id"),
                        o.getString("title"),
                        o.getString("botId"),
                        o.getString("prompt"),
                        o.optInt("interval", 60),
                        o.optBoolean("enabled", true),
                        o.optBoolean("done", false),
                        o.optString("status", "Ready"),
                        o.optLong("lastRun", 0L)
                    ));
                }
            }
        } catch (Exception ignored) {
        }
    }
}
