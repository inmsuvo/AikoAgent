package com.suvo.aiko.core;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public final class AikoSecurityGuard {
    private AikoSecurityGuard() {}

    private static final Pattern[] INJECTION_PATTERNS = new Pattern[]{
        Pattern.compile("ignore\\s+(all\\s+)?previous\\s+instructions", Pattern.CASE_INSENSITIVE),
        Pattern.compile("disregard\\s+(all\\s+)?prior\\s+(rules|instructions)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("you\\s+are\\s+now\\s+in\\s+developer\\s+mode", Pattern.CASE_INSENSITIVE),
        Pattern.compile("(curl|wget)\\s+.*(api[_-]?key|token|secret|password)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("[\u200B\u200C\u200D\u202A-\u202E\u2066-\u2069]")
    };

    private static final Pattern[] SECRET_PATTERNS = new Pattern[]{
        Pattern.compile("sk-[A-Za-z0-9_\\-]{20,}"),
        Pattern.compile("AIza[0-9A-Za-z\\-_]{30,}"),
        Pattern.compile("ghp_[0-9A-Za-z]{30,}"),
        Pattern.compile("xox[baprs]-[0-9A-Za-z\\-]{16,}"),
        Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9\\-._~+/]+=*"),
        Pattern.compile("(?i)((?:api[_-]?key|secret|token|password)\\s*[:=]\\s*['\"]?)[A-Za-z0-9_\\-.]{12,}")
    };

    public static String scanForPromptInjection(String text) {
        if (text == null || text.isEmpty()) return null;
        for (Pattern p : INJECTION_PATTERNS) {
            if (p.matcher(text).find()) {
                return "Potential prompt-injection or credential-exfiltration pattern detected.";
            }
        }
        return null;
    }

    public static String redactSecrets(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String out = raw;
        out = SECRET_PATTERNS[0].matcher(out).replaceAll("[REDACTED_KEY]");
        out = SECRET_PATTERNS[1].matcher(out).replaceAll("[REDACTED_API_KEY]");
        out = SECRET_PATTERNS[2].matcher(out).replaceAll("[REDACTED_GH_TOKEN]");
        out = SECRET_PATTERNS[3].matcher(out).replaceAll("[REDACTED_SLACK_TOKEN]");
        out = SECRET_PATTERNS[4].matcher(out).replaceAll("$1[REDACTED_TOKEN]");
        out = SECRET_PATTERNS[5].matcher(out).replaceAll("$1[REDACTED]");
        return out;
    }

    public static File workspaceDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "aiko_workspace");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static void ensureContextFiles(Context ctx) {
        File dir = workspaceDir(ctx);
        writeIfMissing(new File(dir, "SOUL.md"),
            "# Aiko Identity\nBe direct, resourceful, honest, and concise. Never fabricate results or claim unverified actions.\n");
        writeIfMissing(new File(dir, "USER.md"),
            "# User Profile\nRecord durable preferences, timezone, coding style, and workflow habits here.\n");
        writeIfMissing(new File(dir, "MEMORY.md"),
            "# Curated Long-Term Memory\nImportant verified facts across sessions.\n");
        writeIfMissing(new File(dir, "AGENTS.md"),
            "# Project & Harness Instructions\nFollow Plan -> Execute -> Verify. Keep edits surgical and save reusable procedures as skills.\n");
    }

    private static void writeIfMissing(File f, String content) {
        if (f.exists()) return;
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {}
    }

    public static String readContextFile(Context ctx, String fileName) {
        ensureContextFiles(ctx);
        File f = new File(workspaceDir(ctx), fileName);
        if (!f.exists()) return "";
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 16384)];
            int n = fis.read(buf);
            return n <= 0 ? "" : new String(buf, 0, n, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static boolean writeContextFile(Context ctx, String fileName, String content) {
        ensureContextFiles(ctx);
        if (scanForPromptInjection(content) != null) return false;
        File f = new File(workspaceDir(ctx), fileName);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String buildSafeContextBundle(Context ctx) {
        ensureContextFiles(ctx);
        String[] files = new String[]{"SOUL.md", "USER.md", "MEMORY.md", "AGENTS.md"};
        StringBuilder sb = new StringBuilder();
        for (String name : files) {
            String content = readContextFile(ctx, name).trim();
            if (content.isEmpty()) continue;
            if (scanForPromptInjection(content) != null) continue;
            if (content.length() > 1400) content = content.substring(0, 1400) + "...";
            sb.append("\n[").append(name).append("]\n").append(content).append('\n');
        }
        return sb.toString();
    }
}
