package com.suvo.aiko.core;

import android.content.Context;
import com.suvo.aiko.core.AikoModels.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

public final class AikoStorage {
    private static volatile AikoStorage instance;
    private final File rootDir;

    private ThemeMode themeMode = ThemeMode.SYSTEM;
    private UiStyle uiStyle = UiStyle.LIQUID_GLASS;
    private String activeBotId = "aiko_core";
    private String activeConfigId = "";
    private SafetyConfig safetyConfig = new SafetyConfig(true, true, true, false);

    private final List<BotProfile> bots = new ArrayList<>();
    private final List<BotGroup> groups = new ArrayList<>();
    private final Map<String, List<ChatMessage>> dmMessages = new LinkedHashMap<>();
    private final Map<String, List<ChatMessage>> groupMessages = new LinkedHashMap<>();
    private final List<LlmProviderConfig> llmConfigs = new ArrayList<>();
    private final List<MemoryEntry> memories = new ArrayList<>();
    private final List<StandingRule> rules = new ArrayList<>();
    private final List<RoutineItem> routines = new ArrayList<>();
    private final List<BriefArtifact> briefs = new ArrayList<>();
    private final List<DemoPlaybook> playbooks = new ArrayList<>();
    private final Map<String, AppPolicyMode> appPolicies = new LinkedHashMap<>();
    private final List<AuditRecord> auditLog = new ArrayList<>();
    private final List<McpServerConfig> mcpServers = new ArrayList<>();
    private final List<AgentSkill> agentSkills = new ArrayList<>();
    private AgentMode agentMode = AgentMode.ACT;
    private final List<AgentTodo> agentTodos = new ArrayList<>();
    private final List<AgentHook> agentHooks = new ArrayList<>();
    private final List<WorkspaceCheckpoint> checkpoints = new ArrayList<>();
    private GatewayConfig gatewayConfig = new GatewayConfig("", "", "", false);
    private long totalPromptTokens = 0L;
    private long totalCompletionTokens = 0L;
    private final List<AikoProject> projects = new ArrayList<>();
    private String activeProjectId = "";
    private final List<ChronicleEntry> chronicle = new ArrayList<>();
    private boolean deepThinkEnabled = false;
    private boolean deepSearchEnabled = false;

    public static synchronized void init(Context context) {
        if (instance == null) {
            instance = new AikoStorage(context.getApplicationContext());
        }
    }

    public static AikoStorage get() {
        if (instance == null) throw new IllegalStateException("AikoStorage not initialized");
        return instance;
    }

    private AikoStorage(Context ctx) {
        this.rootDir = new File(ctx.getFilesDir(), "aiko_os");
        if (!rootDir.exists()) rootDir.mkdirs();
        seedDefaults();
        loadState();
        loadMcpServers();
        loadAgentSkills();
        loadHarnessState();
        syncExistingToDatabaseAsync();
    }

    private void syncExistingToDatabaseAsync() {
        AikoDatabase db = AikoDatabase.get();
        if (db == null) return;
        final List<MemoryEntry> memSnap = new ArrayList<>(memories);
        final List<AgentSkill> skSnap = new ArrayList<>(agentSkills);
        final Map<String, List<ChatMessage>> dmSnap = new LinkedHashMap<>();
        for (Map.Entry<String, List<ChatMessage>> e : dmMessages.entrySet()) {
            dmSnap.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        final Map<String, List<ChatMessage>> grpSnap = new LinkedHashMap<>();
        for (Map.Entry<String, List<ChatMessage>> e : groupMessages.entrySet()) {
            grpSnap.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        Thread t = new Thread(() -> {
            for (MemoryEntry m : memSnap) db.indexMemory(m.id, m.category, m.title, m.content, m.updatedAtMs);
            for (AgentSkill sk : skSnap) db.indexSkill(sk.id, sk.name, sk.triggerHint, sk.procedure, sk.updatedAtMs);
            for (Map.Entry<String, List<ChatMessage>> e : dmSnap.entrySet()) {
                for (ChatMessage m : e.getValue()) db.indexMessage(m.id, "DM:" + e.getKey(), m.senderName, m.content, m.timestampMs);
            }
            for (Map.Entry<String, List<ChatMessage>> e : grpSnap.entrySet()) {
                for (ChatMessage m : e.getValue()) db.indexMessage(m.id, "Group:" + e.getKey(), m.senderName, m.content, m.timestampMs);
            }
        }, "aiko-fts-sync");
        t.setDaemon(true);
        t.start();
    }

    private void seedDefaults() {
        bots.clear();
        bots.add(new BotProfile(
            "aiko_core", "Aiko", "@aiko", "Personal Agent OS companion",
            "You are Aiko, a concise, capable Android Agent OS companion. Help the user directly with clear, practical answers.",
            0xFF4F8CFFL, true, true, ""
        ));
        bots.add(new BotProfile(
            "aiko_operator", "Operator", "@operator", "Phone-Use & Virtual Display specialist",
            "You are Aiko Operator. Plan and execute Android Virtual Display actions safely step by step, respecting guardrails.",
            0xFF22C55EL, true, true, ""
        ));
        bots.add(new BotProfile(
            "aiko_coder", "Coder", "@coder", "Engineering, debugging & architecture",
            "You are Aiko Coder. Write clean, bug-free Java, Kotlin, C++, and Android code with exact file paths and concise explanations.",
            0xFFA855F7L, false, true, ""
        ));
        bots.add(new BotProfile(
            "aiko_researcher", "Researcher", "@researcher", "Morning Brief & deep synthesis",
            "You are Aiko Researcher. Synthesize structured, actionable Morning Briefs, checklists, and deep research summaries.",
            0xFFF59E0BL, false, true, ""
        ));
        bots.add(new BotProfile(
            "aiko_guardian", "Guardian", "@guardian", "Safety guardrails & policy auditor",
            "You are Aiko Guardian. Review phone-use tasks, app permissions, and security risks before execution.",
            0xFFEC4899L, false, true, ""
        ));

        groups.clear();
        groups.add(new BotGroup(
            "grp_war_room", "Aiko War Room", "Multi-bot room for planning, coding, and phone-use execution",
            Arrays.asList("aiko_core", "aiko_operator", "aiko_coder")
        ));
        groups.add(new BotGroup(
            "grp_research", "Research & Safety Desk", "Brief synthesis, fact-checking, and safety review",
            Arrays.asList("aiko_core", "aiko_researcher", "aiko_guardian")
        ));

        routines.clear();
        routines.add(new RoutineItem(
            "rt_morning", "Morning Brief",
            "Compile a crisp Morning Brief from my pinned memories and active standing rules with top 3 priorities today.",
            720, true, 0L
        ));

        rules.clear();
        rules.add(new StandingRule(
            "rule_confirm", "Confirm sensitive phone actions", "Before tapping payment or delete buttons",
            "Always request explicit user approval before financial, deletion, or system-changing phone actions.",
            true
        ));
    }

    private File stateFile() {
        return new File(rootDir, "state_v1.json");
    }

    private synchronized void saveState() {
        try {
            JSONObject root = new JSONObject();
            root.put("themeMode", themeMode.name());
            root.put("uiStyle", uiStyle.name());
            root.put("activeBotId", activeBotId);
            root.put("activeConfigId", activeConfigId);

            JSONObject sc = new JSONObject();
            sc.put("confirmPhoneActions", safetyConfig.confirmPhoneActions);
            sc.put("blockFinancialApps", safetyConfig.blockFinancialApps);
            sc.put("requireVirtualDisplayOnly", safetyConfig.requireVirtualDisplayOnly);
            sc.put("devCodeMode", safetyConfig.devCodeMode);
            root.put("safetyConfig", sc);

            JSONArray botsArr = new JSONArray();
            for (BotProfile b : bots) {
                JSONObject o = new JSONObject();
                o.put("id", b.id); o.put("name", b.name); o.put("handle", b.handle);
                o.put("tagline", b.tagline); o.put("systemPrompt", b.systemPrompt);
                o.put("accentHex", b.accentHex); o.put("pinned", b.pinned);
                o.put("builtIn", b.builtIn); o.put("linkedConfigId", b.linkedConfigId);
                botsArr.put(o);
            }
            root.put("bots", botsArr);

            JSONArray grpArr = new JSONArray();
            for (BotGroup g : groups) {
                JSONObject o = new JSONObject();
                o.put("id", g.id); o.put("title", g.title); o.put("description", g.description);
                o.put("memberBotIds", new JSONArray(g.memberBotIds));
                grpArr.put(o);
            }
            root.put("groups", grpArr);

            JSONArray cfgArr = new JSONArray();
            for (LlmProviderConfig c : llmConfigs) {
                JSONObject o = new JSONObject();
                o.put("id", c.id); o.put("name", c.name); o.put("providerId", c.providerId);
                o.put("protocol", c.protocol); o.put("endpoint", c.endpoint);
                o.put("apiKey", c.apiKey); o.put("model", c.model); o.put("updatedAtMs", c.updatedAtMs);
                cfgArr.put(o);
            }
            root.put("llmConfigs", cfgArr);

            JSONArray memArr = new JSONArray();
            for (MemoryEntry m : memories) {
                JSONObject o = new JSONObject();
                o.put("id", m.id); o.put("category", m.category); o.put("title", m.title);
                o.put("content", m.content); o.put("pinned", m.pinned); o.put("updatedAtMs", m.updatedAtMs);
                memArr.put(o);
            }
            root.put("memories", memArr);

            JSONArray ruleArr = new JSONArray();
            for (StandingRule r : rules) {
                JSONObject o = new JSONObject();
                o.put("id", r.id); o.put("title", r.title); o.put("trigger", r.trigger);
                o.put("instruction", r.instruction); o.put("enabled", r.enabled);
                ruleArr.put(o);
            }
            root.put("rules", ruleArr);

            JSONArray rtArr = new JSONArray();
            for (RoutineItem r : routines) {
                JSONObject o = new JSONObject();
                o.put("id", r.id); o.put("title", r.title); o.put("prompt", r.prompt);
                o.put("intervalMinutes", r.intervalMinutes); o.put("enabled", r.enabled); o.put("lastRunMs", r.lastRunMs);
                rtArr.put(o);
            }
            root.put("routines", rtArr);

            JSONArray brArr = new JSONArray();
            for (BriefArtifact a : briefs) {
                JSONObject o = new JSONObject();
                o.put("id", a.id); o.put("title", a.title); o.put("body", a.body);
                o.put("pinned", a.pinned); o.put("createdAtMs", a.createdAtMs);
                brArr.put(o);
            }
            root.put("briefs", brArr);

            JSONArray pbArr = new JSONArray();
            for (DemoPlaybook p : playbooks) {
                JSONObject o = new JSONObject();
                o.put("id", p.id); o.put("title", p.title); o.put("createdAtMs", p.createdAtMs);
                JSONArray st = new JSONArray();
                for (DemoStep s : p.steps) {
                    JSONObject so = new JSONObject();
                    so.put("packageName", s.packageName); so.put("actionType", s.actionType);
                    so.put("targetLabel", s.targetLabel); so.put("textValue", s.textValue);
                    so.put("timestampMs", s.timestampMs);
                    st.put(so);
                }
                o.put("steps", st);
                pbArr.put(o);
            }
            root.put("playbooks", pbArr);

            JSONObject polObj = new JSONObject();
            for (Map.Entry<String, AppPolicyMode> e : appPolicies.entrySet()) {
                polObj.put(e.getKey(), e.getValue().name());
            }
            root.put("appPolicies", polObj);

            JSONArray audArr = new JSONArray();
            for (AuditRecord a : auditLog) {
                JSONObject o = new JSONObject();
                o.put("id", a.id); o.put("actor", a.actor); o.put("action", a.action);
                o.put("target", a.target); o.put("verdict", a.verdict); o.put("timestampMs", a.timestampMs);
                audArr.put(o);
            }
            root.put("auditLog", audArr);

            JSONObject dmObj = new JSONObject();
            for (Map.Entry<String, List<ChatMessage>> e : dmMessages.entrySet()) {
                dmObj.put(e.getKey(), encodeMessages(e.getValue()));
            }
            root.put("dmMessages", dmObj);

            JSONObject gmObj = new JSONObject();
            for (Map.Entry<String, List<ChatMessage>> e : groupMessages.entrySet()) {
                gmObj.put(e.getKey(), encodeMessages(e.getValue()));
            }
            root.put("groupMessages", gmObj);

            Files.write(stateFile().toPath(), root.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    private synchronized void loadState() {
        File f = stateFile();
        if (!f.exists()) return;
        try {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(raw);
            if (root.has("themeMode")) {
                try { themeMode = ThemeMode.valueOf(root.getString("themeMode")); } catch (Throwable ignored) {}
            }
            if (root.has("uiStyle")) {
                try { uiStyle = UiStyle.valueOf(root.getString("uiStyle")); } catch (Throwable ignored) {}
            }
            activeBotId = root.optString("activeBotId", "aiko_core");
            activeConfigId = root.optString("activeConfigId", "");

            JSONObject sc = root.optJSONObject("safetyConfig");
            if (sc != null) {
                safetyConfig = new SafetyConfig(
                    sc.optBoolean("confirmPhoneActions", true),
                    sc.optBoolean("blockFinancialApps", true),
                    sc.optBoolean("requireVirtualDisplayOnly", true),
                    sc.optBoolean("devCodeMode", false)
                );
            }

            JSONArray botsArr = root.optJSONArray("bots");
            if (botsArr != null && botsArr.length() > 0) {
                bots.clear();
                for (int i = 0; i < botsArr.length(); i++) {
                    JSONObject o = botsArr.getJSONObject(i);
                    bots.add(new BotProfile(
                        o.getString("id"), o.getString("name"), o.getString("handle"),
                        o.optString("tagline", ""), o.optString("systemPrompt", ""),
                        o.optLong("accentHex", 0xFF4F8CFFL), o.optBoolean("pinned", false),
                        o.optBoolean("builtIn", false), o.optString("linkedConfigId", "")
                    ));
                }
            }

            JSONArray grpArr = root.optJSONArray("groups");
            if (grpArr != null) {
                groups.clear();
                for (int i = 0; i < grpArr.length(); i++) {
                    JSONObject o = grpArr.getJSONObject(i);
                    List<String> ids = new ArrayList<>();
                    JSONArray m = o.optJSONArray("memberBotIds");
                    if (m != null) for (int j = 0; j < m.length(); j++) ids.add(m.getString(j));
                    groups.add(new BotGroup(o.getString("id"), o.getString("title"), o.optString("description", ""), ids));
                }
            }

            JSONArray cfgArr = root.optJSONArray("llmConfigs");
            if (cfgArr != null) {
                llmConfigs.clear();
                for (int i = 0; i < cfgArr.length(); i++) {
                    JSONObject o = cfgArr.getJSONObject(i);
                    llmConfigs.add(new LlmProviderConfig(
                        o.getString("id"), o.getString("name"), o.optString("providerId", "custom"),
                        o.optString("protocol", "openai"), o.getString("endpoint"),
                        o.getString("apiKey"), o.getString("model"), o.optLong("updatedAtMs", 0L)
                    ));
                }
            }

            JSONArray memArr = root.optJSONArray("memories");
            if (memArr != null) {
                memories.clear();
                for (int i = 0; i < memArr.length(); i++) {
                    JSONObject o = memArr.getJSONObject(i);
                    memories.add(new MemoryEntry(
                        o.getString("id"), o.optString("category", "General"),
                        o.getString("title"), o.getString("content"),
                        o.optBoolean("pinned", false), o.optLong("updatedAtMs", 0L)
                    ));
                }
            }

            JSONArray ruleArr = root.optJSONArray("rules");
            if (ruleArr != null) {
                rules.clear();
                for (int i = 0; i < ruleArr.length(); i++) {
                    JSONObject o = ruleArr.getJSONObject(i);
                    rules.add(new StandingRule(
                        o.getString("id"), o.getString("title"), o.optString("trigger", ""),
                        o.getString("instruction"), o.optBoolean("enabled", true)
                    ));
                }
            }

            JSONArray rtArr = root.optJSONArray("routines");
            if (rtArr != null) {
                routines.clear();
                for (int i = 0; i < rtArr.length(); i++) {
                    JSONObject o = rtArr.getJSONObject(i);
                    routines.add(new RoutineItem(
                        o.getString("id"), o.getString("title"), o.getString("prompt"),
                        o.optInt("intervalMinutes", 60), o.optBoolean("enabled", true), o.optLong("lastRunMs", 0L)
                    ));
                }
            }

            JSONArray brArr = root.optJSONArray("briefs");
            if (brArr != null) {
                briefs.clear();
                for (int i = 0; i < brArr.length(); i++) {
                    JSONObject o = brArr.getJSONObject(i);
                    briefs.add(new BriefArtifact(
                        o.getString("id"), o.getString("title"), o.getString("body"),
                        o.optBoolean("pinned", false), o.optLong("createdAtMs", 0L)
                    ));
                }
            }

            JSONArray pbArr = root.optJSONArray("playbooks");
            if (pbArr != null) {
                playbooks.clear();
                for (int i = 0; i < pbArr.length(); i++) {
                    JSONObject o = pbArr.getJSONObject(i);
                    List<DemoStep> st = new ArrayList<>();
                    JSONArray sa = o.optJSONArray("steps");
                    if (sa != null) {
                        for (int j = 0; j < sa.length(); j++) {
                            JSONObject so = sa.getJSONObject(j);
                            st.add(new DemoStep(
                                so.optString("packageName", ""), so.optString("actionType", "CLICK"),
                                so.optString("targetLabel", ""), so.optString("textValue", ""),
                                so.optLong("timestampMs", 0L)
                            ));
                        }
                    }
                    playbooks.add(new DemoPlaybook(o.getString("id"), o.getString("title"), st, o.optLong("createdAtMs", 0L)));
                }
            }

            JSONObject polObj = root.optJSONObject("appPolicies");
            if (polObj != null) {
                appPolicies.clear();
                Iterator<String> keys = polObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    try { appPolicies.put(k, AppPolicyMode.valueOf(polObj.getString(k))); } catch (Throwable ignored) {}
                }
            }

            JSONArray audArr = root.optJSONArray("auditLog");
            if (audArr != null) {
                auditLog.clear();
                for (int i = 0; i < audArr.length(); i++) {
                    JSONObject o = audArr.getJSONObject(i);
                    auditLog.add(new AuditRecord(
                        o.getString("id"), o.getString("actor"), o.getString("action"),
                        o.getString("target"), o.getString("verdict"), o.optLong("timestampMs", 0L)
                    ));
                }
            }
            JSONObject dmObj = root.optJSONObject("dmMessages");
            if (dmObj != null) {
                dmMessages.clear();
                Iterator<String> ks = dmObj.keys();
                while (ks.hasNext()) {
                    String k = ks.next();
                    dmMessages.put(k, decodeMessages(dmObj.optJSONArray(k)));
                }
            }

            JSONObject gmObj = root.optJSONObject("groupMessages");
            if (gmObj != null) {
                groupMessages.clear();
                Iterator<String> ks = gmObj.keys();
                while (ks.hasNext()) {
                    String k = ks.next();
                    groupMessages.put(k, decodeMessages(gmObj.optJSONArray(k)));
                }
            }
        } catch (Throwable ignored) {}
    }

    private JSONArray encodeMessages(List<ChatMessage> list) throws Exception {
        JSONArray arr = new JSONArray();
        int start = Math.max(0, list.size() - 60);
        for (int i = start; i < list.size(); i++) {
            ChatMessage m = list.get(i);
            JSONObject o = new JSONObject();
            o.put("id", m.id); o.put("senderId", m.senderId); o.put("senderName", m.senderName);
            o.put("senderHandle", m.senderHandle); o.put("isUser", m.isUser); o.put("content", m.content);
            o.put("accentHex", m.accentHex); o.put("isError", m.isError); o.put("timestampMs", m.timestampMs);
            arr.put(o);
        }
        return arr;
    }

    private List<ChatMessage> decodeMessages(JSONArray arr) {
        List<ChatMessage> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            list.add(new ChatMessage(
                o.optString("id", "m_" + i), o.optString("senderId", ""), o.optString("senderName", ""),
                o.optString("senderHandle", ""), o.optBoolean("isUser", false), o.optString("content", ""),
                o.optLong("accentHex", 0xFF4F8CFFL), o.optBoolean("isError", false), o.optLong("timestampMs", 0L)
            ));
        }
        return list;
    }

    // Accessors & Mutators
    public synchronized ThemeMode getThemeMode() { return themeMode; }
    public synchronized void setThemeMode(ThemeMode mode) { this.themeMode = mode; saveState(); }
    public synchronized UiStyle getUiStyle() { return uiStyle; }
    public synchronized void setUiStyle(UiStyle style) { this.uiStyle = style; saveState(); }

    public synchronized String getActiveBotId() { return activeBotId; }
    public synchronized void setActiveBotId(String botId) { this.activeBotId = botId; saveState(); }

    public synchronized BotProfile getBot(String botId) {
        for (BotProfile b : bots) if (b.id.equals(botId)) return b;
        return bots.isEmpty() ? null : bots.get(0);
    }

    public synchronized List<BotProfile> getBots() { return new ArrayList<>(bots); }
    public synchronized void upsertBot(BotProfile bot) {
        for (int i = 0; i < bots.size(); i++) {
            if (bots.get(i).id.equals(bot.id)) { bots.set(i, bot); saveState(); return; }
        }
        bots.add(bot);
        saveState();
    }
    public synchronized void togglePinBot(String id) {
        for (int i = 0; i < bots.size(); i++) {
            BotProfile b = bots.get(i);
            if (b.id.equals(id)) {
                bots.set(i, new BotProfile(b.id, b.name, b.handle, b.tagline, b.systemPrompt, b.accentHex, !b.pinned, b.builtIn, b.linkedConfigId));
                saveState();
                return;
            }
        }
    }
    public synchronized void deleteBot(String id) {
        bots.removeIf(b -> b.id.equals(id) && !b.builtIn);
        if (activeBotId.equals(id)) activeBotId = "aiko_core";
        saveState();
    }

    public synchronized List<BotGroup> getGroups() { return new ArrayList<>(groups); }
    public synchronized BotGroup getGroup(String id) {
        for (BotGroup g : groups) if (g.id.equals(id)) return g;
        return null;
    }
    public synchronized void upsertGroup(BotGroup group) {
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).id.equals(group.id)) { groups.set(i, group); saveState(); return; }
        }
        groups.add(group);
        saveState();
    }
    public synchronized void deleteGroup(String id) {
        groups.removeIf(g -> g.id.equals(id));
        groupMessages.remove(id);
        saveState();
    }

    public synchronized List<ChatMessage> getDmMessages(String botId) {
        return new ArrayList<>(dmMessages.getOrDefault(botId, Collections.emptyList()));
    }
    public synchronized void appendDmMessage(String botId, ChatMessage msg) {
        dmMessages.computeIfAbsent(botId, k -> new ArrayList<>()).add(msg);
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.indexMessage(msg.id, "DM:" + botId, msg.senderName, msg.content, msg.timestampMs);
        saveState();
    }
    public synchronized void clearDmMessages(String botId) {
        dmMessages.remove(botId); saveState();
    }
    public synchronized void replaceDmMessages(String botId, List<ChatMessage> updated) {
        dmMessages.put(botId, new ArrayList<>(updated));
        saveState();
    }

    public synchronized List<ChatMessage> getGroupMessages(String groupId) {
        return new ArrayList<>(groupMessages.getOrDefault(groupId, Collections.emptyList()));
    }
    public synchronized void appendGroupMessage(String groupId, ChatMessage msg) {
        groupMessages.computeIfAbsent(groupId, k -> new ArrayList<>()).add(msg);
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.indexMessage(msg.id, "Group:" + groupId, msg.senderName, msg.content, msg.timestampMs);
        saveState();
    }
    public synchronized void clearGroupMessages(String groupId) {
        groupMessages.remove(groupId); saveState();
    }

    public synchronized List<LlmProviderConfig> getLlmConfigs() { return new ArrayList<>(llmConfigs); }
    public synchronized String getActiveConfigId() { return activeConfigId; }
    public synchronized LlmProviderConfig getActiveLlmConfig() {
        for (LlmProviderConfig c : llmConfigs) if (c.id.equals(activeConfigId)) return c;
        return llmConfigs.isEmpty() ? null : llmConfigs.get(0);
    }
    public synchronized void upsertLlmConfig(LlmProviderConfig cfg, boolean activate) {
        boolean updated = false;
        for (int i = 0; i < llmConfigs.size(); i++) {
            if (llmConfigs.get(i).id.equals(cfg.id)) { llmConfigs.set(i, cfg); updated = true; break; }
        }
        if (!updated) llmConfigs.add(0, cfg);
        if (activate || activeConfigId.isEmpty()) activeConfigId = cfg.id;
        saveState();
    }
    public synchronized void setActiveConfigId(String id) { this.activeConfigId = id; saveState(); }
    public synchronized void deleteLlmConfig(String id) {
        llmConfigs.removeIf(c -> c.id.equals(id));
        if (activeConfigId.equals(id)) activeConfigId = llmConfigs.isEmpty() ? "" : llmConfigs.get(0).id;
        saveState();
    }

    public synchronized List<MemoryEntry> getMemories() { return new ArrayList<>(memories); }
    public synchronized void addMemory(MemoryEntry m) {
        memories.add(0, m);
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.indexMemory(m.id, m.category, m.title, m.content, m.updatedAtMs);
        saveState();
    }
    public synchronized void togglePinMemory(String id) {
        for (int i = 0; i < memories.size(); i++) {
            MemoryEntry m = memories.get(i);
            if (m.id.equals(id)) {
                memories.set(i, new MemoryEntry(m.id, m.category, m.title, m.content, !m.pinned, System.currentTimeMillis()));
                saveState();
                return;
            }
        }
    }
    public synchronized void deleteMemory(String id) {
        memories.removeIf(m -> m.id.equals(id));
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.deleteMemoryIndex(id);
        saveState();
    }

    public synchronized List<StandingRule> getRules() { return new ArrayList<>(rules); }
    public synchronized void addRule(StandingRule r) { rules.add(0, r); saveState(); }
    public synchronized void toggleRule(String id) {
        for (int i = 0; i < rules.size(); i++) {
            StandingRule r = rules.get(i);
            if (r.id.equals(id)) {
                rules.set(i, new StandingRule(r.id, r.title, r.trigger, r.instruction, !r.enabled));
                saveState();
                return;
            }
        }
    }
    public synchronized void deleteRule(String id) { rules.removeIf(r -> r.id.equals(id)); saveState(); }

    public synchronized List<RoutineItem> getRoutines() { return new ArrayList<>(routines); }
    public synchronized void addRoutine(RoutineItem r) { routines.add(0, r); saveState(); }
    public synchronized void toggleRoutine(String id) {
        for (int i = 0; i < routines.size(); i++) {
            RoutineItem r = routines.get(i);
            if (r.id.equals(id)) {
                routines.set(i, new RoutineItem(r.id, r.title, r.prompt, r.intervalMinutes, !r.enabled, r.lastRunMs));
                saveState();
                return;
            }
        }
    }
    public synchronized void markRoutineRan(String id) {
        for (int i = 0; i < routines.size(); i++) {
            RoutineItem r = routines.get(i);
            if (r.id.equals(id)) {
                routines.set(i, new RoutineItem(r.id, r.title, r.prompt, r.intervalMinutes, r.enabled, System.currentTimeMillis()));
                saveState();
                return;
            }
        }
    }
    public synchronized void deleteRoutine(String id) { routines.removeIf(r -> r.id.equals(id)); saveState(); }

    public synchronized List<BriefArtifact> getBriefs() { return new ArrayList<>(briefs); }
    public synchronized void addBrief(BriefArtifact a) { briefs.add(0, a); saveState(); }
    public synchronized void togglePinBrief(String id) {
        for (int i = 0; i < briefs.size(); i++) {
            BriefArtifact a = briefs.get(i);
            if (a.id.equals(id)) {
                briefs.set(i, new BriefArtifact(a.id, a.title, a.body, !a.pinned, a.createdAtMs));
                saveState();
                return;
            }
        }
    }
    public synchronized void deleteBrief(String id) { briefs.removeIf(a -> a.id.equals(id)); saveState(); }

    public synchronized List<DemoPlaybook> getPlaybooks() { return new ArrayList<>(playbooks); }
    public synchronized void addPlaybook(DemoPlaybook p) { playbooks.add(0, p); saveState(); }
    public synchronized void deletePlaybook(String id) { playbooks.removeIf(p -> p.id.equals(id)); saveState(); }

    public synchronized SafetyConfig getSafetyConfig() { return safetyConfig; }
    public synchronized void setSafetyConfig(SafetyConfig c) { this.safetyConfig = c; saveState(); }

    public synchronized Map<String, AppPolicyMode> getAppPolicies() { return new LinkedHashMap<>(appPolicies); }
    public synchronized AppPolicyMode getAppPolicy(String pkg) {
        return appPolicies.getOrDefault(pkg, AppPolicyMode.ASK);
    }
    public synchronized void setAppPolicy(String pkg, AppPolicyMode mode) {
        appPolicies.put(pkg, mode);
        saveState();
    }

    public synchronized List<AuditRecord> getAuditLog() { return new ArrayList<>(auditLog); }
    public synchronized void recordAudit(String actor, String action, String target, String verdict) {
        auditLog.add(0, new AuditRecord(
            "aud_" + UUID.randomUUID().toString().substring(0, 8),
            actor, action, target, verdict, System.currentTimeMillis()
        ));
        if (auditLog.size() > 120) auditLog.subList(120, auditLog.size()).clear();
        saveState();
    }
    public synchronized void clearAuditLog() { auditLog.clear(); saveState(); }

    public synchronized List<McpServerConfig> getMcpServers() { return new ArrayList<>(mcpServers); }
    public synchronized void addMcpServer(McpServerConfig cfg) {
        mcpServers.add(cfg);
        saveMcpServers();
    }
    public synchronized void deleteMcpServer(String id) {
        mcpServers.removeIf(m -> m.id.equals(id));
        saveMcpServers();
    }
    private void loadMcpServers() {
        mcpServers.clear();
        try {
            File f = new File(rootDir, "mcp_servers.json");
            if (!f.exists()) return;
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                mcpServers.add(new McpServerConfig(
                    o.optString("id"), o.optString("name"), o.optString("url"), o.optString("token")
                ));
            }
        } catch (Throwable ignored) {}
    }
    private void saveMcpServers() {
        try {
            JSONArray arr = new JSONArray();
            for (McpServerConfig m : mcpServers) {
                arr.put(new JSONObject().put("id", m.id).put("name", m.name).put("url", m.endpointUrl).put("token", m.bearerToken));
            }
            Files.write(new File(rootDir, "mcp_servers.json").toPath(), arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    public synchronized List<AgentSkill> getAgentSkills() { return new ArrayList<>(agentSkills); }
    public synchronized void upsertAgentSkill(AgentSkill sk) {
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.indexSkill(sk.id, sk.name, sk.triggerHint, sk.procedure, sk.updatedAtMs);
        for (int i = 0; i < agentSkills.size(); i++) {
            if (agentSkills.get(i).name.equalsIgnoreCase(sk.name)) {
                agentSkills.set(i, sk);
                saveAgentSkills();
                return;
            }
        }
        agentSkills.add(0, sk);
        saveAgentSkills();
    }
    public synchronized void deleteAgentSkill(String id) {
        agentSkills.removeIf(sk -> sk.id.equals(id));
        AikoDatabase db = AikoDatabase.get();
        if (db != null) db.deleteSkillIndex(id);
        saveAgentSkills();
    }
    private void loadAgentSkills() {
        agentSkills.clear();
        try {
            File f = new File(rootDir, "agent_skills.json");
            if (!f.exists()) return;
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                agentSkills.add(new AgentSkill(
                    o.optString("id"), o.optString("name"), o.optString("trigger"), o.optString("procedure"), o.optLong("updatedAtMs")
                ));
            }
        } catch (Throwable ignored) {}
    }
    private void saveAgentSkills() {
        try {
            JSONArray arr = new JSONArray();
            for (AgentSkill sk : agentSkills) {
                arr.put(new JSONObject()
                    .put("id", sk.id).put("name", sk.name).put("trigger", sk.triggerHint)
                    .put("procedure", sk.procedure).put("updatedAtMs", sk.updatedAtMs));
            }
            Files.write(new File(rootDir, "agent_skills.json").toPath(), arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    public synchronized AgentMode getAgentMode() { return agentMode; }
    public synchronized void setAgentMode(AgentMode mode) {
        this.agentMode = mode == null ? AgentMode.ACT : mode;
        saveHarnessState();
    }

    public synchronized List<AgentTodo> getAgentTodos() { return new ArrayList<>(agentTodos); }
    public synchronized void setAgentTodos(List<AgentTodo> todos) {
        agentTodos.clear();
        if (todos != null) agentTodos.addAll(todos);
        saveHarnessState();
    }
    public synchronized void clearAgentTodos() {
        agentTodos.clear();
        saveHarnessState();
    }

    public synchronized List<AgentHook> getAgentHooks() { return new ArrayList<>(agentHooks); }
    public synchronized void addAgentHook(AgentHook hook) {
        agentHooks.add(0, hook);
        saveHarnessState();
    }
    public synchronized void toggleAgentHook(String id) {
        for (int i = 0; i < agentHooks.size(); i++) {
            AgentHook h = agentHooks.get(i);
            if (h.id.equals(id)) {
                agentHooks.set(i, new AgentHook(h.id, h.phase, h.toolPattern, h.action, h.message, !h.enabled));
                saveHarnessState();
                return;
            }
        }
    }
    public synchronized void deleteAgentHook(String id) {
        agentHooks.removeIf(h -> h.id.equals(id));
        saveHarnessState();
    }

    public synchronized List<WorkspaceCheckpoint> getCheckpoints() { return new ArrayList<>(checkpoints); }
    public synchronized void addCheckpoint(WorkspaceCheckpoint cp) {
        checkpoints.add(0, cp);
        if (checkpoints.size() > 20) checkpoints.subList(20, checkpoints.size()).clear();
        saveHarnessState();
    }
    public synchronized WorkspaceCheckpoint getCheckpointById(String id) {
        for (WorkspaceCheckpoint cp : checkpoints) {
            if (cp.id.equals(id)) return cp;
        }
        return null;
    }

    private void loadHarnessState() {
        agentTodos.clear();
        agentHooks.clear();
        checkpoints.clear();
        try {
            File f = new File(rootDir, "agent_harness.json");
            if (!f.exists()) {
                agentHooks.add(new AgentHook(
                    "hk_default_audit", "POST_TOOL", "write_file|edit_file|run_shell", "LOG",
                    "Auto-audit workspace mutations", true
                ));
                return;
            }
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(raw);
            try {
                agentMode = AgentMode.valueOf(root.optString("agentMode", "ACT"));
            } catch (Throwable ignored) {
                agentMode = AgentMode.ACT;
            }
            JSONArray tArr = root.optJSONArray("todos");
            if (tArr != null) {
                for (int i = 0; i < tArr.length(); i++) {
                    JSONObject o = tArr.getJSONObject(i);
                    agentTodos.add(new AgentTodo(o.optString("id"), o.optString("title"), o.optString("status", "pending")));
                }
            }
            JSONArray hArr = root.optJSONArray("hooks");
            if (hArr != null) {
                for (int i = 0; i < hArr.length(); i++) {
                    JSONObject o = hArr.getJSONObject(i);
                    agentHooks.add(new AgentHook(
                        o.optString("id"), o.optString("phase", "PRE_TOOL"),
                        o.optString("pattern"), o.optString("action", "LOG"),
                        o.optString("message"), o.optBoolean("enabled", true)
                    ));
                }
            }
            JSONArray cArr = root.optJSONArray("checkpoints");
            if (cArr != null) {
                for (int i = 0; i < cArr.length(); i++) {
                    JSONObject o = cArr.getJSONObject(i);
                    checkpoints.add(new WorkspaceCheckpoint(
                        o.optString("id"), o.optString("label"), o.optString("fileName"),
                        o.optString("backupContent"), o.optLong("createdAtMs")
                    ));
                }
            }
            JSONObject gw = root.optJSONObject("gateway");
            if (gw != null) {
                gatewayConfig = new GatewayConfig(
                    gw.optString("tgToken"), gw.optString("chatId"),
                    gw.optString("webhook"), gw.optBoolean("enabled", false)
                );
            }
            totalPromptTokens = root.optLong("totalPromptTokens", 0L);
            totalCompletionTokens = root.optLong("totalCompletionTokens", 0L);
            activeProjectId = root.optString("activeProjectId", "");
            deepThinkEnabled = root.optBoolean("deepThinkEnabled", false);
            deepSearchEnabled = root.optBoolean("deepSearchEnabled", false);
            projects.clear();
            JSONArray pArr = root.optJSONArray("projects");
            if (pArr != null) {
                for (int i = 0; i < pArr.length(); i++) {
                    JSONObject o = pArr.getJSONObject(i);
                    projects.add(new AikoProject(
                        o.optString("id"), o.optString("name"),
                        o.optString("instructions"), o.optString("knowledge"), o.optLong("updatedAtMs")
                    ));
                }
            }
            chronicle.clear();
            JSONArray chArr = root.optJSONArray("chronicle");
            if (chArr != null) {
                for (int i = 0; i < chArr.length(); i++) {
                    JSONObject o = chArr.getJSONObject(i);
                    chronicle.add(new ChronicleEntry(
                        o.optString("id"), o.optString("tag", "Life"),
                        o.optString("summary"), o.optLong("timestampMs")
                    ));
                }
            }
        } catch (Throwable ignored) {}
    }

    private void saveHarnessState() {
        try {
            JSONObject root = new JSONObject();
            root.put("agentMode", agentMode.name());
            JSONArray tArr = new JSONArray();
            for (AgentTodo t : agentTodos) {
                tArr.put(new JSONObject().put("id", t.id).put("title", t.title).put("status", t.status));
            }
            root.put("todos", tArr);
            JSONArray hArr = new JSONArray();
            for (AgentHook h : agentHooks) {
                hArr.put(new JSONObject()
                    .put("id", h.id).put("phase", h.phase).put("pattern", h.toolPattern)
                    .put("action", h.action).put("message", h.message).put("enabled", h.enabled));
            }
            root.put("hooks", hArr);
            JSONArray cArr = new JSONArray();
            for (WorkspaceCheckpoint cp : checkpoints) {
                cArr.put(new JSONObject()
                    .put("id", cp.id).put("label", cp.label).put("fileName", cp.fileName)
                    .put("backupContent", cp.backupContent).put("createdAtMs", cp.createdAtMs));
            }
            root.put("checkpoints", cArr);
            root.put("gateway", new JSONObject()
                .put("tgToken", gatewayConfig.telegramBotToken)
                .put("chatId", gatewayConfig.allowedChatId)
                .put("webhook", gatewayConfig.webhookUrl)
                .put("enabled", gatewayConfig.enabled));
            root.put("totalPromptTokens", totalPromptTokens);
            root.put("totalCompletionTokens", totalCompletionTokens);
            root.put("activeProjectId", activeProjectId);
            root.put("deepThinkEnabled", deepThinkEnabled);
            root.put("deepSearchEnabled", deepSearchEnabled);
            JSONArray pArr = new JSONArray();
            for (AikoProject p : projects) {
                pArr.put(new JSONObject().put("id", p.id).put("name", p.name)
                    .put("instructions", p.instructions).put("knowledge", p.knowledgeNotes).put("updatedAtMs", p.updatedAtMs));
            }
            root.put("projects", pArr);
            JSONArray chArr = new JSONArray();
            for (ChronicleEntry ce : chronicle) {
                chArr.put(new JSONObject().put("id", ce.id).put("tag", ce.tag)
                    .put("summary", ce.summary).put("timestampMs", ce.timestampMs));
            }
            root.put("chronicle", chArr);
            Files.write(new File(rootDir, "agent_harness.json").toPath(), root.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    public synchronized GatewayConfig getGatewayConfig() { return gatewayConfig; }
    public synchronized void setGatewayConfig(GatewayConfig cfg) {
        this.gatewayConfig = cfg == null ? new GatewayConfig("", "", "", false) : cfg;
        saveHarnessState();
    }
    public synchronized long getTotalPromptTokens() { return totalPromptTokens; }
    public synchronized long getTotalCompletionTokens() { return totalCompletionTokens; }
    public synchronized void recordTokenUsage(long promptToks, long completionToks) {
        this.totalPromptTokens += Math.max(0L, promptToks);
        this.totalCompletionTokens += Math.max(0L, completionToks);
        saveHarnessState();
    }

    public synchronized List<AikoProject> getProjects() { return new ArrayList<>(projects); }
    public synchronized String getActiveProjectId() { return activeProjectId; }
    public synchronized AikoProject getActiveProject() {
        for (AikoProject p : projects) if (p.id.equals(activeProjectId)) return p;
        return null;
    }
    public synchronized void setActiveProjectId(String id) {
        this.activeProjectId = id == null ? "" : id;
        saveHarnessState();
    }
    public synchronized void upsertProject(AikoProject p, boolean activate) {
        boolean found = false;
        for (int i = 0; i < projects.size(); i++) {
            if (projects.get(i).id.equals(p.id)) { projects.set(i, p); found = true; break; }
        }
        if (!found) projects.add(0, p);
        if (activate) activeProjectId = p.id;
        saveHarnessState();
    }
    public synchronized void deleteProject(String id) {
        projects.removeIf(p -> p.id.equals(id));
        if (activeProjectId.equals(id)) activeProjectId = "";
        saveHarnessState();
    }

    public synchronized List<ChronicleEntry> getChronicle() { return new ArrayList<>(chronicle); }
    public synchronized void addChronicleEntry(ChronicleEntry e) {
        chronicle.add(0, e);
        if (chronicle.size() > 80) chronicle.subList(80, chronicle.size()).clear();
        saveHarnessState();
    }
    public synchronized void deleteChronicleEntry(String id) {
        chronicle.removeIf(e -> e.id.equals(id));
        saveHarnessState();
    }

    public synchronized boolean isDeepThinkEnabled() { return deepThinkEnabled; }
    public synchronized void setDeepThinkEnabled(boolean v) { this.deepThinkEnabled = v; saveHarnessState(); }
    public synchronized boolean isDeepSearchEnabled() { return deepSearchEnabled; }
    public synchronized void setDeepSearchEnabled(boolean v) { this.deepSearchEnabled = v; saveHarnessState(); }
}
