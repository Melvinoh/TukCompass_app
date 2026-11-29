package com.project.tukcompass.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

// ---------- Chat list (GET user chats) ----------

@Parcelize
data class ChatModel(
    val chatID: String = "",
    val profileUrl: String? = "",
    val receiverName: String = "",
    val receiverID: String = "",
    val message: String? = "",
    val lastSeen: String? = null,         // ISO string e.g. "2026-11-29T08:42:10.000Z"
    val lastMessageTime: String? = null,  // ISO string, null if the chat has no messages
) : Parcelable

data class ChatResponse(
    val message: String = "",
    val chats: List<ChatModel> = emptyList()
)

data class MessageResponse(
    val response: String = "",
    val chatID: String = "",
    val messages: List<MessageModel> = emptyList()
)

data class MessageModel(
    val chatID: String = "",
    val messageID: String = "",
    val messageContent: String? = "",     // can be null if only a file was sent
    val mediaUrl: String? = null,
    val senderID: String = "",
    val profileUrl: String? = "",
    val senderName: String = "",
    val createdAt: String = "",  
)

data class SendRes(
    val message: String = "",
    val data: MessageModel,
    val lastSeen: List<Int> = emptyList() // Sequelize update returns [affectedCount]
)

data class SendMessage(
    val receiverID: String = "",
    val type: String = "private",
    val message: String = "",
    val chatName: String? = null,
    val chatAvatar: String? = null,
)

data class NewMessagePayload(
    val newMessage: MessageModel
)