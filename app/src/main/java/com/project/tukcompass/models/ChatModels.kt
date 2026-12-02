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
    val lastSeen: String? = null,           // ISO string, receiver's last seen
    val lastMessageTime: String? = null,    // ISO string, null if the chat has no messages
    val lastMessageStatus: String? = null,  // "sent" | "delivered" | "read", null if the last message isn't mine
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
    val status: String = "sent",          // "sending" | "sent" | "delivered" | "read"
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

// "message_deleted": a message was removed by its sender
data class MessageDeleted(
    val chatID: String = "",
    val messageID: String = "",
)

// "messages_delivered" / "messages_read": the other person's phone got / opened my messages
data class MessageStatusUpdate(
    val chatID: String = "",
    val userID: String = "",
    val status: String = "",   // "delivered" or "read"
    val at: String = "",
)

// "user_status" and the answer to "get_status": online now, or last seen
data class UserPresence(
    val userID: String = "",
    val online: Boolean = false,
    val lastSeen: String? = null,
)