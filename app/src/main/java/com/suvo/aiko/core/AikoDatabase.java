package com.suvo.aiko.core;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * WAL-enabled SQLite + FTS5 full-text search index for past sessions,
 * Companion Memory, and Learned Procedural Skills.
 */
public final class AikoDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "aiko_os_fts.db";
    private static final int DB_VERSION = 1;
    private static volatile AikoDatabase instance;
    private volatile boolean ftsAvailable = true;

    public static synchronized void init(Context ctx) {
        if (instance == null) {
            instance = new AikoDatabase(ctx.getApplicationContext());
        }
    }

    public static AikoDatabase get() {
        return instance;
    }

    private AikoDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        try {
            setWriteAheadLoggingEnabled(true);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS messages ("
            + "id TEXT PRIMARY KEY, scope TEXT, sender TEXT, content TEXT, ts INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS memories ("
            + "id TEXT PRIMARY KEY, category TEXT, title TEXT, content TEXT, ts INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS skills ("
            + "id TEXT PRIMARY KEY, name TEXT, trigger_hint TEXT, procedure TEXT, ts INTEGER)");
        try {
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS messages_fts USING fts5(id UNINDEXED, scope, sender, content)");
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS memories_fts USING fts5(id UNINDEXED, category, title, content)");
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS skills_fts USING fts5(id UNINDEXED, name, trigger_hint, procedure)");
        } catch (Throwable t) {
            // Fallback to FTS4 or LIKE if device SQLite build lacks FTS5
            ftsAvailable = false;
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        onCreate(db);
    }

    public void indexMessage(String id, String scope, String sender, String content, long ts) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("id", id);
            cv.put("scope", scope);
            cv.put("sender", sender);
            cv.put("content", content);
            cv.put("ts", ts);
            db.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            if (ftsAvailable) {
                db.delete("messages_fts", "id=?", new String[]{id});
                ContentValues f = new ContentValues();
                f.put("id", id);
                f.put("scope", scope);
                f.put("sender", sender);
                f.put("content", content);
                db.insert("messages_fts", null, f);
            }
        } catch (Throwable ignored) {}
    }

    public void indexMemory(String id, String category, String title, String content, long ts) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("id", id);
            cv.put("category", category);
            cv.put("title", title);
            cv.put("content", content);
            cv.put("ts", ts);
            db.insertWithOnConflict("memories", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            if (ftsAvailable) {
                db.delete("memories_fts", "id=?", new String[]{id});
                ContentValues f = new ContentValues();
                f.put("id", id);
                f.put("category", category);
                f.put("title", title);
                f.put("content", content);
                db.insert("memories_fts", null, f);
            }
        } catch (Throwable ignored) {}
    }

    public void deleteMemoryIndex(String id) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete("memories", "id=?", new String[]{id});
            if (ftsAvailable) db.delete("memories_fts", "id=?", new String[]{id});
        } catch (Throwable ignored) {}
    }

    public void indexSkill(String id, String name, String triggerHint, String procedure, long ts) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("id", id);
            cv.put("name", name);
            cv.put("trigger_hint", triggerHint);
            cv.put("procedure", procedure);
            cv.put("ts", ts);
            db.insertWithOnConflict("skills", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            if (ftsAvailable) {
                db.delete("skills_fts", "id=?", new String[]{id});
                ContentValues f = new ContentValues();
                f.put("id", id);
                f.put("name", name);
                f.put("trigger_hint", triggerHint);
                f.put("procedure", procedure);
                db.insert("skills_fts", null, f);
            }
        } catch (Throwable ignored) {}
    }

    public void deleteSkillIndex(String id) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete("skills", "id=?", new String[]{id});
            if (ftsAvailable) db.delete("skills_fts", "id=?", new String[]{id});
        } catch (Throwable ignored) {}
    }

    private String sanitizeFtsQuery(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("[^A-Za-z0-9_\\s]", " ").trim();
        if (cleaned.isEmpty()) return "";
        String[] parts = cleaned.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(parts.length, 6); i++) {
            if (parts[i].isEmpty()) continue;
            if (sb.length() > 0) sb.append(" OR ");
            sb.append(parts[i]).append('*');
        }
        return sb.toString();
    }

    public List<String> searchMessages(String query, int limit) {
        List<String> results = new ArrayList<>();
        String ftsQ = sanitizeFtsQuery(query);
        if (ftsQ.isEmpty()) return results;
        try {
            SQLiteDatabase db = getReadableDatabase();
            Cursor c = null;
            if (ftsAvailable) {
                try {
                    c = db.rawQuery(
                        "SELECT scope, sender, content FROM messages_fts WHERE messages_fts MATCH ? LIMIT ?",
                        new String[]{ftsQ, String.valueOf(limit)}
                    );
                } catch (Throwable ignored) {
                    ftsAvailable = false;
                }
            }
            if (c == null) {
                String like = "%" + query.trim() + "%";
                c = db.rawQuery(
                    "SELECT scope, sender, content FROM messages WHERE content LIKE ? ORDER BY ts DESC LIMIT ?",
                    new String[]{like, String.valueOf(limit)}
                );
            }
            try (Cursor cur = c) {
                while (cur.moveToNext()) {
                    String scope = cur.getString(0);
                    String sender = cur.getString(1);
                    String content = cur.getString(2).replace('\n', ' ');
                    if (content.length() > 200) content = content.substring(0, 200) + "...";
                    results.add("- [" + scope + "] " + sender + ": " + content);
                }
            }
        } catch (Throwable ignored) {}
        return results;
    }

    public List<String> searchMemories(String query, int limit) {
        List<String> results = new ArrayList<>();
        String ftsQ = sanitizeFtsQuery(query);
        if (ftsQ.isEmpty()) return results;
        try {
            SQLiteDatabase db = getReadableDatabase();
            Cursor c = null;
            if (ftsAvailable) {
                try {
                    c = db.rawQuery(
                        "SELECT category, title, content FROM memories_fts WHERE memories_fts MATCH ? LIMIT ?",
                        new String[]{ftsQ, String.valueOf(limit)}
                    );
                } catch (Throwable ignored) {
                    ftsAvailable = false;
                }
            }
            if (c == null) {
                String like = "%" + query.trim() + "%";
                c = db.rawQuery(
                    "SELECT category, title, content FROM memories WHERE title LIKE ? OR content LIKE ? ORDER BY ts DESC LIMIT ?",
                    new String[]{like, like, String.valueOf(limit)}
                );
            }
            try (Cursor cur = c) {
                while (cur.moveToNext()) {
                    results.add("- [" + cur.getString(0) + "] " + cur.getString(1) + ": " + cur.getString(2));
                }
            }
        } catch (Throwable ignored) {}
        return results;
    }
}
