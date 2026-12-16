package com.suvo.aiko.core;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class AikoTerminalEngine {
    public static final class TerminalSession {
        public final String id;
        public String title;
        public String cwd;
        public boolean useShizuku;
        public final List<String> lines = new CopyOnWriteArrayList<>();
        public final List<String> history = new CopyOnWriteArrayList<>();

        public TerminalSession(String id, String title, String cwd) {
            this.id = id;
            this.title = title;
            this.cwd = cwd;
            this.lines.add("Aiko Shell · " + cwd);
            this.lines.add("Type any Linux/Android command (ls, pwd, cat, sh, git, env) or toggle Shizuku.");
        }
    }

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d]*m");
    private static volatile AikoTerminalEngine instance;
    private final List<TerminalSession> sessions = new CopyOnWriteArrayList<>();

    public static synchronized AikoTerminalEngine get(Context ctx) {
        if (instance == null) {
            instance = new AikoTerminalEngine();
            instance.createSession(ctx);
        }
        return instance;
    }

    private AikoTerminalEngine() {}

    public List<TerminalSession> getSessions() {
        return new ArrayList<>(sessions);
    }

    public TerminalSession createSession(Context ctx) {
        File root = AikoWorkspaceEngine.get().getWorkspaceRoot(ctx);
        String id = "term_" + UUID.randomUUID().toString().substring(0, 6);
        TerminalSession s = new TerminalSession(id, "Shell " + (sessions.size() + 1), root.getAbsolutePath());
        sessions.add(s);
        return s;
    }

    public void closeSession(String id) {
        if (sessions.size() <= 1) return;
        sessions.removeIf(s -> s.id.equals(id));
    }

    public String runCommand(Context ctx, TerminalSession session, String rawCmd) {
        String cmd = rawCmd == null ? "" : rawCmd.trim();
        if (cmd.isEmpty()) return "";
        session.history.add(cmd);
        String shortDir = new File(session.cwd).getName();
        session.lines.add("$ [" + shortDir + "] " + cmd);

        if ("clear".equals(cmd)) {
            session.lines.clear();
            return "";
        }
        if (cmd.equals("cd") || cmd.startsWith("cd ")) {
            String arg = cmd.length() > 2 ? cmd.substring(2).trim() : "";
            File target = arg.isEmpty() || "~".equals(arg)
                ? AikoWorkspaceEngine.get().getWorkspaceRoot(ctx)
                : (arg.startsWith("/") ? new File(arg) : new File(session.cwd, arg));
            try {
                File canon = target.getCanonicalFile();
                if (canon.exists() && canon.isDirectory()) {
                    session.cwd = canon.getAbsolutePath();
                    session.lines.add(session.cwd);
                } else {
                    session.lines.add("cd: no such directory: " + arg);
                }
            } catch (Throwable t) {
                session.lines.add("cd error: " + t.getMessage());
            }
            trimLines(session);
            return session.cwd;
        }

        String output;
        if (session.useShizuku && VirtualDisplayController.get().isShizukuReady()) {
            output = VirtualDisplayController.get().runShizukuShell("cd '" + session.cwd.replace("'", "'\\''") + "' && " + cmd);
        } else {
            output = runLocalShell(session.cwd, cmd);
        }
        String clean = ANSI.matcher(output == null ? "" : output).replaceAll("").trim();
        if (!clean.isEmpty()) {
            for (String l : clean.split("\n")) {
                session.lines.add(l);
            }
        }
        trimLines(session);
        return clean;
    }

    private String runLocalShell(String cwd, String cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", cmd);
            pb.directory(new File(cwd));
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                int count = 0;
                while ((line = br.readLine()) != null && count < 400) {
                    sb.append(line).append('\n');
                    count++;
                }
            }
            p.waitFor(15, TimeUnit.SECONDS);
            return sb.toString();
        } catch (Throwable t) {
            return "shell error: " + t.getMessage();
        }
    }

    private void trimLines(TerminalSession session) {
        while (session.lines.size() > 500) {
            session.lines.remove(0);
        }
    }
}
