package com.suvo.aiko.conversation

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.suvo.aiko.core.llm.ChatMessage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class AikoConversationDb private constructor(ctx: Context) :
    SQLiteOpenHelper(ctx.applicationContext, DB_NAME, null, DB_VERSION) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS conversations (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                title_edited INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                last_preview TEXT NOT NULL DEFAULT '',
                turn_count INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                root_id TEXT NOT NULL,
                parent_id TEXT,
                fork_turn INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_conv_root ON conversations(root_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS conversation_turns (
                conversation_id TEXT NOT NULL,
                turn_index INTEGER NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                reasoning TEXT NOT NULL DEFAULT '',
                timestamp INTEGER NOT NULL,
                PRIMARY KEY (conversation_id, turn_index),
                FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS conversation_checkpoints (
                id TEXT PRIMARY KEY,
                conversation_id TEXT NOT NULL,
                label TEXT NOT NULL,
                turn_count INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                turns_json TEXT NOT NULL,
                FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ckpt_conv ON conversation_checkpoints(conversation_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun syncConversation(
        conversationId: String,
        title: String,
        messages: List<ChatMessage>,
        rootId: String? = null,
        parentId: String? = null,
        forkTurn: Int? = null
    ) {
        if (conversationId.isBlank()) return
        val db = writableDatabase
        val now = System.currentTimeMillis()
        val existing = getSummary(conversationId)
        val resolvedRoot = existing?.rootId ?: rootId ?: conversationId
        val resolvedParent = existing?.parentId ?: parentId
        val resolvedFork = existing?.forkTurn ?: forkTurn
        val preview = messages.lastOrNull { it.contentOrEmpty().isNotBlank() }
            ?.contentOrEmpty()?.trim()?.take(160) ?: ""

        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("id", conversationId)
                put("title", title.ifBlank { existing?.title ?: "Chat" })
                put("title_edited", if (existing?.titleEdited == true) 1 else 0)
                put("created_at", existing?.createdAt ?: now)
                put("updated_at", now)
                put("last_preview", preview)
                put("turn_count", messages.size)
                put("pinned", if (existing?.pinned == true) 1 else 0)
                put("root_id", resolvedRoot)
                if (resolvedParent != null) put("parent_id", resolvedParent) else putNull("parent_id")
                if (resolvedFork != null) put("fork_turn", resolvedFork) else putNull("fork_turn")
            }
            val updated = db.update("conversations", cv, "id = ?", arrayOf(conversationId))
            if (updated == 0) {
                db.insert("conversations", null, cv)
            }

            db.delete("conversation_turns", "conversation_id = ?", arrayOf(conversationId))
            messages.forEachIndexed { idx, msg ->
                val tcv = ContentValues().apply {
                    put("conversation_id", conversationId)
                    put("turn_index", idx)
                    put("role", msg.role.name)
                    put("content", msg.contentOrEmpty())
                    put("reasoning", msg.reasoning ?: "")
                    put("timestamp", now)
                }
                db.insert("conversation_turns", null, tcv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun forkFromTurn(
        sourceId: String,
        forkTurnIndex: Int,
        newId: String = UUID.randomUUID().toString()
    ): AikoConversationSummary? {
        val source = getSummary(sourceId) ?: return null
        val turns = getTurns(sourceId).filter { it.turnIndex <= forkTurnIndex }
        val now = System.currentTimeMillis()
        val forkTitle = "${source.title} (branch)"
        val preview = turns.lastOrNull { it.content.isNotBlank() }?.content?.trim()?.take(160) ?: ""

        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("id", newId)
                put("title", forkTitle)
                put("title_edited", 0)
                put("created_at", now)
                put("updated_at", now)
                put("last_preview", preview)
                put("turn_count", turns.size)
                put("pinned", 0)
                put("root_id", source.rootId.ifBlank { source.id })
                put("parent_id", source.id)
                put("fork_turn", forkTurnIndex)
            }
            val updated = db.update("conversations", cv, "id = ?", arrayOf(newId))
            if (updated == 0) {
                db.insert("conversations", null, cv)
            }
            turns.forEachIndexed { idx, t ->
                val tcv = ContentValues().apply {
                    put("conversation_id", newId)
                    put("turn_index", idx)
                    put("role", t.role)
                    put("content", t.content)
                    put("reasoning", t.reasoning)
                    put("timestamp", t.timestamp)
                }
                db.insert("conversation_turns", null, tcv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return getSummary(newId)
    }

    fun getSummary(id: String): AikoConversationSummary? {
        readableDatabase.rawQuery(
            "SELECT * FROM conversations WHERE id = ? LIMIT 1",
            arrayOf(id)
        ).use { c ->
            return if (c.moveToFirst()) readSummary(c) else null
        }
    }

    fun listAll(): List<AikoConversationSummary> {
        val out = mutableListOf<AikoConversationSummary>()
        readableDatabase.rawQuery(
            "SELECT * FROM conversations ORDER BY pinned DESC, updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) out += readSummary(c)
        }
        return out
    }

    fun getFamily(conversationId: String): List<AikoConversationSummary> {
        val summary = getSummary(conversationId) ?: return emptyList()
        val root = summary.rootId.ifBlank { summary.id }
        val out = mutableListOf<AikoConversationSummary>()
        readableDatabase.rawQuery(
            "SELECT * FROM conversations WHERE root_id = ? OR id = ? ORDER BY created_at ASC",
            arrayOf(root, root)
        ).use { c ->
            while (c.moveToNext()) out += readSummary(c)
        }
        return out
    }

    fun getTurns(conversationId: String): List<AikoTurnRecord> {
        val out = mutableListOf<AikoTurnRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM conversation_turns WHERE conversation_id = ? ORDER BY turn_index ASC",
            arrayOf(conversationId)
        ).use { c ->
            while (c.moveToNext()) {
                out += AikoTurnRecord(
                    conversationId = c.getString(c.getColumnIndexOrThrow("conversation_id")),
                    turnIndex = c.getInt(c.getColumnIndexOrThrow("turn_index")),
                    role = c.getString(c.getColumnIndexOrThrow("role")),
                    content = c.getString(c.getColumnIndexOrThrow("content")),
                    reasoning = c.getString(c.getColumnIndexOrThrow("reasoning")),
                    timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp"))
                )
            }
        }
        return out
    }

    fun search(query: String): List<AikoConversationSearchResult> {
        val q = query.trim()
        if (q.isEmpty()) return listAll().map { AikoConversationSearchResult(it) }
        val lower = q.lowercase()
        val like = "%$q%"
        val results = LinkedHashMap<String, AikoConversationSearchResult>()

        readableDatabase.rawQuery(
            "SELECT * FROM conversations WHERE title LIKE ? COLLATE NOCASE ORDER BY pinned DESC, updated_at DESC",
            arrayOf(like)
        ).use { c ->
            while (c.moveToNext()) {
                val s = readSummary(c)
                results[s.id] = AikoConversationSearchResult(s, matchedInTitle = true)
            }
        }

        readableDatabase.rawQuery(
            """
            SELECT c.*, t.content AS matched_content
            FROM conversations c
            JOIN conversation_turns t ON c.id = t.conversation_id
            WHERE t.content LIKE ? COLLATE NOCASE
            ORDER BY c.updated_at DESC
            """.trimIndent(),
            arrayOf(like)
        ).use { c ->
            while (c.moveToNext()) {
                val s = readSummary(c)
                val body = c.getString(c.getColumnIndexOrThrow("matched_content"))
                val idx = body.lowercase().indexOf(lower).coerceAtLeast(0)
                val start = (idx - 30).coerceAtLeast(0)
                val end = (idx + q.length + 60).coerceAtMost(body.length)
                val snippet = body.substring(start, end).replace('\n', ' ').trim()
                val prev = results[s.id]
                if (prev == null) {
                    results[s.id] = AikoConversationSearchResult(
                        summary = s,
                        matchedSnippet = snippet,
                        matchedInBody = true
                    )
                } else if (!prev.matchedInBody) {
                    results[s.id] = prev.copy(matchedSnippet = snippet, matchedInBody = true)
                }
            }
        }
        return results.values.toList()
    }

    fun setPinned(conversationId: String, pinned: Boolean) {
        val cv = ContentValues().apply { put("pinned", if (pinned) 1 else 0) }
        writableDatabase.update("conversations", cv, "id = ?", arrayOf(conversationId))
    }

    fun saveCheckpoint(conversationId: String, label: String): AikoCheckpoint? {
        if (getSummary(conversationId) == null) return null
        val turns = getTurns(conversationId)
        val ckpt = AikoCheckpoint(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            label = label.ifBlank { "Checkpoint (${turns.size} turns)" },
            turnCount = turns.size,
            createdAt = System.currentTimeMillis(),
            turnsJson = json.encodeToString(turns)
        )
        val cv = ContentValues().apply {
            put("id", ckpt.id)
            put("conversation_id", ckpt.conversationId)
            put("label", ckpt.label)
            put("turn_count", ckpt.turnCount)
            put("created_at", ckpt.createdAt)
            put("turns_json", ckpt.turnsJson)
        }
        writableDatabase.insert("conversation_checkpoints", null, cv)
        return ckpt
    }

    fun listCheckpoints(conversationId: String): List<AikoCheckpoint> {
        val out = mutableListOf<AikoCheckpoint>()
        readableDatabase.rawQuery(
            "SELECT * FROM conversation_checkpoints WHERE conversation_id = ? ORDER BY created_at DESC",
            arrayOf(conversationId)
        ).use { c ->
            while (c.moveToNext()) {
                out += AikoCheckpoint(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    conversationId = c.getString(c.getColumnIndexOrThrow("conversation_id")),
                    label = c.getString(c.getColumnIndexOrThrow("label")),
                    turnCount = c.getInt(c.getColumnIndexOrThrow("turn_count")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                    turnsJson = c.getString(c.getColumnIndexOrThrow("turns_json"))
                )
            }
        }
        return out
    }

    fun restoreCheckpoint(checkpointId: String): List<AikoTurnRecord>? {
        val ckpt = readableDatabase.rawQuery(
            "SELECT * FROM conversation_checkpoints WHERE id = ? LIMIT 1",
            arrayOf(checkpointId)
        ).use { c ->
            if (!c.moveToFirst()) return null
            AikoCheckpoint(
                id = c.getString(c.getColumnIndexOrThrow("id")),
                conversationId = c.getString(c.getColumnIndexOrThrow("conversation_id")),
                label = c.getString(c.getColumnIndexOrThrow("label")),
                turnCount = c.getInt(c.getColumnIndexOrThrow("turn_count")),
                createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                turnsJson = c.getString(c.getColumnIndexOrThrow("turns_json"))
            )
        }
        val turns = runCatching {
            json.decodeFromString<List<AikoTurnRecord>>(ckpt.turnsJson)
        }.getOrNull() ?: return null

        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("conversation_turns", "conversation_id = ?", arrayOf(ckpt.conversationId))
            turns.forEachIndexed { idx, t ->
                val tcv = ContentValues().apply {
                    put("conversation_id", ckpt.conversationId)
                    put("turn_index", idx)
                    put("role", t.role)
                    put("content", t.content)
                    put("reasoning", t.reasoning)
                    put("timestamp", t.timestamp)
                }
                db.insert("conversation_turns", null, tcv)
            }
            val ucv = ContentValues().apply {
                put("turn_count", turns.size)
                put("updated_at", System.currentTimeMillis())
                put("last_preview", turns.lastOrNull { it.content.isNotBlank() }?.content?.take(160) ?: "")
            }
            db.update("conversations", ucv, "id = ?", arrayOf(ckpt.conversationId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return turns
    }

    fun deleteConversation(id: String) {
        writableDatabase.delete("conversations", "id = ?", arrayOf(id))
    }

    fun importSnapshot(
        summaries: List<AikoConversationSummary>,
        turnsByConv: Map<String, List<AikoTurnRecord>>,
        checkpoints: List<AikoCheckpoint>
    ): Int {
        var count = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            summaries.forEach { s ->
                val cv = ContentValues().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("title_edited", if (s.titleEdited) 1 else 0)
                    put("created_at", s.createdAt)
                    put("updated_at", s.updatedAt)
                    put("last_preview", s.lastMessagePreview)
                    put("turn_count", s.turnCount)
                    put("pinned", if (s.pinned) 1 else 0)
                    put("root_id", s.rootId.ifBlank { s.id })
                    if (s.parentId != null) put("parent_id", s.parentId) else putNull("parent_id")
                    if (s.forkTurn != null) put("fork_turn", s.forkTurn) else putNull("fork_turn")
                }
                val updated = db.update("conversations", cv, "id = ?", arrayOf(s.id))
                if (updated == 0) {
                    db.insert("conversations", null, cv)
                }
                db.delete("conversation_turns", "conversation_id = ?", arrayOf(s.id))
                turnsByConv[s.id].orEmpty().forEachIndexed { idx, t ->
                    val tcv = ContentValues().apply {
                        put("conversation_id", s.id)
                        put("turn_index", idx)
                        put("role", t.role)
                        put("content", t.content)
                        put("reasoning", t.reasoning)
                        put("timestamp", t.timestamp)
                    }
                    db.insert("conversation_turns", null, tcv)
                }
                count++
            }
            checkpoints.forEach { ckpt ->
                val cv = ContentValues().apply {
                    put("id", ckpt.id)
                    put("conversation_id", ckpt.conversationId)
                    put("label", ckpt.label)
                    put("turn_count", ckpt.turnCount)
                    put("created_at", ckpt.createdAt)
                    put("turns_json", ckpt.turnsJson)
                }
                db.insertWithOnConflict("conversation_checkpoints", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return count
    }

    private fun readSummary(c: Cursor): AikoConversationSummary {
        val parentIdx = c.getColumnIndexOrThrow("parent_id")
        val forkIdx = c.getColumnIndexOrThrow("fork_turn")
        return AikoConversationSummary(
            id = c.getString(c.getColumnIndexOrThrow("id")),
            title = c.getString(c.getColumnIndexOrThrow("title")),
            titleEdited = c.getInt(c.getColumnIndexOrThrow("title_edited")) != 0,
            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
            updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
            lastMessagePreview = c.getString(c.getColumnIndexOrThrow("last_preview")),
            turnCount = c.getInt(c.getColumnIndexOrThrow("turn_count")),
            pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0,
            rootId = c.getString(c.getColumnIndexOrThrow("root_id")),
            parentId = if (c.isNull(parentIdx)) null else c.getString(parentIdx),
            forkTurn = if (c.isNull(forkIdx)) null else c.getInt(forkIdx)
        )
    }

    companion object {
        private const val DB_NAME = "aiko_conversations.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: AikoConversationDb? = null

        fun get(ctx: Context): AikoConversationDb {
            return instance ?: synchronized(this) {
                instance ?: AikoConversationDb(ctx).also { instance = it }
            }
        }
    }
}
