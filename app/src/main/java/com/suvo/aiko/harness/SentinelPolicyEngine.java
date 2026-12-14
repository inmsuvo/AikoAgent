package com.suvo.aiko.harness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SentinelPolicyEngine {

    private final List<AgentModel.StandingRule> standingRules = new ArrayList<>();
    private final Map<String, Boolean> appWriteAllowed = new HashMap<>();
    private final Set<String> blockedPackages = new HashSet<>();

    private static final String[] HARD_BLOCK_PATTERNS = {
        "rm -rf /",
        "format ",
        "mkfs",
        "dd if=",
        "upi pin",
        "cvv",
        "card number"
    };

    private static final Set<String> READ_ONLY_TOOLS = new HashSet<>();

    static {
        READ_ONLY_TOOLS.add("phone_snapshot");
        READ_ONLY_TOOLS.add("memory_search");
        READ_ONLY_TOOLS.add("web_fetch");
    }

    public SentinelPolicyEngine() {
        blockedPackages.add("com.phonepe.app");
        blockedPackages.add("net.one97.paytm");
        blockedPackages.add("com.google.android.apps.nbu.paisa.user");
    }

    public synchronized void loadRules(List<AgentModel.StandingRule> rules) {
        standingRules.clear();
        if (rules != null) {
            standingRules.addAll(rules);
        }
    }

    public synchronized List<AgentModel.StandingRule> getStandingRules() {
        return Collections.unmodifiableList(new ArrayList<>(standingRules));
    }

    public synchronized AgentModel.StandingRule addStandingRule(
        String toolName,
        String scopePattern,
        AgentModel.PolicyDecision decision,
        String label
    ) {
        AgentModel.StandingRule rule = new AgentModel.StandingRule(
            UUID.randomUUID().toString(),
            toolName,
            scopePattern == null ? "*" : scopePattern,
            decision,
            label == null || label.isEmpty() ? (toolName + " (" + decision.name() + ")") : label
        );
        standingRules.add(0, rule);
        return rule;
    }

    public synchronized void removeStandingRule(String ruleId) {
        standingRules.removeIf(r -> r.id.equals(ruleId));
    }

    public synchronized void setAppWritePermission(String packageName, boolean allowed) {
        if (packageName != null && !packageName.isEmpty()) {
            appWriteAllowed.put(packageName, allowed);
        }
    }

    public synchronized boolean isAppWriteAllowed(String packageName) {
        if (packageName == null) return false;
        if (blockedPackages.contains(packageName)) return false;
        Boolean allowed = appWriteAllowed.get(packageName);
        return allowed == null || allowed;
    }

    public synchronized void setAppBlocked(String packageName, boolean blocked) {
        if (packageName == null) return;
        if (blocked) blockedPackages.add(packageName);
        else blockedPackages.remove(packageName);
    }

    public synchronized Set<String> getBlockedPackages() {
        return new HashSet<>(blockedPackages);
    }

    public synchronized AgentModel.PolicyDecision evaluate(String toolName, String argsJson) {
        String lowerArgs = argsJson == null ? "" : argsJson.toLowerCase(Locale.US);
        for (String danger : HARD_BLOCK_PATTERNS) {
            if (lowerArgs.contains(danger)) {
                return AgentModel.PolicyDecision.DENY;
            }
        }

        if ("phone_launch_app".equals(toolName)) {
            for (String blocked : blockedPackages) {
                if (lowerArgs.contains(blocked.toLowerCase(Locale.US))) {
                    return AgentModel.PolicyDecision.DENY;
                }
            }
        }

        for (AgentModel.StandingRule rule : standingRules) {
            boolean toolMatch = "*".equals(rule.toolName) || rule.toolName.equals(toolName);
            boolean scopeMatch = "*".equals(rule.scopePattern)
                || lowerArgs.contains(rule.scopePattern.toLowerCase(Locale.US));
            if (toolMatch && scopeMatch) {
                return rule.decision;
            }
        }

        if (READ_ONLY_TOOLS.contains(toolName)) {
            return AgentModel.PolicyDecision.ALLOW;
        }
        if ("memory_write".equals(toolName) || "skill_save".equals(toolName)) {
            return AgentModel.PolicyDecision.ALLOW;
        }
        return AgentModel.PolicyDecision.ASK;
    }

    public String buildRecommendation(String toolName, String argsJson) {
        if ("shell_exec".equals(toolName)) {
            return "Approve once after checking the shell command.";
        }
        if ("phone_type".equals(toolName)) {
            return "Verify text before typing into the target app.";
        }
        if ("phone_launch_app".equals(toolName) || "phone_tap".equals(toolName) || "phone_swipe".equals(toolName)) {
            return "Safe to allow on the isolated virtual display; you can take over live anytime.";
        }
        if ("schedule_routine".equals(toolName)) {
            return "Allow if you want Aiko to run this recurring routine automatically.";
        }
        return "Review target and payload before approving.";
    }
}
