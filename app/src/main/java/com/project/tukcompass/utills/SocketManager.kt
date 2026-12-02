package com.project.tukcompass.socket

import android.util.Log
import com.project.tukcompass.models.ChatUpdate
import com.project.tukcompass.models.MessageDeleted
import com.project.tukcompass.models.MessageModel
import com.project.tukcompass.models.MessageStatusUpdate
import com.project.tukcompass.models.UserPresence
import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import javax.inject.Singleton

@Singleton
class SocketManager {

    private var socket: Socket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    // Live messages for the open chat screen ("new_message")
    private val _incomingMessages = MutableSharedFlow<MessageModel>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<MessageModel> = _incomingMessages

    // Live updates for the chat list ("chat_updated")
    private val _chatUpdates = MutableSharedFlow<ChatUpdate>(extraBufferCapacity = 64)
    val chatUpdates: SharedFlow<ChatUpdate> = _chatUpdates

    // Messages removed by their sender ("message_deleted")
    private val _deletedMessages = MutableSharedFlow<MessageDeleted>(extraBufferCapacity = 64)
    val deletedMessages: SharedFlow<MessageDeleted> = _deletedMessages

    // My messages became delivered or read ("messages_delivered" / "messages_read")
    private val _statusUpdates = MutableSharedFlow<MessageStatusUpdate>(extraBufferCapacity = 64)
    val statusUpdates: SharedFlow<MessageStatusUpdate> = _statusUpdates

    // Someone went online or offline ("user_status")
    private val _presence = MutableSharedFlow<UserPresence>(extraBufferCapacity = 64)
    val presence: SharedFlow<UserPresence> = _presence

    // Chat rooms we joined, so we can re-join them after a reconnect
    private val joinedChats = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    // org.json returns the text "null" for a JSON null, so use this for nullable fields
    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key)

    fun connect(baseUrl: String, token: String) {
        // Already connected or connecting: don't create a second socket
        if (socket != null) return

        val opts = IO.Options().apply {
            reconnection = true
            reconnectionAttempts = Int.MAX_VALUE
            reconnectionDelay = 1000
            forceNew = true   // never reuse a cached connection (and an old user's token)
            query = "token=$token"
        }
        socket = IO.socket(baseUrl, opts)

        socket?.on(Socket.EVENT_CONNECT) {
            Log.d("SocketManager", "✅ Connected")
            _connected.tryEmit(true)

            // A reconnect gives a brand-new server socket with no rooms, so join them again
            joinedChats.forEach { socket?.emit("join_chat", it) }
        }

        socket?.on(Socket.EVENT_DISCONNECT) {
            _connected.tryEmit(false)
            Log.w("SocketManager", "⚠️ Disconnected")
        }

        socket?.on("new_message") { args ->
            try {
                val wrapper = args.firstOrNull() as? JSONObject
                val json = wrapper?.optJSONObject("newMessage")
                if (json != null) {
                    val msg = MessageModel(
                        messageID = json.optString("messageID", ""),
                        createdAt = json.optString("createdAt", ""),
                        chatID = json.optString("chatID", ""),
                        messageContent = json.stringOrNull("messageContent"),
                        mediaUrl = json.stringOrNull("mediaUrl"),
                        senderID = json.optString("senderID", ""),
                        senderName = json.optString("senderName", ""),
                        profileUrl = json.stringOrNull("profileUrl"),
                        status = json.optString("status", "sent")
                    )
                    _incomingMessages.tryEmit(msg)
                }
            } catch (e: Exception) {
                Log.e("SocketManager", "Error parsing new_message: ${e.message}")
            }
        }

        socket?.on("chat_updated") { args ->
            try {
                val json = args.firstOrNull() as? JSONObject
                if (json != null) {
                    _chatUpdates.tryEmit(
                        ChatUpdate(
                            chatID = json.optString("chatID", ""),
                            message = json.optString("message", ""),
                            lastMessageTime = json.optString("lastMessageTime", ""),
                            senderID = json.optString("senderID", ""),
                            senderName = json.optString("senderName", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("SocketManager", "Error parsing chat_updated: ${e.message}")
            }
        }

        socket?.on("message_deleted") { args ->
            try {
                val json = args.firstOrNull() as? JSONObject
                if (json != null) {
                    _deletedMessages.tryEmit(
                        MessageDeleted(
                            chatID = json.optString("chatID", ""),
                            messageID = json.optString("messageID", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("SocketManager", "Error parsing message_deleted: ${e.message}")
            }
        }

        socket?.on("messages_delivered") { args -> handleStatusEvent(args, "delivered") }
        socket?.on("messages_read") { args -> handleStatusEvent(args, "read") }

        socket?.on("user_status") { args ->
            try {
                val json = args.firstOrNull() as? JSONObject
                if (json != null) {
                    _presence.tryEmit(
                        UserPresence(
                            userID = json.optString("userID", ""),
                            online = json.optBoolean("online", false),
                            lastSeen = json.stringOrNull("lastSeen")
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("SocketManager", "Error parsing user_status: ${e.message}")
            }
        }

        socket?.on(Socket.EVENT_CONNECT_ERROR) { args ->
            Log.e("SocketManager", "❌ Connection error: ${args.joinToString()}")
        }

        socket?.connect()
    }

    private fun handleStatusEvent(args: Array<Any>, status: String) {
        try {
            val json = args.firstOrNull() as? JSONObject ?: return
            _statusUpdates.tryEmit(
                MessageStatusUpdate(
                    chatID = json.optString("chatID", ""),
                    userID = json.optString("userID", ""),
                    status = status,
                    at = json.optString("at", "")
                )
            )
        } catch (e: Exception) {
            Log.e("SocketManager", "Error parsing $status event: ${e.message}")
        }
    }

    // Ask the server whether a person is online now, or when they were last seen
    fun requestPresence(userID: String, onResult: (UserPresence) -> Unit) {
        socket?.emit("get_status", userID, Ack { args ->
            try {
                val json = args.firstOrNull() as? JSONObject ?: return@Ack
                onResult(
                    UserPresence(
                        userID = json.optString("userID", userID),
                        online = json.optBoolean("online", false),
                        lastSeen = json.stringOrNull("lastSeen")
                    )
                )
            } catch (e: Exception) {
                Log.e("SocketManager", "Error parsing get_status: ${e.message}")
            }
        })
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        joinedChats.clear()
        socket = null
        _connected.tryEmit(false)
    }

    fun joinChat(chatId: String) {
        joinedChats.add(chatId)
        socket?.emit("join_chat", chatId)
    }

    fun leaveChat(chatId: String) {
        joinedChats.remove(chatId)
        socket?.emit("leave_chat", chatId)
    }
}