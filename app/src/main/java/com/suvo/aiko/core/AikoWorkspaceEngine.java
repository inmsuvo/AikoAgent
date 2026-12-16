package com.suvo.aiko.core;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class AikoWorkspaceEngine {
    public static final class FileNode {
        public final String name;
        public final String relativePath;
        public final boolean isDirectory;
        public final long sizeBytes;
        public final long lastModified;

        public FileNode(String name, String relativePath, boolean isDirectory, long sizeBytes, long lastModified) {
            this.name = name;
            this.relativePath = relativePath;
            this.isDirectory = isDirectory;
            this.sizeBytes = sizeBytes;
            this.lastModified = lastModified;
        }
    }

    public static final class GitCommit {
        public final String hash;
        public final String message;
        public final long timestamp;
        public final int fileCount;

        public GitCommit(String hash, String message, long timestamp, int fileCount) {
            this.hash = hash;
            this.message = message;
            this.timestamp = timestamp;
            this.fileCount = fileCount;
        }
    }

    public static final class NoteItem {
        public final String id;
        public final String title;
        public final String body;
        public final boolean pinned;
        public final boolean isTodo;
        public final boolean done;
        public final long updatedAt;

        public NoteItem(String id, String title, String body, boolean pinned, boolean isTodo, boolean done, long updatedAt) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.pinned = pinned;
            this.isTodo = isTodo;
            this.done = done;
            this.updatedAt = updatedAt;
        }
    }

    private static volatile AikoWorkspaceEngine instance;

    public static synchronized AikoWorkspaceEngine get() {
        if (instance == null) instance = new AikoWorkspaceEngine();
        return instance;
    }

    private AikoWorkspaceEngine() {}

    public File getWorkspaceRoot(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "aiko_workspace");
        if (!dir.exists()) {
            dir.mkdirs();
            writeTextFile(new File(dir, "README.md"),
                "# Aiko Workspace\n\nWelcome to your on-device Aiko coding workspace.\nEdit files here, run commands in Terminal, or ask `@coder` to build projects.\n");
            writeTextFile(new File(dir, "hello.py"),
                "def greet(name: str) -> str:\n    return f\"Hello from Aiko OS, {name}!\"\n\nif __name__ == \"__main__\":\n    print(greet(\"Developer\"))\n");
        }
        return dir;
    }

    public File resolveSafe(Context ctx, String relPath) {
        File root = getWorkspaceRoot(ctx);
        if (relPath == null || relPath.trim().isEmpty() || ".".equals(relPath.trim())) return root;
        String clean = relPath.trim().replace("\\", "/");
        while (clean.startsWith("/")) clean = clean.substring(1);
        File target = new File(root, clean);
        try {
            String rootCanon = root.getCanonicalPath();
            String targetCanon = target.getCanonicalPath();
            if (!targetCanon.startsWith(rootCanon)) return root;
        } catch (Throwable ignored) {}
        return target;
    }

    public List<FileNode> listDir(Context ctx, String relDir) {
        File root = getWorkspaceRoot(ctx);
        File dir = resolveSafe(ctx, relDir);
        File[] children = dir.listFiles();
        List<FileNode> out = new ArrayList<>();
        if (children == null) return out;
        Arrays.sort(children, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });
        String rootPath = root.getAbsolutePath();
        for (File f : children) {
            if (f.getName().startsWith(".aiko_git")) continue;
            String abs = f.getAbsolutePath();
            String rel = abs.startsWith(rootPath) ? abs.substring(rootPath.length()) : f.getName();
            while (rel.startsWith("/")) rel = rel.substring(1);
            out.add(new FileNode(f.getName(), rel, f.isDirectory(), f.isDirectory() ? 0L : f.length(), f.lastModified()));
        }
        return out;
    }

    public String readFile(Context ctx, String relPath) {
        File f = resolveSafe(ctx, relPath);
        if (!f.exists() || f.isDirectory()) return "";
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 512 * 1024)];
            int n = fis.read(buf);
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Throwable t) {
            return "";
        }
    }

    public boolean saveFile(Context ctx, String relPath, String content) {
        File f = resolveSafe(ctx, relPath);
        return writeTextFile(f, content == null ? "" : content);
    }

    public boolean createFolder(Context ctx, String relPath) {
        File f = resolveSafe(ctx, relPath);
        return f.exists() || f.mkdirs();
    }

    public boolean deletePath(Context ctx, String relPath) {
        File f = resolveSafe(ctx, relPath);
        File root = getWorkspaceRoot(ctx);
        if (f.equals(root)) return false;
        return deleteRec(f);
    }

    private boolean deleteRec(File f) {
        if (f.isDirectory()) {
            File[] c = f.listFiles();
            if (c != null) for (File ch : c) deleteRec(ch);
        }
        return f.delete();
    }

    private boolean writeTextFile(File f, String content) {
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // ==================== Built-in Git Snapshot Engine ====================
    private File getGitMetaFile(Context ctx) {
        File dir = new File(getWorkspaceRoot(ctx), ".aiko_git");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "commits.json");
    }

    private Map<String, String> snapshotWorkspaceFiles(File root, File cur, Map<String, String> out) {
        File[] list = cur.listFiles();
        if (list == null) return out;
        String rp = root.getAbsolutePath();
        for (File f : list) {
            if (f.getName().startsWith(".aiko_git")) continue;
            if (f.isDirectory()) {
                snapshotWorkspaceFiles(root, f, out);
            } else if (f.length() <= 256 * 1024) {
                String rel = f.getAbsolutePath().substring(rp.length());
                while (rel.startsWith("/")) rel = rel.substring(1);
                try (FileInputStream fis = new FileInputStream(f)) {
                    byte[] b = new byte[(int) f.length()];
                    int n = fis.read(b);
                    out.put(rel, n > 0 ? new String(b, 0, n, StandardCharsets.UTF_8) : "");
                } catch (Throwable ignored) {}
            }
        }
        return out;
    }

    private JSONArray loadCommitArray(Context ctx) {
        File meta = getGitMetaFile(ctx);
        if (!meta.exists()) return new JSONArray();
        try (FileInputStream fis = new FileInputStream(meta)) {
            byte[] b = new byte[(int) Math.min(meta.length(), 4 * 1024 * 1024)];
            int n = fis.read(b);
            return n > 0 ? new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8)) : new JSONArray();
        } catch (Throwable ignored) {
            return new JSONArray();
        }
    }

    public List<GitCommit> getGitLog(Context ctx) {
        JSONArray arr = loadCommitArray(ctx);
        List<GitCommit> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONObject files = o.optJSONObject("files");
            out.add(new GitCommit(
                o.optString("hash", ""),
                o.optString("message", ""),
                o.optLong("timestamp", 0L),
                files != null ? files.length() : 0
            ));
        }
        return out;
    }

    public String getGitDiffStatus(Context ctx) {
        File root = getWorkspaceRoot(ctx);
        Map<String, String> current = snapshotWorkspaceFiles(root, root, new HashMap<>());
        JSONArray arr = loadCommitArray(ctx);
        JSONObject lastFiles = arr.length() > 0 ? arr.optJSONObject(0).optJSONObject("files") : new JSONObject();
        if (lastFiles == null) lastFiles = new JSONObject();

        StringBuilder sb = new StringBuilder();
        int changes = 0;
        for (Map.Entry<String, String> e : current.entrySet()) {
            String rel = e.getKey();
            String now = e.getValue();
            if (!lastFiles.has(rel)) {
                changes++;
                sb.append("A  ").append(rel).append(" (new file, ").append(now.split("\n").length).append(" lines)\n");
            } else {
                String prev = lastFiles.optString(rel, "");
                if (!prev.equals(now)) {
                    changes++;
                    sb.append("M  ").append(rel).append("\n");
                    String[] pLines = prev.split("\n");
                    String[] nLines = now.split("\n");
                    int max = Math.max(pLines.length, nLines.length);
                    int shown = 0;
                    for (int i = 0; i < max && shown < 12; i++) {
                        String pl = i < pLines.length ? pLines[i] : null;
                        String nl = i < nLines.length ? nLines[i] : null;
                        if (pl == null && nl != null) { sb.append("  + ").append(nl).append("\n"); shown++; }
                        else if (nl == null && pl != null) { sb.append("  - ").append(pl).append("\n"); shown++; }
                        else if (pl != null && !pl.equals(nl)) {
                            sb.append("  - ").append(pl).append("\n  + ").append(nl).append("\n");
                            shown += 2;
                        }
                    }
                }
            }
        }
        JSONArray prevNames = lastFiles.names();
        if (prevNames != null) {
            for (int i = 0; i < prevNames.length(); i++) {
                String rel = prevNames.optString(i, "");
                if (!rel.isEmpty() && !current.containsKey(rel)) {
                    changes++;
                    sb.append("D  ").append(rel).append("\n");
                }
            }
        }
        return changes == 0 ? "Working tree clean — no uncommitted changes." : sb.toString().trim();
    }

    public String commitWorkspace(Context ctx, String message) {
        String msg = (message == null || message.trim().isEmpty()) ? "Workspace snapshot" : message.trim();
        File root = getWorkspaceRoot(ctx);
        Map<String, String> current = snapshotWorkspaceFiles(root, root, new HashMap<>());
        try {
            JSONObject filesObj = new JSONObject();
            for (Map.Entry<String, String> e : current.entrySet()) {
                filesObj.put(e.getKey(), e.getValue());
            }
            String hash = UUID.randomUUID().toString().replace("-", "").substring(0, 7);
            JSONObject commit = new JSONObject();
            commit.put("hash", hash);
            commit.put("message", msg);
            commit.put("timestamp", System.currentTimeMillis());
            commit.put("files", filesObj);

            JSONArray prev = loadCommitArray(ctx);
            JSONArray next = new JSONArray();
            next.put(commit);
            for (int i = 0; i < Math.min(prev.length(), 24); i++) {
                next.put(prev.get(i));
            }
            writeTextFile(getGitMetaFile(ctx), next.toString());
            return "Committed " + hash + " (" + current.size() + " files)";
        } catch (Throwable t) {
            return "Commit failed: " + t.getMessage();
        }
    }

    // ==================== Persistent Notes & To-Dos ====================
    private File getNotesFile(Context ctx) {
        return new File(ctx.getFilesDir(), "aiko_notes.json");
    }

    public synchronized List<NoteItem> getNotes(Context ctx) {
        File f = getNotesFile(ctx);
        List<NoteItem> out = new ArrayList<>();
        if (!f.exists()) return out;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 2 * 1024 * 1024)];
            int n = fis.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new NoteItem(
                    o.optString("id", ""),
                    o.optString("title", ""),
                    o.optString("body", ""),
                    o.optBoolean("pinned", false),
                    o.optBoolean("isTodo", false),
                    o.optBoolean("done", false),
                    o.optLong("updatedAt", 0L)
                ));
            }
        } catch (Throwable ignored) {}
        out.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(b.updatedAt, a.updatedAt);
        });
        return out;
    }

    private synchronized void saveNotes(Context ctx, List<NoteItem> list) {
        try {
            JSONArray arr = new JSONArray();
            for (NoteItem item : list) {
                JSONObject o = new JSONObject();
                o.put("id", item.id);
                o.put("title", item.title);
                o.put("body", item.body);
                o.put("pinned", item.pinned);
                o.put("isTodo", item.isTodo);
                o.put("done", item.done);
                o.put("updatedAt", item.updatedAt);
                arr.put(o);
            }
            writeTextFile(getNotesFile(ctx), arr.toString());
        } catch (Throwable ignored) {}
    }

    public synchronized NoteItem upsertNote(Context ctx, String id, String title, String body, boolean pinned, boolean isTodo, boolean done) {
        List<NoteItem> list = getNotes(ctx);
        String nid = (id == null || id.isEmpty()) ? ("note_" + UUID.randomUUID().toString().substring(0, 8)) : id;
        NoteItem item = new NoteItem(nid, title == null ? "" : title.trim(), body == null ? "" : body.trim(), pinned, isTodo, done, System.currentTimeMillis());
        list.removeIf(n -> n.id.equals(nid));
        list.add(0, item);
        saveNotes(ctx, list);
        return item;
    }

    public synchronized void deleteNote(Context ctx, String id) {
        List<NoteItem> list = getNotes(ctx);
        list.removeIf(n -> n.id.equals(id));
        saveNotes(ctx, list);
    }

    // ==================== Full Environment Backup (.zip) ====================
    public File exportBackupZip(Context ctx) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File outDir = ctx.getExternalFilesDir(null);
        if (outDir == null) outDir = ctx.getCacheDir();
        File zipFile = new File(outDir, "Aiko_Backup_" + ts + ".zip");
        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zipFile)))) {
            addDirToZip(zos, getWorkspaceRoot(ctx), "workspace");
            File miniDir = new File(ctx.getFilesDir(), "aiko_mini_apps");
            if (miniDir.exists()) addDirToZip(zos, miniDir, "mini_apps");
            File notesFile = getNotesFile(ctx);
            if (notesFile.exists()) addFileToZip(zos, notesFile, "aiko_notes.json");
            return zipFile;
        } catch (Throwable t) {
            return null;
        }
    }

    private void addDirToZip(ZipOutputStream zos, File dir, String base) throws Exception {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            String path = base + "/" + f.getName();
            if (f.isDirectory()) addDirToZip(zos, f, path);
            else addFileToZip(zos, f, path);
        }
    }

    private void addFileToZip(ZipOutputStream zos, File f, String entryName) throws Exception {
        zos.putNextEntry(new ZipEntry(entryName));
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = fis.read(buf)) != -1) zos.write(buf, 0, r);
        }
        zos.closeEntry();
    }
}
