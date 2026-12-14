package com.suvo.aiko.app.bots

import kotlinx.serialization.Serializable

@Serializable
data class AikoBotProfile(
    val id: String,
    val name: String,
    val handle: String,
    val tagline: String,
    val systemPrompt: String,
    val accentHex: Long,
    val badgeLetter: String,
    val isPinned: Boolean = false,
    val isBuiltIn: Boolean = false,
    val linkedConfigId: String? = null,
)

@Serializable
data class AikoGroupMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderHandle: String,
    val isUser: Boolean,
    val content: String,
    val accentHex: Long = 0xFF6750A4,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
)

@Serializable
data class AikoGroupThread(
    val id: String,
    val title: String,
    val description: String,
    val memberBotIds: List<String>,
    val messages: List<AikoGroupMessage> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
internal data class BotsStorageEnvelope(
    val activeBotId: String = "aiko_core",
    val bots: List<AikoBotProfile> = emptyList(),
)

@Serializable
internal data class GroupsStorageEnvelope(
    val groups: List<AikoGroupThread> = emptyList(),
)
