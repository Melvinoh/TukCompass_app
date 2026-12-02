package com.project.tukcompass.viewModels

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.tukcompass.models.ChatResponse
import com.project.tukcompass.models.ChatUpdate
import com.project.tukcompass.models.DeleteResponse
import com.project.tukcompass.models.MessageModel
import com.project.tukcompass.models.MessageResponse
import com.project.tukcompass.models.MessageStatusUpdate
import com.project.tukcompass.models.SendRes
import com.project.tukcompass.models.UserPresence
import com.project.tukcompass.repositories.ChatRepo
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.statusRank
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class ChatsViewModel @Inject constructor(
    private val repo: ChatRepo,
    private val sharedPrefManager: EncryptedSharedPrefManager
) : ViewModel() {

    // ---------- Chat list ----------

    private val _chats = MutableLiveData<Resource<ChatResponse>>()
    val chats: LiveData<Resource<ChatResponse>> = _chats

    // The chat the user opened from the list (set by ChatFragment, cleared in onResume)
    var openChatID: String? = null

    // ---------- Messages ----------

    private val _messages = MutableLiveData<Resource<List<MessageModel>>>()
    val messages: LiveData<Resource<List<MessageModel>>> = _messages

    private val _messageResponse = MutableLiveData<MessageResponse>()
    val messageResponse: LiveData<MessageResponse> get() = _messageResponse

    private val _sendResponse = MutableLiveData<SendRes>()
    val sendResponse: LiveData<SendRes> get() = _sendResponse

    // ---------- Delete ----------

    private val _deleteChatResult = MutableLiveData<Resource<DeleteResponse>>()
    val deleteChatResult: LiveData<Resource<DeleteResponse>> = _deleteChatResult

    private val _deleteMessageResult = MutableLiveData<Resource<DeleteResponse>>()
    val deleteMessageResult: LiveData<Resource<DeleteResponse>> = _deleteMessageResult

    // ---------- Online / last seen of the person whose chat is open ----------

    private val _presence = MutableLiveData<UserPresence>()
    val presence: LiveData<UserPresence> = _presence
    private var watchedUserID: String? = null

    // ---------- Socket ----------

    val connected: StateFlow<Boolean> = repo.connected
    private var messagesJob: Job? = null
    private var updatesJob: Job? = null
    private var deletionsJob: Job? = null
    private var statusJob: Job? = null
    private var presenceJob: Job? = null

    // Called by ChatFragment. The chat list listens for list updates, deletions and ticks.
    // Live messages are started separately by the message screen.
    fun connectSocket(baseUrl: String, token: String) {
        repo.connectSocket(baseUrl, token)
        startCollectingChatUpdates()
        startCollectingDeletions()
        startCollectingStatusUpdates()
    }

    // Call from your logout code. The ViewModel doesn't disconnect the shared socket,
    // because the message screen's ViewModel was killing the chat list's connection.
    fun disconnectSocket() = repo.disconnectSocket()

    fun joinChat(chatId: String) = repo.joinChat(chatId)

    fun leaveChat(chatId: String) = repo.leaveChat(chatId)

    // Called by MessageFragment so live messages, deletions and ticks appear on the chat screen
    fun startListeningForMessages() {
        startCollectingIncoming()
        startCollectingDeletions()
        startCollectingStatusUpdates()
    }

    // Live messages for the chat screen ("new_message")
    private fun startCollectingIncoming() {
        if (messagesJob?.isActive == true) return
        messagesJob = viewModelScope.launch {
            repo.incomingMessages.collect { msg ->
                val current = _messages.value
                when (current) {
                    is Resource.Success -> {
                        val updatedList = current.data.toMutableList()

                        // Replace our optimistic "temp_" copy with the real message
                        val optimisticIndex = updatedList.indexOfFirst {
                            it.messageID.startsWith("temp_") &&
                                    it.senderID == msg.senderID &&
                                    it.messageContent == msg.messageContent
                        }
                        if (optimisticIndex != -1) {
                            updatedList[optimisticIndex] = msg
                        } else if (updatedList.none { it.messageID == msg.messageID }) {
                            updatedList.add(msg)
                        }
                        _messages.value = Resource.Success(updatedList)
                    }
                    else -> {
                        _messages.value = Resource.Success(listOf(msg))
                    }
                }
                // Reload from the server (this also marks the chat as read)
                loadMessages(msg.chatID)
            }
        }
    }

    // A message was deleted by its sender: drop it from the open chat screen
    // and refresh the chat list (its last message may have changed)
    private fun startCollectingDeletions() {
        if (deletionsJob?.isActive == true) return
        deletionsJob = viewModelScope.launch {
            repo.deletedMessages.collect { event ->
                val current = _messages.value
                if (current is Resource.Success) {
                    _messages.value = Resource.Success(
                        current.data.filter { it.messageID != event.messageID }
                    )
                }
                if (_chats.value is Resource.Success) getUserchats()
            }
        }
    }

    // The other person's phone got / opened my messages: move the ticks forward
    private fun startCollectingStatusUpdates() {
        if (statusJob?.isActive == true) return
        statusJob = viewModelScope.launch {
            repo.statusUpdates.collect { event -> applyStatusUpdate(event) }
        }
    }

    private fun applyStatusUpdate(event: MessageStatusUpdate) {
        val myID = sharedPrefManager.getUser()?.userID ?: return
        val newRank = statusRank(event.status)

        // Open chat screen: upgrade MY messages in that chat
        val msgs = _messages.value
        if (msgs is Resource.Success) {
            var changed = false
            val updated = msgs.data.map {
                if (it.chatID == event.chatID && it.senderID == myID &&
                    statusRank(it.status) < newRank
                ) {
                    changed = true
                    it.copy(status = event.status)
                } else it
            }
            if (changed) _messages.value = Resource.Success(updated)
        }

        // Chat list: upgrade the tick on the last message (only set when it's mine)
        val list = _chats.value
        if (list is Resource.Success) {
            var changed = false
            val updated = list.data.chats.map {
                if (it.chatID == event.chatID && it.lastMessageStatus != null &&
                    statusRank(it.lastMessageStatus) < newRank
                ) {
                    changed = true
                    it.copy(lastMessageStatus = event.status)
                } else it
            }
            if (changed) _chats.value = Resource.Success(list.data.copy(chats = updated))
        }
    }

    // Live updates for the chat list ("chat_updated")
    private fun startCollectingChatUpdates() {
        if (updatesJob?.isActive == true) return
        updatesJob = viewModelScope.launch {
            repo.chatUpdates.collect { update -> applyChatUpdate(update) }
        }
    }

    private fun applyChatUpdate(update: ChatUpdate) {
        val current = _chats.value
        if (current !is Resource.Success) return

        val list = current.data.chats.toMutableList()
        val index = list.indexOfFirst { it.chatID == update.chatID }

        // Brand-new chat (or one I deleted) that isn't in the list: reload from the server
        if (index == -1) {
            getUserchats()
            return
        }

        val isMine = update.senderID == sharedPrefManager.getUser()?.userID
        val isOpen = update.chatID == openChatID

        val old = list.removeAt(index)
        list.add(
            0, // move to the top, like WhatsApp
            old.copy(
                message = update.message,
                lastMessageTime = update.lastMessageTime,
                lastMessageStatus = if (isMine) "sent" else null,
                unreadCount = if (isMine || isOpen) 0 else old.unreadCount + 1
            )
        )
        _chats.value = Resource.Success(current.data.copy(chats = list))

        if (isOpen && !isMine) markChatRead(update.chatID)
    }

    // ---------- Online / last seen ----------

    // Start showing "online" / "last seen" for this person on the chat screen
    fun watchPresence(userID: String) {
        watchedUserID = userID

        // First answer from the server...
        repo.requestPresence(userID) { result ->
            if (result.userID == watchedUserID) _presence.postValue(result)
        }

        // ...then live changes while the screen is open
        if (presenceJob?.isActive == true) return
        presenceJob = viewModelScope.launch {
            repo.presence.collect { p ->
                if (p.userID == watchedUserID) _presence.value = p
            }
        }
    }

    fun stopWatchingPresence() {
        watchedUserID = null
    }

    // ---------- Chat list actions ----------

    fun getUserchats() {
        viewModelScope.launch {
            _chats.value = Resource.Loading
            val response = repo.getUserChats()
            _chats.postValue(response)
        }
    }

    // Removes the unread badge instantly, before the server round-trip
    fun clearUnread(chatID: String) {
        val current = _chats.value
        if (current !is Resource.Success) return

        val list = current.data.chats.map {
            if (it.chatID == chatID) it.copy(unreadCount = 0) else it
        }
        _chats.value = Resource.Success(current.data.copy(chats = list))
    }

    fun markChatRead(chatID: String) {
        viewModelScope.launch { repo.markChatRead(chatID) }
    }

    fun deleteChat(chatId: String) {
        _deleteChatResult.value = Resource.Loading
        viewModelScope.launch {
            val result = repo.deleteChat(chatId)
            _deleteChatResult.value = result
            // Refresh AFTER the delete finished
            if (result is Resource.Success) getUserchats()
        }
    }

    // ---------- Messages ----------

    fun loadMessages(chatID: String) {
        viewModelScope.launch {
            // Only show the loading state on the first load, so the list
            // doesn't blank out every time a new message arrives
            if (_messages.value !is Resource.Success) {
                _messages.value = Resource.Loading
            }
            try {
                when (val res = repo.getChatMessages(chatID)) {
                    is Resource.Success -> {
                        _messages.value = Resource.Success(res.data.messages)
                        _messageResponse.value = res.data
                    }
                    is Resource.Error -> {
                        // Keep showing the old messages if we already have some
                        if (_messages.value !is Resource.Success) {
                            _messages.value = Resource.Error(res.message)
                        }
                    }
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e("ChatsViewModel", "loadMessages exception: ${e.message}")
            }
        }
    }

    fun sendMessage(
        receiverID: String,
        type: String,
        message: String,
        chatName: String? = null,
        chatAvatar: String? = null,
        imageUri: Uri?,
        context: Context
    ) {
        val userID = sharedPrefManager.getUser()?.userID ?: "unknown_user"
        val tempID = "temp_${System.currentTimeMillis()}"

        // Show the message immediately (with a clock), BEFORE the network call.
        // createdAt is ISO like the server's, so the time formatter works on it.
        val optimisticMessage = MessageModel(
            messageID = tempID,
            createdAt = Instant.now().toString(),
            chatID = "",
            messageContent = message,
            mediaUrl = imageUri?.toString(),
            senderID = userID,
            senderName = "You",
            profileUrl = "",
            status = "sending"
        )
        addMessage(optimisticMessage)

        viewModelScope.launch {
            try {
                when (val result = repo.sendMessage(
                    receiverID, type, message, chatName, chatAvatar, imageUri, context
                )) {
                    is Resource.Success -> {
                        _sendResponse.value = result.data

                        // If the socket didn't swap the temp message for the real one
                        // (e.g. a brand-new chat we haven't joined yet), reload
                        val stillTemp = (_messages.value as? Resource.Success)
                            ?.data?.any { it.messageID == tempID } == true
                        val realChatID = result.data.data.chatID
                        if (stillTemp && realChatID.isNotEmpty()) {
                            joinChat(realChatID)
                            loadMessages(realChatID)
                        }
                    }
                    is Resource.Error -> {
                        Log.e("ChatsViewModel", "Send message error: ${result.message}")
                        removeMessage(tempID)   // the send failed, so take it back out
                    }
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e("ChatsViewModel", "Exception sending message: ${e.message}")
                removeMessage(tempID)
            }
        }
    }

    fun deleteMessage(messageID: String, chatID: String) {
        _deleteMessageResult.value = Resource.Loading
        viewModelScope.launch {
            _deleteMessageResult.value = repo.deleteMessage(messageID)
            loadMessages(chatID)
        }
    }

    private fun addMessage(message: MessageModel) {
        val updated = when (val current = _messages.value) {
            is Resource.Success -> current.data + message
            else -> listOf(message)
        }
        _messages.value = Resource.Success(updated)
    }

    private fun removeMessage(messageID: String) {
        val current = _messages.value
        if (current is Resource.Success) {
            _messages.value = Resource.Success(current.data.filter { it.messageID != messageID })
        }
    }

    // No repo.disconnectSocket() here: the socket is shared by every screen.
    // Disconnect it on logout with disconnectSocket().
}