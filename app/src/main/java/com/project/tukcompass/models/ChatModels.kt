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
    val lastSeen: String? = null,         // ISO string, receiver's last seen
    val lastMessageTime: String? = null,  // ISO string, null if the chat has no messages
    val unreadCount: Int = 0,
) : Parcelable

data class ChatResponse(
    val message: String = "",
    val chats: List<ChatModel> = emptyList()
)

// ---------- Messages in a chat ----------

data class MessageResponse(
    val response: String = "",
    val chatID: String = "",
    val messages: List<MessageModel> = emptyList()
)

data class MessageModel(
    val chatID: String = "",
    val messageID: String = "",
    val messageContent: String? = "",     // null if only a file was sent
    val mediaUrl: String? = null,
    val senderID: String = "",
    val profileUrl: String? = "",
    val senderName: String = "",
    val createdAt: String = "",
)

// ---------- Send message ----------

data class SendRes(
    val message: String = "",
    val data: MessageModel = MessageModel(),
)

data class SendMessage(
    val receiverID: String = "",
    val type: String = "private",
    val message: String = "",
    val chatName: String? = null,
    val chatAvatar: String? = null,
)

// ---------- Socket events ----------

data class NewMessagePayload(
    val newMessage: MessageModel
)

// "chat_updated": sent to every member's personal room when a message is sent
data class ChatUpdate(
    val chatID: String = "",
    val message: String = "",
    val lastMessageTime: String = "",
    val senderID: String = "",
    val senderName: String = "",
)

// "user_status": for the message screen header (online / last seen)
data class UserStatus(
    val userID: String = "",
    val online: Boolean = false,
    val lastSeen: String? = null,
)